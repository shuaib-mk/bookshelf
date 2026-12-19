function physicalMass(b){
 const soft=b.binding==="Paperback";
 const height=b.height?Math.max(110,Math.min(175,b.height*.7)):(soft?121:132)+Math.floor(editionSeed(b)/137)%41;
 const pages=b.total||b.estimatedPages||Math.floor((b.paperText?.length||0)/1700)||280;
 const weight=(soft?.17:material(b)[0]==="Leather"?.6:.45)+Math.max(24,Math.min(1800,pages))*.00165*(height/150)**2;
 return Math.max(.52,Math.min(1.92,weight));
}
function bookMass(b){
 return Math.max(.83,Math.min(1.26,Math.sqrt(physicalMass(b))));
}
function jacketFinish(model,b){
 model.style.setProperty("--c",b.color);
 model.style.setProperty("--wear",wearOf(b));
 model.style.setProperty("--polish",Math.min(1,(b.polish||0)/100));
 model.style.setProperty("--corners",Math.min(1,(b.corners||0)/100));
 model.style.setProperty("--edge",({Ivory:"#f0db9e",Honey:"#c38a49",White:"#fff"})[b.edgeTone]||"#fff");
 model.dataset.binding=b.binding||"Hardcover";
}
function benchControls(b,model,update,rotate){
 const panel=document.createElement("div");
 panel.className="bench";
 panel.innerHTML='<div class=modeBar></div><div class=benchTools></div>';
 model.parentNode.after(panel);
 const strip=panel.firstChild,area=panel.lastChild;
 const button=(where,name,fn)=>{
  const node=document.createElement("button");node.textContent=name;node.onclick=fn;where.append(node);return node;
 };
 const modes=["Cover","Spine","Pages","Back","Restore","Light"];
 function select(mode){
  area.replaceChildren();
  for(const child of strip.children)child.setAttribute("aria-pressed",child.textContent===mode);
  const choices={Cover:["Hardcover","Paperback","Leather"],Pages:["White","Ivory","Honey"],Back:["#294235","#672e32","#314365","#885832","#232222"]};
  const field={Cover:"binding",Pages:"edgeTone",Back:"color"}[mode];
  rotate(({Spine:63,Pages:-71,Back:165})[mode]??24);
  if(choices[mode]){
   for(const name of choices[mode]){
    const opt=button(area,name,()=>{b[field]=name;update();select(mode)});
    opt.setAttribute("aria-pressed",(b[field]||choices[mode][0])===name);
    if(mode==="Back"){opt.style.background=name;opt.textContent="";opt.setAttribute("aria-label",name)}
   }
  }else if(mode==="Spine"){
   $("#weave").focus();
  }else if(mode==="Restore"){
   const pad=document.createElement("div");pad.className="rub";
   let tool="Clean",last=null,travel=0;
   const reset=()=>{last=null;travel=0;pad.style.backgroundSize="0% 100%";pad.textContent="Rub here to "+tool.toLowerCase()};
   for(const name of ["Clean","Corners","Polish"])button(area,name,()=>{tool=name;reset()});
   area.append(pad);reset();
   pad.onpointerdown=e=>{last=e;pad.setPointerCapture(e.pointerId)};
   pad.onpointermove=e=>{
    if(!last)return;
    travel=Math.min(1,travel+Math.hypot(e.clientX-last.clientX,e.clientY-last.clientY)/(2*pad.clientWidth));last=e;
    pad.style.backgroundSize=travel*100+"% 100%";
   };
   pad.onpointercancel=reset;
   pad.onpointerup=()=>{
    if(tool==="Clean"){$("#aging").checked=true;b.restored=(b.restored||0)+wearOf({...b,aging:true})*travel}
    else{const key=tool.toLowerCase();b[key]=Math.min(100,(b[key]||0)+Math.round(100*travel))}
    update();reset();
   };
  }else{
   const label=document.createElement("label");
   label.innerHTML='<input type=checkbox> Remember reading light';
   const box=label.firstChild;box.checked=b.rememberLight!==false;
   box.onchange=()=>{b.rememberLight=box.checked;if(!box.checked)delete b.lightSample};
   area.append(label);
   if(b.lightSample)area.append(document.createTextNode(new Date(b.lightSample).toLocaleString()+" · "+(b.readingLight||"")));
  }
 }
 for(const mode of modes)button(strip,mode,()=>select(mode));
 select("Cover");
}
