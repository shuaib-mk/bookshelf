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
  wide=false;stopLighting();modal.removeEventListener("close",stopLighting);obs.disconnect();cancelAnimationFrame(spreadFrame);
  exit.remove();jump(index);
  if(reduced){view.remove();return}
  view.removeAttribute("id");view.className="spreadLeaving";view.inert=true;
  const pose=getComputedStyle(view).transform;
  const animation=view.animate([{opacity:1,transform:pose},{opacity:0,transform:"scale(1.22)"}],{duration:motionTime(310),easing:"cubic-bezier(.4,0,.2,1)"});
  animation.finished.then(()=>view.remove(),()=>view.remove());
 }
 view.occupied=()=>turning||touches.size>0;view.reflow=()=>{if(turning||touches.size)return false;base=null;cache.clear();paint();return true};
 const obs=new ResizeObserver(resize);obs.observe(view);resize();
 if(!reduced)view.animate([{opacity:0,transform:"scale(1.22)"},{opacity:1,transform:"none"}],{duration:motionTime(310),easing:"cubic-bezier(.4,0,.2,1)"});
 exit.onclick=leave;
 modal.addEventListener("close",()=>obs.disconnect(),{once:true});
 view.onpointerdown=e=>{
  if(turning||touches.size>=2)return;
  touches.set(e.pointerId,{x:e.clientX,y:e.clientY});view.setPointerCapture(e.pointerId);
  if(touches.size===2){zoom=fingers();grip=null;paint();return}
  grip={position:0,velocity:0,stamp:performance.now(),lag:0,x:e.offsetX,y:e.offsetY,last:e.timeStamp,speed:0,anchor:Math.max(0,Math.min(1,.5+(e.offsetY/view.clientHeight-.5)*view.height/h)),t:0,dir:e.offsetX>view.clientWidth/2?1:-1,tilt:0};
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
  // Closed-form damped spring from SpreadMesh.LeafInertia.
  const dt=Math.min(.1,Math.max(0,(now-grip.stamp)/1000));
  const d=grip.position-grip.t,v=grip.velocity;
  const decay=Math.exp(-30*dt),c=Math.cos(22*dt),s=Math.sin(22*dt)/22;
  grip.stamp=now;
  grip.position=grip.t+decay*(d*c+(v+30*d)*s);
  grip.velocity=decay*(v*c-(30*v+1384*d)*s);
  const lag=grip.lag=Math.max(-.11,Math.min(.11,grip.position-grip.t));
  paint(grip.t,grip.dir,grip.tilt,grip.anchor,lag);
  if(Math.abs(lag)>.0005||Math.abs(grip.velocity)>.01)spreadFrame=requestAnimationFrame(drawDrag);
 };
 view.onpointercancel=view.onpointerup=e=>{
  touches.delete(e.pointerId);if(!grip)return;
  const {t,dir,tilt,x,anchor,speed,last,lag}=grip;grip=null;
  const tap=Math.abs(e.offsetX-x)<6;
  if(tap&&Math.abs(x/view.clientWidth-.5)<.18)return paint();
  if(index+2*flow*dir<0||index+2*flow*dir>=count)return;
  const velocity=e.timeStamp-last<90?speed:0;
  const ok=e.type==="pointerup"&&(tap||t>.27||t>.055&&velocity>1.1);
  const remaining=ok?1-t:t,along=ok?velocity:-velocity;
  const stockRate=({Recycled:.88,Fine:1.13,Linen:.94})[opts.stock]||1;
  const ms=(ok?470:305)*(.47+.53*Math.sqrt(remaining))/(stockRate*(1+.14*Math.min(2,Math.max(0,along))));
  const duration=Math.max(1,motionTime(Math.max(155,Math.min(535,ms))));
  const slope=Math.max(0,Math.min(2.65,along*duration*.001/Math.max(.001,remaining)));
  turning=true;const start=performance.now();
  if(ok)playStock("paper");
  function frame(now){
   if(!wide||!view.isConnected)return;
   const v=reduced?1:Math.max(0,Math.min(1,(now-start)/duration));
   const u=v*v*(3-2*v)+slope*v*(1-v)*(1-v);
   if(u<1){paint(t+(Number(ok)-t)*u,dir,tilt*(1-u),anchor,lag*(1-u));requestAnimationFrame(frame)}
   else{if(ok)jump(index+2*flow*dir);paint();turning=false}
  }
  requestAnimationFrame(frame);
 };
}
const spreadButton=document.createElement("button");
spreadButton.textContent="Two pages";spreadButton.onclick=spread;settings.prepend(spreadButton);

