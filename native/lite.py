"""Prepare the Lite resource tree. Originals in src/main are never changed."""
from pathlib import Path
import shutil
from PIL import Image

base = Path(__file__).resolve().parent
src = base / 'src/main'
dest = base / 'build/lite-inputs'
for folder in ('assets','res'):
    target = dest / folder
    if target.exists():
        for old in target.rglob('*'):
            if old.is_file() and not (src / old.relative_to(dest)).exists():
                old.unlink()
    for path in (src / folder).rglob('*'):
        if not path.is_file():
            continue
        out = dest / path.relative_to(src)
        out.parent.mkdir(parents=True,exist_ok=True)
        if path.suffix == '.jpg' and path.parent.name=='books':
            with Image.open(path) as img:
                img.thumbnail((360,540),Image.Resampling.LANCZOS)
                img.convert('RGB').save(out,quality=78,optimize=True)
        elif path.suffix=='.jpg' and folder=='res':
            with Image.open(path) as img:
                img.save(out,quality=86,optimize=True)
        elif path.suffix=='.png' and path.parent.name=='decor':
            with Image.open(path) as img:
                img.save(out,optimize=True)
        elif path.name in ('note_paper.webp','note_clip.webp','shelf_collection.webp','bookends.webp','hourglass.webp'):
            with Image.open(path) as img:
                img.save(out,quality=86,method=5)
        else:
            shutil.copyfile(path,out)
        if out.stat().st_size>path.stat().st_size:
            shutil.copyfile(path,out)
manifest=(src/'AndroidManifest.xml').read_text(encoding='utf8')
(dest/'AndroidManifest.xml').write_text(manifest.replace('android:label="Readvyn"', 'android:label="Readvyn Lite"'),encoding='utf8')
print('Lite asset savings:',sum((src / p.relative_to(dest)).stat().st_size-p.stat().st_size for p in dest.rglob('*') if p.is_file()))
