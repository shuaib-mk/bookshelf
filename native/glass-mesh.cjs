// Shared GLES 2 / WebGL model. Y is the spindle, one unit is half the height.
const fs=require('node:fs'),dest=__dirname+'/src/main/assets/';
const data=[];
function lathe(profile,kind,x=0,z=0,n=48){
 for(let i=1;i<profile.length;i++){
  const [a,r]=profile[i-1],[b,s]=profile[i],len=Math.hypot(b-a,r-s);
  function point(y,rad,k){
   const t=k*2*Math.PI/n,c=Math.cos(t),d=Math.sin(t);
   data.push(x+rad*c,y,z+rad*d,c*(b-a)/len,(r-s)/len,d*(b-a)/len,kind);
  }
  for(let k=0;k<n;k++){
   point(a,r,k);point(b,s,k);point(b,s,k+1);
   point(a,r,k);point(b,s,k+1);point(a,r,k+1);
  }
 }
}
function pair(profile,kind,x,z,n){
 lathe(profile,kind,x,z,n);
 lathe(profile.map(([y,r])=>[-y,r]).reverse(),kind,x,z,n);
}
pair([[.85,0],[.85,.49],[.86,.525],[.88,.54],[.9,.54],[.905,.516],[.935,.516],[.944,.55],[.96,.55],[.982,.53],[.99,.5],[.99,.44],[.982,.43],[.982,.3],[.992,.29],[.992,.28],[.982,.27],[.982,0]],0);
pair([[.897,.524],[.94,.524]],1);
pair([[.806,0],[.806,.26],[.825,.3],[.85,.315]],0);
for(let k=0;k<3;k++){
 const x=.458*Math.cos(k*Math.PI*2/3+.45),z=.458*Math.sin(k*Math.PI*2/3+.45);
 pair([[0,.043],[.04,.042],[.07,.031],[.09,.034],[.105,.024],[.70,.024],[.71,.036],[.73,.036],[.75,.028],[.77,.04],[.817,.041],[.827,.057],[.85,.057]],0,x,z,16);
}
function radius(y){return .014+.34*Math.sin(y*2.72)}
const profile=Array.from({length:41},(_,k)=>[k*.81/40,radius(k*.81/40)]);
pair(profile,2);
for(const side of [-1,1]){
 for(const [x,y] of [[-1,-1],[-1,1],[1,1],[-1,-1],[1,1],[1,-1]])data.push(x,y,side,0,0,0,3);
}
for(let j=0;j<46;j++)for(const [x,y] of [[-1,-1],[-1,1],[1,1],[-1,-1],[1,1],[1,-1]])data.push(x,y,j,0,0,0,4);
const opaque=data.length/7;
pair(profile.map(([y,r])=>[y,r+.009]),5);
// Reuse vertices around each ring; the glass and metal still draw in two passes.
const pool=new Map(),points=[],indices=[];
for(let i=0;i<data.length;i+=7){
 const vertex=data.slice(i,i+7).map(Math.fround);
 const key=vertex.join(",");
 if(!pool.has(key)){pool.set(key,points.length/7);points.push(...vertex)}
 indices.push(pool.get(key));
}
if(points.length/7>65535)throw Error("Mesh exceeds 16-bit index range");
const model=Buffer.from(new Float32Array(points).buffer);
// Quantiles of occupied volume for every degree of tilt, integrated in horizontal disks.
const levels=[];
for(let i=0;i<=180;i++){
 const c=Math.cos(i*Math.PI/180),s=Math.sin(i*Math.PI/180);
 const heights=[];
 for(let j=0;j<100;j++){
  const y=.81*(j+.5)/100,r=radius(y);
  for(let k=0;k<Math.round(780*r*r);k++)heights.push(c*y+s*r*Math.sqrt((k+.5)/Math.round(780*r*r))*Math.cos(k*2.399963+j));
 }
 heights.sort((a,b)=>b-a);
 for(let j=0;j<=100;j++)levels.push(heights[Math.round((heights.length-1)*j/100)]);
}
const header=Buffer.alloc(8);header.writeInt32LE(opaque);header.writeInt32LE(data.length/7,4);
fs.writeFileSync(dest+'glass.bin',Buffer.concat([header,Buffer.from(new Float32Array(levels).buffer),model,Buffer.from(new Uint16Array(indices).buffer)]));
