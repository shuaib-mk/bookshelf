// Installed inside showPaper so every mode shares its pagination and offsets.
const pointers=new Map();
let holdTimer, fan, pinch, multi=false, wide=false;
function jump(n){
 index=Math.max(0,Math.min(count-1,n));
 b.paperIndex=index;b.paperOffset=offsets[index*rows];
 recordTurn(b,index,count);refresh();save(true);
}
function stopFan(commit){
 clearTimeout(holdTimer);
 if(!fan)return;
 const n=fan.n;fan.label.remove();fan=null;
 if(commit)jump(n);else ctx.drawImage(current,0,0);
}
function fanAt(y){
 const d=(fan.y-y)*fan.side*flow;
 const amount=d>0?count-1-index:index;
 const f=Math.min(1,Math.abs(d)/Math.max(.025,y<fan.y?fan.y:1-fan.y));
 const near=Math.min(amount,14);
 const n=Math.round(index+Math.sign(d)*(near*f+(amount-near)*f**3.4));
 if(n===fan.n)return;
 fan.n=n;fan.label.textContent=(n+1)+" / "+count;
 if(performance.now()-fan.sound>95){playStock("riffle");fan.sound=performance.now()}
 if(fan.frame)return;
 fan.frame=requestAnimationFrame(()=>{
  if(!fan)return;
  fan.frame=0;
  const dir=Math.sign(fan.n-index)*flow;
  ctx.drawImage(current,0,0);ctx.save();
  ctx.translate(dir>0?0:W,0);
  ctx.scale(dir>0?1:-1,1);
  ctx.shadowColor="#0005";ctx.shadowBlur=12;
  for(let k=1;k<=Math.min(8,Math.abs(fan.n-index));k++){
   ctx.fillStyle=k%2?"#d7cdbd":"#f8f2e7";
   ctx.fillRect(0,0,W-k*7,H);
  }
  ctx.restore();
  ctx.drawImage(pageAt(fan.n),dir<0?60:0,0,W-60,H);
 });
}
function span(points){
 const [a,c]=[...points.values()];
 return Math.hypot(a.x-c.x,a.y-c.y);
}
function captureTurn(e){
 if(busy||wide)return;
 const pt={x:e.clientX,y:e.clientY};
 if(e.type==="pointerdown"){
  pointers.set(e.pointerId,pt);
  leaf.setPointerCapture(e.pointerId);
  if(pointers.size===2){
   pinch=span(pointers);multi=true;drag=null;stopFan(false);
   ctx.drawImage(current,0,0);
  }else{
   const x=e.offsetX/leaf.clientWidth,y=e.offsetY/leaf.clientHeight;
   if(x<.13||x>.87)holdTimer=setTimeout(()=>{
    if(!drag||drag.d||!leaf.isConnected)return;
    drag=null;
    const label=document.createElement("output");
    label.id="fanLabel";label.textContent="Slide up or down";
    modal.append(label);fan={y,side:x>.5?1:-1,label,n:index,sound:0};
   },360);
  }
 }else if(e.type==="pointermove"){
  if(!pointers.has(e.pointerId))return;
  pointers.set(e.pointerId,pt);
  if(drag&&Math.hypot(pt.x-drag.x,pt.y-drag.y)>5)clearTimeout(holdTimer);
  if(fan)fanAt(Math.min(1,Math.max(0,e.offsetY/leaf.clientHeight)));
  if(multi&&pointers.size===2&&span(pointers)<pinch*.86)spread();
 }else{
  pointers.delete(e.pointerId);stopFan(e.type==="pointerup");
  if(!pointers.size)multi=false;
 }
 if(multi||wide||fan)e.stopImmediatePropagation();
}
for(const t of ["pointerdown","pointermove","pointerup","pointercancel"])leaf.addEventListener(t,captureTurn,true);
modal.addEventListener("close",()=>stopFan(false),{once:true});
function spread(){
 if(wide||busy)return;
 wide=true;tools(false);drag=null;multi=false;pointers.clear();stopFan(false);
 const view=document.createElement("canvas"),exit=document.createElement("button");
 view.id="spreadView";view.setAttribute("aria-label","Two page spread");
 exit.className="spreadExit";exit.textContent="Return to page";
 modal.append(view,exit);
 const g=view.getContext("2d"),cache=new Map(),touches=new Map();
 let grip,turning=false,zoom,spreadFrame=0;
 let cx,cy,w,h,magnification=1,tx=0,ty=0;
 function fingers(){
  const [a,b]=touches.values();
  return {x:(a.x+b.x-view.clientWidth)/2,y:(a.y+b.y-view.clientHeight)/2,d:Math.max(1,span(touches))};
 }
 function moveBook(){
  const next=fingers(),scale=Math.max(1,Math.min(4,magnification*next.d/zoom.d));
  function shift(old,focus,current,size,half){
   const limit=size*Math.min((scale-1)*.5,Math.max(0,half*scale-.12));
   return Math.max(-limit,Math.min(limit,current+(old-focus)*scale/magnification));
  }
  tx=shift(tx,zoom.x,next.x,view.clientWidth,w/view.width);
  ty=shift(ty,zoom.y,next.y,view.clientHeight,h/view.height/2);
  magnification=scale;zoom=next;
  view.style.transform="translate("+tx+"px,"+ty+"px) scale("+scale+")";
 }
 function resize(){
  const scale=Math.min(devicePixelRatio,2);
  view.width=view.clientWidth*scale;view.height=view.clientHeight*scale;
  cx=view.width/2;cy=view.height/2;
  base=null;cache.clear();magnification=1;tx=ty=0;view.style.transform="none";touches.clear();grip=null;
  w=Math.min(cx*.88,cy*1.65*W/H);h=w*H/W;
  paint();
 }
 /* spread surface */

 function leave(){
  if(!wide)return;
  wide=false;stopLighting();modal.removeEventListener("close",stopLighting);obs.disconnect();view.remove();exit.remove();jump(index);
 }
 view.occupied=()=>turning||touches.size>0;view.reflow=()=>{if(turning||touches.size)return false;base=null;cache.clear();paint();return true};
 const obs=new ResizeObserver(resize);obs.observe(view);resize();
 if(!reduced)view.animate([{opacity:0,transform:"scale(1.22)"},{opacity:1,transform:"none"}],{duration:300});
 exit.onclick=leave;
 modal.addEventListener("close",()=>obs.disconnect(),{once:true});
 view.onpointerdown=e=>{
  if(turning||touches.size>=2)return;
  touches.set(e.pointerId,{x:e.clientX,y:e.clientY});view.setPointerCapture(e.pointerId);
  if(touches.size===2){zoom=fingers();grip=null;paint();return}
  grip={x:e.offsetX,y:e.offsetY,last:e.timeStamp,speed:0,anchor:Math.max(0,Math.min(1,.5+(e.offsetY/view.clientHeight-.5)*view.height/h)),t:0,dir:e.offsetX>view.clientWidth/2?1:-1,tilt:0};
 };
 view.onpointermove=e=>{
  if(!touches.has(e.pointerId))return;
  touches.set(e.pointerId,{x:e.clientX,y:e.clientY});
  if(touches.size===2)return moveBook();
  if(!grip)return;
  const dx=(grip.x-e.offsetX)*grip.dir;
  if(index+2*flow*grip.dir<0||index+2*flow*grip.dir>=count)return;
  const prev=grip.t;
  grip.t=Math.max(0,Math.min(.995,dx*magnification/(view.clientWidth*.88)));
  const dt=e.timeStamp-grip.last;
  if(dt>0)grip.speed=.35*grip.speed+.65*(grip.t-prev)*1000/dt;
  grip.last=e.timeStamp;
  grip.tilt=Math.max(-.42,Math.min(.42,(e.offsetY-grip.y)/(.44*view.clientHeight)));
  if(!spreadFrame)spreadFrame=requestAnimationFrame(drawDrag);
 };
 function drawDrag(now){
  spreadFrame=0;
  if(!grip||turning||!view.isConnected)return;
  const lag=Math.max(-.11,Math.min(.11,-grip.speed*.043))*Math.exp(-Math.max(0,now-grip.last)/45);
  paint(grip.t,grip.dir,grip.tilt,grip.anchor,lag);
  if(Math.abs(lag)>.0005)spreadFrame=requestAnimationFrame(drawDrag);
 };
 view.onpointercancel=view.onpointerup=e=>{
  touches.delete(e.pointerId);if(!grip)return;
  const {t,dir,tilt,x,anchor,speed,last}=grip;grip=null;
  const tap=Math.abs(e.offsetX-x)<6;
  if(tap&&Math.abs(x/view.clientWidth-.5)<.18)return paint();
  if(index+2*flow*dir<0||index+2*flow*dir>=count)return;
  const velocity=e.timeStamp-last<90?speed:0;
  const ok=e.type==="pointerup"&&(tap||t>.27||t>.055&&velocity>1.1);
  const remaining=ok?1-t:t,along=ok?velocity:-velocity;
  const duration=Math.max(1,motionTime(Math.max(155,(ok?470:305)*(.47+.53*Math.sqrt(remaining))/(1+.14*Math.min(2,Math.max(0,along))))));
  const slope=Math.max(0,Math.min(2.65,along*duration*.001/Math.max(.001,remaining)));
  turning=true;const start=performance.now();
  if(ok)playStock("paper");
  function frame(now){
   if(!view.isConnected)return;
   const v=reduced?1:Math.max(0,Math.min(1,(now-start)/duration));
   const u=v*v*(3-2*v)+slope*v*(1-v)*(1-v);
   if(u<1){paint(t+(Number(ok)-t)*u,dir,tilt*(1-u),anchor,Math.max(-.11,Math.min(.11,-velocity*.043))*(1-u));requestAnimationFrame(frame)}
   else{if(ok)jump(index+2*flow*dir);paint();turning=false}
  }
  requestAnimationFrame(frame);
 };
}
const spreadButton=document.createElement("button");
spreadButton.textContent="Two pages";spreadButton.onclick=spread;settings.prepend(spreadButton);

