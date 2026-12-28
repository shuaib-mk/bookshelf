if(b.online){
 const live=b.online;
 const help=document.createElement("p");help.textContent="Online · Marks, folds and progress last until you close the book.";settings.prepend(help);
 leaf.streamClose=()=>{live.back();leaf.pullMore=null};
 let fetching=false;
 leaf.pullMore=async()=>{
  if(fetching||live.done||index<count-6||!leaf.isConnected)return;
  fetching=true;
  try{
   const extra=await live.more();
   while(leaf.isConnected&&(busy||drag||pointers.size||fan||$("#spreadView")?.occupied?.()))await new Promise(resolve=>setTimeout(resolve,90));
   if(!leaf.isConnected||live.controller.signal.aborted)return;
   if(extra){b.paperText+=extra;paginate();$("#spreadView")?.reflow()}
   fetching=false;
   if(!live.done)queueMicrotask(()=>leaf.pullMore?.());
  }catch{
   if(!leaf.isConnected)return;
   const retry=document.createElement("button");retry.className="streamRetry";retry.textContent="Stream interrupted · Reconnect";
   retry.onclick=async()=>{retry.disabled=true;try{await live.reconnect(b.paperText.length);retry.remove();fetching=false;leaf.pullMore()}catch{retry.disabled=false}};
   modal.append(retry);
  }
 };
 leaf.pullMore();
}
