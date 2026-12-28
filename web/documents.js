async function documentFile(key,value){
 if(value instanceof Blob)value=await value.arrayBuffer();
 return new Promise((resolve,reject)=>{
  const r=indexedDB.open("ReadifyDocuments",1);
  r.onupgradeneeded=()=>r.result.createObjectStore("files");
  r.onerror=()=>reject(r.error);
  r.onsuccess=()=>{
   const db=r.result,tx=db.transaction("files",value===undefined?"readonly":"readwrite"),store=tx.objectStore("files");
   const op=value===undefined?store.get(key):value===null?store.delete(key):store.put(value,key);
   tx.oncomplete=()=>{db.close();resolve(op.result instanceof ArrayBuffer?new Blob([op.result]):op.result)};tx.onabort=()=>{db.close();reject(tx.error)};
  };
 });
}
function importDocument(){
 pop("Import a document",'<p>Choose a PDF or EPUB to keep in this browser. Keep your original file for recovery.</p><input type=file accept=".epub,.pdf" id=docFile><label>Title<input id=docTitle></label><label>Author<input id=docAuthor></label><button class=primary id=docAdd disabled>Add to library</button><p id=docStatus></p>');
 const picker=$("#docFile"),button=$("#docAdd"),label=$("#docTitle"),author=$("#docAuthor"),msg=$("#docStatus");
 picker.onchange=()=>{label.value=picker.files[0]?.name.replace(/\.(pdf|epub)$/i,"")||"";button.disabled=!label.value};
 button.onclick=async()=>{
  const file=picker.files[0];if(!file||!label.value.trim())return;
  const id=uid(),type=file.name.split(".").pop().toLowerCase();
  button.disabled=true;
  try{
   const head=await file.slice(0,8).text();
   if(type==="pdf"?!head.startsWith("%PDF"):type!=="epub"||!head.startsWith("PK"))throw Error();
   await documentFile(id,file);
   db.books.push({id,title:label.value.trim(),author:author.value.trim(),format:"Ebook",status:statuses[0],color:colors[0],page:0,total:0,documentKey:id,documentType:type});
   try{save()}catch(e){db.books.pop();await documentFile(id,null);throw e}
   render();detail(id);
  }catch{button.disabled=false;msg.textContent="Couldn’t import this document. Check the file and available space."}
 };
}
async function epubBook(file){
 let size=0;
 const entries=fflate.unzipSync(new Uint8Array(await file.arrayBuffer()),{filter:f=>{
  size+=f.originalSize;if(size>100000000)throw Error();return true;
 }});
 const xml=path=>new DOMParser().parseFromString(fflate.strFromU8(entries[path]),"application/xml");
 const resolve=(path,ref)=>decodeURIComponent(new URL(ref,"https://book.invalid/"+path).pathname.slice(1));
 const opf=xml("META-INF/container.xml").querySelector("rootfile").getAttribute("full-path");
 const pkg=xml(opf),items=new Map([...pkg.querySelectorAll("manifest item")].map(x=>[x.id,resolve(opf,x.getAttribute("href"))]));
 const chapters=[...pkg.querySelectorAll("spine itemref")].map(x=>items.get(x.getAttribute("idref"))).filter(x=>entries[x]);
 if(!chapters.length)throw Error();
 const urls=new Map();
 function asset(path){
  if(!entries[path])return "";
  if(!urls.has(path))urls.set(path,URL.createObjectURL(new Blob([entries[path]])));
  return urls.get(path);
 }
 return {count:chapters.length,dispose:()=>urls.forEach(u=>URL.revokeObjectURL(u)),draw(index,target){
  const path=chapters[index],doc=xml(path);
  const frame=document.createElement("iframe");frame.setAttribute("sandbox","");frame.title="Chapter "+(index+1);
  for(const n of doc.querySelectorAll("script,iframe,object,embed,form,base,meta,link,audio,video"))n.remove();
  for(const a of doc.querySelectorAll("a"))a.removeAttribute("href");
  for(const img of doc.querySelectorAll("img,image")){
   const src=img.getAttribute("src")||img.getAttribute("href")||img.getAttribute("xlink:href");
   if(src)img.setAttribute(img.localName==="img"?"src":"href",asset(resolve(path,src)));
  }
  frame.srcdoc='<meta http-equiv="Content-Security-Policy" content="default-src &apos;none&apos;; img-src blob: data:; style-src &apos;unsafe-inline&apos;"><style>body{max-width:42em;margin:auto;padding:5%;font:18px/1.55 Georgia}img,svg{max-width:100%;height:auto}</style>'+new XMLSerializer().serializeToString(doc);
  target.replaceChildren(frame);
 }};
}
async function pdfBook(file){
 const pdf=await import("./pdf.mjs");pdf.GlobalWorkerOptions.workerSrc=new URL("./pdf.worker.mjs",location.href).href;
 const task=pdf.getDocument({data:await file.arrayBuffer(),isEvalSupported:false});
 let doc;
 try{doc=await task.promise}catch(error){await task.destroy();throw error}
 return {count:doc.numPages,dispose:()=>task.destroy(),async draw(i,target){
  const page=await doc.getPage(i+1),base=page.getViewport({scale:1});
  const scale=Math.min(Math.sqrt(8000000/(base.width*base.height)),Math.max(1,target.clientWidth*2/base.width));
  const viewport=page.getViewport({scale}),canvas=document.createElement("canvas");
  canvas.width=viewport.width;canvas.height=viewport.height;
  await page.render({canvas,viewport}).promise;target.replaceChildren(canvas);page.cleanup();
 }};
}
async function openDocument(b){
 pop(esc(b.title),'<div id=documentPage>Opening…</div><div class=row><button id=docPrev>Previous</button><input class=grow id=docSeek type=range min=1><small id=docCount></small><button id=docNext>Next</button></div>');
 const el=$("#documentPage"),seek=$("#docSeek"),prev=$("#docPrev"),next=$("#docNext"),info=$("#docCount");
 try{
  const file=await documentFile(b.documentKey);
  const doc=await (b.documentType==="pdf"?pdfBook:epubBook)(file);
  if(!el.isConnected||!modal.open)return doc.dispose();
  modal.addEventListener("close",doc.dispose,{once:true});
  b.total=doc.count;seek.max=doc.count;
  async function show(page){
   seek.disabled=prev.disabled=next.disabled=true;
   try{
    await doc.draw(page-1,el);
    el.scrollTop=0;seek.value=b.page=page;info.textContent=page+" / "+doc.count;save(true);
   }catch{el.textContent="Unable to display this page."}
   seek.disabled=false;prev.disabled=page<=1;next.disabled=page>=doc.count;
  }
  prev.onclick=()=>show(b.page-1);next.onclick=()=>show(b.page+1);seek.onchange=()=>show(+seek.value);
  await show(Math.min(b.total,b.page||1));
 }catch{el.textContent="This document is unavailable or protected. Check the original file."}
}
