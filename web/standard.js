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
 if(editing)return homeDraft;
 homeBooksOnly=units(list).filter(x=>!x.d);
 const order=db.homeBookOrder?.[db.chosen||""];
 if(Array.isArray(order)){
  const rank=new Map(order.map((key,i)=>[key,i]));
  homeBooksOnly.sort((a,b)=>(rank.get(a.key)??Infinity)-(rank.get(b.key)??Infinity));
 }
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
let homeDraft=[];
function homeEdit(){
 homeDraft=placeHome(accentList()).map(x=>({...x}));
 editing=true;selected=[];paintHome();scrollTo(0,0);
}
function paintHome(){
 const picked=homeDraft.find(x=>selected.includes(x.key));
 main.innerHTML='<div class=row><h1>Home shelf</h1><button onclick="go(0)">Done</button></div><p>Drag to rearrange. Tap a book to add decor beside it.</p>'+shelf([])+
 '<aside id=homeTools><button onclick="homeTray()">Decor</button>'+
 (picked?.d?'<button onclick="changeAccent(0)">Size</button>'+(stopNames.includes(picked.d)?'<button onclick="changeAccent(1)">Flip</button>':'')+'<button onclick="changeAccent(2)">Remove</button>':'')+'</aside>';
 scheduleShelf();
}
function persistHome(moved){
 db.homeDecor=homeDraft.filter(x=>x.d);
 homeBooksOnly=homeDraft.filter(x=>x.ids);
 if(moved)db.homeBookOrder={...db.homeBookOrder,[db.chosen||""]:homeBooksOnly.map(x=>x.key)};
 rememberHome(homeDraft);save();paintHome();
}
function changeAccent(mode){
 const x=homeDraft.find(x=>selected.includes(x.key));if(!x?.d)return;
 if(mode===0)x.size=x.size>=124?44:Math.min(124,x.size+20);
 if(mode===1)x.leftSide=!x.leftSide;
 if(mode===2){homeDraft.splice(homeDraft.indexOf(x),1);selected=[]}
 persistHome(false);
}
function homeTray(){
 pop("Studio",'<div class=studio></div>');
 for(const d of studio){
  const btn=document.createElement("button");
  btn.innerHTML='<img src="'+studioURL(d)+'">'+d+(stopNames.includes(d)?" stop":"");
  btn.onclick=()=>{
   const x={key:"home-"+uid(),d,size:decorSize(d),leftSide:false};
   const i=homeDraft.findIndex(item=>selected.includes(item.key));
   homeDraft.splice(i<0?homeDraft.findIndex(item=>item.ids)+1:i+1,0,x);
   selected=[x.key];modal.close();persistHome(false);
   main.querySelector(".selected")?.scrollIntoView({block:"nearest"});
  };
  modal.querySelector(".studio").append(btn);
 }
}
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
