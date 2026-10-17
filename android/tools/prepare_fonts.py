"""Fetch pinned OFL font blobs, verify checksums, and build a Korean subset."""

import base64
import hashlib
import io
import json
from pathlib import Path
import sys
import urllib.request
import zipfile

ANDROID_ROOT = Path(__file__).resolve().parents[1]
MODULE = ANDROID_ROOT / "core/designsystem"
TOOLS = ANDROID_ROOT / ".tmp/fonttools"
WHEEL_URL = "https://files.pythonhosted.org/packages/3d/61/4161946319472aaa9b897bd18ad5108a5b10f5ebaa503d921a001ac4fff9/fonttools-4.67.0-py3-none-any.whl"
WHEEL_SHA256 = "4304f03ed7f4ba000a8dcc941ad854bfa52e2f3b6112b8f099b6f431cf98e701"


def fetch(url):
    request = urllib.request.Request(url, headers={"User-Agent": "Hannun-build"})
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read()


def fonttools():
    if not (TOOLS / "fontTools/__init__.py").exists():
        wheel = fetch(WHEEL_URL)
        if hashlib.sha256(wheel).hexdigest() != WHEEL_SHA256:
            raise RuntimeError("fontTools wheel checksum mismatch")
        with zipfile.ZipFile(io.BytesIO(wheel)) as archive:
            for name in archive.namelist():
                target = (TOOLS / name).resolve()
                if not target.is_relative_to(TOOLS.resolve()):
                    raise RuntimeError("unsafe wheel entry")
            archive.extractall(TOOLS)
    sys.path.insert(0, str(TOOLS))


def blob(repository, expected_sha):
    data = json.loads(fetch(f"https://api.github.com/repos/{repository}/git/blobs/{expected_sha}"))
    content = base64.b64decode(data["content"])
    actual = hashlib.sha1(f"blob {len(content)}\0".encode() + content).hexdigest()
    if actual != expected_sha:
        raise RuntimeError("Git blob checksum mismatch")
    return content


def main():
    fonttools()
    from fontTools import subset
    from fontTools.ttLib import TTFont

    definitions = [
        ("google/fonts", "0cb13a998ed525ba226d911b10d6c4c4f923a961", "plus_jakarta_sans.ttf",
         "https://github.com/google/fonts/tree/main/ofl/plusjakartasans"),
        ("orioncactus/pretendard", "32b0811eae2cbfeb5f6ddaf34015ecaa726b006a", "hannun_korean.ttf",
         "https://github.com/orioncactus/pretendard/tree/main/packages/pretendard"),
    ]
    records = []
    for repository, sha, filename, source in definitions:
        data = blob(repository, sha)
        output = MODULE / "src/main/res/font" / filename
        output.parent.mkdir(parents=True, exist_ok=True)
        if filename == "hannun_korean.ttf":
            font = TTFont(io.BytesIO(data), recalcTimestamp=False)
            options = subset.Options()
            options.name_IDs = ["*"]
            options.name_languages = ["*"]
            subsetter = subset.Subsetter(options=options)
            subsetter.populate(unicodes=set(range(0x100)) | set(range(0x1100, 0x1200)) |
                               set(range(0x3130, 0x3190)) | set(range(0xAC00, 0xD7A4)) |
                               set(range(0xA960, 0xA980)) | set(range(0xD7B0, 0xD800)) |
                               set(range(0x2000, 0x2070)) | set(range(0xFF00, 0xFFF0)) | {0x20A9})
            subsetter.subset(font)
            # A modified font uses a different family name; retain copyright and OFL name records.
            postscript_ids = {instance.postscriptNameID for instance in font["fvar"].instances}
            for record in font["name"].names:
                if record.nameID in (1, 4, 6, 16):
                    name = "HannunKorean" if record.nameID == 6 else "Hannun Korean"
                    record.string = name.encode(record.getEncoding())
                elif record.nameID == 25:
                    record.string = "HannunKorean".encode(record.getEncoding())
                elif record.nameID == 3 or record.nameID in postscript_ids:
                    name = record.toUnicode().replace("PretendardVariable", "HannunKorean")
                    record.string = name.encode(record.getEncoding())
            font.save(output)
        else:
            output.write_bytes(data)
        records.append({"file": filename, "source": source, "git_blob_sha1": sha,
                        "source_sha256": hashlib.sha256(data).hexdigest(),
                        "bundled_sha256": hashlib.sha256(output.read_bytes()).hexdigest()})

    for repository, sha, filename in [
        ("google/fonts", "ea69b0ca12a02556c436680ea0a159efb7a748fa", "plus-jakarta-sans-OFL.txt"),
        ("orioncactus/pretendard", "160421b6039671e5c85e1646bee4167844a5d69c", "pretendard-OFL.txt"),
    ]:
        output = MODULE / "src/main/assets/licenses" / filename
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_bytes(blob(repository, sha))
    (MODULE / "FONT-PROVENANCE.json").write_text(
        json.dumps({"fonttools_version": "4.67.0", "fonttools_wheel_sha256": WHEEL_SHA256, "fonts": records}, indent=2) + "\n",
        encoding="utf-8", newline="\n",
    )
    print("Prepared verified Plus Jakarta Sans and Hannun Korean (Pretendard subset), with OFL licenses.")


if __name__ == "__main__":
    main()
