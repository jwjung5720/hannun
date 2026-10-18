import json
from pathlib import Path
import tempfile
import unittest

from check_release import MANUAL_GATES, assess


class ReleaseGateTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parents[2] / ".tmp")
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)

    def test_absent_evidence_never_becomes_a_release_approval(self):
        report = assess(self.root, {})
        self.assertFalse(report["ready"])
        self.assertTrue(all(not row["passed"] for row in report["gates"]))

    def fixture(self, count=100):
        path = self.root / "android/app/src/main/assets/content/base/cards.json"
        path.parent.mkdir(parents=True)
        rows = [{"id": f"c{i}", "korean_text": f"간판{i}", "category": ("DAILY", "TRANSPORT", "SHOPPING", "FOOD", "SIGHTS")[i % 5], "l10n": {lang: {"status": "published", "reviewed_by": "Fixture reviewer", "reviewed_at": "2020-01-01"} for lang in ("en", "ja")}} for i in range(count)]
        path.write_text(json.dumps({"cards": rows}), encoding="utf-8")
        outputs = {
            "android/app/build/outputs/apk/release/app-release-unsigned.apk": b"test-only-artifact",
            "android/app/src/main/baseline-prof.txt": b"HSPLapp/hannun/app/MainActivity;->onCreate(Landroid/os/Bundle;)V\n",
            "android/app/build/test-results/testDebugUnitTest/TEST-fixture.xml": b'<testsuite name="ContentValidationTest" tests="1" failures="0" errors="0" skipped="0"/>',
            "android/phase20-build.log": b"BUILD SUCCESSFUL\n",
            "release/evidence/fixture.txt": b"Temporary test fixture; not real release evidence.",
        }
        for name, data in outputs.items():
            file = self.root / name
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_bytes(data)
        return {"gates": {name: {"status": "passed", "reviewer": "Fixture reviewer", "reviewed_at": "2020-01-01", "evidence_path": "release/evidence/fixture.txt"} for name in MANUAL_GATES}}

    def test_twenty_card_milestone_does_not_override_the_prd_hundred_card_release_requirement(self):
        report = assess(self.root, self.fixture(20))
        self.assertFalse(report["ready"])
        self.assertFalse(next(row for row in report["gates"] if row["id"] == "published_content")["passed"])

    def test_signed_attestations_need_local_nonempty_evidence_and_cannot_escape_the_workspace(self):
        evidence = self.fixture()
        self.assertTrue(assess(self.root, evidence)["ready"])
        first = next(iter(evidence["gates"].values()))
        first["evidence_path"] = "../outside.txt"
        self.assertFalse(assess(self.root, evidence)["ready"])
        first["evidence_path"] = "release/evidence/fixture.txt"
        first["reviewer"] = None
        self.assertFalse(assess(self.root, evidence)["ready"])

    def test_failed_or_skipped_tests_block_release_even_with_complete_manual_attestations(self):
        evidence = self.fixture()
        report_file = self.root / "android/app/build/test-results/testDebugUnitTest/TEST-fixture.xml"
        report_file.write_text('<testsuite tests="1" failures="1" errors="0" skipped="0"/>')
        self.assertFalse(assess(self.root, evidence)["ready"])

    def test_null_or_non_text_content_reviewers_cannot_satisfy_the_human_review_gate(self):
        evidence = self.fixture()
        path = self.root / "android/app/src/main/assets/content/base/cards.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        for invalid in (None, False, 123):
            with self.subTest(reviewer=invalid):
                data["cards"][0]["l10n"]["en"]["reviewed_by"] = invalid
                path.write_text(json.dumps(data), encoding="utf-8")
                self.assertFalse(assess(self.root, evidence)["ready"])

    def test_withdrawn_cards_do_not_satisfy_the_hundred_active_sign_release_requirement(self):
        evidence = self.fixture()
        manifest = self.root / "android/app/src/main/assets/content/base/manifest.json"
        manifest.write_text(json.dumps({"withdrawn": ["c0"]}), encoding="utf-8")
        self.assertFalse(assess(self.root, evidence)["ready"])

    def test_malformed_test_counts_fail_closed_instead_of_crashing_the_report(self):
        evidence = self.fixture()
        path = self.root / "android/app/build/test-results/testDebugUnitTest/TEST-fixture.xml"
        path.write_text('<testsuite name="ContentValidationTest" tests="many" failures="0"/>')
        self.assertFalse(assess(self.root, evidence)["ready"])

    def test_malformed_evidence_containers_remain_pending(self):
        self.fixture()
        self.assertFalse(assess(self.root, {"gates": None})["ready"])


if __name__ == "__main__":
    unittest.main()
