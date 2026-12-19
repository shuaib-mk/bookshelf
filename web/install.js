const statusLine=document.querySelector("main > section > #status");
function statusMessage(message){if(statusLine)statusLine.textContent=message}
if(statusLine){
 window.addEventListener("beforeinstallprompt",event=>{
  event.preventDefault();
  const button=document.createElement("button");
  button.textContent="Install Shelf";
  button.style.cssText="display:block;background:#eee;color:#151515;border:none;border-radius:24px;font:inherit;padding:10px 22px;margin-bottom:18px";
  button.onclick=async()=>{
   button.disabled=true;
   try{await event.prompt();await event.userChoice}
   finally{button.remove()}
  };
  statusLine.before(button);
 });
}
if("serviceWorker" in navigator){
 statusMessage("Saving the library for offline reading…");
 navigator.serviceWorker.register("./worker.js").then(registration=>{
  const pending=registration.installing;
  if(pending)pending.addEventListener("statechange",()=>{
   if(pending.state==="redundant"&&!registration.active)
    statusMessage("Couldn’t save all books. Check available storage and reload while online.");
  });
  return navigator.serviceWorker.ready;
 }).then(()=>statusMessage("Ready offline in this browser."))
 .catch(()=>statusMessage("Offline setup unavailable. Reopen online to retry."));
}else statusMessage("Offline reading requires a secure connection and service worker support.");
