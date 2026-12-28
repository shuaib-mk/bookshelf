// Match the nine native Jacket layouts in a 720-unit spine coordinate system.
let spinePrints=new WeakMap();
document.fonts?.addEventListener("loadingdone",()=>{spinePrints=new WeakMap()});
function printedSpine(b,width,height){
 const fields=[b.id,b.title,b.author,b.color,b.image,b.bands,material(b)[0],spineUnits(b)];
 const cached=spinePrints.get(b);
 if(cached&&fields.every((value,i)=>value===cached.fields[i]))return cached.svg;
 const svg=renderPrintedSpine(b);
 spinePrints.set(b,{fields,svg});
 return svg;
}
function renderPrintedSpine(b){
 const seed=editionSeed(b),style=b.jacketStyle??(material(b)[0]==="Leather"?0:Math.floor(seed/11)%9);
 const w=spineUnits(b);
 const title=b.title,author=(b.author||"").split(",")[0].trim().split(/\s+/).pop();
 const ink=/^#[\da-f]{6}$/i.test(b.color)?b.color:"#354d68";
 const luminance=ink.slice(1).match(/../g).map(c=>parseInt(c,16)/255).reduce((sum,x,i)=>sum+[.2126,.7152,.0722][i]*(x<=.04045?x/12.92:((x+.055)/1.055)**2.4),0);
 const paper="rgb("+(235-seed%16)+","+(230-seed%13)+","+(212-seed%18)+")",dark="#1b1d1f";
 const accent=luminance>.42?dark:paper;
 const sans="bold 100px Arial",serif='100px "Anthropic Serif",Georgia,serif',italic="italic 100px Georgia";
 const face=style%2? sans:serif;
 const parts=[];
 function block(a,z,color){parts.push('<rect y="'+a+'" width="100%" height="'+(z-a)+'" fill="'+color+'"/>')}
 function line(text,a,z,font,color,size,up=false){
  if(!text)return;
  const m=printedSpine.measure??=document.createElement("canvas").getContext("2d");
  m.font=font;
  const px=Math.min(size,100*(z-a)/Math.max(1,m.measureText(text).width));
  parts.push('<text transform="translate('+w/2+' '+(a+z)/2+') rotate('+(up?-90:90)+')" text-anchor="middle" dominant-baseline="central" fill="'+color+'" style="font:'+esc(font.replace("100px",px+"px"))+'">'+esc(text)+'</text>');
 }
 function art(a,z){
  if(!/^(books\/\d+\.jpg$|data:image\/|https:\/\/)/i.test(b.image||""))return block(a,z,ink);
  parts.push('<image x="0" y="'+a+'" width="'+w+'" height="'+(z-a)+'" preserveAspectRatio="xMidYMid slice" href="'+esc(b.image)+'"/>');
 }
 block(0,720,ink);
 switch(style){
  case 1:case 6:
   block(0,720,paper);line(author.toUpperCase(),24,153,sans,"#9d2c1d",w*.36);
   line(title,172,style===1?560:628,face,dark,w*.68);
   if(style===1)art(582,720);else block(657,720,ink);break;
  case 2:case 7:
   block(0,720,"#0005");art(0,style===2?176:112);
   line(style===7?title.toUpperCase():title,style===2?193:134,551,face,"white",w*.69);
   line(author,573,696,italic,paper,w*.45);break;
  case 3:
   block(0,720,"#0003");block(100,580,paper);line(title,122,558,serif,dark,w*.56,true);
   line(author.toUpperCase(),591,702,sans,accent,w*.32,true);break;
  case 4:
   art(0,720);block(0,720,"#0008");line(title,68,538,"bold "+serif,"white",w*.72);
   line(author,553,685,sans,"white",w*.38);break;
  case 5:
   line(title.toUpperCase(),45,520,sans,accent,w*.74,true);line(author,551,697,serif,accent,w*.37,true);break;
  case 8:
   block(0,720,dark);line(author.toUpperCase(),22,171,sans,paper,w*.39);
   line(title,193,575,italic,"white",w*.68);art(590,698);break;
  default:
   const gold="#f0d699";
   parts.push('<rect x="5" y="12" width="'+(w-10)+'" height="696" rx="6" fill="none" stroke="#d6ae72" stroke-width="2"/>');
   for(const y of [25,110,579,693])block(y,y+2,gold);
   const rays=6+2*(seed%4);
   for(let i=0;i<rays;i++)parts.push('<path transform="translate('+w/2+' 66) rotate('+360*i/rays+')" d="M0 -3 L-3 -11 L0 -20 L3 -11 Z" fill="'+gold+'"/>');
   line(title,127,562,serif,gold,w*.52,true);line(author.toUpperCase(),594,679,serif,gold,w*.27,true);
 }
 if(b.id==="anthology"&&Array.isArray(b.bands)){
  const step=96/b.bands.length;
  b.bands.forEach((tone,i)=>block(492+i*step,492+(i+1)*step,/^#[0-9a-f]{6}$/i.test(tone)?tone:"#888"));
 }
 return '<svg class="printed" aria-hidden="true" viewBox="0 0 '+w+' 720" preserveAspectRatio="none">'+parts.join("")+'</svg>';
}
