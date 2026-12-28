function bookEase(value){
 const t=Math.min(1,Math.max(0,value));
 return t*t*(3-2*t);
}
function animateTab(i){
 const duration=motionTime(310);
 if(!duration)return;
 const timing={duration,easing:"cubic-bezier(.4,0,.2,1)"};
 const icon=document.querySelector("nav .active svg");
 const start=["translateY(7px)","rotate(-14deg)","scaleX(.55)","translateX(8px)","scaleY(.4)"][i];
 icon?.animate([{transform:start},{transform:"none"}],timing);
}
let outgoingTab;
function leaveTab(next){
 outgoingTab?.remove();
 const duration=motionTime(310);
 if(!duration||!main.firstChild||modal.open)return;
 const r=main.getBoundingClientRect(),forward=next>tab;
 const nav=document.querySelector("nav");
 const initial=nav.querySelector(".active")?.getBoundingClientRect().left;
 const drag=parseFloat(nav.style.getPropertyValue("--slide"))||0;
 const old=document.createElement("div");
 old.inert=true;old.setAttribute("aria-hidden","true");
 old.style.cssText="position:fixed;pointer-events:none;overflow:hidden;contain:paint;left:"+r.x+"px;top:"+r.y+"px;width:"+r.width+"px;height:"+r.height+"px";
 // Move existing nodes so canvas pixels survive the exit without copying the shelf.
 while(main.firstChild)old.append(main.firstChild);
 old.querySelectorAll("[id]").forEach(x=>x.removeAttribute("id"));
 outgoingTab=old;
 return ()=>{
  document.body.append(old);
  const button=nav.querySelector(".active");
  if(button&&initial!=null){
   const shift=initial+drag-button.getBoundingClientRect().left;
   const start=performance.now();
   function slide(now){
    if(!button.isConnected||tracking!=null){button.style.removeProperty("--slide");return}
    const t=Math.max(0,(now-start)/duration);
    if(t>=1){button.style.removeProperty("--slide");return}
    button.style.setProperty("--slide",shift*(1-turnEase(t))+"px");
    requestAnimationFrame(slide);
   }
   button.style.setProperty("--slide",shift+"px");
   requestAnimationFrame(slide);
  }
  const timing={duration,easing:"cubic-bezier(.4,0,.2,1)"};
  const exit=old.animate([{opacity:1,transform:"none"},{opacity:0,transform:"translateX("+(forward?-100/24:100/22)+"%)"}],timing);
  const clear=()=>{old.remove();if(outgoingTab===old)outgoingTab=null};
  exit.finished.then(clear,clear);
  main.animate([{opacity:0,transform:"translateX("+(forward?100/22:-100/24)+"%)"},{opacity:1,transform:"none"}],timing);
 };
}
