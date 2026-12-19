function relief(key,x,y){
 const dome=(cx,cy,rx,ry)=>Math.max(0,1-((x-cx)/rx)**2-((y-cy)/ry)**2)**.68;
 const cylinder=(cx,r)=>dome(cx,.5,r,8);
 switch(key){
 case "camera":return .085+.24*dome(.54,.63,.285,.42)+.035*cylinder(.5,.53);
 case "lamp":return Math.max(.29*dome(.5,.15,.54,.2),.07*cylinder(.5,.09),.29*dome(.5,.94,.35,.115));
 case "candle":return .4*cylinder(.5,.51)*Math.min(1,y*14);
 case "mug":return Math.max(.36*cylinder(.37,.381),.065*dome(.86,.43,.16,.32));
 case "vase":return Math.max(.26*cylinder(.5,.29),.46*dome(.5,.59,.51,.48));
 case "fern":case "jade":case "bonsai":case "echeveria":{
  const base=key==="bonsai"?.23:key==="fern"?.25:.36,canopy=key==="bonsai"?.25:.32;
  return Math.max(.24*dome(.5,canopy,.55,canopy+.07),base*cylinder(.5,base)*Math.max(0,Math.min(1,(y-.45)*6)));
 }
 case "microscope":return Math.max(.24*dome(.51,.91,.5,.1),.13*cylinder(.38,.15));
 case "bust":return Math.max(.38*dome(.5,.32,.5,.36),.22*cylinder(.5,.37));
 default:return .08+.26*dome(.5,.51,.5,.6);
 }
}
let activeRelief;
async function objectRenderer(item,key){
 if(key==="clock"||key==="hourglass"||!motionTime(310))return;
 const photo=item.firstChild;
 await photo.decode();
 if(!item.isConnected)return;
 const canvas=document.createElement("canvas");
 canvas.className="depthView";
 canvas.width=768;canvas.height=Math.round(768*photo.naturalHeight/photo.naturalWidth);
 const ratio=canvas.width/canvas.height;
 if(key==="globe"){
  const atlas=document.createElement("canvas");atlas.width=1024;atlas.height=512;
  const map=atlas.getContext("2d");
  map.fillStyle="#dfc592";map.fillRect(0,0,1024,512);map.fillStyle="#86633f";
  const land=await (await fetch("decor/land.geojson")).json();
  if(!item.isConnected)return;
  for(const f of land.features){
   map.beginPath();
   for(const [lon,lat] of f.geometry.coordinates[0])map.lineTo((lon+180)*1024/360,(90-lat)*512/180);
   map.closePath();map.fill();
  }
  map.strokeStyle="#70442455";map.beginPath();
  for(let i=0;i<=24;i++){let x=i*1024/24;map.moveTo(x,0);map.lineTo(x,512);map.moveTo(0,x);map.lineTo(1024,x)}
  map.stroke();
  const c=canvas.getContext("2d"),r=canvas.width*.446;
  let lon=-85,spin;
  function draw(){
   c.clearRect(0,0,canvas.width,canvas.height);c.drawImage(photo,0,0,canvas.width,canvas.height);
   c.save();c.translate(canvas.width*.46,canvas.height*.362);c.rotate(.4014);
   c.beginPath();c.arc(0,0,r,0,Math.PI*2);c.clip();
   const left=((lon%1024)+1024)%1024;
   for(let i=0;i<180;i++){
    const v=(i+.5)/180,y=-r*Math.cos(v*Math.PI),dx=r*Math.sin(v*Math.PI);
    const height=Math.PI*dx/180+1.2;
    for(const x of [left-1024,left])c.drawImage(atlas,0,i*512/180,1024,512/180,-dx+x*dx/256,y-height/2,4*dx,height);
   }
   const g=c.createRadialGradient(-.28*r,-.32*r,0,-.28*r,-.32*r,1.37*r);
   g.addColorStop(0,"#ffffff55");g.addColorStop(.5,"#fff0");g.addColorStop(1,"#0e080299");
   c.fillStyle=g;c.fillRect(-r,-r,2*r,2*r);c.restore();
  }
  item.append(canvas);photo.style.opacity=0;draw();
  let prev=0,speed=0,time=0;
  activeRelief={move(x){cancelAnimationFrame(spin);const now=performance.now(),delta=(x-prev)*360/item.clientWidth;
   speed=Math.max(-2400,Math.min(2400,delta*1000/Math.max(10,now-time)));time=now;prev=x;lon+=delta;draw()},
   end(){prev=0;function frame(now){if(!canvas.isConnected)return;const dt=Math.min(.05,(now-time)/1000);time=now;lon+=speed*dt;speed*=Math.exp(-5*dt);draw();if(Math.abs(speed)>2)spin=requestAnimationFrame(frame)}spin=requestAnimationFrame(frame)},
   dispose(){cancelAnimationFrame(spin)}};
  return;
 }
 const gl=canvas.getContext("webgl",{alpha:true,premultipliedAlpha:false,antialias:true});
 if(!gl)return;
 const program=gl.createProgram();
 function shader(type,source){
  const s=gl.createShader(type);gl.shaderSource(s,source);gl.compileShader(s);
  if(!gl.getShaderParameter(s,gl.COMPILE_STATUS))throw Error(gl.getShaderInfoLog(s));
  gl.attachShader(program,s);gl.deleteShader(s);
 }
 shader(gl.VERTEX_SHADER,`attribute vec3 point;attribute vec2 normal;uniform vec4 pose;uniform vec2 light;
 varying vec2 uv;varying float brightness;
 void main(){
 uv=point.xy;
 float turn=sin(pose.x),tilt=sin(pose.y);
 float x=.5+cos(pose.x)*(uv.x-.5)+turn*point.z;
 float y=1.+(uv.y-1.)*cos(pose.y)+tilt*pose.z*point.z*min(1.,(1.-uv.y)*6.);
 float shine=clamp(1.-abs(uv.x-.35-.33*light.x+.32*turn+.12*uv.y)/.21,0.,1.);
 brightness=clamp(.92+pose.w*shine*shine+dot(clamp(normal,-1.,1.),vec2(.20*light.x-.21*turn-.045,.12*light.y-.1*tilt-.055)),.47,1.);
 gl_Position=vec4((2.*x-1.)/1.4,(1.-2.*y)/1.4,0.,1.);}`);
 shader(gl.FRAGMENT_SHADER,`precision mediump float; varying vec2 uv;varying float brightness;uniform sampler2D art;
 void main(){vec4 p=texture2D(art,uv);gl_FragColor=vec4(p.rgb*brightness,p.a);}`);
 gl.linkProgram(program);if(!gl.getProgramParameter(program,gl.LINK_STATUS))throw Error("Mesh unavailable");
 gl.useProgram(program);
 const data=[],indices=[],N=28;
 for(let j=0;j<=N;j++)for(let i=0;i<=N;i++){
  const x=i/N,y=j/N,k=j*(N+1)+i,d=(dx,dy)=>relief(key,x+dx/N,y+dy/N);
  data.push(x,y,d(0,0),(d(-1,0)-d(1,0))*14,(d(0,-1)-d(0,1))*14);
  if(i<N&&j<N)indices.push(k,k+1,k+N+1,k+1,k+N+2,k+N+1);
 }
 gl.bindBuffer(gl.ARRAY_BUFFER,gl.createBuffer());gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(data),gl.STATIC_DRAW);
 for(const [name,n,offset] of [["point",3,0],["normal",2,12]]){
  const loc=gl.getAttribLocation(program,name);gl.enableVertexAttribArray(loc);gl.vertexAttribPointer(loc,n,gl.FLOAT,false,20,offset);
 }
 gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER,gl.createBuffer());gl.bufferData(gl.ELEMENT_ARRAY_BUFFER,new Uint16Array(indices),gl.STATIC_DRAW);
 gl.bindTexture(gl.TEXTURE_2D,gl.createTexture());
 for(const t of [gl.TEXTURE_WRAP_S,gl.TEXTURE_WRAP_T])gl.texParameteri(gl.TEXTURE_2D,t,gl.CLAMP_TO_EDGE);
 gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MIN_FILTER,gl.LINEAR);
 gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,photo);
 const pose=gl.getUniformLocation(program,"pose"),light=gl.getUniformLocation(program,"light");
 const gloss=["lamp","camera","vase","cat","candle","mug"].includes(key)?.2:.065;
 let x=0,y=0,frame=0,lx=0,ly=0;
 function draw(){
  frame=0;
  gl.uniform4f(pose,x+lx*.085,y+ly*.035,ratio,gloss);gl.uniform2f(light,lx,ly);
  gl.clear(gl.COLOR_BUFFER_BIT);gl.drawElements(gl.TRIANGLES,indices.length,gl.UNSIGNED_SHORT,0);
 }
 function queue(){if(!frame)frame=requestAnimationFrame(draw)}
 canvas.classList.add("reliefView");item.append(canvas);draw();photo.style.opacity=0;
 canvas.onwebglcontextlost=()=>{photo.style.opacity=1;canvas.remove()};
 activeRelief={move(dx,dy){x=Math.max(-.43,Math.min(.43,dx*1.1/item.clientWidth));y=Math.max(-.22,Math.min(.22,dy*.6/item.clientHeight));queue()},
 light(a,b){lx=a;ly=b;queue()},end(){x=y=0;queue()},
 dispose(){cancelAnimationFrame(frame);gl.getExtension("WEBGL_lose_context")?.loseContext()}};
}
