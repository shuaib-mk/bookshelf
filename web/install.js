let shelfInstallEvent;
const statusLine=document.querySelector("main > section > #status");
function statusMessage(message){if(statusLine)statusLine.textContent=message}
function installButtons(){
 const installed=matchMedia("(display-mode: standalone)").matches||navigator.standalone;
 for(const button of document.querySelectorAll("[data-install]")){
  button.hidden=!!installed||!!statusLine&&!shelfInstallEvent;
  button.textContent=shelfInstallEvent?"Install Readify":"How to install";
 }
}
async function installShelf(){
 const prompt=shelfInstallEvent;
 if(!prompt){location.assign("./install.html");return}
 shelfInstallEvent=null;
 try{await prompt.prompt();await prompt.userChoice}
 catch{location.assign("./install.html")}
 finally{installButtons()}
}
window.addEventListener("beforeinstallprompt",e=>{
 e.preventDefault();shelfInstallEvent=e;installButtons();
});
window.addEventListener("appinstalled",()=>{shelfInstallEvent=null;installButtons();statusMessage("Readify installed.")});
installButtons();
if("serviceWorker" in navigator){
 statusMessage("Saving the library for offline reading…");
 navigator.serviceWorker.register("./worker.js",{scope:"./",updateViaCache:"none"}).then(registration=>{
  const pending=registration.installing;
  if(pending)pending.addEventListener("statechange",()=>{
   if(pending.state==="redundant"&&!registration.active)
    statusMessage("Couldn’t save all books. Check available storage and reload while online.");
  });
  return navigator.serviceWorker.ready;
 }).then(()=>statusMessage("Ready offline in this browser."))
 .catch(()=>statusMessage("Offline setup unavailable. Reopen online to retry."));
}else statusMessage("Offline reading requires a secure connection and service worker support.");
