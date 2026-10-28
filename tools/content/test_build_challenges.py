import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from build_challenges import build


class ChallengeBuildTest(unittest.TestCase):
    def test_manifest_version_name_is_rejected_before_writing(self):
        with tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parents[2] / ".tmp") as directory:
            root = Path(directory)
            source = root / "source.json"
            source.write_text('{"version":"manifest"}', encoding="utf-8")
            with self.assertRaises(ValueError):
                build(source, root / "out")

    def test_duplicate_source_keys_are_not_silently_canonicalized(self):
        with tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parents[2] / ".tmp") as directory:
            root = Path(directory)
            source = root / "source.json"
            source.write_text('{"version":"test-1","version":"test-2"}', encoding="utf-8")
            with self.assertRaises(ValueError):
                build(source, root / "out")

    def setUp(self):
        self.temporary_root = Path(__file__).resolve().parents[2] / ".tmp"
        self.temporary_root.mkdir(exist_ok=True)

    def test_rebuild_is_deterministic_and_hashes_lf_bytes(self):
        with tempfile.TemporaryDirectory(dir=self.temporary_root) as directory:
            root = Path(directory)
            source = root / "source.json"
            source.write_text('{"version":"test-1","text":"선불"}', encoding="utf-8")
            output = root / "out"
            build(source, output)
            first = (output / "manifest.json").read_bytes()
            build(source, output)
            self.assertEqual(first, (output / "manifest.json").read_bytes())
            data = (output / "test-1.json").read_bytes()
            entry = json.loads(first)["files"]["test-1"]
            self.assertNotIn(b"\r", data)
            self.assertEqual(entry["size"], len(data))
            self.assertEqual(entry["sha256"], hashlib.sha256(data).hexdigest())

    def test_version_cannot_be_replaced_and_previous_versions_are_retained(self):
        with tempfile.TemporaryDirectory(dir=self.temporary_root) as directory:
            root = Path(directory)
            source, output = root / "source.json", root / "out"
            source.write_text('{"version":"test-1","value":1}', encoding="utf-8")
            build(source, output)
            source.write_text('{"version":"test-1","value":2}', encoding="utf-8")
            with self.assertRaises(ValueError):
                build(source, output)
            source.write_text('{"version":"test-2","value":2}', encoding="utf-8")
            build(source, output)
            manifest = json.loads((output / "manifest.json").read_bytes())
            self.assertEqual(set(manifest["files"]), {"test-1", "test-2"})
            self.assertEqual(json.loads((output / "test-1.json").read_bytes())["value"], 1)

    def test_unsafe_version_and_source_overwrite_are_rejected(self):
        with tempfile.TemporaryDirectory(dir=self.temporary_root) as directory:
            root = Path(directory)
            source = root / "test-1.json"
            source.write_text('{"version":"../escape"}', encoding="utf-8")
            with self.assertRaises(ValueError):
                build(source, root / "out")
            source.write_text('{"version":"test-1"}', encoding="utf-8")
            original = source.read_bytes()
            with self.assertRaises(ValueError):
                build(source, root)
            self.assertEqual(source.read_bytes(), original)


if __name__ == "__main__":
    unittest.main()
