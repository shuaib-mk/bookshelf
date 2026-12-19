// Drive the same flight used by taps. Before the dwell timeout normal scrolling wins.
let heldBook;
function releaseHeld(cancel,time=performance.now()){
 const state=heldBook;if(!state)return;
 heldBook=null;clearTimeout(state.delay);
 if(!state.animations)return;
 const {animations,back,progress,mass}=state;
 const impulse=time-state.time>95?0:Math.max(-4,Math.min(4,state.speed/(170*mass)));
 const commit=!cancel&&progress+.075*impulse>.39;
 const open=back?!commit:commit;
 const release=()=>{
  modal.style.removeProperty("--reveal");
  if(!open){returnSpot=null;modal.close()}
  finishFlight?.();
 };
 if(!open)playStock("board");
 const shield=e=>{e.preventDefault();e.stopImmediatePropagation()};
 window.addEventListener("click",shield,true);
 setTimeout(()=>window.removeEventListener("click",shield,true),100);
 for(const anim of animations){
  anim.playbackRate=(open?1:-1)*Math.max(.8,Math.min(2,1+Math.abs(impulse)*.25));
  anim.play();
 }
 Promise.allSettled(animations.map(a=>a.finished)).then(release);
}
function moveHeld(s,progress){
 s.progress=progress;
 const t=s.back?1-progress:progress;
 for(const animation of s.animations)animation.currentTime=t*animation.effect.getTiming().duration;
 modal.style.setProperty("--reveal",Math.min(1,2*t));
}
document.addEventListener("pointerdown",e=>{
 if(heldBook){releaseHeld(true);return}
 if(editing||!e.isPrimary||e.button!==0||!motionTime(310))return;
 const back=!!e.target.closest(".stage>.model")&&!!returnSpot&&!!$("#turn");
 const slot=back?returnSpot.node:e.target.closest("main .unit");
 if(!slot?.isConnected||!slot.querySelector(".binding:not(.flat)"))return;
 const b=back?book():find(layout().items.find(x=>x.key===slot.dataset.key)?.ids?.[0]||slot.dataset.key);
 if(!b)return;
 const state=heldBook={back,slot,id:e.pointerId,x:e.clientX,y:e.clientY,time:e.timeStamp,distance:0,speed:0,mass:bookMass(b)};
 state.delay=setTimeout(()=>{
  if(!slot.isConnected||!heldBook||back&&!modal.open)return;
  if(back)flyBook(b,bookOrigin(slot),modal.querySelector(".stage .model"));
  else choose(slot.dataset.key,slot);
  const flight=modal.querySelector(".flight");
  if(!flight)return;
  state.animations=flight.getAnimations({subtree:true}).filter(a=>a.effect.getTiming().duration>0);
  if(!state.animations.length){heldBook=null;return}
  for(const anim of state.animations)anim.pause();
  moveHeld(state,back?.02:.055);
  playStock("slide");
  if(navigator.vibrate)navigator.vibrate(8);
 },325);
},true);
document.addEventListener("pointermove",e=>{
 const s=heldBook;if(s?.id!==e.pointerId)return;
 const distance=Math.hypot(e.clientX-s.x,e.clientY-s.y);
 if(!s.animations){if(distance>7)releaseHeld(true);return}
 e.stopImmediatePropagation();e.preventDefault();
 const f=distance/(innerWidth*.47*s.mass);
 const d=f<.8?f:.8+.18*(1-Math.exp(-5*(f-.8)));
 s.speed=1000*(distance-s.distance)/Math.max(1,e.timeStamp-s.time);
 s.time=e.timeStamp;s.distance=distance;
 moveHeld(s,s.back?d:.055+.94*d);
},{capture:true,passive:false});
for(const event of ["pointerup","pointercancel"])document.addEventListener(event,e=>{
 if(heldBook?.id===e.pointerId)releaseHeld(event==="pointercancel",e.timeStamp);
},true);
document.addEventListener("touchmove",e=>{if(heldBook?.animations)e.preventDefault()},{passive:false,capture:true});
window.addEventListener("blur",()=>releaseHeld(true));
