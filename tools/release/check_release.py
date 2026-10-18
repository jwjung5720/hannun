"""Assess release evidence without substituting implementation progress for release approval."""
import argparse
from collections import Counter
from datetime import date
import hashlib
import json
from pathlib import Path
import re
import unicodedata
import xml.etree.ElementTree as ET

MANUAL_GATES = (
    "device_e2e", "talkback", "performance_audio_monkey", "human_language_rights_audio",
    "usability", "learning_pilot", "html_parity", "signing_and_play", "owner_contact",
)


def _reviewed(record):
    try:
        reviewer = record.get("reviewed_by")
        return isinstance(reviewer, str) and bool(reviewer.strip()) and date.fromisoformat(record["reviewed_at"]) <= date.today()
    except (ValueError, KeyError, TypeError, AttributeError):
        return False


def assess(root, evidence):
    root = Path(root).resolve()
    evidence = evidence if isinstance(evidence, dict) else {}
    attestations = evidence.get("gates")
    attestations = attestations if isinstance(attestations, dict) else {}
    gates = []
    def add(identifier, passed, detail):
        gates.append({"id": identifier, "passed": bool(passed), "detail": detail})

    try:
        rows = json.loads((root / "android/app/src/main/assets/content/base/cards.json").read_text(encoding="utf-8"))["cards"]
        manifest_path = root / "android/app/src/main/assets/content/base/manifest.json"
        withdrawn = json.loads(manifest_path.read_text(encoding="utf-8")).get("withdrawn", []) if manifest_path.is_file() else []
        if not isinstance(withdrawn, list) or not all(isinstance(value, str) for value in withdrawn):
            raise ValueError("Invalid withdrawal list")
        published = [row for row in rows if row["id"] not in withdrawn and all(row["l10n"].get(lang, {}).get("status") == "published" and _reviewed(row["l10n"][lang]) for lang in ("en", "ja"))]
        unique = {unicodedata.normalize("NFC", row["korean_text"]).strip() for row in published}
        counts = Counter(row["category"] for row in published)
        valid_content = len(unique) >= 100 and len(unique) == len(published) == len({row["id"] for row in published}) and all(counts[category] >= 15 for category in ("DAILY", "TRANSPORT", "SHOPPING", "FOOD", "SIGHTS"))
        add("published_content", valid_content, f"en/ja reviewed distinct signs: {len(unique)}; PRD requires 100 and 15 per category")
    except (OSError, ValueError, KeyError, TypeError, AttributeError):
        add("published_content", False, "Published content or review metadata is unavailable")

    suites = []
    malformed = False
    for path in root.glob("android/**/build/test-results/**/TEST-*.xml"):
        if "buildSrc" in path.parts:
            continue
        try:
            suites.append(ET.parse(path).getroot())
        except (OSError, ET.ParseError):
            malformed = True
    def clean(suite):
        try:
            return int(suite.get("tests", 0)) > 0 and all(int(suite.get(key, 0)) == 0 for key in ("failures", "errors", "skipped"))
        except (ValueError, TypeError):
            return False
    build_log = root / "android/phase20-build.log"
    built = build_log.is_file() and "BUILD SUCCESSFUL" in build_log.read_text(encoding="utf-8", errors="replace")
    add("unit_tests", built and bool(suites) and not malformed and all(clean(suite) for suite in suites), "Requires the Phase20 full build log and clean JUnit reports")
    add("runtime_content", any("ContentValidationTest" in suite.get("name", "") and clean(suite) for suite in suites), "Uses the Android runtime content validation suite")
    apk = root / "android/app/build/outputs/apk/release/app-release-unsigned.apk"
    add("release_apk", apk.is_file() and apk.stat().st_size > 0, hashlib.sha256(apk.read_bytes()).hexdigest() if apk.is_file() else "Release APK is missing")
    profile = root / "android/app/src/main/baseline-prof.txt"
    profile_valid = profile.is_file() and any(re.match(r"^[HSP]*L[^;]+;", line) for line in profile.read_text(encoding="utf-8").splitlines())
    add("baseline_profile", profile_valid, "Requires a generated and reviewed baseline profile")

    for identifier in MANUAL_GATES:
        record = attestations.get(identifier, {})
        record = record if isinstance(record, dict) else {}
        approved = False
        try:
            reviewer = record.get("reviewer")
            path = (root / record["evidence_path"]).resolve()
            approved = record.get("status") == "passed" and isinstance(reviewer, str) and bool(reviewer.strip()) and date.fromisoformat(record["reviewed_at"]) <= date.today() and path.is_relative_to(root) and path.is_file() and path.stat().st_size > 0
        except (ValueError, KeyError, TypeError, OSError):
            pass
        add(identifier, approved, "Requires a dated reviewer and nonempty local evidence; pending is not passed")
    return {"ready": all(row["passed"] for row in gates), "gates": gates}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[2])
    parser.add_argument("--evidence", type=Path)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    evidence_path = args.evidence or args.root / "release/evidence.json"
    evidence = json.loads(evidence_path.read_text(encoding="utf-8")) if evidence_path.is_file() else {}
    report = assess(args.root, evidence)
    text = json.dumps(report, ensure_ascii=False, indent=2) + "\n"
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(text, encoding="utf-8")
    print(text)
    raise SystemExit(0 if report["ready"] else 1)


if __name__ == "__main__":
    main()
