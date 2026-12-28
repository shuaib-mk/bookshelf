const volumeLimit=16*1024*1024;
async function volumeText(response){
 if(!response.ok||/html/i.test(response.headers.get("content-type")||"")||+response.headers.get("content-length")>volumeLimit)throw Error();
 const reader=response.body?.getReader();
 const decoder=new TextDecoder();
 let bytes=0,text="";
 if(reader){
  for(;;){
   const {done,value}=await reader.read();
   if(done)break;
   bytes+=value.length;
   if(bytes>volumeLimit){await reader.cancel();throw Error()}
   text+=decoder.decode(value,{stream:true});
  }
  text+=decoder.decode();
 }else{
  const data=await response.arrayBuffer();
  if(data.byteLength>volumeLimit)throw Error();
  text=decoder.decode(data);
 }
 if(!text.trim()||text.includes("\0")||/^\s*<(?:html|!doctype)/i.test(text))throw Error();
 return text;
}
function exploreShelf(){
 pop("Explore",'<form id=archiveSearch><input type=search required placeholder="Title, author or ISBN" aria-label="Search Internet Archive"><label><input type=checkbox checked> Open texts only</label><button class=primary>Search Internet Archive</button></form><div id=hits></div>');
 const form=$("#archiveSearch"),hits=$("#hits");
 form.insertAdjacentHTML("beforebegin",'<label>Search in<select id=provider><option value=ia>Internet Archive</option><option value=pg>Gutenberg</option><option value=ol>Open Library</option><option value=en>Wikisource</option><option value=ar>ويكي مصدر</option></select></label>');
 const provider=$("#provider");
 provider.onchange=()=>{form.querySelector("label").hidden=provider.value!=="ia";form.querySelector("button").textContent="Search "+provider.selectedOptions[0].text;changed()};
 let controller,timer;
 const cache=new Map();
 form.elements[0].dir="auto";
 hits.setAttribute("aria-live","polite");
 function cancel(){clearTimeout(timer);controller?.abort()}
 function changed(){
  cancel();hits.textContent="";
  if((form.elements[0].value.match(/[\p{L}\p{N}]/gu)||[]).length>=2)
   timer=setTimeout(()=>{if(form.isConnected&&modal.open)search(1)},320);
 }
 form.elements[0].oninput=changed;
 form.elements[1].onchange=changed;
 modal.addEventListener("close",cancel,{once:true});
 async function search(page){
  cancel();
  const term=form.elements[0].value.trim(),isbn=searchKey(term).replace(/[\s-]/g,"");
  const words=term.match(/[\p{L}\p{M}\p{N}]+/gu)?.slice(0,24);
  if(!words)return;
  const match=/^(?:\d{9}[\dxX]|\d{13})$/.test(isbn)?"isbn:"+isbn:'("'+words.join('" AND "')+'")';
  const q="mediatype:texts AND "+match+(form.elements[1].checked?' AND format:"DjVuTXT" AND NOT access-restricted-item:true':"");
  controller?.abort();controller=new AbortController();
  const {signal}=controller;
  hits.textContent="Searching…";
  try{
   const params=new URLSearchParams({q,"fl[]":"identifier,title,creator,year,access-restricted-item",rows:12,page,output:"json"});
   const key=provider.value+params.toString();
   if(!cache.has(key)){
    let data;
    if(provider.value!=="ia")data=await otherSources(provider.value,term,page,signal);
    else{
    const response=await fetch("https://archive.org/advancedsearch.php?"+params,{signal});
    if(!response.ok)throw Error();
    data=(await response.json()).response;}
    if(signal.aborted||!hits.isConnected)return;
    if(cache.size>=16)cache.delete(cache.keys().next().value);
    cache.set(key,data);
   }
   const {docs,numFound}=cache.get(key);
   hits.textContent=numFound+" results";
   const lookup=searchKey(term);
   function priority(doc){
    const title=searchKey(doc.title),author=searchKey(doc.creator);
    return title===lookup||author===lookup?0:title.startsWith(lookup)||author.startsWith(lookup)?1:author.includes(lookup)?2:title.includes(lookup)?3:4;
   }
   for(const doc of [...docs].sort((a,b)=>priority(a)-priority(b))){
    const id=doc.identifier;
    if(!/^[a-zA-Z0-9_][a-zA-Z0-9_.-]{0,149}$/.test(id))continue;
    const title=String(doc.title||id),author=[doc.creator].flat().filter(Boolean).join(", "),image=doc.image??(doc.wiki?"":"https://archive.org/services/img/"+id);
    const row=document.createElement("article");
    row.innerHTML='<div class=row><img loading=lazy width=48 src="'+image+'"><div class=grow><strong dir=auto>'+esc(title)+'</strong><br>'+esc(author)+'</div></div><button>Read online</button> <button>Add to library</button> <button>Add &amp; download</button>';
    hits.append(row);
    const [online,add,download]=row.querySelectorAll("button");
    download.disabled=String(doc["access-restricted-item"])==="true";
    if(!image)row.querySelector("img").remove();
    online.disabled=download.disabled;
    let choices,selector;
    if(doc.editions){
     online.hidden=download.hidden=!doc.editions.length;
     if(doc.editions.length){
      const picker=document.createElement("select");
      for(const name of doc.editions)picker.add(new Option("Check edition · "+name,name));
      row.insertBefore(picker,online);
      picker.onchange=()=>{choices=null;selector?.remove();selector=null;download.disabled=false;online.disabled=false};
      doc.picker=picker;
     }else row.append("No linked public text.");
    }
    async function store(text){
     const choice=selector?.value;
     const key=(doc.picker?doc.picker.value+"/":"")+(choice||choices?.[0]?.name||"");
     const existing=db.books.find(b=>b.archiveKey===id&&(!key||b.archiveFile===key||!b.archiveFile&&key===choices[0].name));
     if(existing&&(!text||existing.paperText||existing.offlineText)){
      if(!text||existing.paperText||await archiveStore(existing.textKey||existing.id)){
       viewBook(existing.id);return;
      }
     }
     const b=existing||{title,author,image,archiveKey:id,id:uid(),shelf:"Internet Archive",format:"Ebook",status:statuses[0],color:colors[db.books.length%colors.length],page:0,total:0};
     if(key)b.archiveFile=key;
     if(selector&&!existing)b.title=title+" · "+key.replace(/(_djvu)?[.]txt$/i,"").slice(-45);
     if(text){
      if(doc.language)b.language=doc.language;
      await archiveStore(b.textKey||b.id,text);b.offlineText=true;b.bindingFlow=readingFlow(text,b.language);delete b.paperText;
      b.total||=Math.ceil(text.length/1700);
     }
     if(!existing)db.books.push(b);
     save();render();add.textContent="Open";
     if(!existing)cacheImage(b);
    }
    add.onclick=()=>store();
    online.onclick=()=>load(true);
    download.onclick=()=>load(false);
    async function load(stream){
     const edition=doc.picker?.value||id;
     online.disabled=true;
     download.disabled=true;download.textContent="Downloading…";
     try{
      if(doc.url||doc.wiki){
       if(stream)await onlineBook({title,author,image,language:doc.language},s=>sourceResponse(doc,s));
       else await store(await volumeText(await sourceResponse(doc,signal)));
       return;
      }
      if(!choices){
      const meta=await (await fetch("https://archive.org/metadata/"+edition,{signal})).json();
      if(!meta.metadata||meta.is_dark||String(meta.metadata["access-restricted-item"])==="true")throw Error();
      choices=meta.files.filter(f=>!f.private&&/^[^/\\]+\.txt$/i.test(f.name)&&!f.name.startsWith("__")&&(/_djvu\.txt$/i.test(f.name)||["Plain Text","DjVuTXT","Text","UTF-8 Text"].includes(f.format))&&(!f.size||+f.size<=volumeLimit)).sort((a,b)=>b.size-a.size);
      if(choices.length>1){
       selector=document.createElement("select");selector.setAttribute("aria-label","Choose volume");
       for(const f of choices)selector.add(new Option(f.name,f.name));
       selector.onchange=()=>{download.disabled=false;download.textContent="Download volume"};
       row.insertBefore(selector,add);selector.onchange();return;
      }
      }
      if(selector)selector.disabled=true;
      const file=choices[selector?.selectedIndex||0];
      if(!file)throw Error();
      const url="https://archive.org/download/"+edition+"/"+encodeURIComponent(file.name);
      if(stream)return await onlineBook({title,author,image},s=>fetch(url,{signal:s,cache:"no-store"}));
      const res=await fetch(url,{signal});
      const text=await volumeText(res);
      if(signal.aborted||!row.isConnected)return;
      await store(text);
      download.textContent="Saved offline";
     }catch{download.textContent="Text unavailable · Retry";download.disabled=false;if(!choices?.length)choices=null}
     finally{
      online.disabled=false;
      if(selector)selector.disabled=false;
      if(download.textContent==="Downloading…"){download.disabled=false;download.textContent=stream?"Add & download":"Saved offline"}
     }
    };
   }
   for(const n of [page-1,page+1])if(n>0&&(n-1)*12<numFound){
    const btn=document.createElement("button");btn.textContent=n<page?"Previous":"Next";btn.onclick=()=>{modal.scrollTop=0;search(n)};hits.append(btn);
   }
  }catch{if(!signal.aborted)hits.textContent="Couldn’t reach Internet Archive. Check your connection and retry."}
 }
 form.onsubmit=e=>{e.preventDefault();search(1)};
}
function archiveStore(id,text){
 return new Promise((resolve,reject)=>{
  const req=indexedDB.open("ShelfTexts",1);
  req.onupgradeneeded=()=>req.result.createObjectStore("texts");
  req.onerror=()=>reject(req.error);
  req.onsuccess=()=>{
   const conn=req.result,tx=conn.transaction("texts",text!==undefined?"readwrite":"readonly");
   const store=tx.objectStore("texts"),op=text===null?store.delete(id):text?store.put(text,id):store.get(id);
   tx.onabort=()=>{conn.close();reject(tx.error)};
   tx.oncomplete=()=>{conn.close();resolve(op.result)};
  };
 });
}
