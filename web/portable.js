async function portableLibrary(){
 const copy=JSON.parse(JSON.stringify(db));
 const texts=[];
 for(const b of copy.books){
  if(!b.offlineText)continue;
  const body=await archiveStore(b.textKey||b.id);
  if(!body)throw Error("Missing offline text for "+b.title);
  texts.push([b.id,body]);delete b.textKey;
 }
 return {...copy,portable:{version:1,texts,frames:shelfHistory.frames.slice()}};
}
async function restorePortable(copy){
 const data=copy.portable;
 delete copy.portable;
 if(data){
  if(data.version!==1||!Array.isArray(data.texts)||!Array.isArray(data.frames)||data.frames.length>90)throw Error();
  const bodies=new Map(data.texts);
  for(const frame of data.frames){
   const scene=JSON.parse(frame.state);
   if(!Number.isFinite(frame.time)||!Array.isArray(scene.books)||!scene.books.every(b=>typeof b.title==="string"&&/^#[a-f0-9]{6}$/i.test(b.color)&&/^[a-zA-Z0-9_-]+$/.test(b.id)))throw Error();
  }
  for(const b of copy.books){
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
