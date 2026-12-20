// Screen-sized spread cache. Bend the full printed raster, including all annotations.
 const arch=u=>.121*(1-(1-u)**3)-.086*u*u;
 const moving=document.createElement("canvas");
 let base,baseIndex,light=0,lightFrame=0;
 function curved(n,side,support=1){
  const key=n*4+(side>0?1:0)+(support===0?2:0);
  const transient=support>0&&support<1;
  if(!transient&&cache.has(key))return cache.get(key);
  const raw=n>=0&&n<count?pageAt(n):null,sheet=transient?moving:document.createElement("canvas");
  if(sheet.width!==Math.ceil(w))sheet.width=Math.ceil(w);
  if(sheet.height!==Math.ceil(h+w*.1))sheet.height=Math.ceil(h+w*.1);
  const p=sheet.getContext("2d");
  p.globalCompositeOperation="source-over";
  p.clearRect(0,0,sheet.width,sheet.height);
  const cols=support===0?1:32;
  for(let i=0;i<cols;i++){
   const x0=Math.round(i*sheet.width/cols),x1=Math.round((i+1)*sheet.width/cols);
   const u=side>0?i/cols:1-i/cols;
   const y=w*(.1-support*arch(u)),end=w*(.1-support*arch(u+side/cols));
   p.setTransform(1,(end-y)/(x1-x0),0,1,x0,y);
   if(!raw){p.fillStyle=opts.night?"#242321":"#eee5d3";p.fillRect(0,0,x1-x0,h);continue}
   p.drawImage(raw,x0*W/sheet.width,0,(x1-x0)*W/sheet.width,H,0,0,x1-x0,h);
  }
  p.resetTransform();
  p.globalCompositeOperation="source-atop";
  const shadow=p.createLinearGradient(side>0?0:w,0,side>0?w:0,0);
  for(const [u,alpha] of [[0,.61],[.04,.23],[.17,.04],[.43,0],[1,.08]])
   shadow.addColorStop(u,"rgba(32,18,6,"+alpha+")");
  p.fillStyle=shadow;p.fillRect(0,0,sheet.width,sheet.height);
  if(transient)return sheet;
  if(cache.size>=6)cache.delete(cache.keys().next().value);
  cache.set(key,sheet);
  return sheet;
 }
 function frame(){
  base=document.createElement("canvas");base.width=view.width;base.height=view.height;
  const p=base.getContext("2d");
  baseIndex=index;
  p.fillStyle="#151515";p.fillRect(0,0,view.width,view.height);
  p.translate(cx,cy-h/2);
  const soft=b.binding==="Paperback",tone=b.color||"#54372b";
  const depth=w*(.023+.067*webWidth(b)/43)*(soft?.8:1),board=w*(soft?.005:.010);
  const fraction=index/Math.max(1,count-1);
  const bottom=w*(soft?.016:.022);
  const left=-w-board-.59*(w*.007+depth*fraction),right=w+board+.59*(w*.007+depth*(1-fraction));
  p.shadowColor="#000d";p.shadowBlur=w*.11;p.shadowOffsetY=w*.04;
  const r=w*.008,top=-w*.041;
  p.fillStyle=tone;p.beginPath();p.moveTo(left+r,top);p.lineTo(-w*.26,top);
  p.bezierCurveTo(-w*.13,top,-w*.05,-r,0,-r);
  p.bezierCurveTo(w*.05,-r,w*.13,top,w*.26,top);
  p.lineTo(right-r,top);p.quadraticCurveTo(right,top,right,top+r);
  p.lineTo(right,h+bottom-r);p.quadraticCurveTo(right,h+bottom,right-r,h+bottom);
  p.lineTo(left+r,h+bottom);p.quadraticCurveTo(left,h+bottom,left,h+bottom-r);
  p.lineTo(left,top+r);p.quadraticCurveTo(left,top,left+r,top);p.closePath();p.fill();
  p.shadowColor="transparent";
  p.fillStyle="#0004";p.fill();
  if(!soft){
   const rim=p.createLinearGradient(0,h+bottom-w*.012,0,h+bottom);
   rim.addColorStop(0,"#fff4");rim.addColorStop(.45,"#fff0");rim.addColorStop(1,"#0006");
   p.fillStyle=rim;p.fillRect(left+w*.006,h+bottom-w*.012,right-left-w*.012,w*.012);
  }
  for(const side of [-1,1]){
   p.save();p.scale(side,1);

   const layers=w*.007+depth*(side<0?fraction:1-fraction);
   const steps=Math.ceil(layers*.59);
   for(let k=steps;k>0;k--){
    const z=k*layers*.599/steps;
    p.beginPath();p.moveTo(0,h+w*.012*k/steps);
    for(let i=1;i<=32;i++){
     const u=i/32;
     p.lineTo((w+z)*u,h-w*arch(u)+w*(.83*arch(u)+.012*(1-u)**2)*k/steps);
    }
    p.lineTo(w+z,-w*arch(1)+.2*z);p.lineTo(w,-w*arch(1));
    p.lineTo(.86*w,h-.12*w);p.lineTo(0,h-.08*w);p.closePath();
    p.fillStyle=opts.night?"#49433f":"hsl(37 30% "+(89-18*k/steps-4*(k*13%5))+"%)";p.fill();
    p.strokeStyle="rgba(46,26,14,.34)";p.lineWidth=.65;p.stroke();
   }
   p.restore();
  }
  if(soft){
   p.fillStyle="#0006";
   for(const y of [0,h+.003*w]){
    p.beginPath();p.ellipse(0,y,.05*w,y===0?r:.013*w,0,0,Math.PI*2);p.fill();
   }
  }
  if(!soft)for(const end of [0,h]){
   p.save();p.translate(0,end);if(!end)p.scale(1,-.65);
   p.fillStyle="#302116";p.beginPath();p.ellipse(0,0,.105*w,.031*w,0,0,Math.PI*2);p.fill();
   for(let i=-12;i<=12;i++){
    p.fillStyle=i%3?"#795539":"#bd9563";
    p.fillRect(i*.007*w,0,.005*w,w*(.026-.013*i*i/144));
   }
   p.restore();
  }
 }
 function paint(t=0,dir=1,tilt=0,anchor=.5,inertia=0){
  if(!base||baseIndex!==index)frame();
  const top=cy-h/2-w*.1;
  g.drawImage(base,0,0);
  for(const side of [-1,1]){
   const n=index+(side===1?1:0)+(t&&dir===side?2*dir:0);
   g.drawImage(curved(n,side),cx+(side<0?-w:0),top,w,Math.ceil(h+w*.1));
  }
  function illuminate(){
   if(!light)return;
   g.save();g.beginPath();
   for(const side of [-1,1]){
    for(let i=0;i<=32;i++)g.lineTo(cx+side*w*i/32,cy-h/2-w*arch(i/32));
    for(let i=32;i>=0;i--)g.lineTo(cx+side*w*i/32,cy+h/2-w*arch(i/32));
    g.closePath();
   }
   g.clip();
   const glow=g.createLinearGradient(cx-w,0,cx+w,0);
   glow.addColorStop(0,light<0?"#fff2":"#0003");glow.addColorStop(.5,"#0000");glow.addColorStop(1,light>0?"#fff2":"#0003");
   g.globalAlpha=Math.abs(light);g.fillStyle=glow;g.fillRect(0,0,view.width,view.height);g.restore();
  }
  if(!t)return illuminate();
  const contact=Math.max(0,1-Math.min(t,1-t)/.18);
  const support=contact*contact*(3-2*contact);
  const front=t<.82?curved(index+(dir===1?1:0),dir,support):null;
  const back=t>.18?curved(index+(dir===1?2:-1),-dir,support):null;
  const bend=Math.sin(t*Math.PI),height=(front||back).height;
  g.save();g.translate(cx,top);
  const roll=g.createLinearGradient(0,0,1,0);
  roll.addColorStop(0,"rgba(0,0,0,"+.24*bend+")");roll.addColorStop(.55,"rgba(255,255,255,"+.13*bend+")");roll.addColorStop(1,"rgba(0,0,0,"+.16*bend+")");
  const shade=g.createLinearGradient(0,0,1,0);
  shade.addColorStop(0,"rgba(0,0,0,"+.21*Math.sqrt(bend)+")");shade.addColorStop(1,"#0000");
  const pitch=Math.max(-.22,Math.min(.22,(anchor-.5)*2*(.115+.035*(1-t)-.55*inertia)+.24*tilt));
  const axis=Math.cos(Math.PI*t)-.44*bend*inertia;
  for(let j=0;j<80;j++){
   const v=j/80;
   const x=w*dir*(axis-2*pitch*(v-.5)*bend*bend),sheet=(dir*x>0?front:back)||front||back;
   const start=Math.min(0,x),width=Math.max(.5,Math.abs(x));
   const y=v*height+(v-.5)*h*.012*bend,dy=height/80*(1+.012*bend)+1;
   if(v>.06&&v<.94&&bend>.01){
    const reach=Math.sign(x)*w*.14*bend;
    g.save();g.translate(x,y);g.scale(reach,dy);
    g.fillStyle=shade;g.fillRect(0,0,1,1);g.restore();
   }
   g.drawImage(sheet,0,v*height,sheet.width,height/80,start,y,width,dy);
   if(v>.06&&v<.94){
    g.save();g.translate(start,y);g.scale(width,dy);g.fillStyle=roll;g.fillRect(0,0,1,1);g.restore();
   }
  }
  g.restore();
  illuminate();
 }
 function shiftLight(e){
  if(turning||grip||!db.light||e.gamma==null||document.hidden)return;
  const next=Math.max(-1,Math.min(1,e.gamma/40));
  if(Math.abs(next-light)<.025)return;
  light=next;
  if(!lightFrame)lightFrame=requestAnimationFrame(()=>{lightFrame=0;if(wide&&!turning&&!grip)paint()});
 }
 function stopLighting(){
  window.removeEventListener("deviceorientation",shiftLight);
  cancelAnimationFrame(lightFrame);
 }
 if(db.light)window.addEventListener("deviceorientation",shiftLight);
 modal.addEventListener("close",stopLighting,{once:true});
