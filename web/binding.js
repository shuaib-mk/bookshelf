function editionSeed(b){
 const text=b.title+(b.author||"");let h=0;
 for(let i=0;i<text.length;i++)h=(Math.imul(h,31)+text.charCodeAt(i))|0;
 return h>>>1;
}
function webWidth(b){
 const seed=editionSeed(b);
 return Math.min(43,Math.max(13,(b.total||b.estimatedPages||Math.floor((b.paperText?.length||0)/1700)||230)*(.045+seed%17*.0018)+(b.binding==="Paperback"?4:8)+(Math.floor(seed/19)%7-3)));
}
function spineUnits(b){
 if(b.id==="anthology")return Math.max(42,Math.min(150,Math.floor(38+10*Math.sqrt(b.total||0))));
 const h=b.height>0?Math.max(110,Math.min(175,b.height*.7)):(b.binding==="Paperback"?121:132)+Math.floor(editionSeed(b)/137)%41;
 return Math.max(50,Math.min(182,Math.round(webWidth(b)*720/h)));
}
function volumeDepth(b){
 return spineUnits(b)*270/720*(b.binding==="Paperback"?.79:b.binding==="Leather"?1.12:1);
}
function material(b){
 const type=b.spineMaterial&&b.spineMaterial!=="Auto"?b.spineMaterial:b.binding==="Paperback"?"Paper":b.binding==="Leather"?"Leather":"Cloth";
 return [type,b.spineTexture??(b.spine?25:68)];
}
function fabric(b){
 const [type,level]=material(b);
 return "background-image:var(--"+type+");opacity:"+level/100;
}
function bindingPanel(b){
 const draft={...b};
 pop("Binding",'<div class=stage>'+modelMarkup(draft)+'</div><label>Spine material<select id=weave>'+options(["Auto","Cloth","Leather","Paper","Linen"],draft.spineMaterial||"Auto")+'</select></label><label>Texture<input type=range min=0 max=100 id=weaveAmount value="'+material(b)[1]+'"></label><button id=acceptBinding class=primary>Save</button>');
 const model=modal.querySelector(".model");
 $("#acceptBinding").insertAdjacentHTML("beforebegin",'<label><input id=aging type=checkbox '+(b.aging?"checked":"")+'> Age as I read</label><label>Wear intensity<input type=range min=40 max=180 id=wear value="'+Math.round((b.wearRate||1)*100)+'"></label><button id=restoreCover>Restore edges</button>');
 $("#restoreCover").onclick=()=>{draft.restored=wearOf({...draft,aging:true,restored:0});update()};
 let yaw=63,geometry;
 const stage=model.parentNode;
 stage.onpointerdown=e=>stage.setPointerCapture(e.pointerId);
 stage.onpointermove=e=>{if(stage.hasPointerCapture(e.pointerId)){yaw+=e.movementX*.65;projectFaces(model,yaw)}};
 projectFaces(model,63);
 const update=()=>{
  draft.aging=$("#aging").checked;draft.wearRate=+$("#wear").value/100;

  draft.spineMaterial=$("#weave").value;draft.spineTexture=+$("#weaveAmount").value;
  const key=[draft.binding,draft.color,draft.spineMaterial].join("/");
  if(geometry!==key){
   geometry=key;
   const tmp=document.createElement("template");tmp.innerHTML=modelMarkup(draft);
   model.replaceChildren(...tmp.content.firstChild.childNodes);
   model.style.setProperty("--depth",volumeDepth(draft)+"px");
   projectFaces(model,yaw);
  }
  applyPatina(model,draft);jacketFinish(model,draft);
  model.querySelector(".side .grain").style.cssText=fabric(draft);
 };
 update();$("#aging").onchange=$("#wear").oninput=$("#weave").onchange=$("#weaveAmount").oninput=update;
 benchControls(draft,model,update,angle=>{yaw=angle;projectFaces(model,yaw)});
 $("#acceptBinding").textContent="Reassemble";
 $("#acceptBinding").onclick=()=>{
  update();Object.assign(b,{aging:draft.aging,wearRate:draft.wearRate,restored:draft.restored||0,spineMaterial:draft.spineMaterial,spineTexture:draft.spineTexture});
  for(const key of ["binding","edgeTone","color","polish","corners","rememberLight","lightSample"])
   if(draft[key]===undefined)delete b[key];else b[key]=draft[key];
  save();render();viewBook(b.id);
 };
}
function wearOf(b){
 if(!b.aging)return 0;
 const fraction=Math.max(b.progressText||0,(b.page||0)/Math.max(1,b.total),b.furthest||0);
 return Math.max(0,Math.min(1,(.025+.41*fraction+.24*(b.reads?.length||0)+.00135*(b.turns||0))*(b.wearRate||1)-(b.restored||0)));
}
function pageFinish(c,b,n,scale,night){
 const wear=wearOf(b);
 if(wear&&!night){
  const g=c.createLinearGradient(0,0,c.canvas.width,0);
  g.addColorStop(0,"#95572c");g.addColorStop(.075,"#f0ba59");g.addColorStop(.95,"#f0ba59");g.addColorStop(1,"#ad723a");
  c.save();c.globalAlpha=wear*.23;c.fillStyle=g;c.fillRect(0,0,c.canvas.width,c.canvas.height);c.restore();
 }
}
function recordTurn(b,index,count){
 b.turns=(b.turns||0)+1;b.progressText=(index+1)/count;
 b.furthest=Math.max(b.progressText,b.furthest||0);if(!b.online)db.lastRead=b.id;
 b.visitedOffsets=[...(b.visitedOffsets||[]),b.paperOffset].slice(-100);
}
