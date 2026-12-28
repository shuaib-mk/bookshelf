function instrument(node,name){
 const dial=document.createElement("canvas");
 dial.className="instrument";
 dial.width=name==="clock"?542:328;dial.height=name==="clock"?498:492;
 node.append(dial);
 return dial;
}
function drawInstrument(dial){
 const c=dial.getContext("2d"),w=dial.width,h=dial.height;
 c.clearRect(0,0,w,h);
 c.save();
 if(w===542){
  c.translate(274,218);
  const r=w*.239,g=c.createRadialGradient(0,0,0,0,0,r);
  g.addColorStop(0,"#f7eddb");g.addColorStop(1,"#d5bd9a");
  c.fillStyle=g;c.beginPath();c.arc(0,0,r,0,Math.PI*2);c.fill();
  c.fillStyle="#36200f";c.textAlign="center";c.font="34px Georgia";
  for(let j=1;j<=60;j++){
   const a=j*Math.PI/30;
   c.save();c.rotate(a);c.fillRect(-1,-r*.985,2,j%5?4:12);c.restore();
   if(j%5===0)c.fillText(j/5,Math.sin(a)*r*.748,12-Math.cos(a)*r*.748);
  }
  const d=new Date(),m=d.getHours()*60+d.getMinutes();
  c.lineCap="round";c.strokeStyle="#171311";
  for(const [a,len,weight] of [[m*Math.PI/360,.53,8],[m*Math.PI/30,.79,5]]){
   c.lineWidth=weight;c.beginPath();c.moveTo(0,0);c.lineTo(Math.sin(a)*r*len,-Math.cos(a)*r*len);c.stroke();
  }
  c.fillStyle="#93682c";c.beginPath();c.arc(0,0,9,0,Math.PI*2);c.fill();
 }else{
  const t=db.timer,ms=elapsed(),fill=t?.limit?Math.min(1,ms/t.limit):(ms%3600000)/3600000;
  c.scale(w,h);
  const radius=t=>.012+.285*Math.sin(2.05*t);
  if(!dial.volume){
   const v=dial.volume=[0];
   for(let i=1;i<=200;i++)v.push(v[i-1]+radius((i-.5)/200)**2);
   const path=dial.bulbs=new Path2D();
   for(const sign of [-1,1]){
    path.moveTo(.5,.5);
    for(let i=0;i<=36;i++)path.lineTo(.5-radius(i/36),.5+sign*.39*i/36);
    for(let i=36;i>=0;i--)path.lineTo(.5+radius(i/36),.5+sign*.39*i/36);
    path.closePath();
   }
   const tile=document.createElement('canvas');tile.width=tile.height=96;
   const g=tile.getContext('2d');
   let seed=418;
   for(let k=0;k<96*96;k++){
    seed=(Math.imul(1664525,seed)+1013904223)>>>0;
    g.fillStyle=seed&256?"#ffefd0":"#572902";g.globalAlpha=(seed%76)/255;
    g.fillRect(k%96,Math.floor(k/96),1,1);
   }
   dial.grain=c.createPattern(tile,"repeat");
   dial.grain.setTransform(new DOMMatrix().scale(1/w,1/h));
   const gold=dial.gold=c.createLinearGradient(.2,0,.8,0);
   ["#76502d","#c79758","#e7c482","#c29155","#714627"].forEach((color,i)=>gold.addColorStop(i/4,color));
  }
  const v=dial.volume,q=v[200]*(1-fill);
  let i=1;while(i<200&&v[i]<q)i++;
  const level=(i-1+(q-v[i-1])/(v[i]-v[i-1]))/200;
  const top=.5-.39*level,base=1-top,mound=Math.min(.058,fill*1.6,(1-fill)*.7),hit=base-mound;
  c.clip(dial.bulbs);
  c.fillStyle=dial.gold;
  if(fill){
   c.save();c.beginPath();c.moveTo(0,1);c.lineTo(0,base+2*mound);c.lineTo(.5,hit);c.lineTo(1,base+2*mound);c.lineTo(1,1);c.fill();c.clip();
   c.fillStyle="#904a1744";c.beginPath();c.moveTo(.5,hit);c.lineTo(.85,base+1.1*mound);c.lineTo(.5,base+.5*mound);c.fill();
   const reach=Math.min(radius(level),mound*4.6);
   for(let j=0;j<24;j++){
    const a=Math.PI*j/24,b=Math.PI*(j+1)/24;
    c.beginPath();c.moveTo(.5,hit);
    for(const angle of [a,b])c.lineTo(.5+reach*Math.cos(angle),base+reach*.05*Math.sin(angle));
    c.fillStyle="#ffdf9d";c.globalAlpha=.42-.31*Math.cos(a);c.fill();
   }
   c.globalAlpha=1;c.fillStyle=dial.grain;c.fillRect(0,.5,1,.5);c.restore();
  }
  if(fill<1){
   c.fillStyle=dial.gold;c.fillRect(0,top,1,.5-top);c.fillStyle=dial.grain;c.fillRect(0,top,1,.5-top);
   const r=radius(level);
   c.fillStyle="#ffe1a1";c.beginPath();c.ellipse(.5,top,r,r*.075,0,0,7);c.fill();
   c.fillStyle="#b47d39";c.beginPath();c.ellipse(.5,top,r*.31,r*.04,0,0,7);c.fill();
   if(t?.start)for(let j=0;j<38;j++){
    const phase=(ms%390/390+j/38)%1;
    c.fillStyle=j%3?"#b27b38":"#ffe7a3";
    c.fillRect(.495+.004*Math.sin(j*4),.493+(hit-.493)*phase*phase,.01,.006);
   }
  }
 }
 c.restore();
}
let instrumentTimer,glassTimer;
function readingGlass(){
 clearTimeout(glassTimer);
 const host=main.querySelector(".sessionGlass")||(main.querySelector(".sessionGlassSlot")&&activeGlass?.host);
 if(document.hidden)return;
 if(activeGlass?.host!==host){activeGlass?.close();activeGlass=null}
 if(!host||document.hidden)return;
 if(!host.dataset.flat){
  if(!activeGlass)activeGlass=makeGlass(host);
  activeGlass?.wake();
  if(activeGlass)return;
 }
 const dial=host.querySelector("canvas")||instrument(host,"hourglass");
 drawInstrument(dial);
 if(db.timer?.start)glassTimer=setTimeout(readingGlass,motionTime(310)?34:1000);
}
function shelfTime(){
 clearTimeout(instrumentTimer);readingGlass();
 if(document.hidden)return;
 let delay=60000-Date.now()%60000;
 for(const img of main.querySelectorAll('img.studioItem[src="decor/clock.png"],img.studioItem[src="decor/hourglass.webp"]')){
  const node=img.parentNode;
  if(!node)continue;
  const dial=node.querySelector("canvas")||instrument(node,img.src.endsWith("clock.png")?"clock":"hourglass");
  drawInstrument(dial);
  if(dial.width===328&&db.timer?.start)delay=1000;
 }
 if(main.querySelector(".case .instrument"))instrumentTimer=setTimeout(shelfTime,delay);
}
document.addEventListener("visibilitychange",shelfTime);
function timerControls(box,close){
 const controls=document.createElement("section");
 controls.className="timerControls";box.append(controls);
 controls.onclick=e=>e.stopPropagation();
 function renderTimer(){
  controls.replaceChildren();
  const btn=(label,fn)=>{const b=document.createElement("button");b.textContent=label;b.onclick=fn;controls.append(b)};
  if(!db.timer){
   const choice=document.createElement("select");
   for(const b of db.books)choice.add(new Option(b.title,b.id,false,b.id===book()?.id));
   controls.append(choice);
   for(const min of [5,10,20,30,60])btn(min+"m",()=>{
    if(!choice.value)return;
    current=choice.value;const b=book();
    db.lastRead=current;b.started||=day();if(b.status!==statuses[2])b.status=statuses[1];
    db.timer={id:current,start:Date.now(),ms:0,limit:min*60000};
    save();renderTimer();shelfTime();
   });
  }else{
   controls.append(document.createTextNode(find(db.timer.id)?.title||"Reading timer"),document.createElement("br"));
   btn(db.timer.start?"Pause":"Resume",()=>{const t=db.timer;t.ms=elapsed();t.start=t.start?0:Date.now();save();renderTimer();shelfTime()});
   btn("Finish",()=>{current=db.timer.id;close();logEntry(true)});
   btn("Discard",async()=>{if(await askUser("Discard this session?")){delete db.timer;save();renderTimer();shelfTime()}});
  }
 }
 renderTimer();
}
async function readISBN(file){
 if(!file)return;
 const status=$("#hits");status.textContent="Reading barcode…";
 try{
  if(!window.ZXingWASM)await new Promise((resolve,reject)=>{
   const script=document.createElement("script");script.src="barcode.js";script.onload=resolve;script.onerror=reject;document.head.append(script);
  });
  ZXingWASM.prepareZXingModule({overrides:{locateFile:()=>new URL("barcode.wasm",location.href).href}});
  const result=await ZXingWASM.readBarcodes(file,{tryHarder:true});
  const isbn=result.map(r=>r.text).find(s=>/^97[89]\d{10}$/.test(s));
  if(!status.isConnected)return;
  if(!isbn)throw Error();
  $("#catalog input[name=q]").value=isbn;
  await lookup(isbn);
 }catch{status.textContent="Couldn’t read the ISBN. Try a clearer photo or enter it above."}
}
