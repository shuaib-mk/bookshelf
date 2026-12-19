// Same wall projection and grouping as Explore.kt.
function roomPlan(books){
 const c=document.createElement("canvas");c.width=450;c.height=282;c.style.width="min(150px,45%)";
 const g=c.getContext("2d");
 const pt=(x,y,z)=>[450*(.48+.43*x-.4*y),282*(.44+.26*x+.25*y-.4*z)];
 function shape(color,points,width){
  g.beginPath();for(const p of points)g.lineTo(...p);
  if(width){g.lineWidth=width;g.strokeStyle=color;g.stroke()}else{g.fillStyle=color;g.fill()}
 }
 shape("#42413f",[pt(0,0,0),pt(1,0,0),pt(1,1,0),pt(0,1,0)]);
 for(let i=1;i<=6;i++)shape("#323232",[pt(i/7,0,0),pt(i/7,1,0)],1);
 for(let side=0;side<2;side++){
  const wall=(x,y)=>side?pt(x,0,y):pt(0,x,y);
  shape(side?"#202020":"#272727",[wall(0,0),wall(1,0),wall(1,1),wall(0,1)]);
  for(let i=0;i<4;i++)shape("#77736b",[wall(0,i/3),wall(1,i/3)],3);
  for(let i=0;i<36&&books[2*i+side];i++){
   const x=(i%12+.5)/12,y=Math.floor(i/12)/3+.03;
   shape(books[2*i+side].color,[wall(x,y),wall(x,y+.21+i%3*.02)],11.7);
  }
 }
 return c;
}
function rooms(make){
 const groups=new Map(),latest=new Map();
 for(const l of db.logs)if((latest.get(l.id)||"")<l.date)latest.set(l.id,l.date);
 for(const b of db.books){
  const year=String(b.finished||latest.get(b.id)||b.started||"").slice(0,4)||"Undated";
  const name=b.status===statuses[1]?"Reading desk":b.shelf||"Main hall";
  if(!groups.has(year))groups.set(year,new Map());
  const halls=groups.get(year);
  if(!halls.has(name))halls.set(name,[]);
  halls.get(name).push(b);
 }
 const bar=make("div","");bar.className="row";
 const hint=make("small","",bar),toggle=make("button","",bar),area=make("div","");
 let zoom=.55,base=0;
 function adjust(next,target){
  const plan=next<.44;
  if(!area.childElementCount||plan!==(zoom<.44)){
   area.replaceChildren();
   toggle.textContent=plan?"Shelves":"Floor plan";
   hint.textContent=plan?"Tap a room to enter":"Pinch to zoom. Tap a book to open.";
   for(const year of [...groups.keys()].sort().reverse()){
    const halls=groups.get(year);
    make("h2",year+" · "+[...halls.values()].reduce((n,row)=>n+row.length,0),area);
    for(const [name,row] of halls){
     const section=make("section","",area);
     if(plan){
      const button=make("button",name+" · "+row.length+" ›",section);
      button.className="row";button.style.width="100%";button.prepend(roomPlan(row));
      button.onclick=()=>adjust(.72,row);
     }else{
      make("h3",name,section);
      const rail=make("div","",section);rail.className="exhibitRail";
      for(const b of row){
       const cell=make("button","",rail);cell.innerHTML=spine(b);
       cell.setAttribute("aria-label",b.title);cell.onclick=()=>viewBook(b.id);
      }
     }
     if(target===row)requestAnimationFrame(()=>section.scrollIntoView({block:"nearest",behavior:motionTime(310)?"smooth":"auto"}));
    }
   }
   if(motionTime(260))area.animate([{opacity:.4,transform:"scale(.97)"},{opacity:1,transform:"none"}],motionTime(260));
  }
  zoom=next;area.style.setProperty("--roomScale",zoom/.55);
 }
 toggle.onclick=()=>adjust(zoom<.44?.55:.32);
 area.addEventListener("touchmove",e=>{
  if(e.touches.length!==2)return;
  e.preventDefault();const [a,b]=e.touches,d=Math.hypot(a.clientX-b.clientX,a.clientY-b.clientY);
  if(base)adjust(Math.min(1.8,Math.max(.32,zoom*d/base)));
  base=d;
 },{passive:false});
 area.ontouchend=area.ontouchcancel=()=>base=0;
 adjust(zoom);
}
function rewindControls(make,range,scene){
 let timer,x,start;
 const play=make("button","Play rewind");
 function stop(){clearInterval(timer);timer=null;play.textContent="Play rewind"}
 function seek(n){range.value=n;range.oninput()}
 play.onclick=()=>{
  if(timer)return stop();
  if(!+range.value)seek(range.max);
  play.textContent="Pause";
  timer=setInterval(()=>{
   if(!range.isConnected||!modal.open)return stop();
   seek(+range.value-1);if(!+range.value)stop();
  },850);
 };
 range.addEventListener("input",stop);
 make("button","Latest").onclick=()=>{stop();seek(range.max)};
 scene.addEventListener("touchmove",e=>{
  if(e.touches.length!==2)return;
  e.preventDefault();stop();
  const cx=(e.touches[0].clientX+e.touches[1].clientX)/2;
  if(x==null){start=+range.value;x=cx}
  seek(Math.round(start+(cx-x)*range.max/scene.clientWidth));
 },{passive:false});
 scene.ontouchend=scene.ontouchcancel=()=>x=null;
}
function museumPose(rail){
 let frame;
 function draw(){
  frame=0;
  const center=rail.scrollLeft+rail.clientWidth/2;
  for(const stage of rail.querySelectorAll(".stage")){
   const f=(center-stage.offsetLeft-stage.offsetWidth/2)/Math.max(1,stage.offsetWidth);
   if(Math.abs(f)>1.6)continue;
   if(!stage.firstChild)stage.innerHTML=modelMarkup(find(stage.dataset.book));
   projectFaces(stage.firstChild,26+63*f,-5,.79-.13*Math.abs(f));
   stage.style.background="radial-gradient(circle at "+(41+23*f)+"% 46%,#514738,transparent 65%)";
  }
 }
 function schedule(){if(!frame)frame=requestAnimationFrame(draw)}
 rail.onscroll=schedule;schedule();
}
