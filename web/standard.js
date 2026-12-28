const stopNames=["brass","marble","walnut","iron"];
let addingLeft=false;
const stopAtlas=new Image(),stopCache={};
stopAtlas.src="bookends.webp";
function stopImage(name){
 if(stopCache[name])return stopCache[name];
 if(!stopAtlas.naturalWidth)return stopAtlas.src;
 const [x,y,r,b]=[[199,17,525,585],[745,17,1074,587],[190,643,532,1236],[745,643,1078,1237]][stopNames.indexOf(name)];
 const canvas=document.createElement("canvas"),s=stopAtlas.naturalWidth/1254;
 canvas.width=r-x;canvas.height=b-y;
 canvas.getContext("2d").drawImage(stopAtlas,x*s,y*s,(r-x)*s,(b-y)*s,0,0,r-x,b-y);
 return stopCache[name]=canvas.toDataURL();
}
stopAtlas.onload=()=>{document.querySelectorAll("[data-stop]").forEach(img=>img.src=stopImage(img.dataset.stop))};
function decorSize(d){return stopNames.includes(d)?55:d==="pothos"?89:72}
function accentList(){
 return (db.homeDecor||[]).map((o,i)=>typeof o==="string"?{d:o,key:"home-"+i,leftSide:!i,size:decorSize(o)}:o).filter(o=>o&&studio.includes(o.d));
}
let homeBooksOnly=[];
function homeSlots(list){
 homeBooksOnly=units(list).filter(x=>!x.d);
 return homeBooksOnly.length?placeHome(accentList()):[];
}
function placeHome(pieces){
 const raw=homeBooksOnly,gaps=Array.from({length:raw.length+1},()=>[]);
 const pending=new Map(pieces.map(x=>[x.key,x])),anchors=new Map(raw.map((x,i)=>[x.ids[0],i]));
 for(const row of db.homePositions?.[db.chosen||""]||[]){
  if(!pending.has(row.key))continue;
  const pos=row.start?0:row.end?raw.length:anchors.get(row.before)??Math.min(row.index,raw.length);
  gaps[pos].push(pending.get(row.key));pending.delete(row.key);
 }
 for(const x of [...pending.values()].sort((a,b)=>Number(stopNames.includes(b.d))-Number(stopNames.includes(a.d)))){
  const edge=x.leftSide?0:raw.length;
  let pos=edge;
  if(!stopNames.includes(x.d)&&gaps[edge].length){
   for(let i=0;i<gaps.length;i++){
    if(gaps[i].length<gaps[pos].length||gaps[i].length===gaps[pos].length&&Math.abs(i-raw.length/2)<Math.abs(pos-raw.length/2))pos=i;
   }
  }
  if(pos)gaps[pos].push(x);else gaps[pos].unshift(x);
 }
 return gaps.flatMap((g,i)=>raw[i]?[...g,raw[i]]:g);
}
function rememberHome(order){
 let i=0;
 const positions=[];
 for(const x of order){
  if(x.ids){i++;continue}
  positions.push({key:x.key,index:i,start:i===0,end:i===homeBooksOnly.length,before:homeBooksOnly[i]?.ids[0]});
 }
 db.homePositions={...db.homePositions,[db.chosen||""]:positions};
}
function homeEdit(left=true){
 const pieces=accentList();
 pop("Home decor",'<p>Choose a starting side. Move items between books for this Home view.</p><div class=row><button id=chooseLeft>Left</button><button id=chooseRight>Right</button></div><div id=placed></div><div class=studio></div><button class=wide onclick="modal.close()">Done</button>');
 function commit(){db.homeDecor=pieces;save();render();homeEdit(left)}
 for(const side of [true,false]){
  const btn=$(side?"#chooseLeft":"#chooseRight");btn.classList.toggle("primary",side===left);btn.onclick=()=>homeEdit(side);
 }
 const order=placeHome(pieces);
 const label=x=>x.d?x.d+" #"+(pieces.indexOf(x)+1):find(x.ids[0])?.title||"Book";
 for(const o of order.filter(x=>x.d)){
  const row=document.createElement("div");row.className="row";
  row.innerHTML='<img width=32 height=42 style="object-fit:contain" src="'+studioURL(o.d)+'"><span class=grow></span><button>Move</button><button>Remove</button>';
  const after=order[order.indexOf(o)+1];
  row.children[1].textContent=label(o);
  row.children[2].onclick=()=>{
   const rest=order.filter(x=>x!==o);
   pop("Move "+esc(label(o)),"<div id=positions></div><button class=wide id=cancelMove>Cancel</button>");
   $("#cancelMove").onclick=()=>homeEdit(left);
   for(let i=0;i<=rest.length;i++){
    const button=document.createElement("button");button.className="wide";
    button.textContent=rest[i]?"Before "+label(rest[i]):"At the end";
    button.onclick=()=>{rest.splice(i,0,o);rememberHome(rest);commit()};
    $("#positions").append(button);
   }
  };
  row.lastChild.onclick=()=>{pieces.splice(pieces.indexOf(o),1);rememberHome(order.filter(x=>x!==o));commit()};
  $("#placed").append(row);
  const info=document.createElement("small");info.textContent=after?"Before "+label(after):"At the end";$("#placed").append(info);
  if(stopNames.includes(o.d)){
   const flip=document.createElement("button");flip.textContent="Flip bookend";
   flip.onclick=()=>{o.leftSide=!o.leftSide;rememberHome(order);commit()};$("#placed").append(flip);
  }
 }
 for(const d of studio){
  const btn=document.createElement("button");
  btn.innerHTML='<img src="'+studioURL(d)+'">'+d+(stopNames.includes(d)?" stop":"");
  btn.onclick=()=>{pieces.push({key:"home-"+uid(),d,size:decorSize(d),leftSide:left});commit()};
  modal.querySelector(".studio").append(btn);
 }
}
function openAccent(node,key){const item=accentList().find(x=>x.key===key);if(item)inspectAccent(node,item)}
function reserveDecor(list,item){
 const next=list[list.indexOf(item)+1];
 if(!item.d&&next?.d&&!next.leftSide)return next.size+4;
 if(item.d&&item.leftSide&&next?.ids)return next.face?95:next.ids.length>1?140:width(find(next.ids[0]))+2;
 return 0;
}
function studioArt(x){
 const stop=stopNames.includes(x.d);
 return '<img class=studioItem draggable=false '+(stop?'data-stop="'+x.d+'" ':'')+'src="'+studioURL(x.d)+'">'+(x.d==="pothos"?'<span class=trails></span>':'');
}
function shelfPiece(key){return key.startsWith("home-")?accentList().find(o=>o.key===key):layout().items.find(o=>o.key===key)}
function inspectAccent(node,x){
 if(node.blockTap)return;
 if(x.d==="pothos")return tendPlant(x);
 if(stopNames.includes(x.d)){
  pop("Bookend",'<img style="display:block;height:132px;margin:auto" src="'+studioURL(x.d)+'"><label>Opening<input type=range min=0 max=28 value="'+(x.slide||0)+'"></label><label>Plate tilt<input type=range min=0 max=21 value="'+(x.angle||0)+'"></label><button class=wide>Done</button>');
  const [slide,angle]=modal.querySelectorAll("input");
  slide.oninput=angle.oninput=()=>{x.slide=+slide.value;x.angle=+angle.value;scheduleShelf()};
  modal.querySelector(".wide").onclick=()=>modal.close();modal.addEventListener("close",()=>save(),{once:true});return;
 }
 inspectStudio(node,x.d)
}
function prepareRow(row,items,size){
 let stops=false;
 for(const [i,{node,w}] of items.entries()){
  const img=node.querySelector("[data-stop]");
  if(node.querySelector(".trails"))growPlant(node);
  if(!img)continue;
  stops=true;
  const x=shelfPiece(node.dataset.key);if(!x)continue;
  const dir=x.leftSide?-1:1;
  const tilt=db.lean===false?0:Math.min(21,x.angle||0);
  const span=Math.max(0,size*.94-items.at(-1).x-items.at(-1).w);
  const travel=Math.min(span/2,x.slide||0);
  img.style.transformOrigin="bottom center";
  img.style.transform="scaleX("+dir+") skewX("+(-tilt)+"deg)";
  node.style.transform="translateX("+(x.leftSide?0:travel)+"px)";
  if(!editing){
   node.style.touchAction="pan-y";
   node.onpointerdown=e=>{
    const rect=node.getBoundingClientRect(),top=e.clientY<rect.top+rect.height*.36;
    const from=top?tilt:travel;
    node.setPointerCapture(e.pointerId);
    node.onpointermove=m=>{
     const dx=(m.clientX-e.clientX)*dir;
     if(Math.abs(dx)<3)return;
     node.blockTap=true;
     if(top)x.angle=Math.max(0,Math.min(21,from+dx*.54));
     else x.slide=Math.max(0,Math.min(28,from+dx));
     scheduleShelf();
    };
    node.onlostpointercapture=()=>{node.onpointermove=null;if(node.blockTap)save();setTimeout(()=>node.blockTap=false,240)};
   };
   for(let k=i-dir;k>=0&&k<items.length;k-=dir){
    const book=items[k];if(!book.node.querySelector(".binding:not(.flat)"))break;
    const angle=dir*Math.min(tilt,Math.atan((travel+span*.25)/Math.max(book.h,1))*57);
    book.node.style.transformOrigin=(dir>0?"right":"left")+" bottom";
    book.node.style.transform="translateX("+(dir<0?travel:0)+"px) rotate("+angle+"deg)";
   }
  }
 }
 return stops;
}
function standardSettings(){
 return '<a class=coffee href="https://buymeacoffee.com/q04ti" target=_blank rel=noopener><strong>Support the dev</strong><span>Buy me a coffee ↗</span></a><button onclick="importDocument()">Import EPUB or PDF</button><details><summary>Opening & walkthrough</summary><label><input type=checkbox '+(db.everyOpening?"checked":"")+' onchange="db.everyOpening=this.checked;save()"> Show opening on every launch</label><button onclick="modal.close();playIntro(false)">Replay opening</button><button onclick="modal.close();tourStart()">Walkthrough</button></details><button onclick="webUpdate()">App updates</button><button onclick="privacyPanel()">Privacy & storage</button>';
}
function standardTab(){
 if(tab===0){
  const pick=main.querySelector('[aria-label="Home shelf"]');
  if(pick)pick.insertAdjacentHTML("afterend",'<button onclick="homeEdit()">Edit Home decor</button>');
 }
 if(tab===4)weeklyShelf();
}
