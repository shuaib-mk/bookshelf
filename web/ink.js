// Keep coordinates tied to character positions, independent of viewport scale.
function inkGeometry(n){
 const scale=W/leaf.clientWidth,first=n*rows,end=Math.min(first+rows,lines.length);
 const baseline=i=>size+40*scale+(i-first)*step;
 ctx.font=face;
 function left(i,k){return inset+ctx.measureText(lines[i].slice(0,k)).width}
 function encode(e){
  const x=e.offsetX*scale,y=e.offsetY*scale;
  const i=Math.min(end-1,Math.max(first,first+Math.floor((y-40*scale)/step)));
  let a=0,z=lines[i].length;
  while(a<z){const k=Math.ceil((a+z)/2);if(left(i,k)>x)z=k-1;else a=k}
  return [offsets[i]+a,Math.round((x-left(i,a))/scale*10)/10,Math.round((y-baseline(i))/scale*10)/10];
 }
 function decode([at,dx,dy]){
  if(at<offsets[first]||at>=(offsets[end]??Infinity))return null;
  let i=first;while(i+1<end&&offsets[i+1]<=at)i++;
  return [left(i,at-offsets[i])+dx*scale,baseline(i)+dy*scale];
 }
 return {scale,encode,decode};
}
function drawMarks(c,n,marks=b.marks){
 if(!marks?.length)return;
 const {scale,decode}=inkGeometry(n);
 c.save();c.lineCap="round";c.lineJoin="round";
 for(const mark of marks){
  const points=mark.points.map(decode).filter(Boolean);
  if(!points.length)continue;
  const [x,y]=points[0];
  if(mark.kind==="Sticky"){
   c.save();c.scale(scale,scale);c.translate(Math.min(W/scale-92,Math.max(x/scale,0)),Math.min(H/scale-52,Math.max(0,y/scale)));
   c.fillStyle="#0003";c.fillRect(2,3,90,50);c.fillStyle="#ffeb9c";c.fillRect(0,0,90,50);
   c.fillStyle="#352c1b";c.font="11px system-ui";
   (mark.text.match(/.{1,12}/gu)||[]).slice(0,3).forEach((line,i)=>c.fillText(line,4,14+i*13,82));
   c.restore();continue;
  }
  c.strokeStyle=mark.kind==="Highlight"?"#ffbc0066":mark.kind==="Thread"?"#b94c42":opts.night?"#b1cff5":"#25466c";
  c.lineWidth=scale*(mark.kind==="Highlight"?17:2);
  c.beginPath();c.moveTo(x,y);
  if(mark.kind==="Thread")c.quadraticCurveTo((x+points.at(-1)[0])/2,y+20*scale,...points.at(-1));
  else for(const p of points)c.lineTo(...p);
  c.stroke();
 }
 c.restore();
}
function stationery(){
 tools(false);
 const toolbar=document.createElement("div");
 toolbar.className="stationery";
 modal.append(toolbar);
 let mode="Highlight",stroke,undo=[],frame=0;
 const pen=inkGeometry(index);
 const names=["Highlight","Pen","Sticky","Thread","Erase","Undo","Done"];
 function paint(){
  frame=0;ctx.drawImage(current,0,0);
  if(stroke&&mode!=="Erase"&&mode!=="Sticky")drawMarks(ctx,index,[stroke]);
 }
 function commit(marks){
  undo.push(b.marks||[]);if(undo.length>15)undo.shift();
  b.marks=marks;save(true);refresh();
 }
 function input(e){
  e.preventDefault();e.stopImmediatePropagation();
  if(e.type==="pointercancel"){stroke=null;paint();return}
  if(e.type==="pointerdown"){
   leaf.setPointerCapture(e.pointerId);
   stroke={kind:mode,points:[pen.encode(e)]};
  }
  if(!stroke)return;
  if(e.type==="pointermove"){
   if(stroke.points.length<1500)stroke.points.push(pen.encode(e));
   if(!frame)frame=requestAnimationFrame(paint);return;
  }
  if(e.type!=="pointerup")return;
  const item=stroke;stroke=null;item.at=item.points[0][0];
  if(mode==="Highlight"||mode==="Thread"){
   const positions=item.points.map(p=>p[0]);
   item.text=b.paperText.slice(Math.min(...positions),Math.max(...positions)+1).trim();
  }
  if(mode==="Sticky"){
   const prompt=document.createElement("dialog");
   prompt.innerHTML='<form method=dialog><label>Sticky note<textarea maxlength=36 required></textarea></label><button value=place>Place</button><button value=cancel formnovalidate>Cancel</button></form>';
   document.body.append(prompt);prompt.showModal();
   prompt.onclose=()=>{if(prompt.returnValue==="place"){item.text=prompt.querySelector("textarea").value.trim().replace(/\s+/g," ");if(item.text)commit([...(b.marks||[]),item])}prompt.remove()};
  }else if(mode==="Erase"){
   const path=item.points.map(pen.decode).filter(Boolean);
   commit((b.marks||[]).filter(mark=>!mark.points.some(p=>{
    const a=pen.decode(p);
    return a&&path.some(q=>Math.hypot(q[0]-a[0],q[1]-a[1])<pen.scale*(mark.kind==="Sticky"?45:14));
   })));
  }else commit([...(b.marks||[]),item]);
 }
 const events=["pointerdown","pointermove","pointerup","pointercancel"];
 function intercept(e){if(e.target===leaf)input(e)}
 for(const t of events)modal.addEventListener(t,intercept,true);
 function finish(){
  for(const t of events)modal.removeEventListener(t,intercept,true);
  cancelAnimationFrame(frame);toolbar.remove();modal.removeEventListener("close",finish);
 }
 modal.addEventListener("close",finish);
 for(const name of names){
  const button=document.createElement("button");button.textContent=name;
  button.setAttribute("aria-pressed",String(mode===name));
  button.onclick=()=>{
   if(name==="Done")return finish();
   if(name==="Undo"){if(undo.length){b.marks=undo.pop();save(true);refresh()}return}
   mode=name;for(const btn of toolbar.children)btn.setAttribute("aria-pressed",String(btn===button));
  };
  toolbar.append(button);
 }
}
const markButton=document.createElement("button");
markButton.textContent="Mark";markButton.onclick=stationery;
$(".paperNav").prepend(markButton);
const fold=document.createElement("button");fold.textContent="Fold corner";
fold.onclick=()=>{
 const at=offsets[index*rows],end=offsets[(index+1)*rows]??Infinity;
 const other=(b.folds||[]).filter(x=>x<at||x>=end);
 b.folds=other.length===(b.folds||[]).length?[...other,at]:other;
 save(true);refresh();tools(false);
};
settings.prepend(fold);
const resetText=document.createElement("button");
resetText.textContent="Default";resetText.onclick=()=>{
 Object.assign(opts,{point:17,leading:11.5,inset:20});
 for(const key of ["point","leading","inset"])$("#"+key).value=opts[key];
 paginate();save(true);
};
settings.prepend(resetText);
