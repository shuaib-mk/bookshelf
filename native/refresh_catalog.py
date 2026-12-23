"""Refresh the offline title index using the public Project Gutenberg catalog."""
import csv
import gzip
import io
from pathlib import Path
from urllib.request import urlopen

target = Path(__file__).parent / "src/main/assets/gutenberg.tsv.gz"
url = "https://www.gutenberg.org/cache/epub/feeds/pg_catalog.csv.gz"
with urlopen(url, timeout=60) as response:
    data = gzip.decompress(response.read()).decode("utf-8-sig")
rows = []
for row in csv.DictReader(io.StringIO(data)):
    if row["Type"] == "Text" and row["Text#"].isdigit():
        fields = [row[k] for k in ("Text#", "Title", "Authors", "Language")]
        rows.append("\t".join(" ".join(f.split())[:320] for f in fields))
assert len(rows) > 60000
target.write_bytes(gzip.compress("\n".join(rows).encode(), mtime=0))
print(len(rows), target.stat().st_size)
