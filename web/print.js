// PrintLayout.kt uses UTF-16 offsets into the original edition. Replace layout
// separators with equal-length placeholders so marks still refer to that text.
function printInfo(raw){
 const text=bookParagraphs(raw.replace(/\r/g," "));
 const contents=/^[ \t\u2003]*(?:table of )?contents[ \t\u2060.]*$/im.exec(text.slice(0,65000));
 const entries=new Map();
 let body=text;
 if(contents){
  const from=contents.index;
  const pattern=/^[ \t\u2003]*(?:chapter[ \t]+)?(\d{1,3}|[IVXLCDM]{1,7})[.:)]?[ \t]+([^\n]{1,180}?(?:\n[ \t]{5,}(?!\d+\.)[^\n]+?)?)(?:[ .…·\t]{2,}|[ \t]+)(\d{1,4}|[ivxlcdm]{1,7})[ \t\u2060]*$/gim;
  const section=text.slice(from,from+17500);
  const flat=section.replace(pattern,(s,number,label,page,at)=>{
   entries.set(from+at,{number:number+".",label:label.replace(/\s+/g," ").replace(/[ .]+$/,""),page});
   return s.replace(/\n/g," ");
  });
  if(entries.size>=3)body=text.slice(0,from)+flat+text.slice(from+section.length);
  else entries.clear();
 }
 const last=Array.from(entries.keys()).at(-1);
 const formats=new Map();
 function layout(ctx,para,start,lines,offsets,size,face,limit,rows){
  const entry=entries.get(start);
  const clean=para.replace(/[\u2060]/g,"").trim();
  const inContents=entries.size&&start>=contents.index&&start<=last;
  if(inContents&&start===contents.index){
   while(lines.length%rows){lines.push("");offsets.push(Math.max(0,start-1))}
  }
  if(!entry){
   if(clean&&clean.length<86&&(/^(?:(?:part|letter|chapter|book|volume|stave)\s+(?:[a-z]{1,12}|\d+)\.?|(?:table of )?contents|[IVXLCDM]{1,7}\.?)$/i.test(clean)||para.search(/\S/)>=(inContents?12:18)))formats.set(lines.length,{heading:true});
   return false;
  }
  ctx.save();ctx.font=face.replace(/^[\d.]+/,String(size*.81));
  const gutter=Math.max(ctx.measureText("88. ").width,ctx.measureText(entry.number+" ").width);
  const width=limit-gutter-ctx.measureText("8888 ").width;
  const parts=[];let label="";
  for(const word of entry.label.split(" ")){
   const line=label?label+" "+word:word;
   if(label&&ctx.measureText(line).width>width){parts.push(label);label=word}else label=line;
  }
  parts.push(label);ctx.restore();
  if(parts.length<=rows&&lines.length%rows+parts.length>rows)
   while(lines.length%rows){lines.push("");offsets.push(Math.max(0,start-1))}
  let pos=start;
  parts.forEach((part,i)=>{
   formats.set(lines.length,{label:part,gutter,number:i?"":entry.number,page:i===parts.length-1?entry.page:""});
   lines.push(part);offsets.push(pos);pos+=part.length+1;
  });
  return true;
 }
 function draw(c,line,index,x,y,width,size){
  const style=formats.get(index);
  if(!style){
   const first=line.match(/\p{L}/u)?.[0]||"";
   const rtl=/[\u0590-\u08ff\ufb1d-\ufefc]/u.test(first);
   c.direction=rtl?"rtl":"ltr";c.textAlign=rtl?"right":"left";
   c.fillText(line,rtl?x+width:x,y,width);
   c.direction="ltr";c.textAlign="left";return;
  }
  c.save();
  if(style.heading){c.textAlign="center";c.fillText(line.trim(),x+width/2,y,width)}
  else{
   c.font=c.font.replace(/^[\d.]+/,String(size*.81));
   c.textAlign="right";c.fillText(style.number,x+style.gutter-c.measureText(" ").width,y);
   c.textAlign="left";c.fillText(line,x+style.gutter,y,Math.max(1,width-style.gutter-c.measureText("8888 ").width));
   if(style.page){
    c.textAlign="right";c.fillText(style.page,x+width,y);
    const right=x+width-c.measureText(style.page).width-size*.36;
    for(let dot=x+style.gutter+c.measureText(line).width+size*.4;dot<right;dot+=size*.26){
     c.beginPath();c.arc(dot,y-size*.075,size*.027,0,Math.PI*2);c.fill();
    }
   }
  }
  c.restore();
 }
 return {body,layout,draw,formats};
}
