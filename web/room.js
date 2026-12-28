const studio="brass marble walnut iron pothos bonsai bust camera candle cat clock echeveria elephant fern globe hourglass jade knight lamp microscope mug vase".split(" ");
const studioURL=name=>stopNames.includes(name)?stopImage(name):"decor/"+name+(name==="hourglass"?".webp":".png");
function playStock(name){
 if(db.bookSounds&&!document.hidden)new Audio(name+".wav").play().catch(()=>{});
}
function webRoom(){
 pop("Customize shelf", `<label><input type=checkbox ${db.lean!==false?"checked":""} onchange="db.lean=this.checked;save();render()"> Lean books naturally</label>
 <label><input type=checkbox ${db.bookSounds?"checked":""} onchange="db.bookSounds=this.checked;save()"> Book sounds</label>
 <button onclick="enableLight(this)">${db.light?"Disable":"Enable"} tilt lighting</button>
 <h3>Shelf collection</h3><div class="designs">${["Original","Fluted oak","Heritage","Travertine","Midnight",...(layout().photo?["My photo"]:[])].map((label,i)=>`<button aria-pressed="${(layout().preset??(layout().photo?5:db.defaultPreset||0))===i}" onclick="chooseDesign(${i})"><span id="shelfOption${i}"></span>${label}</button>`).join("")}</div>
 <label>Shelf photograph<input type=file accept="image/*" onchange="cropShelf(this)"></label>
 <button onclick="delete layout().photo;delete layout().preset;save();render();webRoom()">Restore wood</button>
 <div class=case><div id=finishSample class=shelf></div></div>
 <label>Wood finish<input id=woodTone type=color value="${layout().wood||'#484848'}" oninput="previewFinish()" onchange="save()"></label>
 <div class=modeBar>${Object.entries({Natural:"#484848",Ash:"#888888",Walnut:"#73482c",Charcoal:"#252525",Oak:"#b6a996",Slate:"#38474c",Cherry:"#5c393b"}).map(([n,v])=>`<button onclick="$('#woodTone').value='${v}';$('#woodAmount').value=${n==="Natural"?0:40};previewFinish();save()">${n}</button>`).join("")}</div>
 <label>Wood colour<input id=woodAmount type=range min=0 max=100 value="${layout().colorAmount??0}" oninput="previewFinish()" onchange="save()"></label>
 <label>Lighting<input id=woodLight type=range min=0 max=100 value="${layout().lightAmount??50}" oninput="previewFinish()" onchange="save()"></label>
 <h3>Studio</h3><label>Bookend side<select onchange="addingLeft=this.value==='left'"><option>right</option><option ${addingLeft?"selected":""}>left</option></select></label><div class=studio>${studio.map(n=>`<button onclick="decorate('${n}')"><img src="${studioURL(n)}">${n}</button>`).join("")}</div>`);
 finishShelf($("#finishSample"),layout());
 modal.querySelectorAll(".designs span").forEach((el,i)=>{
  el.style.background=i===0?"var(--walnut) center/cover":i===5?'url("'+layout().photo+'") center/cover':designTexture(i)
 });
}
function designTexture(i){
 return "url(shelf_collection.webp) "+((i-1)%2*100)+"% "+(i>2?100:0)+"%/200% 200%";
}
function chooseDesign(i){
 const s=layout();s.preset=i;s.colorAmount=0;delete s.wood;save();render();webRoom();
}
function lighting(e){
 if(!db.light||document.hidden||e.gamma==null)return;
 activeRelief?.light?.(Math.max(-1,Math.min(1,e.gamma/40)),Math.max(-1,Math.min(1,((e.beta||0)-45)/45)));
 document.body.style.setProperty("--light",Math.round(50+Math.max(-40,Math.min(40,e.gamma)))+"%");
}
async function enableLight(btn){
 try{
  if(!db.light&&(!window.DeviceOrientationEvent||DeviceOrientationEvent.requestPermission&&await DeviceOrientationEvent.requestPermission()!=="granted"))throw Error();
  db.light=!db.light;
  if(db.light)window.addEventListener("deviceorientation",lighting);
  else {window.removeEventListener("deviceorientation",lighting);document.body.style.removeProperty("--light")}
  btn.textContent=(db.light?"Disable":"Enable")+" tilt lighting";save()
 }catch{btn.textContent="Motion access unavailable"}
}
if(db.light)window.addEventListener("deviceorientation",lighting);
function settleShelf(){
 shelfTime();
 const shelves=[...main.querySelectorAll(".case .shelf")];
 const rows=shelves.map(row=>[row,[...row.children].map(node=>({node,w:node.offsetWidth,h:node.offsetHeight,x:node.offsetLeft})),row.clientWidth]);
 rows.forEach(([row,items,size],i)=>{
  finishShelf(row,tab===0?db.layouts?.[db.chosen||"All books"]||{}:layout());
  for(const item of items)item.node.style.transform="";
  if(prepareRow(row,items,size))return;
  if(db.lean===false||editing||!items.length)return;
  let j=items.length;
  while(j&&items[j-1].node.querySelector(".binding:not(.flat)"))j--;
  const run=items.slice(j);
  if(!run.length)return;
  const left=run[0].x,right=size*.94;
  function pack(group,l,r,rev){
   if(rev)group=group.slice().reverse();
   let lo=0,hi=Math.PI/2;
   for(let step=0;step<20;step++){
    const a=(lo+hi)/2;
    let x=l;
    if(group.every(({w,h},k)=>(x+=k?w/Math.cos(a):w)+h*Math.sin(a)<=r))lo=a;else hi=a;
   }
   let x=l;
   group.forEach(({w,node,x:base},k)=>{
    x+=k?w/Math.cos(lo):w;
    const target=rev?l+r-x:x-w;
    node.style.transformOrigin=(rev?"left":"right")+" bottom";
    node.style.transform="translateX("+(target-base)+"px) rotate("+(rev?-lo:lo)+"rad)";
   });
  }
  if(i%3===2&&run.length>=6){
   const n=run.length>>1,mid=run[n].x+(right-run.at(-1).x-run.at(-1).w)/2;
   pack(run.slice(0,n),left,mid,true);pack(run.slice(n),mid,right,false);
  }else pack(run,left,right,i%3===1);
 });
}
let layoutFrame;
function scheduleShelf(){
 cancelAnimationFrame(layoutFrame);layoutFrame=requestAnimationFrame(settleShelf);
}
new MutationObserver(records=>{
 for(const record of records){
  if(record.target===main||record.target.matches?.(".case,.shelf")||[...record.addedNodes,...record.removedNodes].some(node=>node.matches?.(".case,.sessionGlass,.sessionGlassSlot")||node.querySelector?.(".case,.sessionGlass,.sessionGlassSlot"))){
   scheduleShelf();
   break;
  }
 }
}).observe(main,{childList:true,subtree:true});
function shelfScale(){return Math.max(1,Math.min(1.55,innerWidth/740))}
let lastWidth=innerWidth;
window.addEventListener("resize",()=>{
 if(lastWidth!==innerWidth&&tab<2&&!heldBook){lastWidth=innerWidth;render()}
 scheduleShelf();
});
function inspectStudio(node,name){
 const img=node.querySelector("img"),rect=img.getBoundingClientRect();
 const box=document.createElement("dialog");
 box.className="objectView";
 box.innerHTML='<div><img draggable=false src="'+studioURL(name)+'"><output></output></div><button aria-label="Close">×</button>';
 document.body.append(box);box.showModal();
 const item=box.firstChild,out=item.lastChild;
 const dial=["clock","hourglass"].includes(name)?instrument(item,name):null;
 objectRenderer(item,name).catch(()=>{item.firstChild.style.opacity=1});
 if(name==="hourglass")timerControls(box,close);
 const pos=()=>{
  const r=img.getBoundingClientRect(),t=item.getBoundingClientRect();
  return "translate("+(r.x+r.width/2-innerWidth/2)+"px,"+(r.y+r.height/2-innerHeight/2)+"px) scale("+r.width/item.offsetWidth+")";
 };
 const duration=motionTime(310*1.56*(["globe","bust","clock"].includes(name)?1.12:1));
 img.style.visibility="hidden";node.querySelector("canvas")?.style.setProperty("visibility","hidden");
 item.animate([{transform:pos()},{transform:"none"}],{duration,easing:"cubic-bezier(.4,0,.2,1)"});
 let closing=false,grip,interval;
 function close(){
  if(closing)return;closing=true;clearTimeout(interval);activeRelief?.end();
  item.animate([{transform:getComputedStyle(item).transform},{transform:pos()}],{duration,easing:"cubic-bezier(.4,0,.2,1)",fill:"forwards"}).finished.then(()=>{img.style.visibility="";node.querySelector("canvas")?.style.removeProperty("visibility");activeRelief?.dispose();activeRelief=null;box.close();box.remove()});
 }
 box.oncancel=e=>{e.preventDefault();close()};
 box.onclick=e=>{if(!item.contains(e.target))close()};
 item.onpointerdown=e=>{item.setPointerCapture(e.pointerId);grip={x:e.clientX,y:e.clientY,time:e.timeStamp}};
 item.onpointermove=e=>{
  if(!grip)return;
  const x=e.clientX-grip.x,y=e.clientY-grip.y;
  activeRelief?.move(x,y);
  if(name==="globe"&&activeRelief&&Math.abs(x)>Math.abs(y))return;
  item.style.transform="translate("+x+"px,"+y+"px) perspective(750px) rotateY("+x*.12+"deg) rotateZ("+x*.025+"deg)";
 };
 item.onpointercancel=item.onpointerup=e=>{
  if(!grip||closing)return;
  activeRelief?.end();
  const y=e.clientY-grip.y;
  if(e.type!=="pointercancel"&&(y>90||y>28&&y/(e.timeStamp-grip.time)>.6))close();
  else{
   if(e.type!=="pointercancel"&&Math.abs(y)<6&&Math.abs(e.clientX-grip.x)<6){
    if(name==="hourglass"&&!db.timer)box.querySelector(".timerControls button")?.click();
    if(["lamp","candle"].includes(name))item.classList.toggle("lit");
   }
   const pose=getComputedStyle(item).transform;
   item.getAnimations().forEach(animation=>animation.cancel());
   if(duration&&pose!=="none"){
    const matrix=new DOMMatrixReadOnly(pose);
    const frames=Array.from({length:25},(_,i)=>{
     const t=i/24,decay=t===1?0:Math.exp(-7*t)*(Math.cos(5.62*t)+1.245*Math.sin(5.62*t));
     return {transform:"translate("+matrix.m41*decay+"px,"+matrix.m42*decay+"px) perspective(750px) rotateY("+matrix.m41*.12*decay+"deg) rotateZ("+matrix.m41*.025*decay+"deg)"};
    });
    item.animate(frames,{duration,easing:"linear"});
   }
   item.style.transform="";
  }grip=null;
 };
 function tick(){
  if(closing)return;
  if(!document.hidden){
   drawInstrument(dial);
   out.textContent=name==="clock"?new Date().toLocaleTimeString():clockText();
  }
  interval=setTimeout(tick,name==="hourglass"&&db.timer?.start&&!document.hidden?65:1000);
 }
 if(dial)tick();
}
const bar=$("nav");
let tracking;
bar.addEventListener("pointerdown",e=>{
 const button=e.target.closest("button.active");if(!button)return;
 tracking=e.clientX;button.setPointerCapture(e.pointerId);
});
bar.addEventListener("pointermove",e=>{
 if(tracking==null)return;
 const r=bar.getBoundingClientRect(),step=r.width/5;
 const x=Math.max(0,Math.min(4,(e.clientX-r.left)/step-.5));
 bar.style.setProperty("--slide",(x-tab)*step+"px");
});
let suppressTabClick=false;
bar.addEventListener("click",e=>{if(suppressTabClick&&e.detail){e.preventDefault();e.stopImmediatePropagation();suppressTabClick=false}},true);
bar.addEventListener("pointerup",e=>{
 if(tracking==null)return;
 const r=bar.getBoundingClientRect();
 if(Math.abs(e.clientX-tracking)>5){
 suppressTabClick=true;setTimeout(()=>suppressTabClick=false,300);
 go(Math.max(0,Math.min(4,Math.floor((e.clientX-r.left)*5/r.width))));}
 tracking=null;bar.style.removeProperty("--slide");
});
bar.onpointercancel=()=>{tracking=null;bar.style.removeProperty("--slide")};
