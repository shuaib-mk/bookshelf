from pathlib import Path
from PIL import Image
import hashlib,json
root=Path(__file__).resolve().parent
src=root/'src/main/assets/books'
out=root/'starter-assets'
(out/'books').mkdir(parents=True,exist_ok=True)
index={}
for b in json.loads((src.parent/'archive.json').read_text('utf8')):
    id=str(b['archiveId'])
    data=(src/(id+'.txt')).read_bytes()
    index[id]=[len(data),hashlib.sha256(data).hexdigest()]
    with Image.open(src/(id+'.jpg')) as image:
        image.thumbnail((480,720),Image.Resampling.LANCZOS)
        image.convert('RGB').save(out/'books'/(id+'.jpg'),quality=85,optimize=True)
(out/'starter.json').write_text(json.dumps(index,separators=(',',':')),encoding='utf8')
