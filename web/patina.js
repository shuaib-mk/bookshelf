// Small bounded cache. Never generate textures in the gesture or page frame loops.
const wornFaces=new Map();
function patina(b,side){
 const age=Math.floor(wearOf(b)*25)/25;
 if(!(age>0))return "";
 const spine=side==="spine",soft=b.binding==="Paperback",leather=b.binding==="Leather";
 const width=spine?spineUnits(b):480;
 const key=[b.id,side,width,b.binding,age,b.corners].join("|");
 if(wornFaces.has(key))return wornFaces.get(key);
 const canvas=document.createElement("canvas");canvas.width=width;canvas.height=720;
 const g=canvas.getContext("2d"),strength=age*(soft?1.15:leather?.65:.9),corners=1-(b.corners||0)/100;
 let seed=0;
 for(const ch of b.id+side)seed=Math.imul(seed,31)+ch.charCodeAt(0);
 function noise(){seed=(Math.imul(seed,1664525)+1013904223)>>>0;return seed/4294967296}
 g.fillStyle=leather?"#77497c":"#d1b47c";g.globalAlpha=strength*40/255;g.fillRect(0,0,width,720);
 g.strokeStyle="#e8d3a9";
 for(let i=0;i<Math.floor(strength*600);i++){
  const x=noise()*width,y=noise()>.5?0:720,corner=(2*x/width-1)**4*corners;
  g.globalAlpha=(.22+noise()*.65)*164*strength/255;g.lineWidth=noise()*1.7+.5;
  g.beginPath();g.moveTo(x,y);g.lineTo(x+noise()*3,y+(y?-1:1)*noise()*(3+corner*22));g.stroke();
 }
 g.globalAlpha=1;
 for(const x of [0,width])for(const y of [0,720]){
  const r=10+strength*42*corners,gradient=g.createRadialGradient(x,y,0,x,y,r);
  gradient.addColorStop(0,"rgba(233,206,155,"+strength*170*corners/255+")");gradient.addColorStop(1,"transparent");
  g.fillStyle=gradient;g.fillRect(x-r,y-r,2*r,2*r);
 }
 if(spine||soft){
  const count=soft?4:2;
  for(let i=1;i<=count;i++){
   const x=spine?width*i/(count+1):i*5,gradient=g.createLinearGradient(x-2,0,x+3,0);
   for(const [at,color] of [[0,"transparent"],[.33,"#1d100964"],[.67,"#f8e0b050"],[1,"transparent"]])gradient.addColorStop(at,color);
   g.globalAlpha=strength;g.fillStyle=gradient;g.fillRect(x-2,5,5,710);
  }
 }
 const result='<i class="patina" style="background-image:url('+canvas.toDataURL()+')"></i>';
 if(wornFaces.size>=32)wornFaces.delete(wornFaces.keys().next().value);
 wornFaces.set(key,result);return result;
}
function applyPatina(model,b){
 const state=[b.id,Math.floor(wearOf(b)*25),b.binding,b.corners].join("/");
 if(model.dataset.patina===state)return;
 model.dataset.patina=state;
 for(const [name,side] of [["front","image"],["back","back"],["side","spine"]]){
  const face=model.querySelector("."+name);
  face.querySelector(".patina")?.remove();
  face.insertAdjacentHTML("beforeend",patina(b,side));
 }
}
