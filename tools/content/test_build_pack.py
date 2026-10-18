import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import zipfile
import shutil

from build_pack import PackBuildError, build_pack


class PackBuilderTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parents[2] / ".tmp")
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.source = self.root / "source"
        self.source.mkdir()
        self.row = {"id": "sample", "revision": 1, "image": "images/sample.webp", "audio": "audio/sample.ogg", "l10n": {lang: {"status": "draft"} for lang in ("en", "ja")}}
        for path in ("images/sample.webp", "audio/sample.ogg"):
            target = self.source / path
            target.parent.mkdir(exist_ok=True)
            target.write_bytes(b"test-fixture-only")
        self.save()

    def save(self):
        (self.source / "cards.json").write_text(json.dumps({"cards": [self.row]}), encoding="utf-8")

    def test_reproducible_zip_has_all_exact_file_hashes_and_preserves_drafts(self):
        first, second = self.root / "first.zip", self.root / "second.zip"
        build_pack(self.source, first, "candidate-1")
        build_pack(self.source, second, "candidate-1")
        self.assertEqual(first.read_bytes(), second.read_bytes())
        with zipfile.ZipFile(first) as archive:
            manifest = json.loads(archive.read("manifest.json"))
            self.assertEqual(manifest["pack_version"], "candidate-1")
            for path, description in manifest["files"].items():
                data = archive.read(path)
                self.assertEqual(description, {"size": len(data), "sha256": hashlib.sha256(data).hexdigest()})
            self.assertEqual(json.loads(archive.read("cards.json"))["cards"][0]["l10n"]["en"]["status"], "draft")

    def test_missing_audio_preserves_an_existing_output_and_leaves_no_temp_file(self):
        output = self.root / "pack.zip"
        output.write_bytes(b"previous")
        (self.source / "audio/sample.ogg").unlink()
        with self.assertRaises(PackBuildError):
            build_pack(self.source, output, "candidate-1")
        self.assertEqual(output.read_bytes(), b"previous")
        self.assertEqual(list(self.root.glob(".pack-*")), [])

    def test_additional_sources_extend_a_pack_without_mutating_or_duplicating_base_cards(self):
        additional = self.root / "additional"
        shutil.copytree(self.source, additional)
        row = dict(self.row, id="another")
        (additional / "cards.json").write_text(json.dumps({"cards": [row]}), encoding="utf-8")
        output = self.root / "combined.zip"
        build_pack(self.source, output, "next", additional_sources=[additional])
        with zipfile.ZipFile(output) as archive:
            self.assertEqual([row["id"] for row in json.loads(archive.read("cards.json"))["cards"]], ["sample", "another"])
        self.assertEqual(len(json.loads((self.source / "cards.json").read_text())["cards"]), 1)
        (additional / "cards.json").write_text(json.dumps({"cards": [self.row]}), encoding="utf-8")
        with self.assertRaises(PackBuildError):
            build_pack(self.source, output, "next", additional_sources=[additional])

    def test_unsafe_paths_and_overwriting_sources_are_rejected(self):
        self.row["image"] = "../outside.webp"
        self.save()
        with self.assertRaises(PackBuildError):
            build_pack(self.source, self.root / "pack.zip", "candidate-1")
        with self.assertRaises(PackBuildError):
            build_pack(self.source, self.source / "cards.json", "candidate-1")

    def test_release_requires_actual_publication_and_review_metadata_in_both_locales(self):
        with self.assertRaises(PackBuildError):
            build_pack(self.source, self.root / "pack.zip", "candidate-1", release_count=1)
        for translation in self.row["l10n"].values():
            translation.update(status="published", reviewed_by="test-only-reviewer", reviewed_at="2026-10-19")
        self.save()
        build_pack(self.source, self.root / "pack.zip", "candidate-1", release_count=1)
        del self.row["l10n"]["ja"]["reviewed_by"]
        self.save()
        with self.assertRaises(PackBuildError):
            build_pack(self.source, self.root / "bad.zip", "candidate-1", release_count=1)

    def publish_fixture(self):
        for translation in self.row["l10n"].values():
            translation.update(status="published", reviewed_by="test-only-reviewer", reviewed_at="2026-10-19")
        self.save()

    def test_null_or_non_text_reviewers_never_approve_a_release(self):
        self.publish_fixture()
        for invalid in (None, False, 123):
            self.row["l10n"]["en"]["reviewed_by"] = invalid
            self.save()
            with self.assertRaises(PackBuildError):
                build_pack(self.source, self.root / "pack.zip", "next", release_count=1)

    def test_case_colliding_paths_are_rejected_before_producing_an_uninstallable_zip(self):
        upper = self.source / "images/SAMPLE.webp"
        if not upper.exists():
            upper.write_bytes((self.source / "images/sample.webp").read_bytes())
        second = dict(self.row, id="second", image="images/SAMPLE.webp")
        (self.source / "cards.json").write_text(json.dumps({"cards": [self.row, second]}), encoding="utf-8")
        with self.assertRaises(PackBuildError):
            build_pack(self.source, self.root / "pack.zip", "next")

    def test_withdrawn_cards_do_not_count_as_active_release_content(self):
        self.publish_fixture()
        (self.source / "manifest.json").write_text(json.dumps({"withdrawn": ["sample"]}), encoding="utf-8")
        with self.assertRaises(PackBuildError):
            build_pack(self.source, self.root / "pack.zip", "next", release_count=1)

    def test_additional_source_withdrawals_are_preserved(self):
        additional = self.root / "additional"
        shutil.copytree(self.source, additional)
        (additional / "cards.json").write_text(json.dumps({"cards": [dict(self.row, id="another")]}), encoding="utf-8")
        (additional / "manifest.json").write_text(json.dumps({"withdrawn": ["another"]}), encoding="utf-8")
        output = self.root / "combined.zip"
        build_pack(self.source, output, "next", additional_sources=[additional])
        with zipfile.ZipFile(output) as archive:
            self.assertEqual(json.loads(archive.read("manifest.json"))["withdrawn"], ["another"])


if __name__ == "__main__":
    unittest.main()
