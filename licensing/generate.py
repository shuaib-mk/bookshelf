"""Run from repo root after gradlew -p native -I ../licensing/runtime.gradle licenseList."""
from pathlib import Path
import json, zipfile, subprocess
def read(p):
    return Path(p).read_text(encoding="utf-8-sig").strip()
def save(p,text):
    Path(p).write_text(text.strip()+"\n",encoding="utf8",newline="\n")
assets=Path("native/src/main/assets")
sections={}
sections["Readvyn • q04ti"]=read("LICENSE")
sections["Fonts"]= """q04ti Text Regular 11.4
Embedded notice: Copyright 2026 q04ti
Declared license: Apache License 2.0 (full text below).

EB Garamond 12 All SC — Copyright 2010–2013 Georg A. Duffner.
Noto Sans Symbols 2 — Copyright 2022 The Noto Project Authors.
The following SIL Open Font License notices apply to the latter two fonts only."""
sections["EB Garamond"]=read(assets/"EBGaramond-OFL.txt").split("Files: tests/")[0]
sections["Noto Sans Symbols 2"]=read(assets/"Noto-OFL.txt")
sections["Sounds"]=read("native/SOUNDS.md")
sections["Books, covers and catalog"]="""Each edition keeps its individual terms. Check the original text for edition notices.
Project Gutenberg catalog • https://www.gutenberg.org/cache/epub/feeds/pg_catalog.csv.gz
https://www.gutenberg.org/policy/permission.html
Online sources and user imports remain subject to their own terms.
Globe land outlines • Natural Earth ne_110m_land, public domain • https://www.naturalearthdata.com/
Artwork without a documented grant is excluded from the personal-use license unless owned by q04ti.

"""+read("Archive-sources.md")
books=json.loads(read(assets/"archive.json"))
for b in books:
    assert b["archiveKey"] in sections["Books, covers and catalog"]
    for ext in ("jpg","txt"):
        assert (assets/"books"/(str(b["archiveId"])+"."+ext)).is_file()
deps=dict(line.split("\t") for line in read("native/build/license-list.tsv").splitlines())
sections["Android libraries"]="Apache License 2.0 • CameraX also includes libyuv under BSD-3-Clause.\n\n"+"\n".join(sorted(deps))
with zipfile.ZipFile(next(v for k,v in deps.items() if k.startswith("jakarta.inject:"))) as z:
    sections["Jakarta Dependency Injection"]=z.read("META-INF/NOTICE.md").decode()
sections["libyuv • CameraX"]=read("licensing/libyuv.txt")
sections["Apache License 2.0"]=read("web/node_modules/pdfjs-dist/LICENSE")
sections["Web libraries"]="PDF.js, ZXing-C++ and ZXingWasm.cpp use Apache 2.0. Zint backend uses BSD-3-Clause. The wrapper has separate MIT terms."
for path,file in [("node_modules/papaparse","LICENSE"),("node_modules/jsbarcode","MIT-LICENSE.txt"),("node_modules/zxing-wasm","LICENSE"),("web/node_modules/fflate","LICENSE"),("web/node_modules/pdfjs-dist",None)]:
    pkg=json.loads(read(path+"/package.json"))
    sections[pkg["name"]+" "+pkg["version"]]=read(path+"/"+file) if file else "See Apache License 2.0 above."
sections["Zint backend"]=read("licensing/zint-bsd.txt")
save(assets/"credits.txt","\n====\n".join(k+"\n"+v.strip() for k,v in sections.items()))
rows=[]
for lock in ["package-lock.json","web/package-lock.json"]:
    for path,p in sorted(json.loads(read(lock))["packages"].items()):
        if path: rows.append("\t".join([lock,path,p.get("version",""),str(p.get("license","Check upstream")),p.get("resolved","")]))
save("licensing/npm.tsv","Lockfile\tPackage\tVersion\tDeclared license\tSource\n"+"\n".join(rows))

def route(path):
    if path.startswith("android/"): return "Gradle wrapper • upstream terms"
    if path.endswith("serif.ttf") or path.endswith("q04tiText-Regular.ttf"):return "q04ti Text • verify grant • Q04T applies to app only"
    if path.endswith(("binding_caps.ttf","fleurons.ttf","OFL.txt")):return "SIL OFL 1.1 • credits.txt"
    if "/books/" in path or path.endswith(("archive.json","gutenberg.tsv.gz")):return "Edition or catalog • Archive-sources.md and credits.txt"
    if path.endswith(".wav"):return "Public domain or CC0 • native/SOUNDS.md"
    if path.endswith("land.geojson"):return "Natural Earth • public domain"
    if path.endswith(("zint-bsd.txt","libyuv.txt")):return "BSD-3-Clause • upstream notice"
    if path.endswith(("package-lock.json","npm.tsv")):return "Dependency metadata • licensing/npm.tsv"
    if path.endswith(("credits.txt","Shelf-comparison.html")):return "Mixed • LICENSE and individual notices"
    if path.endswith((".png",".webp",".jpg",".jpeg",".svg","ornaments.json",".bin","shelf_icon.xml")):return "Original portions under LICENSE • verify underlying assets"
    return "LICENSE • q04ti original portions only"
paths=set(subprocess.check_output(["git","ls-files","-z"]).decode().strip("\0").split("\0"))
paths={p for p in paths if Path(p).exists()}
paths.update(["assets/q04tiText-Regular.ttf","LICENSE","native/src/main/assets/credits.txt","licensing/files.tsv"])
paths.update(p.as_posix() for p in Path("licensing").iterdir() if p.is_file())
save("licensing/files.tsv","File\tNotice or review route\n"+"\n".join(p+"\t"+route(p) for p in sorted(paths)))
