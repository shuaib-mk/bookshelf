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
  const sand=c.createLinearGradient(.225,0,.775,0);
  sand.addColorStop(0,"#815429");sand.addColorStop(.5,"#e4be76");sand.addColorStop(1,"#ad7638");
  c.fillStyle=sand;c.save();
  c.beginPath();c.rect(0,.49-.334*Math.sqrt(1-fill),1,.5);c.clip();
  c.beginPath();c.moveTo(.5,.492);c.bezierCurveTo(.49,.441,.16,.32,.245,.156);
  c.lineTo(.755,.156);c.bezierCurveTo(.84,.32,.51,.441,.5,.492);c.fill();c.restore();
  const bottom=.895-.31*fill;
  c.save();c.beginPath();c.moveTo(.5,.502);c.bezierCurveTo(.49,.55,.1,.69,.29,.895);
  c.lineTo(.71,.895);c.bezierCurveTo(.9,.69,.51,.55,.5,.502);c.clip();
  if(fill){c.beginPath();c.moveTo(0,bottom+.04);c.lineTo(.5,bottom-Math.min(.04,fill*.4));c.lineTo(1,bottom+.04);c.lineTo(1,1);c.lineTo(0,1);c.fill()}
  c.restore();
  if(t?.start&&fill<1)for(let j=0;j<22;j++){
   const phase=(Date.now()/500+j/22)%1;c.fillRect(.496+.003*Math.sin(j),.49+(bottom-.49)*phase*phase,.007,.004);
  }
 }
 c.restore();
}
let instrumentTimer;
function shelfTime(){
 clearTimeout(instrumentTimer);
 if(document.hidden)return;
 let delay=60000-Date.now()%60000;
 for(const img of main.querySelectorAll('img.studioItem[src="decor/clock.png"],img.studioItem[src="decor/hourglass.png"]')){
  const node=img.parentNode;
  if(!node)continue;
  const dial=node.querySelector("canvas")||instrument(node,img.src.endsWith("clock.png")?"clock":"hourglass");
  drawInstrument(dial);
  if(dial.width===328&&db.timer?.start)delay=1000;
 }
 if(main.querySelector(".instrument"))instrumentTimer=setTimeout(shelfTime,delay);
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
