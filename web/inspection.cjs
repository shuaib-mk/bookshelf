// Input and placement follow native Inspect.kt. Reuse the existing model and flight.
module.exports=patch=>{
 patch('x = initial === "hero" ? -12 : 0','x = initial === "hero" ? -2.4 : 0');
 patch('hero: 34','hero: 42');
 patch('  let poseFrame = 0;',`
  const bindingAction=modal.querySelector(".angles button[onclick]");
  bindingAction.className="inspectBinding";
  modal.querySelector(".row").append(bindingAction);
  const mass=physicalMass(b),resistance=1/bookMass(b);
  let vx=0,vy=0,movedAt=0,pinched=false;
  function coast(){
   const start=performance.now(),duration=motionTime(920*mass),pitch=x,yaw=y;
   if(!duration||Math.abs(vx)+Math.abs(vy)<=48)return;
   cancelAnimationFrame(poseFrame);
   function step(now){
    if(!m.isConnected||!modal.open)return;
    const f=Math.max(0,Math.min(1,(now-start)/duration)),t=f*.92*mass,k=5.6/mass;
    y=yaw+vx*(1-Math.exp(-k*t))/k;
    x=Math.max(-85,Math.min(85,pitch+vy*(1-Math.exp(-9*t))/9));
    pose();
    if(f<1)poseFrame=requestAnimationFrame(step);
   }
   poseFrame=requestAnimationFrame(step);
  }
  let poseFrame = 0;`);
 patch("p.set(e.pointerId, e);\n    tap =",`p.set(e.pointerId,e);
    vx=vy=movedAt=0;pinched=p.size>1;
    tap =`);
 patch("if (dist) z = Math.min(1.6, Math.max(0.5, (z * d) / dist));",`if(dist){
       if(d>dist&&z*d/dist>1.38){p.clear();dist=0;bindingPanel(book());return}
       z=Math.min(1.65,Math.max(.55,z*d/dist));
      }`);
 patch(`y += (e.clientX - a.clientX) * 0.8;
      x = Math.max(-85, Math.min(85, x - (e.clientY - a.clientY) * 0.5));`,`const dx=(m.dataset.rtl==="true"?-1:1)*(e.clientX-a.clientX),dy=e.clientY-a.clientY,dt=Math.max(5,e.timeStamp-a.timeStamp);
      y+=dx*.72*resistance;
      x=Math.max(-85,Math.min(85,x-dy*.52*resistance));
      vx=.35*vx+.65*Math.max(-920,Math.min(920,dx*720*resistance/dt));
      vy=.35*vy+.65*Math.max(-280,Math.min(280,-dy*380/dt));
      movedAt=e.timeStamp;`);
 patch("    tap = null;\n    p.delete(e.pointerId);",`    if(!tap&&!pinched&&!heldBook&&e.type==="pointerup"&&movedAt&&e.timeStamp-movedAt<120)coast();
    tap = null;
    p.delete(e.pointerId);`);
 patch("const lean = shelfItem ?",`const zoom=shelfItem?parseFloat(getComputedStyle(slot.closest(".case")).zoom)||1:1;
  const lean = shelfItem ?`);
 patch("(1 + p * 0.45)", "zoom*(1 + p * 0.45)");
 patch("182)) * perspective","182)) * perspective * zoom");
 patch("(slot.offsetHeight / 270) * perspective,\n          (slot.offsetHeight / 270) * perspective,", "(slot.offsetHeight / 270) * perspective * zoom,\n          (slot.offsetHeight / 270) * perspective * zoom,");
};
