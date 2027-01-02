"""Use smaller, pixel-identical decoration textures in signed builds."""
from pathlib import Path
from io import BytesIO
from PIL import Image

base = Path(__file__).resolve().parent
dest = base / 'build/compact/decor'
dest.mkdir(parents=True, exist_ok=True)
for source in (base / 'src/main/assets/decor').glob('*.png'):
    original = Image.open(source).convert('RGBA')
    data = BytesIO()
    original.save(data, 'WEBP', lossless=True, exact=True, method=6)
    decoded = Image.open(BytesIO(data.getvalue())).convert('RGBA')
    if decoded.size != original.size or decoded.tobytes() != original.tobytes():
        raise ValueError(source.name)
    # BitmapFactory reads the header. Keep the asset key stable across editions.
    target = dest / source.name
    target.write_bytes(min(source.read_bytes(), data.getvalue(), key=len))
