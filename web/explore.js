function exploreShelf(){
 pop("Explore",'<form id=archiveSearch><input type=search required placeholder="Title, author or ISBN" aria-label="Search Internet Archive"><label><input type=checkbox checked> Open texts only</label><button class=primary>Search Internet Archive</button></form><div id=hits></div>');
 const form=$("#archiveSearch"),hits=$("#hits");
 let controller;
 modal.addEventListener("close",()=>controller?.abort(),{once:true});
 async function search(page){
  const term=form.elements[0].value.trim(),isbn=term.replace(/[\s-]/g,"");
  const words=term.match(/[\p{L}\p{M}\p{N}]+/gu)?.slice(0,24);
  if(!words)return;
  const match=/^(?:\d{9}[\dxX]|\d{13})$/.test(isbn)?"isbn:"+isbn:'("'+words.join('" AND "')+'")';
  const q="mediatype:texts AND "+match+(form.elements[1].checked?' AND format:"DjVuTXT" AND NOT access-restricted-item:true':"");
  controller?.abort();controller=new AbortController();
  const {signal}=controller;
  hits.textContent="Searching…";
  try{
   const params=new URLSearchParams({q,"fl[]":"identifier,title,creator,year,access-restricted-item",rows:12,page,output:"json"});
   const response=await fetch("https://archive.org/advancedsearch.php?"+params,{signal});
   if(!response.ok)throw Error();
   const {docs,numFound}=(await response.json()).response;
   if(signal.aborted)return;
   hits.textContent=numFound+" results";
   for(const doc of docs){
    const id=doc.identifier;
    if(!/^[a-zA-Z0-9_][a-zA-Z0-9_.-]{0,149}$/.test(id))continue;
    const title=String(doc.title||id),author=[doc.creator].flat().filter(Boolean).join(", "),image="https://archive.org/services/img/"+id;
    const row=document.createElement("article");
    row.innerHTML='<div class=row><img loading=lazy width=48 src="'+image+'"><div class=grow><strong>'+esc(title)+'</strong><br>'+esc(author)+'</div></div><button>Add to library</button> <button>Download text</button>';
    hits.append(row);
    const [add,download]=row.querySelectorAll("button");
    download.disabled=String(doc["access-restricted-item"])==="true";
    async function store(text){
     const existing=db.books.find(b=>b.archiveKey===id);
     if(existing&&!text){viewBook(existing.id);return}
     const b=existing||{title,author,image,archiveKey:id,id:uid(),shelf:"Internet Archive",format:"Ebook",status:statuses[0],color:colors[db.books.length%colors.length],page:0,total:0};
     if(text){
      await archiveStore(b.textKey||b.id,text);b.offlineText=true;
      b.total||=Math.ceil(text.length/1700);
     }
     if(!existing)db.books.push(b);
     save();render();add.textContent="Open";
     if(!existing)cacheImage(b);
    }
    add.onclick=()=>store();
    download.onclick=async()=>{
     download.disabled=true;download.textContent="Downloading…";
     try{
      const meta=await (await fetch("https://archive.org/metadata/"+id,{signal})).json();
      if(!meta.metadata||meta.is_dark||String(meta.metadata["access-restricted-item"])==="true")throw Error();
      const file=meta.files.filter(f=>!f.private&&/^[^/\\]+\.txt$/i.test(f.name)&&!f.name.startsWith("__")&&(/_djvu\.txt$/i.test(f.name)||["Plain Text","DjVuTXT","Text","UTF-8 Text"].includes(f.format))&&+f.size<=4000000).sort((a,b)=>b.size-a.size)[0];
      if(!file)throw Error();
      const res=await fetch("https://archive.org/download/"+id+"/"+encodeURIComponent(file.name),{signal});
      if(!res.ok||res.headers.get("content-type")?.includes("html"))throw Error();
      const bytes=await res.arrayBuffer();if(!bytes.byteLength||bytes.byteLength>4000000)throw Error();
      await store(new TextDecoder().decode(bytes));
      download.textContent="Saved offline";
     }catch{download.textContent="Text unavailable · Retry";download.disabled=false}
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
   const conn=req.result,tx=conn.transaction("texts",text?"readwrite":"readonly");
   const store=tx.objectStore("texts"),op=text?store.put(text,id):store.get(id);
   tx.onabort=()=>{conn.close();reject(tx.error)};
   tx.oncomplete=()=>{conn.close();resolve(op.result)};
  };
 });
}
