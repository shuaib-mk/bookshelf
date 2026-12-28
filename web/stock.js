// PaperStock.kt uses java.util.Random. Split the 48-bit state to avoid precision loss.
const paperTones={Classic:["#f6f6f5","#181818"],Fine:["#fafafa","#16181b"],Linen:["#f3eddf","#1f1e1a"],Recycled:["#e7dfcf","#201e1b"]};
const webStock = (() => {
  const tiles = new Map();
  function tile(kind) {
    if(tiles.has(kind)) return tiles.get(kind);
    const base=2**24, mul=0x5deece66d, low=mul%base, high=Math.floor(mul/base);
    let a=low^68741,b=high;
    function bits(n) {
      const m=a*low+11;
      b=(a*high+b*low+Math.floor(m/base))%base;
      a=m%base;
      return Math.floor((b*base+a)/2**(48-n));
    }
    function int(n) {
      let v;
      do {v=bits(31)} while(v>=2**31-(2**31%n));
      return v%n;
    }
    const rand=()=>bits(24)/base;
    const t=document.createElement("canvas");
    t.width=t.height=512;
    const c=t.getContext("2d"), pixels=c.createImageData(512,512);
    for(let i=0;i<512*512;i++){
      let v=int(14)+int(14)-13;
      if(kind==="Fine")v=Math.trunc(v*2/3);
      if(kind==="Linen")v+=((i%8===0)?11:i%8===1?-10:0)+([7,-7,0,0][(i>>9)%4]);
      const k=i*4;
      if(v>0)pixels.data[k]=pixels.data[k+1]=pixels.data[k+2]=255;
      pixels.data[k+3]=Math.abs(v);
    }
    c.putImageData(pixels,0,0);
    c.lineCap="round";
    const count=kind==="Fine"?450:kind==="Recycled"?5600:3600;
    for(let i=0;i<count;i++){
      const x=rand()*512,y=rand()*512,angle=rand()*Math.PI,len=2+10*rand()**3;
      const dx=Math.cos(angle)*len,dy=Math.sin(angle)*len;
      c.lineWidth=.45+rand()*.85;
      c.strokeStyle=bits(1)?"black":"white";
      c.globalAlpha=(5+int(13))/255;
      if(kind==="Recycled"&&int(7)===0){
        c.lineWidth=1+rand()*1.8;
        c.globalAlpha=(22+int(32))/255;
      }
      for(const u of x<13?[x,x+512]:x>499?[x,x-512]:[x])
        for(const v of y>499?[y,y-512]:[y]){
          c.beginPath();c.moveTo(u,v);c.lineTo(u+dx,v+dy);c.stroke();
        }
    }
    tiles.set(kind,t);
    return t;
  }
  const tones=paperTones;
  return (c,opts,id,index,density)=>{
    const {night,stock,strength}=opts;
    const {width,height}=c.canvas;
    c.fillStyle=tones[stock][+night];
    c.fillRect(0,0,width,height);
    if(!strength)return;
    let seed=0;
    for(let i=0;i<id.length;i++)seed=(Math.imul(seed,31)+id.charCodeAt(i))|0;
    seed+=Math.imul(index,0x61c88647);
    const scale=Math.max(1,Math.min(2.3,density*(stock==="Fine"?.38:.56)));
    const pattern=c.createPattern(tile(stock),"repeat");
    pattern.setTransform(new DOMMatrix().scale(scale).translate(seed&511,(seed>>>9)&511));
    c.save();
    c.globalAlpha=Math.round(strength*(night?1.55:2.55))/255;
    c.fillStyle=pattern;c.fillRect(0,0,width,height);c.restore();
  };
})();
function bookParagraphs(source){
  if(!/\n[ \r]?\n/.test(source))return source;
  let text=source.replace(/^(.{47,}\p{Ll})\n(?=[\p{Ll}\d])/gmu,(match,line)=>
    /^Project Gutenberg/i.test(line)?match:line+" ");
  // Preserve source character positions even when collapsing blank lines.
  return text.replace(/\n(?:[ \t\r]*\n)+/g,(run,i)=>{
    const prose=i>0&&(/[.!?…”’"']/.test(source[i-1])||i-source.lastIndexOf("\n",i-1)>65);
    const many=run.indexOf("\n",1)<run.length-1;
    const tail=many?"\n\n":prose?"\n\u2003":"\n";
    return "\u2060".repeat(run.length-tail.length)+tail;
  });
}

// Compose FastOutSlowInEasing, cubic-bezier(.4, 0, .2, 1).
function turnEase(x){
  if(x<=0||x>=1)return x;
  let lo=0,hi=1;
  for(let i=0;i<14;i++){
    const t=(lo+hi)/2;
    if(t*(1.2+t*(-1.8+1.6*t))<x)lo=t;else hi=t;
  }
  const t=(lo+hi)/2;
  return t*t*(3-2*t);
}
