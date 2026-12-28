function weeklyShelf(offset=0){
 const head=main.querySelector("h1");if(!head)return;
 main.querySelector(".weekly")?.remove();
 const section=document.createElement("section");section.className="weekly";head.after(section);
 const monday=new Date();monday.setHours(12,0,0,0);monday.setDate(monday.getDate()-(monday.getDay()+6)%7-offset*7);
 const days=Array.from({length:7},(_,i)=>{const dt=new Date(monday);dt.setDate(dt.getDate()+i);return day(dt)});
 const logs=db.logs.filter(l=>days.includes(l.date));
 const sum=(rows,key)=>rows.reduce((n,x)=>n+(+x[key]||0),0);
 const values=days.map(d=>sum(logs.filter(l=>l.date===d),"seconds"));
 const ranked=[...new Set(logs.map(x=>x.id))].map(id=>({book:find(id),time:sum(logs.filter(l=>l.id===id),"seconds")})).filter(x=>x.book).sort((a,b)=>b.time-a.time);
 section.innerHTML='<select aria-label="Reading week">'+Array.from({length:53},(_,i)=>'<option '+(i===offset?"selected":"")+'>'+(i===0?"This week":i===1?"Last week":i+" weeks ago")+'</option>').join("")+'</select><h2>'+durationText(sum(logs,"seconds"))+'</h2><div class=weekRack></div><p>'+ranked.length+' books · '+sum(logs,"pages")+' pages · '+logs.filter(l=>l.done).length+' finished</p><div class=dayInfo></div>';
 section.querySelector("select").onchange=e=>weeklyShelf(e.target.selectedIndex);
 function show(title,books){
  const list=section.querySelector(".dayInfo");list.replaceChildren();const h=document.createElement("h3");h.textContent=title;list.append(h);
  for(const {book,time} of books){
   const el=document.createElement("button");el.className="wide";el.textContent=book.title+" · "+durationText(time);el.onclick=()=>viewBook(book.id);list.append(el);
  }
 }
 if(ranked.length)show("Most read",ranked);
 days.forEach((date,i)=>{
  const el=document.createElement("button");
  el.innerHTML='<i style="height:'+(24+values[i]/Math.max(...values,1)*104)+'px;--col:'+i/6*100+'%"></i>'+"MTWTFSS"[i];
  el.setAttribute("aria-label",date+" "+durationText(values[i]));
  el.onclick=()=>show(date+" · "+durationText(values[i]),ranked.filter(x=>logs.some(l=>l.id===x.book.id&&l.date===date)).map(x=>({...x,time:sum(logs.filter(l=>l.id===x.book.id&&l.date===date),"seconds")})));
  section.querySelector(".weekRack").append(el);
 });
}
function plantLength(x){
 const p=x.growth;if(!p)return 3;
 return Math.min(36,p.length+(p.on?Math.min(7,Math.max(0,(Date.now()-p.at)/86400000))*1.4:0));
}
function tendPlant(x){
 const p=x.growth??={length:3,at:Date.now(),on:false};
 pop("Trailing pothos",'<p>Water for up to seven days of growth. Trim the longest shoots or pause growth.</p><label><input type=checkbox id=growing '+(p.on?"checked":"")+'> Grow over time</label><p id=plantInfo></p><button id=water>Water</button> <button id=trim>Trim</button> <button id=inspectPlant>Inspect</button>');
 function info(){ $("#plantInfo").textContent=(p.on?Date.now()-p.at>=604800000?"Needs water":"Growing":"Paused")+" · "+Math.floor(plantLength(x))+" leaves" }
 function change(trim=0){p.length=Math.max(1,plantLength(x)-trim);p.at=Date.now();p.on=$("#growing").checked;save();scheduleShelf();info()}
 info();$("#growing").onchange=()=>change();$("#water").onclick=()=>change();$("#trim").onclick=()=>change(3);
 $("#inspectPlant").onclick=()=>{modal.close();const node=[...main.querySelectorAll(".unit")].find(n=>n.dataset.key===x.key);if(node)inspectStudio(node,x.d)};
}
function growPlant(node){
 const x=shelfPiece(node.dataset.key);if(!x)return;
 const vines=node.querySelector(".trails"),n=Math.floor(plantLength(x));
 if(vines.childElementCount===n)return;
 vines.replaceChildren();
 let seed=[...x.key].reduce((s,c)=>Math.imul(s^c.charCodeAt(0),16777619),123);
 function rnd(){seed=(Math.imul(seed,1664525)+1013904223)>>>0;return seed/4294967296}
 const stems=[{x:0,y:0},{x:6,y:0},{x:-6,y:0}];
 for(let i=0;i<n;i++){
  const j=i<3?0:(i-3)%3,pt=stems[j],a=(j===0?rnd()-.5:(j===1?-1:1)*(i<16?1.29:.4))+rnd()*.3;
  const el=document.createElement("i"),length=15+rnd()*12;
  el.style.cssText="left:"+pt.x+"px;top:"+pt.y+"px;height:"+length+"px;transform:rotate("+a+"rad);--leaf:"+((i%2?-1:1)*(16+rnd()*53))+"deg";
  vines.append(el);pt.x-=Math.sin(a)*length;pt.y+=Math.cos(a)*length;
 }
}
main.addEventListener("pointerdown",e=>{
 if(!motionTime(310)||!e.target.closest(".unit"))return;
 for(const vine of main.querySelectorAll(".trails")){
  const r=vine.getBoundingClientRect(),dx=r.left-e.clientX;
  if(Math.abs(dx)<110&&Math.abs(r.top-e.clientY)<300)vine.animate([0,1,-.36,.12,0].map(v=>({transform:"rotate("+((dx>0?-1:1)*v*21)+"deg)"})),{duration:motionTime(1050),easing:"ease-in-out"});
 }
});
