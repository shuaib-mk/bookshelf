function enterReader(b,edit){
 const model=modal.querySelector(".stage .model");
 const origin=model?.getBoundingClientRect();
 const cover=model?.querySelector(".front")?.cloneNode(true);
 showPaper(b,edit);
 const page=$("#leaf");
 if(page&&b.rememberLight!==false&&Date.now()-(b.lightSample||0)>1800000){
  b.lightSample=Date.now();b.readingLight=db.readingStyle?.night?"Dark paper":"Light paper";
  save(true);
 }
 if(!page||!origin||!cover||!motionTime(310))return;
 playStock("cover_open");
 const box=page.getBoundingClientRect();
 if(!box.width||!origin.width||!page.beginOpening)return;
 const layer=document.createElement("div"),board=document.createElement("div");
 const rtl=readingFlow(b.paperText||"",b.language)<0;
 layer.style.cssText="position:absolute;inset:0;pointer-events:none;perspective:1600px;overflow:hidden;z-index:5";
 board.style.cssText="position:absolute;inset:0;transform-origin:0 0;transform-style:preserve-3d";
 cover.style.cssText="position:absolute;inset:0;width:100%;height:100%;background:"+b.color+";transform-origin:"+(rtl?"right":"left")+" center;backface-visibility:hidden;box-shadow:0 5px 22px #0005;overflow:hidden";
 board.className="model readerBoard";
 board.style.width=box.width+"px";board.style.height=box.height+"px";
 board.style.margin="0";
 cover.querySelectorAll("img").forEach(img=>{img.style.maxHeight="none";img.style.width="100%";img.style.height="100%"});
 const lining=document.createElement("div");
 lining.style.cssText="position:absolute;inset:0;backface-visibility:hidden;background:linear-gradient(to "+(rtl?"left":"right")+",#0004,transparent 10%),"+(page.classList.contains("night")?"#242424":"#ede4d1")+";transform-origin:"+cover.style.transformOrigin;
 board.append(lining);
 board.append(cover);layer.append(board);modal.append(layer);
 const duration=motionTime(310*5.3*bookMass(b)),start=performance.now();
 const drawLeaves=page.beginOpening();
 lining.style.backgroundColor=drawLeaves.paper;
 page.style.transformOrigin="0 0";
 let frame;
 function finish(){
  cancelAnimationFrame(frame);layer.remove();
  page.style.transform=page.style.transformOrigin="";
  page.removeEventListener("pointerdown",finish,true);
  modal.removeEventListener("close",finish);
  drawLeaves(1);
 }
 function step(now){
  const t=Math.max(0,(now-start)/duration);
  if(t>=1||!page.isConnected||!modal.open)return finish();
  const open=Math.max(0,(t-.30)/.70),left=1-bookEase((t-.11)/.89);
  const scaleX=1+left*(origin.width/box.width-1),scaleY=1+left*(origin.height/box.height-1);
  board.style.transform=page.style.transform="translate("+((origin.left-box.left)*left)+"px,"+((origin.top-box.top)*left)+"px) scale("+scaleX+","+scaleY+")";
  const angle=180*bookEase(open/.48);
  cover.style.transform="rotateY("+(rtl?angle:-angle)+"deg)";
  lining.style.transform=cover.style.transform+" rotateY(180deg) translateX("+(rtl?"100%":"-100%")+")";
  drawLeaves(open);
  frame=requestAnimationFrame(step);
 }
 page.addEventListener("pointerdown",finish,true);
 modal.addEventListener("close",finish,{once:true});
 step(start);
}
