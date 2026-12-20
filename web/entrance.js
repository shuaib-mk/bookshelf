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
 const from="translate("+(origin.left-box.left)+"px,"+(origin.top-box.top)+"px) scale("+origin.width/box.width+","+origin.height/box.height+")";
 const layer=document.createElement("div");
 layer.style.cssText="position:absolute;inset:0;pointer-events:none;perspective:1400px;overflow:hidden;z-index:5";
 modal.append(layer);
 const timing={duration:motionTime(850),easing:"cubic-bezier(.22,.63,.24,1)"};
 page.style.transformOrigin="0 0";
 const move=page.animate([{transform:from},{transform:"none"}],timing);
 page.beginOpening?.();
 {
  const sheet=document.createElement("div");
  sheet.style.cssText="position:absolute;inset:0;transform-origin:0 0;transform-style:preserve-3d";
  layer.append(sheet);
  sheet.animate([{transform:from},{transform:"none"}],timing);
  const face=cover;
  face.style.cssText="position:absolute;inset:0;width:100%;height:100%;background:#272523;transform-origin:left center;box-shadow:6px 0 32px #0005;overflow:hidden";
  const rtl=readingFlow(b.paperText||"",b.language)<0;
  if(rtl){face.style.transformOrigin="right center";face.style.boxShadow="-6px 0 32px #0005";face.classList.add("rightHinge")}
  sheet.append(face);
  face.animate([{transform:"rotateY(0)"},{transform:rtl?"rotateY(62deg) skewY(3deg)":"rotateY(-62deg) skewY(-3deg)",offset:.56},{transform:rtl?"rotateY(105deg) skewY(1deg)":"rotateY(-105deg) skewY(-1deg)"}],{duration:motionTime(520),delay:motionTime(45),fill:"both",easing:"cubic-bezier(.4,0,.2,1)"});
 }
 move.finished.then(()=>layer.remove(),()=>layer.remove());
}
