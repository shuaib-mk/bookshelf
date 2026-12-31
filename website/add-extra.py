"""Prepare one optional Readvyn download. Requires Pillow."""
import argparse
import hashlib
import json
import re
from io import BytesIO
from pathlib import Path

from PIL import Image, ImageOps


def encode(image, edge, limit):
    image = image.copy()
    image.thumbnail((edge, edge), Image.Resampling.LANCZOS)
    for quality in (93, 86, 78, 68):
        data = BytesIO()
        image.save(data, format="WEBP", quality=quality, method=5)
        if data.tell() <= limit:
            return data.getvalue()
    raise ValueError("Image too large. Try a smaller source.")


def add(folder, key, name, kind, source, replace):
    if not re.fullmatch("[a-z0-9-]{1,48}", key) or key.endswith("-preview"):
        raise ValueError("Use a lowercase ID without the reserved -preview suffix.")
    name = name.strip()
    if not 1 <= len(name) <= 42:
        raise ValueError("Choose a display name of 1 to 42 characters.")
    catalog = folder / "catalog.json"
    entries = json.loads(catalog.read_text(encoding="utf8"))
    index = next((i for i, item in enumerate(entries) if item["id"] == key), len(entries))
    if index < len(entries) and not replace:
        raise ValueError("That ID exists. Use --replace to update it.")
    with Image.open(source) as image:
        art = ImageOps.exif_transpose(image).convert("RGBA")
        if kind == "decor":
            bounds = art.getchannel("A").getbbox()
            if not bounds:
                raise ValueError("Empty artwork.")
            art = art.crop(bounds)
        full = encode(art, 2048, 2_000_000)
        preview = encode(art, 240, 65536)
    entries[index:index+1] = [dict(id=key, type=kind, name=name, sha256=hashlib.sha256(full).hexdigest())]
    raw = (json.dumps(entries, ensure_ascii=False, indent=2) + "\n").encode()
    if len(raw) > 2_000_000:
        raise ValueError("Catalog exceeds the app's 2 MB limit.")
    (folder / (key + ".webp")).write_bytes(full)
    (folder / (key + "-preview.webp")).write_bytes(preview)
    catalog.write_bytes(raw)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("type", choices=["decor", "finish"])
    parser.add_argument("id")
    parser.add_argument("name")
    parser.add_argument("source", type=Path)
    parser.add_argument("--replace", action="store_true")
    args = parser.parse_args()
    add(Path(__file__).resolve().parent / "extras", args.id, args.name, args.type, args.source, args.replace)
