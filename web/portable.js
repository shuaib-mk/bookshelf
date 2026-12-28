async function portableLibrary(){
 const copy=JSON.parse(JSON.stringify(db));
 const texts=[],documents=[];
 for(const b of copy.books){
  if(b.documentKey){
   const file=await documentFile(b.documentKey);
   if(!file)throw Error("Missing original for "+b.title);
   const bytes=await new Promise((resolve,reject)=>{
    const r=new FileReader();r.onload=()=>resolve(r.result.split(",")[1]);r.onerror=()=>reject(r.error);r.readAsDataURL(file);
   });
   documents.push([b.id,bytes]);
  }
  if(!b.offlineText)continue;
  const body=await archiveStore(b.textKey||b.id);
  if(!body)throw Error("Missing offline text for "+b.title);
  texts.push([b.id,body]);delete b.textKey;
 }
 return {...copy,portable:{version:1,texts,documents,frames:shelfHistory.frames.slice()}};
}
async function restorePortable(copy){
 const data=copy.portable;
 delete copy.portable;
 if(data){
  if(data.version!==1||!Array.isArray(data.texts)||!Array.isArray(data.frames)||data.frames.length>90)throw Error();
  const bodies=new Map(data.texts),documents=new Map(data.documents||[]);
  for(const frame of data.frames){
   const scene=JSON.parse(frame.state);
   if(!Number.isFinite(frame.time)||!Array.isArray(scene.books)||!scene.books.every(b=>typeof b.title==="string"&&/^#[a-f0-9]{6}$/i.test(b.color)&&/^[a-zA-Z0-9_-]+$/.test(b.id)))throw Error();
  }
  for(const b of copy.books){
   if(b.documentKey&&data.documents){
    const bytes=documents.get(b.id);
    if(typeof bytes!=="string"||!bytes||!["pdf","epub"].includes(b.documentType))throw Error();
    const binary=atob(bytes);
    if(!binary.startsWith(b.documentType==="pdf"?"%PDF":"PK"))throw Error();
    const buf=new Uint8Array(binary.length);
    for(let i=0;i<buf.length;i++)buf[i]=binary.charCodeAt(i);
    b.documentKey="restore_"+uid();
    await documentFile(b.documentKey,new Blob([buf]));
   }
   if(!b.offlineText)continue;
   const text=bodies.get(b.id);
   if(typeof text!=="string"||!text||text.length>volumeLimit)throw Error();
   // Stage under new keys so an interrupted import cannot replace existing downloads.
   b.textKey="restore_"+uid();
   await archiveStore(b.textKey,text);
  }
 }
 const old=db;
 try{
  localStorage.setItem("q04ti-shelf",JSON.stringify(copy));
  db=copy;
 }catch(err){db=old;throw err}
 shelfHistory.replace(data?.frames||[]);
}
