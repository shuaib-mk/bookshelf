const shelfHistory=(()=>{
 const key="shelf-timeline";
 let frames=[];
 try{frames=JSON.parse(localStorage.getItem(key)||"[]")}catch{}
 function snapshot(){
  const books=db.books.map(({id,title,author,status,color,page,total,shelf,shelves,face,spineMaterial,spineTexture})=>({id,title,author,status,color,page,total,shelf,shelves,face,spineMaterial,spineTexture}));
  const layouts=Object.fromEntries(Object.entries(db.layouts||{}).map(([name,l])=>[name,{items:l?.items?.filter(x=>!x.d||studio.includes(x.d)),hidden:l?.hidden,wood:l?.wood}]));
  return JSON.stringify({books,layouts,face:db.face});
 }
 let prior=snapshot();
 function record(){
  if(!db.keepTimeline)return;
  const state=snapshot();if(state===prior)return;
  const time=Date.now();
  if(!frames.length)frames.push({time,state:prior});
  if(frames.length>1&&time-frames.at(-1).time<30000)frames.pop();
  frames.push({time,state});prior=state;
  while(frames.length>2&&(frames.length>90||JSON.stringify(frames).length>600000))frames.shift();
  try{localStorage.setItem(key,JSON.stringify(frames))}catch{frames.pop()}
 }
 return {record,replace(next){
  frames=next;prior=snapshot();
  try{localStorage.setItem(key,JSON.stringify(frames))}catch{localStorage.removeItem(key);alert("History is available for this session only. Storage is full.")}
 },get frames(){return frames},reset(){frames=[];prior=snapshot();localStorage.removeItem(key)}};
})();
function libraryExplore(mode="Rooms"){
 if(mode==="Gravity")return gravityMap();
 if(mode==="Archive")return exploreShelf();
 const modes=["Rooms","Museum","Rewind","Gravity","Anthology","Archive"];
 pop("Explore",'<div class=modeBar>'+modes.map(m=>'<button aria-pressed="'+(m===mode)+'" onclick="libraryExplore(\''+m+'\')">'+m+'</button>').join("")+'</div><div id=exhibits></div>');
 const root=$("#exhibits");
 const make=(tag,text,parent=root)=>{
  const el=document.createElement(tag);el.textContent=text;parent.append(el);return el;
 };
 if(mode==="Rooms")rooms(make);
 if(mode==="Museum"){
  const dates=b=>[b.finished,...(b.reads||[]).map(r=>r.finished),...db.logs.filter(l=>l.done&&l.id===b.id).map(l=>l.date)].filter(Boolean).sort().reverse();
  const finished=db.books.filter(b=>b.status===statuses[2]||dates(b).length).sort((a,b)=>(dates(b)[0]||"").localeCompare(dates(a)[0]||""));
  const memories=bookPassages();
  make("p",finished.length?"Swipe through finished books. Tap a cover to inspect it.":"Finish a book to display it here.");
  const rail=make("div","");rail.className="museumRail";
  finished.forEach(b=>{
   const section=make("article","",rail);
   const art=make("div","",section);art.className="stage";art.dataset.book=b.id;
   art.setAttribute("role","button");art.tabIndex=0;art.setAttribute("aria-label",b.title);
   art.onkeydown=e=>{if(e.key==="Enter"||e.key===" ")art.click()};
   art.onclick=e=>{e.stopPropagation();viewBook(b.id)};
   make("h2",b.title,section);make("small",b.author,section);
   const seconds=db.logs.reduce((n,l)=>n+(l.id===b.id?l.seconds:0),0);
   make("p",([...new Set(dates(b))].join(" · ")||"Completed")+" · "+Math.round(seconds/60)+" min",section);
   if(b.review)make("p",b.review,section);
   for(const n of memories.filter(n=>n.id===b.id).sort((a,c)=>Number(c.text===b.museumFavourite)-Number(a.text===b.museumFavourite))){
    const pin=make("button","",section);
    const update=()=>pin.textContent=(b.museumFavourite===n.text?"★ ":"☆ ")+n.text;
    pin.onclick=()=>{b.museumFavourite=b.museumFavourite===n.text?"":n.text;save();update()};update();
   }
  });
  museumPose(rail);
 }
 if(mode==="Rewind"){
  const toggle=make("label","Keep local history ");
  const check=make("input","",toggle);check.type="checkbox";check.checked=!!db.keepTimeline;
  check.onchange=()=>{db.keepTimeline=check.checked;save();libraryExplore(mode)};
  const frames=shelfHistory.frames;
  make("p",frames.length?"Move through saved snapshots of your library.":"No saved changes yet. History stays on this device.");
  if(!frames.length)return;
  const range=make("input","");range.type="range";range.min=0;range.max=frames.length-1;range.value=range.max;
  const date=make("p",""),scene=make("div","");scene.className="case";
  range.oninput=()=>{
   const frame=frames[+range.value],state=JSON.parse(frame.state);
   date.textContent=new Date(frame.time).toLocaleString()+" · "+state.books.length+" books";
   scene.replaceChildren();
   const layout=state.layouts[filter||"All books"];
   const order=layout?.items?.flatMap(item=>item.ids||[])||[];
   const books=state.books.filter(b=>(!filter||b.shelf===filter||b.status===filter||b.shelves?.includes(filter))&&!layout?.hidden?.includes(b.id));
   books.sort((a,b)=>(order.includes(a.id)?order.indexOf(a.id):Infinity)-(order.includes(b.id)?order.indexOf(b.id):Infinity));
   const rail=make("div","",scene);rail.className="exhibitRail";
   for(const b of books){const item=make("button","",rail);item.innerHTML=spine(b);item.onclick=()=>date.textContent=b.title+" · "+b.status+" · "+b.page+"/"+b.total}
  };
  range.oninput();
  rewindControls(make,range,scene);
  make("button","Clear").onclick=async()=>{if(await askUser("Delete history?")){shelfHistory.reset();libraryExplore(mode)}};
 }
 if(mode==="Anthology"){
  const list=bookPassages().sort((a,b)=>String(a.date).localeCompare(String(b.date)));
  if(!list.length){make("p","Highlight a passage or save a note to start your anthology.");return}
  const paperText=list.map(n=>find(n.id).title+(n.date?" · "+n.date:"")+"\n\n"+n.text).join("\n\n\n");
  const old=find("anthology");
  const volume={status:statuses[0],page:0,...old,id:"anthology",title:"Your Anthology",author:db.readerName||"Personal collection",color:find(list[0].id).color,shelf:"Personal",format:"Ebook",paperText,bands:[...new Set(list.map(n=>find(n.id).color))],total:Math.ceil(paperText.length/700)};
  const stage=make("div","");stage.className="stage";stage.innerHTML=modelMarkup(volume);
  let angle=38;
  const pose=()=>{projectFaces(stage.firstChild,angle,-4)};
  pose();stage.onpointerdown=e=>stage.setPointerCapture(e.pointerId);
  stage.onpointermove=e=>{if(stage.hasPointerCapture(e.pointerId)){angle+=e.movementX*.6;pose()}};
  make("h2",volume.title);
  make("p",list.length+" passages from "+new Set(list.map(n=>n.id)).size+" books");
  make("button",old?"Update & open":"Bind & open").onclick=()=>{
   if(old)Object.assign(old,volume);else db.books.push(volume);
   save();render();viewBook(volume.id);
  };
 }
}
function personalize(){
 pop("Personalize",'<form id=profile><label>Greeting name<input name=readerName maxlength=60 value="'+esc(db.readerName||"")+'"></label><label>Open on<select name=launchTab>'+["Home","Library","Reading","Notes","Stats"].map((v,i)=>'<option value="'+i+'" '+((db.launchTab??1)===i?"selected":"")+'>'+v+'</option>').join("")+'</select></label><h3>Home sections</h3>'+[["showDaily","Daily reading"],["showShelf","Bookshelf"],["showJournal","From your journal"]].map(([key,label])=>'<label><input type=checkbox name="'+key+'" '+(db[key]===false?"":"checked")+'> '+label+'</label>').join("")+'<label>Animation speed<select name=motionMs>'+[[0,"Off"],[210,"Quick"],[310,"Standard"],[440,"Slow"]].map(([v,label])=>'<option value="'+v+'" '+((db.motionMs??310)===v?"selected":"")+'>'+label+'</option>').join("")+'</select></label><button class=primary>Save</button></form>');
 $("#profile").onsubmit=e=>{
  e.preventDefault();const values=new FormData(e.target);
  db.readerName=values.get("readerName").trim();db.launchTab=+values.get("launchTab");db.motionMs=+values.get("motionMs");
  for(const key of ["showDaily","showShelf","showJournal"])db[key]=values.has(key);
  save();modal.close();render();
 };
}
function motionTime(ms){
 return matchMedia("(prefers-reduced-motion:reduce)").matches?0:Math.round(ms*(db.motionMs??310)/310);
}
function syncHome(){
 document.body.style.setProperty("--motion",motionTime(310)+"ms");
 document.body.classList.toggle("still",!motionTime(310));
 if(tab!==0)return;
 const goal=main.querySelector(".goal"),shelfTitle=goal?.nextElementSibling;
 if(!goal)return;
 const pick=main.querySelector('[aria-label="Home shelf"]');
 if(pick){
  pick.selectedIndex=db.chosen?Math.max(0,[...pick.options].findIndex(o=>o.value===db.chosen)):0;
  shelfTitle.firstElementChild.replaceWith(pick);
 }
 const progress=goal.querySelector("progress");
 goal.style.setProperty("--done",Math.min(100,progress.value/progress.max*100)+"%");
 goal.firstElementChild.firstChild.remove();
 goal.firstElementChild.lastChild.append(" today");
 goal.hidden=db.showDaily===false;
 shelfTitle.hidden=db.showShelf===false;
 const shelves=main.querySelector(".case");if(shelves)shelves.hidden=db.showShelf===false;
 if(db.showJournal===false){
  const h=[...main.querySelectorAll("h2")].find(h=>h.textContent==="From your journal");
  if(h){h.nextElementSibling?.remove();h.remove()}
 }
}
function orientBook(node,y){
 const radians=y*Math.PI/180;
 node.classList.toggle("turned",Math.cos(radians)<0);
 node.classList.toggle("edgeOn",Math.sin(radians)<0);
}
function stepMonth(amount){
 const d=new Date(month+"-01T12:00:00");
 d.setMonth(d.getMonth()+amount);month=day(d).slice(0,7);render();
}
function readSelected(){
 const b=book();if(!b)return;
 const origin=bookOrigin(modal.querySelector(".overview .book")||main.querySelector(".hero .book"));
 viewBook(b.id,null,"hero",origin);
 openPaper(b);
}
function flattensFaces(){
 const probe=document.createElement("div");
 probe.style.cssText="position:fixed;top:0;left:0;width:20px;transform-style:preserve-3d;transform:rotateY(90deg);pointer-events:none";
 probe.innerHTML='<div style="width:20px;height:10px;transform:rotateY(-90deg)"></div>';
 document.body.append(probe);
 const flattened=probe.firstChild.getBoundingClientRect().width<10;
 probe.remove();return flattened;
}
const flatEngine=flattensFaces();
function projectFaces(m,y,x=0,z=1){
 orientBook(m,y);
 const pose="rotateX("+x+"deg) rotateY("+y+"deg) scale3d("+[z,z,z]+")";
 m.style.transform=pose;
 if(!flatEngine)return;
 m.classList.add("projected");
 const rotation="perspective(1000px) "+pose;
 m.style.setProperty("--rotate",rotation);
 m.style.setProperty("--top",x<0?"visible":"hidden");
 m.style.setProperty("--base",x>0?"visible":"hidden");
}

function homeQueue(){
 if(db.chosen&&db.chosen!=="All books")return chosenBooks();
 if(db.chosen)return db.books;
 return db.books.filter(b=>b.status===statuses[1]).concat(db.books.filter(b=>b.status===statuses[0]).slice(0,4));
}
