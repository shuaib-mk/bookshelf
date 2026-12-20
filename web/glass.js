let activeGlass=null,glassModel;
function makeGlass(host){
 const canvas=document.createElement("canvas");
 const gl=canvas.getContext("webgl",{alpha:true,antialias:true,preserveDrawingBuffer:true});
 if(!gl){host.dataset.flat="1";return null}
 const control=new AbortController(),listen=(node,type,fn)=>node.addEventListener(type,fn,{signal:control.signal});
 let ready=false,frame=0,last=0,opaque,count,levels,program,buffer,indices;
 const uniforms={},matrix=new Float32Array(9),g=new Float32Array([0,-1,0]);
 let pitch=-.18,yaw=.21,roll=0,flip=0,vx=0,vy=0,bottom=1,started=false,reversed=false;
 let gx=0,gy=-1,gz=0,backdrop,anchor,single;
 const pointers=new Map();
 let visible=true;
 const wake=()=>{if(ready&&visible&&!frame&&!document.hidden)frame=requestAnimationFrame(draw)};
 const observer=new IntersectionObserver(entries=>{
  visible=entries[entries.length-1].isIntersecting;
  if(visible)wake();
 });
 observer.observe(host);
 function dispose(){
  ready=false;observer.disconnect();control.abort();cancelAnimationFrame(frame);clearTimeout(single);
  backdrop?.remove();anchor?.remove();canvas.remove();host.classList.remove("live");
  if(host.classList.contains("lifted"))host.remove();
  if(indices)gl.deleteBuffer(indices);if(buffer)gl.deleteBuffer(buffer);if(program)gl.deleteProgram(program);
 }
 function shader(type,source){
  const obj=gl.createShader(type);
  gl.shaderSource(obj,source);gl.compileShader(obj);
  if(!gl.getShaderParameter(obj,gl.COMPILE_STATUS))throw Error(gl.getShaderInfoLog(obj));
  gl.attachShader(program,obj);gl.deleteShader(obj);
 }
 function init(bytes){
  if(control.signal.aborted)return;
  program=gl.createProgram();
  shader(gl.VERTEX_SHADER,GLASS_VERTEX_SOURCE);
  shader(gl.FRAGMENT_SHADER,GLASS_FRAGMENT_SOURCE);
  gl.linkProgram(program);
  if(!gl.getProgramParameter(program,gl.LINK_STATUS))throw Error(gl.getProgramInfoLog(program));
  gl.useProgram(program);
  [opaque,count]=new Int32Array(bytes,0,2);
  levels=new Float32Array(bytes,8,181*101);
  buffer=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,buffer);
  gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(bytes,8+levels.byteLength,(bytes.byteLength-count*2-8-levels.byteLength)/4),gl.STATIC_DRAW);
  indices=gl.createBuffer();gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER,indices);
  gl.bufferData(gl.ELEMENT_ARRAY_BUFFER,new Uint16Array(bytes,bytes.byteLength-count*2,count),gl.STATIC_DRAW);
  ["pos","normal","kind"].forEach((name,i)=>{
   const id=gl.getAttribLocation(program,name);
   gl.enableVertexAttribArray(id);gl.vertexAttribPointer(id,i===2?1:3,gl.FLOAT,false,28,i*12);
  });
  for(const key of ["state","model","fit","gravity"])uniforms[key]=gl.getUniformLocation(program,key);
  gl.enable(gl.DEPTH_TEST);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);
  host.append(canvas);host.classList.add("live");ready=true;wake();
 }
 glassModel??=fetch("glass.bin").then(r=>{if(!r.ok)throw Error("Missing model");return r.arrayBuffer()});
 glassModel.then(init).catch(err=>{
  if(control.signal.aborted)return;
  console.warn(err);glassModel=null;host.dataset.flat="1";dispose();activeGlass=null;readingGlass();
 });
 function level(d,f){
  if(f<=0)return 2;
  const a=Math.acos(Math.min(1,Math.max(-1,d)))*180/Math.PI,i=Math.min(179,Math.floor(a)),amount=f*86,j=Math.floor(amount);
  function row(k){const u=k*101+j;return levels[u]+(levels[u+1]-levels[u])*(amount-j)}
  return row(i)+(row(i+1)-row(i))*(a-i);
 }
 function draw(now){
  frame=0;
  if(!visible||!host.isConnected||document.hidden)return;
  const dt=Math.max(.001,Math.min(.05,(now-last)/1000));last=now;
  const change=flip*(1-Math.exp(-9*dt));pitch+=change;flip-=change;
  if(!pointers.size){pitch+=vy*dt;yaw+=vx*dt;vx*=Math.exp(-6*dt);vy*=Math.exp(-6*dt)}
  const ca=Math.cos(yaw),sa=Math.sin(yaw),cb=Math.cos(pitch),sb=Math.sin(pitch),cr=Math.cos(roll),sr=Math.sin(roll);
  matrix.set([cr*ca-sr*sb*sa,sr*ca+cr*sb*sa,-cb*sa,-sr*cb,cr*cb,sb,cr*sa+sr*sb*ca,sr*sa-cr*sb*ca,cb*ca]);
  let error=0;
  for(let i=0;i<3;i++){
   const j=i*3,d=gx*matrix[j]+gy*matrix[j+1]+gz*matrix[j+2]-g[i];
   error+=Math.abs(d);g[i]+=d*(1-Math.exp(-12*dt));
  }
  if(Math.hypot(...g)<.95&&error>1.95)g[Math.abs(g[0])<.8?0:1]+=.12;
  if(error<=.008){
   for(let i=0;i<3;i++)g[i]=gx*matrix[i*3]+gy*matrix[i*3+1]+gz*matrix[i*3+2];
  }
  const len=Math.hypot(...g);
  for(let i=0;i<3;i++)g[i]/=len;
  const t=db.timer,ms=elapsed(),f=t?.limit?Math.min(1,ms/t.limit):(ms%3600000)/3600000;
  const session=!!t&&f<1;
  if(started!==session){started=session;bottom=session?f:1;reversed=false}
  const speed=Math.max(0,(Math.abs(g[1])-.46)/.54);
  let flow=0;
  if(speed&&(!session||t.start)){
   if(g[1]>0){reversed=true;bottom=Math.max(0,bottom-dt*speed/7);if(bottom>0)flow=1}
   else{
    const goal=t?f:1;
    if(bottom<goal)bottom=Math.min(goal,bottom+dt*speed/7);
    if(!reversed&&t)bottom=goal;
    if(bottom>=goal)reversed=false;
    if(bottom<goal||t?.start&&bottom<1)flow=-1;
   }
  }
  const width=Math.min(768,Math.round(host.clientWidth*Math.min(3,devicePixelRatio)));
  if(canvas.width!==width){canvas.width=width;canvas.height=Math.round(width*1.5)}
  gl.viewport(0,0,canvas.width,canvas.height);
  gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  gl.uniformMatrix3fv(uniforms.model,false,matrix);gl.uniform3fv(uniforms.gravity,g);
  gl.uniform4f(uniforms.state,level(g[1],1-bottom),level(-g[1],bottom),now%410/410,flow);
  const scale=Math.min(1.26,1/(.72+.46*Math.abs(matrix[3])));
  gl.uniform2f(uniforms.fit,scale,scale/1.5);
  gl.drawElements(gl.TRIANGLES,opaque,gl.UNSIGNED_SHORT,0);
  gl.enable(gl.BLEND);gl.depthMask(false);gl.drawElements(gl.TRIANGLES,count-opaque,gl.UNSIGNED_SHORT,opaque*2);gl.depthMask(true);gl.disable(gl.BLEND);
  if(error>.008||Math.abs(vx)+Math.abs(vy)>.015||Math.abs(flip)>.001)wake();
  else if(flow)setTimeout(wake,21);
 }
 function lift(){
  const from=host.getBoundingClientRect();
  if(anchor){
   anchor.replaceWith(host);anchor=null;backdrop.remove();host.classList.remove("lifted");
  }else{
   anchor=document.createElement("div");anchor.className="sessionGlassSlot";
   anchor.style.cssText="height:"+from.height+"px;margin:12px auto 0";
   host.replaceWith(anchor);
   backdrop=document.createElement("div");backdrop.className="glassBackdrop";
   document.body.append(backdrop,host);host.classList.add("lifted");
   let startY;
   backdrop.onpointerdown=e=>{startY=e.clientY;backdrop.setPointerCapture(e.pointerId)};
   backdrop.onpointermove=e=>{if(startY!=null)host.style.translate="0 "+Math.max(0,e.clientY-startY)*.72+"px"};
   backdrop.onpointerup=()=>{startY=null;lift()};
  }
  host.style.translate="";
  const box=host.getBoundingClientRect();
  host.animate([{transform:"translate("+(from.left+from.width/2-box.left-box.width/2)+"px,"+(from.top+from.height/2-box.top-box.height/2)+"px) scale("+from.width/box.width+")"},{transform:"none"}],{duration:motionTime(430),easing:"cubic-bezier(.23,.85,.28,1.06)"});
  wake();
 }
 const tilt=e=>{
  if(e.beta==null||e.gamma==null)return;
  const b=e.beta*Math.PI/180,c=e.gamma*Math.PI/180,a=(screen.orientation?.angle||window.orientation||0)*Math.PI/180;
  const x=Math.sin(c)*Math.cos(b),y=-Math.sin(b);
  gx=x*Math.cos(a)+y*Math.sin(a);gy=y*Math.cos(a)-x*Math.sin(a);gz=-Math.cos(b)*Math.cos(c);wake();
 };
 listen(window,"deviceorientation",tilt);listen(window,"resize",wake);
 let asked=false,dragged=false,down;
 host.tabIndex=0;host.setAttribute("role","button");host.setAttribute("aria-label","Rotate hourglass. Tap to enlarge, double tap to flip");
 listen(window,"keydown",e=>{if(anchor&&e.key==="Escape"||document.activeElement===host&&e.key==="Enter")lift()});
 listen(host,"pointerdown",e=>{
  if(!asked&&window.DeviceOrientationEvent?.requestPermission){asked=true;DeviceOrientationEvent.requestPermission().catch(()=>{})}
  host.setPointerCapture(e.pointerId);pointers.set(e.pointerId,e);vx=vy=0;dragged=pointers.size>1;down=e;
 });
 listen(host,"pointermove",e=>{
  const prev=pointers.get(e.pointerId);if(!prev)return;
  if(!dragged&&Math.hypot(e.clientX-down.clientX,e.clientY-down.clientY)<4)return;
  dragged=true;
  if(pointers.size===2){
   const q=[...pointers.values()].find(v=>v!==prev);
   const angle=p=>Math.atan2(p.clientY-q.clientY,p.clientX-q.clientX);
   roll-=angle(e)-angle(prev);
  }else{
   const dx=(e.clientX-prev.clientX)*5/host.clientHeight,dy=(e.clientY-prev.clientY)*5/host.clientHeight;
   yaw+=dx;pitch+=dy;
   const speed=600/Math.max(8,e.timeStamp-prev.timeStamp);
   vx=Math.max(-7,Math.min(7,dx*speed));vy=Math.max(-7,Math.min(7,dy*speed));
  }
  pointers.set(e.pointerId,e);wake();
 });
 listen(host,"pointercancel",e=>pointers.delete(e.pointerId));
 listen(host,"pointerup",e=>{
  pointers.delete(e.pointerId);
  if(!dragged){
   if(single){clearTimeout(single);single=0;flip=Math.PI}
   else single=setTimeout(()=>{single=0;lift()},245)
  }
  wake();
 });
 return {host,wake,close:dispose};
}