// Android OpeningLeaves cadence, with one common clock for the camera and hinge.
leaf.beginOpening=()=>{
 const starts=[.12,.265,.398,.526,.663],spans=[.324,.296,.272,.283,.302],corners=[-.64,.84,-.38,-.76,1];
 const last=current,images=[],phases=new Float32Array(5);
 const paper=paperTones[opts.stock][+opts.night];
 const hinge=ctx.createLinearGradient(flow<0?W:0,0,flow<0?W*.91:W*.09,0);
 hinge.addColorStop(0,"#0006");hinge.addColorStop(1,"#0000");
 function source(i){
  if(images[i])return images[i];
  const n=index-5+i;
  if(n>=0)return images[i]=pageAt(n);
  const c=document.createElement("canvas");
  c.width=W;c.height=H;
  const p=c.getContext("2d");
  webStock(p,opts,b.id,n,W/leaf.clientWidth);
  p.fillStyle=opts.night?"#eee":"#28241e";p.textAlign="center";
  p.font=Math.round(W*.055)+"px Georgia";
  p.fillText([b.title,b.author,"Readvyn",b.title,b.author][i]||b.title,W/2,H*(.32+i*.04),W*.78);
  return images[i]=c;
 }
 // Project connected strips from the fixed binding. The tip trails the root.
 function turn(i){
  const u=phases[i],img=source(i),lift=Math.sin(Math.PI*u);
  const strips=32,dx=W/strips,theta=Math.PI*u;
  let x=0,z=0,top=0,bottom=H;
  const shade=lift*.24;
  ctx.save();
  if(flow<0){ctx.translate(W,0);ctx.scale(-1,1)}
  // The cast shadow widens with the tip height and follows the moving edge.
  if(shade>.001){
   const center=theta+.09*lift+.12*corners[i]*lift;
   const arc=.59*lift;
   const edge=W*Math.cos(center)*Math.sin(arc)/arc;
   const depth=W*(.02+.13*lift);
   if(edge+depth>0&&edge<W){
    const shadow=ctx.createLinearGradient(edge,0,edge+depth,0);
    shadow.addColorStop(0,"#130e07");shadow.addColorStop(1,"transparent");
    ctx.save();ctx.transform(1,0,-corners[i]*lift*.038,1,0,0);
    ctx.globalAlpha=shade;ctx.fillStyle=shadow;ctx.fillRect(edge,0,depth,H);ctx.restore();
   }
  }
  for(let k=0;k<strips;k++){
   const f=(k+.5)/strips;
   const a=theta+lift*(.68-1.18*f+.12*corners[i]);
   const nx=x+dx*Math.cos(a),nz=z+dx*Math.sin(a);
   if(nx<=0&&x<=0&&a>Math.PI*.5)break;
   const bend=corners[i]*lift*f*f*H*.037;
   const y=bend-nz*.055,end=H+bend+nz*.055;
   const width=nx-x;
   if(Math.abs(width)>.1){
    ctx.save();
    ctx.transform(width/dx,(y-top)/dx,0,(bottom-top)/H,x,top);
    if(flow<0){ctx.translate(dx,0);ctx.scale(-1,1)}
    const sx=flow<0?W-(k+1)*dx:k*dx;
    const span=dx+Math.min(2,dx/Math.abs(width)*.65);
    if(width<0){ctx.fillStyle=paper;ctx.fillRect(0,0,span,H);ctx.globalAlpha=.11}
    ctx.drawImage(img,sx,0,dx,H,0,0,span,H);
    ctx.fillStyle="#20170e";ctx.globalAlpha=lift*(.05+.19*Math.abs(Math.sin(a)));
    ctx.fillRect(0,0,span,H);ctx.restore();
   }
   x=nx;z=nz;top=y;bottom=end;
  }
  ctx.restore();
 }
 let prepared=0;
 const drawOpening=t=>{
  if(t>=1){if(current===last)ctx.drawImage(last,0,0);images.length=0;return}
  if(prepared<5)source(prepared++);
  let waiting=5;
  for(let i=0;i<5;i++){
   phases[i]=bookEase((t-starts[i])/spans[i]);
   if(!phases[i]&&waiting===5)waiting=i;
  }
  ctx.drawImage(waiting===5?last:source(waiting),0,0);
  for(let i=waiting-1;i>=0;i--)if(phases[i]<1)turn(i);
  ctx.save();ctx.globalAlpha=bookEase(t/.29)*(1-bookEase((t-.77)/.23));
  ctx.fillStyle=hinge;ctx.fillRect(0,0,W,H);ctx.restore();
 };
 drawOpening.paper=paper;
 return drawOpening;
};
