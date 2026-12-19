function bookPassages(){
 const entries=[],seen=new Set(),ids=new Set(db.books.map(b=>b.id));
 function add(n){
  const text=n.text?.trim(),key=n.id+"\n"+text;
  if(!text||n.id==="anthology"||!ids.has(n.id)||seen.has(key))return;
  entries.push({...n,text,date:n.date||""});seen.add(key);
 }
 for(const n of db.notes)add(n);
 for(const b of db.books){
  for(const m of b.marks||[]){
   const a=m.points?.map(p=>p[0])||[];
   const text=m.text||(["Highlight","Thread"].includes(m.kind)&&a.length?b.paperText?.slice(Math.min(...a),Math.max(...a)+1):"");
   add({id:b.id,text,offset:m.at});
  }
  add({id:b.id,text:b.lastLetter,date:b.finished});
 }
 return entries;
}
function connectedPassages(section,id){
 const common=new Set("this that there their they would should have from with which what were been could more than some about when then your into only will like them said very after such where himself herself".split(" "));
 const terms=s=>new Set((s.toLowerCase().match(/\p{L}{4,}/gu)||[]).filter(w=>!common.has(w)));
 const keys=terms(section);
 return bookPassages().filter(n=>n.id!==id).map(n=>({...n,score:[...terms(n.text)].reduce((s,w)=>s+(keys.has(w)?Math.min(10,w.length):0),0)})).filter(n=>n.score>=7).sort((a,b)=>b.score-a.score).slice(0,6);
}
