"""Package independent text challenges without changing reviews or the card-pack schema."""

from __future__ import annotations

import hashlib
import argparse
import json
from pathlib import Path
import re


def canonical(value):
    return (json.dumps(value, ensure_ascii=False, indent=2) + "\n").encode("utf-8")


def unique_pairs(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("Duplicate JSON key")
        result[key] = value
    return result


def build(source, destination):
    source, destination = Path(source), Path(destination)
    value = json.loads(source.read_text(encoding="utf-8"), object_pairs_hook=unique_pairs)
    version = value["version"]
    if not isinstance(version, str) or not re.fullmatch(r"[a-zA-Z0-9._-]{1,80}", version) or version.casefold() == "manifest":
        raise ValueError("Unsafe version")
    data = canonical(value)
    destination.mkdir(parents=True, exist_ok=True)
    target = destination / (version + ".json")
    if target.resolve() == source.resolve():
        raise ValueError("Source cannot be overwritten")
    if target.exists() and target.read_bytes() != data:
        raise ValueError("Catalog versions are immutable; use a new version")
    manifest_path = destination / "manifest.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"), object_pairs_hook=unique_pairs) if manifest_path.exists() else {"schema_version": 1, "files": {}}
    manifest["current_version"] = version
    manifest["files"][version] = {"file": target.name, "size": len(data), "sha256": hashlib.sha256(data).hexdigest()}
    target.write_bytes(data)
    manifest_path.write_bytes(canonical(manifest))


if __name__ == "__main__":
    root = Path(__file__).resolve().parents[2]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, default=root / "android/content/challenges/challenge-1.json")
    parser.add_argument("--output", type=Path, default=root / "android/app/src/main/assets/challenges")
    args = parser.parse_args()
    build(args.source, args.output)
