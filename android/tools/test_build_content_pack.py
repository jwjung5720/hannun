"""Regression checks for byte-stable, cross-platform content generation."""

import json
from pathlib import Path
import tempfile
import unittest

from build_content_pack import ANDROID_ROOT, write_json


class ContentSerializationTest(unittest.TestCase):
    def test_json_uses_git_lf_bytes_before_manifest_hashing(self):
        temporary_root = ANDROID_ROOT / "build/content-tool-tests"
        temporary_root.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=temporary_root) as directory:
            output = Path(directory) / "cards.json"
            value = {"cards": [{"korean_text": "화장실", "status": "draft"}]}
            write_json(output, value)
            data = output.read_bytes()
            self.assertNotIn(b"\r\n", data)
            self.assertTrue(data.endswith(b"\n"))
            self.assertEqual(json.loads(data), value)
            write_json(output, value)
            self.assertEqual(output.read_bytes(), data)


if __name__ == "__main__":
    unittest.main()
