"""Build the bundled pack from editable, reviewable source without publishing drafts.

Requires Pillow and an explicit local ffmpeg binary. No network or voice generation.
"""

from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import subprocess

from PIL import Image

ANDROID_ROOT = Path(__file__).resolve().parents[1]
REPOSITORY_ROOT = ANDROID_ROOT.parent
SOURCE = ANDROID_ROOT / "content/source/cards.json"
OUTPUT = ANDROID_ROOT / "app/src/main/assets/content/base"

JAPANESE_DRAFTS = {
    "restroom": ("トイレ", "駅・デパート・飲食店などで使われる案内です。", "トイレはどこですか？", "公共の通路にある案内板。", "ファジャンシル"),
    "exit": ("出口", "駅や建物から出るときは、矢印の方向へ進みます。", "出口はどこですか？", "駅の壁にある文字と矢印。", "チュルグ"),
    "convenience": ("コンビニ", "飲み物やお菓子のほか、交通カードのチャージもできます。", "コンビニはどこですか？", "街角の店先にある看板。", "ピョニジョム"),
    "pharmacy": ("薬局", "薬を買ったり、薬剤師に相談したりできるお店です。", "薬局はどこですか？", "緑の十字のそばに文字がある店先。", "ヤックク"),
    "entrance": ("入口", "建物や施設に入るときの案内です。「出口（출구）」の反対です。", "入口はどこですか？", "公共施設の前にある案内板。", "イプク"),
    "subway": ("地下鉄", "地下鉄に乗るときは、この表示を探してみましょう。", "地下鉄の駅はどこですか？", "道路から下りる階段のそばにある看板。", "チハチョル"),
    "transfer": ("乗り換え", "別の路線に乗り換えるときの案内です。矢印に従って進みます。", "ここで乗り換えればいいですか？", "駅の通路にある文字と路線のマーク。", "ファンスン"),
    "checkout": ("レジ（会計）", "買うものが決まったら、ここでお金を払います。", "ここでお会計ですか？", "店内のカウンターの上にある看板。", "ケサンデ"),
    "takeout": ("持ち帰り（テイクアウト）", "飲食店で料理や飲み物を持ち帰るときに使います。", "持ち帰りでお願いします。", "カフェのカウンターに置かれた小さな看板。", "ポジャン"),
    "busstop": ("バス停", "バスに乗るときは、この表示のある場所で待ちます。", "バス停はどこですか？", "道路沿いに立つ案内板。", "ポスジョンニュジャン"),
}


def write_json(path: Path, value: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def import_prototype() -> None:
    if SOURCE.exists():
        raise RuntimeError("Source already exists; review changes manually instead of overwriting it.")
    result = subprocess.run(
        ["node", "-e", "process.stdout.write(JSON.stringify(require(process.argv[1]).cards))", str(REPOSITORY_ROOT / "design/domain.js")],
        check=True, capture_output=True, encoding="utf-8",
    )
    cards = []
    for original in json.loads(result.stdout):
        meaning, context, phrase, alt, reading = JAPANESE_DRAFTS[original["id"]]
        common = {"status": "draft"}
        cards.append({
            "id": original["id"], "revision": 1, "category": original["category"].upper(),
            "korean_text": original["text"], "image": f"images/{original['id']}.webp",
            "audio": f"audio/{original['id']}.ogg", "focus": original["focus"],
            "brief": {"intent": original["text"] + " 안내 표지", "situation": "한국 여행 중 해당 표지를 만났을 때", "action": "표지의 뜻을 이해하고 필요한 장소로 이동하거나 요청한다"},
            "l10n": {
                "en": {"meaning": original["meaning"], "context": original["context"],
                       "phrase": {"ko": original["cue"], "text": original["cueMeaning"]}, "alt": original["alt"], **common},
                "ja": {"meaning": meaning, "context": context, "phrase": {"ko": original["cue"], "text": phrase},
                       "alt": alt, "reading": reading, **common},
            },
        })
    write_json(SOURCE, {"cards": cards})


def build(ffmpeg: Path) -> None:
    if not ffmpeg.is_file():
        raise FileNotFoundError(ffmpeg)
    cards = json.loads(SOURCE.read_text(encoding="utf-8"))["cards"]
    audio_manifest = json.loads((REPOSITORY_ROOT / "design/assets/audio/manifest.json").read_text(encoding="utf-8"))
    if audio_manifest["provider"] != "Typecast" or audio_manifest["voice_name"]["eng"] != "Jiseon":
        raise RuntimeError("The approved Typecast Jiseon source is required.")
    voices = {entry["id"]: entry for entry in audio_manifest["cards"]}
    provenance = []
    for card in cards:
        card_id = card["id"]
        image_source = REPOSITORY_ROOT / "design/assets" / f"{card_id}.png"
        voice = voices[card_id]
        audio_source = REPOSITORY_ROOT / "design" / voice["file"]
        if sha256(audio_source) != voice["sha256"]:
            raise RuntimeError(f"Typecast source checksum mismatch: {card_id}")
        image_target, audio_target = OUTPUT / card["image"], OUTPUT / card["audio"]
        image_target.parent.mkdir(parents=True, exist_ok=True)
        audio_target.parent.mkdir(parents=True, exist_ok=True)
        with Image.open(image_source) as image:
            image = image.convert("RGB")
            image.thumbnail((1440, 1080), Image.Resampling.LANCZOS)
            image.save(image_target, format="WEBP", quality=90, method=6)
        subprocess.run([
            str(ffmpeg), "-hide_banner", "-loglevel", "error", "-y", "-i", str(audio_source),
            "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
            "-c:a", "libvorbis", "-q:a", "4", "-ac", "1", "-ar", "24000", str(audio_target),
        ], check=True)
        provenance.append({"id": card_id, "image_source_sha256": sha256(image_source),
                           "audio_source_sha256": sha256(audio_source), "audio_provider": "Typecast", "voice": "Jiseon"})
    # Editorial briefs stay outside the distributed bundle.
    write_json(OUTPUT / "cards.json", {"cards": [{key: value for key, value in card.items() if key != "brief"} for card in cards]})
    paths = ["cards.json"] + sorted(card[key] for card in cards for key in ("image", "audio"))
    manifest = {
        "schema_version": 1, "pack_version": "base-1", "min_app_version": 1,
        "locales": ["en"], "withdrawn": [], "development_only": True,
        "files": {path: {"size": (OUTPUT / path).stat().st_size, "sha256": sha256(OUTPUT / path)} for path in paths},
    }
    write_json(OUTPUT / "manifest.json", manifest)
    write_json(ANDROID_ROOT / "content/source/provenance.json", {
        "basis": "Existing HTML prototype; human publication review remains pending.",
        "ffmpeg_sha256": sha256(ffmpeg), "media": provenance,
    })
    print(f"Built {len(cards)} cards; {sum((OUTPUT / path).stat().st_size for path in paths):,} bytes. Drafts remain unpublished.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ffmpeg", type=Path, required=True)
    parser.add_argument("--import-prototype", action="store_true")
    arguments = parser.parse_args()
    if arguments.import_prototype:
        import_prototype()
    build(arguments.ffmpeg)
