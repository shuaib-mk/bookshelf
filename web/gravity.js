function gravityMap(){
 if(!db.books.length)return pop("Reading gravity","<p>Add books to see connections.</p>");
 pop("Reading gravity",'<small>Drag or flick a cover. Select two books to compare.</small><button id=scatterBooks>Scatter</button><select id=focusBook></select><div id=orbit><canvas></canvas></div><div id=compareBooks></div>');
 const orbit=$("#orbit"),ink=orbit.firstChild,select=$("#focusBook"),panel=$("#compareBooks");
 const c=ink.getContext("2d");
 let focus=book(),second,points=[],edges=[],grab,frame,remaining;
 const words=new Map();
 for(const b of db.books){
  select.add(new Option(b.title,b.id));
  const text=[b.title,b.tags,db.notes.filter(n=>n.id===b.id).map(n=>n.text).join(" ").slice(0,3000)].join(" ");
  words.set(b,new Set(text.toLowerCase().match(/[\p{L}\p{N}]{4,}/gu)||[]));
 }
 const pair=(a,b)=>[a.id,b.id].sort().join("|");
 const opposed=new Set(db.opposed||[]);
 const common=(a,b)=>[...words.get(a)].filter(x=>words.get(b).has(x));
 function score(a,b){
  if(opposed.has(pair(a,b)))return -1;
  return Number(!!a.author&&a.author===b.author)+Math.min(6,common(a,b).length)*.28;
 }
 function details(){
  panel.replaceChildren();
  const line=document.createElement("p");
  line.textContent=second?focus.title+" × "+second.title:focus.title;
  panel.append(line);
  const action=(label,fn)=>{const el=document.createElement("button");el.textContent=label;el.onclick=fn;panel.append(el)};
  action("Open",()=>viewBook(focus.id));
  if(!second)return;
  const key=pair(focus,second);
  action("Focus second",()=>{focus=second;reset()});
  action(opposed.has(key)?"Clear opposition":"Opposing ideas",()=>{
   if(opposed.has(key))opposed.delete(key);else opposed.add(key);
   db.opposed=[...opposed];save();connect();details();wake();
  });
  const summary=document.createElement("p");
  summary.textContent=[focus.author&&focus.author===second.author?focus.author:"",...common(focus,second).slice(0,10)].filter(Boolean).join(" · ")||"No shared terms yet";
  panel.append(summary);
 }
 function connect(){
  edges=[];
  points.forEach((a,i)=>points.slice(0,i).forEach(b=>edges.push({a,b,p:score(a.book,b.book)})));
 }
 function reset(){
  select.value=focus.id;second=null;orbit.replaceChildren(ink);
  ink.width=orbit.clientWidth*2;ink.height=orbit.clientHeight*2;c.scale(2,2);
  const ranked=db.books.filter(b=>b!==focus).map(b=>[b,score(focus,b)]).sort((a,b)=>b[1]-a[1]);
  points=[focus,...ranked.slice(0,49).map(x=>x[0])].map((book,i)=>{
   const node=document.createElement("button");node.title=book.title;node.setAttribute("aria-label",book.title);
   node.style.backgroundColor=book.color;
   if(book.image){const img=new Image();img.src=book.image;img.draggable=false;node.append(img)}
   else node.textContent=book.title;
   orbit.append(node);
   const radius=Math.min(ink.width,ink.height)*.19*Math.sqrt(i/Math.max(1,ranked.slice(0,49).length));
   const p={book,node,x:ink.width/4+Math.cos(i*2.4)*radius,y:ink.height/4+Math.sin(i*2.4)*radius,vx:0,vy:0};
   node.onpointerdown=e=>{node.setPointerCapture(e.pointerId);grab=p;p.x0=e.clientX;p.y0=e.clientY;p.moved=false};
   node.onpointermove=e=>{
    if(grab!==p)return;
    const r=orbit.getBoundingClientRect();
    p.vx=(e.clientX-r.left-p.x)*.55;p.vy=(e.clientY-r.top-p.y)*.55;
    p.x=e.clientX-r.left;p.y=e.clientY-r.top;
    p.moved||=Math.hypot(e.clientX-p.x0,e.clientY-p.y0)>5;wake();
   };
   node.onpointerup=node.onpointercancel=()=>{grab=null;wake()};
   node.onclick=()=>{if(!p.moved){second=book===focus?null:book;details();wake()}};
   return p;
  });
  details();connect();wake();
 }
 function wake(){remaining=140;if(!frame)frame=requestAnimationFrame(step)}
 function step(){
  frame=0;if(!orbit.isConnected||!modal.open||document.hidden)return;
  const w=ink.width/2,h=ink.height/2;
  c.clearRect(0,0,w,h);
  for(const {a,b,p} of edges){
   const dx=b.x-a.x,dy=b.y-a.y,d=Math.max(.01,Math.hypot(dx,dy));
   const force=(Math.min(0,d-45)*.063+(p<0?Math.min(0,d-180)*.012:p*(d-70)*.002))/d;
   a.vx+=dx*force;a.vy+=dy*force;b.vx-=dx*force;b.vy-=dy*force;
   if(p){c.strokeStyle=p<0?"#b36860":"#ffffff38";c.beginPath();c.moveTo(a.x,a.y);c.lineTo(b.x,b.y);c.stroke()}
  }
  for(const p of points){
   if(p!==grab){
    const spring=p.book===focus?.035:.0018;
    p.vx=(p.vx+(w/2-p.x)*spring)*.86;p.vy=(p.vy+(h/2-p.y)*spring)*.86;
    p.x+=p.vx;p.y+=p.vy;
   }
   p.x=Math.max(16,Math.min(w-16,p.x));p.y=Math.max(24,Math.min(h-24,p.y));
   p.node.style.transform="translate("+(p.x-12)+"px,"+(p.y-18)+"px)";
   p.node.classList.toggle("focused",p.book===focus||p.book===second);
  }
  if(--remaining>0)frame=requestAnimationFrame(step);
 }
 $("#scatterBooks").onclick=()=>{
  const w=ink.width/2,h=ink.height/2;
  points.forEach((p,i)=>{
   const a=2*Math.PI*i/points.length,x=Math.cos(a),y=Math.sin(a);
   p.x=w*(.5+x*.19);p.y=h*(.5+y*.19);
   p.vx=w*x*.034;p.vy=h*y*.034;
  });
  wake();
 };
 const resize=new ResizeObserver(()=>{
  if(!orbit.isConnected||!modal.open){resize.disconnect();return}
  const w=orbit.clientWidth,h=orbit.clientHeight;
  if(!w||!h||w*2===ink.width&&h*2===ink.height)return;
  for(const p of points){p.x*=2*w/ink.width;p.y*=2*h/ink.height}
  ink.width=w*2;ink.height=h*2;c.scale(2,2);wake();
 });
 resize.observe(orbit);
 modal.addEventListener("close",()=>resize.disconnect(),{once:true});
 select.onchange=()=>{focus=find(select.value);reset()};reset();
}
