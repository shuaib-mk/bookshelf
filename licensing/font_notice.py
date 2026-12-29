from pathlib import Path
from fontTools.ttLib import TTFont,newTable
from io import BytesIO
paths=[Path('assets/q04tiText-Regular.ttf'),Path('native/src/main/res/font/serif.ttf')]
raw=paths[0].read_bytes()
assert raw==paths[1].read_bytes()
f=TTFont(BytesIO(raw),recalcTimestamp=False,lazy=True)
assert 'DSIG' not in f
if 'meta' not in f:f['meta']=newTable('meta')
notice=b'Readvyn application license only. This notice does not license the typeface or change its ownership.\n\n'+Path('LICENSE').read_text(encoding='utf-8-sig').encode()
f['meta'].data['Q04T']=notice
out=BytesIO()
f.save(out)
a=TTFont(BytesIO(raw));b=TTFont(BytesIO(out.getvalue()),checkChecksums=2)
assert b['meta'].data['Q04T']==notice
for k in a.reader.keys():
 if k=='meta': continue
 x,y=a.reader[k],b.reader[k]
 if k=='head':x,y=x[:8]+x[12:],y[:8]+y[12:]
 assert x==y,k
for path in paths:path.write_bytes(out.getvalue())
print(len(a.reader.keys()),len(b.reader.keys()),len(out.getvalue())-len(raw))
