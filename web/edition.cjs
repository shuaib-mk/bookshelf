// Match Typesetting.kt while keeping the raw edition intact for export/editing.
const fs=require("node:fs");
const kotlin=fs.readFileSync("native/src/main/java/Typesetting.kt","utf8");
const starts=new Map(Array.from(kotlin.matchAll(/(\d+) -> (\d+) to "([^"]+)"/g),([,id,n,title])=>[+id,[+n,title]]));
if(!starts.size)throw Error("Missing native edition offsets");
exports.opening=(b,text)=>{
  const offset=b.archiveStart||0;
  const [n,title]=starts.get(b.archiveId)||[];
  if(n>offset&&text.slice(n,n+120).trimStart().startsWith(title))return n;
  const first=text.slice(offset,offset+1600);
  if(!/^(?:This eBook was )?Produced by\b/i.test(first))return offset;
  const letter=first.indexOf("\nLetter 1");
  if(b.archiveId===84&&letter>=0)return offset+letter+1;
  const end=first.indexOf("\n\n");
  return end>=0&&end+2<first.length?offset+end+2:offset;
};