// Keep the final raster unchanged. The same cylindrical fold as a drag runs
// on the actual preceding pages and is interruptible before the first swipe.
leaf.beginOpening=()=>{
 if(reduced)return;
 const sequence=[];
 for(let n=Math.max(0,index-5);n<index;n++)sequence.push(pageAt(n));
 while(sequence.length<5){
  const blank=document.createElement("canvas");
  blank.width=W;blank.height=H;
  webStock(blank.getContext("2d"),opts,b.id,0,W/leaf.clientWidth);
  const pen=blank.getContext("2d");pen.fillStyle=opts.night?"#eee":"#28241e";pen.textAlign="center";pen.font="32px Georgia";pen.fillText(b.title,W/2,H*.38,W*.8);pen.font="22px Georgia";pen.fillText(b.author||"Readify",W/2,H*.47,W*.8);sequence.unshift(blank);
 }
 const last=current;
 sequence.push(last);
 const sheets=sequence.slice(0,-1).map((top,i)=>{
  const reverse=document.createElement("canvas");
  reverse.width=W;reverse.height=H;
  const brush=reverse.getContext("2d");
  webStock(brush,opts,b.id,index-sequence.length+1+i,W/leaf.clientWidth);
  brush.globalAlpha=.106;brush.drawImage(top,0,0);
  return {top,under:sequence[i+1],reverse,dir:flow,y:H};
 });
 const startTime=performance.now()+motionTime(220);
 let interrupted=false;
 function stop(){
  interrupted=true;
  leaf.removeEventListener("pointerdown",stop,true);
  if(current===last)ctx.drawImage(last,0,0);
 }
 leaf.addEventListener("pointerdown",stop,true);
 function step(now){
  if(interrupted||!leaf.isConnected||!modal.open||busy||current!==last)return stop();
  const pos=Math.max(0,(now-startTime)/Math.max(1,motionTime(620)))*sheets.length;
  if(pos>=sheets.length)return stop();
  const i=Math.floor(pos),u=turnEase(pos-i);
  if(u===0)ctx.drawImage(sheets[i].top,0,0);
  else draw(sheets[i],u,(.25+.09*i)*(1-u));
  requestAnimationFrame(step);
 }
 step(performance.now());
};
