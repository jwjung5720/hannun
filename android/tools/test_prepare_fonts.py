"""Check that modified font names obey the reserved-name rule and retain attribution."""

import unittest

from prepare_fonts import MODULE, fonttools

fonttools()
from fontTools.ttLib import TTFont


class FontNamingTest(unittest.TestCase):
    def test_modified_font_renames_all_variable_postscript_instances(self):
        with TTFont(MODULE / "src/main/res/font/hannun_korean.ttf") as font:
            postscript_ids = {instance.postscriptNameID for instance in font["fvar"].instances}
            naming_ids = {1, 3, 4, 6, 16, 25} | postscript_ids
            for record in font["name"].names:
                if record.nameID in naming_ids:
                    self.assertNotIn("Pretendard", record.toUnicode())
            self.assertTrue(any(record.nameID == 0 and "Kil" in record.toUnicode() for record in font["name"].names))


if __name__ == "__main__":
    unittest.main()
