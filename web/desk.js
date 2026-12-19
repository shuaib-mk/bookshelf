const previousVisit=b.lastOpened;
b.lastOpened=day();
function openDesk(mode){
 if(!leaf.isConnected||!modal.open||document.querySelector(".paperDesk"))return;
 tools(false);
 const panel=document.createElement("dialog");panel.className="paperDesk";
 document.body.append(panel);
 panel.onclose=()=>panel.remove();
 function add(tag,label,parent=panel){
  const el=document.createElement(tag);el.textContent=label;parent.append(el);return el;
 }
 const head=add("div","");head.className="row";
 add("h3",mode,head);
 const close=add("button","×",head);close.setAttribute("aria-label","Close");close.onclick=()=>panel.close();
 const section=lines.slice(index*rows,(index+1)*rows).join(" ");
 if(mode==="Reading slip"){
  const card=add("div","");card.className="slipPaper";
  add("small","Last opened  "+(previousVisit||"Today"),card);
  const excerpt=add("p",(b.lastLetter||bookPassages().find(n=>n.id===b.id)?.text||section).slice(0,360),card);
  const note=add("textarea","",card);note.value=b.slipNote||"";note.placeholder="Write on the back";note.hidden=true;
  const flip=add("button","Write on back");
  let x,turning=false;
  flip.onclick=async()=>{
   if(turning)return;turning=true;
   const duration=motionTime(360)/2;
   const pose=a=>"perspective(800px) rotateY("+a+"deg)";
   if(duration)await card.animate([{transform:pose(0)},{transform:pose(90)}],{duration,easing:"ease-in"}).finished.catch(()=>{});
   note.hidden=!note.hidden;excerpt.hidden=!note.hidden;
   flip.textContent=note.hidden?"Write on back":"Front";
   if(duration)await card.animate([{transform:pose(-90)},{transform:pose(0)}],{duration,easing:"ease-out"}).finished.catch(()=>{});
   turning=false;
  };
  card.onpointerdown=e=>{x=e.clientX;card.setPointerCapture(e.pointerId)};
  card.onpointerup=e=>{if(Math.abs(e.clientX-x)>card.clientWidth*.16)flip.click()};
  add("button","Tuck away").onclick=()=>{b.slipNote=note.value;save(true);panel.close()};
 }else if(mode==="The last page"){
  add("h2",b.title);
  const letter=add("textarea","");letter.placeholder="A note to your future self (optional)";letter.value=b.lastLetter||"";
  add("button","Finish and return to shelf").onclick=()=>{
   Object.assign(b,{lastLetter:letter.value,finished:day(),status:statuses[2],page:b.total,progressText:1});
   panel.close();save();modal.close();render();
  };
 }else{
  const related=connectedPassages(section,b.id);
  if(!related.length)add("p","No matching passages from other books on this page.");
  for(const n of related){
   const other=find(n.id);
   add("h3",other.title);add("p",n.text);
   add("button","Open book").onclick=()=>{panel.close();viewBook(other.id)};
  }
 }
 panel.onclick=e=>{if(e.target===panel&&e.clientY<panel.getBoundingClientRect().top)panel.close()};
 panel.showModal();
}
const deskRow=document.createElement("div");deskRow.className="modeBar";
for(const [label,mode] of [["Slip","Reading slip"],["Connections","Connections"],["Finish","The last page"]]){
 const btn=document.createElement("button");btn.textContent=label;btn.onclick=()=>openDesk(mode);deskRow.append(btn);
}
settings.prepend(deskRow);
if((Date.parse(day())-Date.parse(previousVisit)>=604800000)||(b.lastLetter&&b.status===statuses[2]))
 setTimeout(()=>openDesk("Reading slip"),motionTime(1050));
