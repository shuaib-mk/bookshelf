let pgList;
async function otherSources(provider,term,page,signal){
 const q=encodeURIComponent(term),offset=(page-1)*12;
 if(provider==="pg"){
  if(!pgList){
   const res=await fetch("gutenberg.tsv.gz",{signal});
   if(!res.ok)throw Error();
   const bytes=new Uint8Array(await res.arrayBuffer());
   const raw=bytes[0]===31?fflate.gunzipSync(bytes):bytes;
   pgList=new TextDecoder().decode(raw).trim().split("\n");
  }
  const terms=term.toLowerCase().split(/\s+/);
  const matches=pgList.filter(line=>{const t=line.toLowerCase();return terms.every(x=>t.includes(x))});
  return {numFound:matches.length,docs:matches.slice(offset,offset+12).map(line=>{
   const [n,title,creator,language]=line.split("\t");
   return {identifier:"pg-"+n,title,creator,language,image:"https://www.gutenberg.org/cache/epub/"+n+"/pg"+n+".cover.medium.jpg",url:"https://www.gutenberg.org/cache/epub/"+n+"/pg"+n+".txt"}
  })};
 }
 if(provider==="ol"){
  const r=await fetch("https://openlibrary.org/search.json?q="+q+"&fields=key,title,author_name,ia,cover_i&limit=12&page="+page,{signal});
  const data=await r.json();
  return {numFound:data.numFound,docs:data.docs.map(x=>({identifier:"ol-"+x.key.split("/").pop(),title:x.title,creator:x.author_name,image:x.cover_i?"https://covers.openlibrary.org/b/id/"+x.cover_i+"-L.jpg":"",editions:(x.ia||[]).filter(k=>/^[\w.-]+$/.test(k))}))};
 }
 const base="https://"+(provider==="ar"?"ar":"en")+".wikisource.org/w/api.php?origin=*&format=json&formatversion=2&";
 const r=await fetch(base+"action=query&list=search&srsearch="+q+"&srlimit=12&sroffset="+offset,{signal}),data=(await r.json()).query;
 return {numFound:data.searchinfo.totalhits,docs:data.search.map(x=>({identifier:"wiki-"+provider+"-"+x.pageid,title:x.title,language:provider,creator:"Wikisource · CC BY-SA",wiki:base+"action=parse&prop=text&pageid="+x.pageid}))};
}
async function sourceResponse(doc,signal){
 const response=await fetch(doc.url||doc.wiki,{signal,cache:"no-store"});
 if(!response.ok)throw Error();
 if(!doc.wiki)return response;
 const html=(await response.json()).parse.text;
 const fragment=document.createElement("template");fragment.innerHTML=html;
 fragment.content.querySelectorAll("style,script").forEach(e=>e.remove());
 fragment.content.querySelectorAll("p,br,h1,h2,h3").forEach(e=>e.after("\n"));
 return new Response(fragment.content.textContent);
}
async function onlineBook(meta,get){
 const controller=new AbortController(),online={notes:[],done:false,controller};
 const response=await get(controller.signal);
 if(!response.ok||/html/i.test(response.headers.get("content-type")||""))throw Error();
 let input=response.body.getReader(),decoder=new TextDecoder();
 let surplus="";
 online.more=async function(){
  while(surplus.length<16384&&!online.done){
   const part=await input.read();
   online.done=part.done;
   surplus+=decoder.decode(part.value,{stream:!part.done});
  }
  const n=surplus.length>16384?Math.max(15000,surplus.lastIndexOf("\n",16384)):surplus.length;
  const result=surplus.slice(0,n);surplus=surplus.slice(n);
  return result;
 };
 online.reconnect=async n=>{
  const fresh=await get(controller.signal);
  if(!fresh.ok)throw Error();
  input=fresh.body.getReader();decoder=new TextDecoder();online.done=false;surplus="";
  while(n>0){
   const chunk=await online.more();
   if(!chunk.length)throw Error();
   if(chunk.length>n)surplus=chunk.slice(n)+surplus;
   n-=chunk.length;
  }
 };
 const paperText=await online.more();
 if(!paperText.trim()||paperText.includes("\0")||/^\s*<(?:html|!doctype)/i.test(paperText))throw Error();
 if(!modal.open||!$("#archiveSearch")){controller.abort();return}
 const previous=[...modal.childNodes],top=modal.scrollTop;
 const book={...meta,id:uid(),online,paperText,color:"#284e46",marks:[],folds:[],page:0};
 online.back=()=>{controller.abort();modal.replaceChildren(...previous);modal.scrollTop=top};
 enterReader(book);
 modal.addEventListener("close",()=>controller.abort(),{once:true});
}
