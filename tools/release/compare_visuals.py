import hashlib
import json
from pathlib import Path
from PIL import Image, ImageDraw, ImageOps

root = Path(__file__).resolve().parents[2]
pairs = [
    ("HOME", root / "android/design-reference/home.png", root / "android/app/src/test/snapshots/home-1.png"),
    ("LEARN", root / "android/design-reference/learn.png", root / "android/app/src/test/snapshots/learn.png"),
    ("RESULT", root / "android/design-reference/result.png", root / "android/app/build/snapshots/result.png"),
]
canvas = Image.new("RGB", (744, 3 * 680), "#eeeeee")
draw = ImageDraw.Draw(canvas)
sources = []
for row, (label, html, native) in enumerate(pairs):
    for column, path in enumerate((html, native)):
        with Image.open(path) as original:
            image = ImageOps.contain(original.convert("RGB"), (360, 640))
            x, y = 8 + column * 372, row * 680
            draw.text((x, y + 6), f"{label} - {'HTML' if column == 0 else 'ANDROID'} {original.width}x{original.height}", fill="black")
            canvas.paste(image, (x + (360-image.width)//2, y+30))
            sources.append({"path": path.relative_to(root).as_posix(), "size": list(original.size), "sha256": hashlib.sha256(path.read_bytes()).hexdigest()})
output = root / "release"
output.mkdir(exist_ok=True)
canvas.save(output / "visual-comparison.png", optimize=True)
(output / "visual-comparison-sources.json").write_text(json.dumps(sources, indent=2) + "\n", encoding="utf-8")
