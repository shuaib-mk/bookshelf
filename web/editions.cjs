const fs=require("node:fs"),assert=require("node:assert/strict");
const edition=require("./edition.cjs");
const {printInfo}=new Function(fs.readFileSync("web/stock.js","utf8")+"\n"+fs.readFileSync("web/print.js","utf8")+"\nreturn {printInfo}")();
const books=require("../native/src/main/assets/archive.json");
const ctx={save(){},restore(){},measureText(s){return {width:s.length*8}}};
let headings=0,entries=0;
for(const b of books){
 const raw=fs.readFileSync("web-preview/books/"+b.archiveId+".txt","utf8");
 const start=edition.opening(b,raw);
 const info=printInfo(raw);
 assert.equal(info.body.length,raw.length);
 assert.ok(start>=0&&start<raw.length);
 let offset=0;
 const lines=[],positions=[];
 for(const para of info.body.split("\n")){
  if(!info.layout(ctx,para,offset,lines,positions,17,"17px Georgia",320,32)){
   positions.push(offset);lines.push(para);
  }
  offset+=para.length+1;
 }
 assert.ok(positions.every((p,i)=>!i||p>=positions[i-1]),b.title);
 for(const row of info.formats.values())if(row.heading)headings++;else if(row.page)entries++;
 assert.ok(fs.statSync("web-preview/books/"+b.archiveId+".jpg").size>0);
}
console.log(books.length,"editions",headings,"headings",entries,"contents rows");
assert.ok(entries>0);
