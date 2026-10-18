"""Build a deterministic content archive; Android PackValidator remains the runtime authority."""
import argparse
from datetime import date
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import tempfile
import zipfile


class PackBuildError(ValueError):
    pass


def _pairs(items):
    result = {}
    for key, value in items:
        if key in result:
            raise PackBuildError(f"Duplicate JSON field: {key}")
        result[key] = value
    return result


def _json(data):
    return (json.dumps(data, ensure_ascii=False, sort_keys=True, indent=2) + "\n").encode("utf-8")


def build_pack(source, output, version, *, release_count=None, min_app_version=1, additional_sources=()):
    source, output = Path(source), Path(output)
    temporary = None
    try:
        if source.is_symlink():
            raise PackBuildError("Symbolic source directory")
        source = source.resolve(strict=True)
        roots = [source]
        for additional in additional_sources:
            additional = Path(additional)
            if additional.is_symlink():
                raise PackBuildError("Symbolic additional source")
            roots.append(additional.resolve(strict=True))
        output = output.resolve()
        if any(output.is_relative_to(root) for root in roots):
            raise PackBuildError("Output must be outside the source directory")
        if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._-]{0,79}", version) or version == "active":
            raise PackBuildError("Unsafe pack version")
        if type(min_app_version) is not int or min_app_version < 1:
            raise PackBuildError("Invalid minimum app version")

        def read(path, maximum=16 * 1024 * 1024, root=source):
            if not isinstance(path, str) or not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._/-]{0,160}", path):
                raise PackBuildError("Unsafe asset path")
            parts = PurePosixPath(path).parts
            if any(part in (".", "..") for part in path.split("/")) or "//" in path:
                raise PackBuildError("Unsafe asset path")
            file = root
            for part in parts:
                file = file / part
                if file.is_symlink():
                    raise PackBuildError("Symbolic asset path")
            if not file.resolve(strict=True).is_relative_to(root) or not file.is_file() or file.stat().st_size > maximum:
                raise PackBuildError("Missing or oversized asset")
            return file.read_bytes()

        catalogs = [(root, json.loads(read("cards.json", 1024 * 1024, root).decode("utf-8"), object_pairs_hook=_pairs)) for root in roots]
        rows = [row for _, catalog in catalogs for row in catalog["cards"]]
        cards = {"cards": rows}
        if not isinstance(rows, list) or not rows:
            raise PackBuildError("No cards")
        identifiers = [row["id"] for row in rows]
        if len(set(identifiers)) != len(identifiers):
            raise PackBuildError("Duplicate card identifier")
        withdrawn = set()
        for root in roots:
            if (root / "manifest.json").exists():
                entries = json.loads(read("manifest.json", 1024 * 1024, root).decode("utf-8"), object_pairs_hook=_pairs).get("withdrawn", [])
                if not isinstance(entries, list) or not all(isinstance(entry, str) for entry in entries):
                    raise PackBuildError("Invalid withdrawal list")
                withdrawn.update(entries)
        active_rows = [row for row in rows if row["id"] not in withdrawn]
        if release_count is not None:
            if type(release_count) is not int or release_count < 1 or len(active_rows) != release_count:
                raise PackBuildError("Release card count does not match")
            for row in active_rows:
                for locale in ("en", "ja"):
                    translation = row["l10n"][locale]
                    reviewer = translation.get("reviewed_by")
                    if translation.get("status") != "published" or not isinstance(reviewer, str) or not reviewer.strip():
                        raise PackBuildError("Release requires published, human-reviewed English and Japanese")
                    date.fromisoformat(translation["reviewed_at"])
        files = {"cards.json": _json(cards)}
        for root, catalog in catalogs:
            for row in catalog["cards"]:
                for field in ("image", "audio"):
                    path = row[field]
                    data = read(path, root=root)
                    if path in files and files[path] != data:
                        raise PackBuildError("Conflicting asset paths between sources")
                    files[path] = data
        if len(files) > 1024 or sum(map(len, files.values())) > 64 * 1024 * 1024:
            raise PackBuildError("Pack size limit exceeded")
        if len({path.casefold() for path in files}) != len(files):
            raise PackBuildError("Case-colliding archive paths")
        manifest = {
            "schema_version": 1, "pack_version": version, "min_app_version": min_app_version,
            "locales": ["en", "ja"], "withdrawn": sorted(withdrawn),
            "files": {path: {"size": len(data), "sha256": hashlib.sha256(data).hexdigest()} for path, data in sorted(files.items())},
        }
        files["manifest.json"] = _json(manifest)
        output.parent.mkdir(parents=True, exist_ok=True)
        descriptor, name = tempfile.mkstemp(prefix=".pack-", suffix=".zip", dir=output.parent)
        os.close(descriptor)
        temporary = Path(name)
        with zipfile.ZipFile(temporary, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
            for path, data in sorted(files.items()):
                entry = zipfile.ZipInfo(path, date_time=(1980, 1, 1, 0, 0, 0))
                entry.create_system = 3
                entry.external_attr = 0o100644 << 16
                entry.compress_type = zipfile.ZIP_DEFLATED
                archive.writestr(entry, data)
        with temporary.open("r+b") as stream:
            os.fsync(stream.fileno())
        temporary.replace(output)
        return {"pack_version": version, "size": output.stat().st_size, "sha256": hashlib.sha256(output.read_bytes()).hexdigest()}
    except PackBuildError:
        raise
    except (OSError, ValueError, KeyError, TypeError) as failure:
        raise PackBuildError(str(failure)) from failure
    finally:
        if temporary is not None:
            temporary.unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--version", required=True)
    parser.add_argument("--release-count", type=int)
    parser.add_argument("--min-app-version", type=int, default=1)
    parser.add_argument("--additional-source", type=Path, action="append", default=[])
    options = parser.parse_args()
    try:
        result = build_pack(options.source, options.output, options.version, release_count=options.release_count, min_app_version=options.min_app_version, additional_sources=options.additional_source)
    except PackBuildError as failure:
        parser.exit(1, f"Pack rejected: {failure}\n")
    print(json.dumps(result, sort_keys=True))


if __name__ == "__main__":
    main()
