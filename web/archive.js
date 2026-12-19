function openPaper(b, edit = false) {
  if (b.paperText || !b.offlineText && !Number.isInteger(b.archiveId)) return enterReader(b, edit);
  const target = modal.querySelector(".stage");
  const button = modal.querySelector("#hide")?.previousElementSibling;
  if (button) { button.disabled = true; button.textContent = "Opening…"; }
  (b.offlineText ? archiveStore(b.textKey||b.id) : fetch("books/"+b.archiveId+".txt").then(response=>{
    if (!response.ok) throw Error();
    return response.text();
  })).then(text=>{
    if(!text)throw Error();
    if (!modal.open || !target?.isConnected) return;
    // Keep bundled text outside JSON backups and localStorage. User edits persist.
    Object.defineProperty(b,"paperText",{configurable:true,get:()=>text,set(value){
      Object.defineProperty(this,"paperText",{value,writable:true,enumerable:true,configurable:true});
    }});
    enterReader(b,edit);
  }).catch(()=>{
    if(button?.isConnected){button.disabled=false;button.textContent="Retry";}
  });
}
function showPaper(b, edit = false) {
