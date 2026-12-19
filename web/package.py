import hashlib
import json
import re
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED

root = Path(__file__).resolve().parent.parent / "web-preview"
worker = (root / "worker.js").read_text(encoding="utf8")
files = json.loads(re.search(r"^const files=(\[.*?\]);", worker, re.M)[1]) + ["worker.js"]
if not {"index.html","reader.html","install.html","app.webmanifest","icon192.png","icon.png"} <= set(files):
    raise ValueError("Incomplete app")
out = root / "Shelf-web-preview.zip"
tmp = out.with_suffix(".tmp")
with ZipFile(tmp, "w") as z:
    for name in sorted(files):
        if not re.fullmatch(r"(?:decor/|books/)?[\w.-]+", name) or name.endswith(".zip"):
            raise ValueError(name)
        z.writestr(ZipInfo(name), (root / name).read_bytes(), compress_type=ZIP_DEFLATED)
with ZipFile(tmp) as z:
    for name in files:
        if z.read(name) != (root / name).read_bytes():
            raise ValueError(name)
tmp.replace(out)
digest = hashlib.sha256(out.read_bytes()).hexdigest()
out.with_suffix(".zip.sha256").write_text(f"{digest}  {out.name}\n", encoding="ascii")
print(len(files), out, digest)
