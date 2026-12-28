function privacyPanel(){
 pop("Privacy & storage",'<p>Books, documents and notes stay in this browser unless you export them or enable sync. Online search sends queries to the selected provider. Covers and text load from their hosts. Online progress and marks are temporary.</p><p id=usage></p><button onclick="backup()">Export library</button><button onclick="navigator.storage?.persist?.().then(ok=>this.textContent=ok?\'Persistent storage enabled\':\'Browser manages storage\')">Request persistent storage</button><p>Delete a book in Details. Clearing site data removes the local library. Keep original PDF and EPUB files.</p>');
 const out=$("#usage");navigator.storage?.estimate?.().then(s=>out.textContent=Math.round(s.usage/1e6)+" MB used on this site");
}
async function webUpdate(){
 pop("App updates","<p id=checkWeb>Checking…</p>");
 const line=$("#checkWeb");
 try{
  const reg=await navigator.serviceWorker.getRegistration();await reg.update();
  line.textContent=reg.installing?"Preparing update. Check again shortly.":reg.waiting?"Update available":"You’re up to date.";
  if(reg.waiting){
   const btn=document.createElement("button");btn.textContent="Update now";
   btn.onclick=()=>{navigator.serviceWorker.addEventListener("controllerchange",()=>location.reload(),{once:true});reg.waiting.postMessage("activate")};line.after(btn);
  }
 }catch{line.textContent="Open the installed website online to check for updates."}
}
function tourStart(){
 const original=tab;
 const steps=[[1,"header .primary","Add a book","Enter details or scan the ISBN. Import a PDF or EPUB from Settings."],[1,"[aria-label*=Search]","Find books","Search your library or open Internet Archive and choose an online source."],[1,".unit","Open a book","Drag to rotate, then tap Read. Swipe a corner to turn a page or pinch to open a spread."],[1,"[aria-label='Shelf appearance']","Make it yours","Change the wood, add a bookend or grow a plant."],[0,"[aria-label='Home shelf']","Your reading queue","Choose a shelf and edit its Home decor independently."],[2,".sessionGlass","Time a session","Choose a duration and start reading. Tap the hourglass to inspect it."],[3,"main h1","Notes","Keep a quote or thought. Long-press a note to pin it."],[4,"main h1","Stats","Pick a week to explore your reading time and most-read books."]];
 let index=0;
 const tip=document.createElement("section");tip.className="tour";document.body.append(tip);
 function end(){document.querySelector(".aim")?.classList.remove("aim");tip.remove();go(original)}
 function step(){
  document.querySelector(".aim")?.classList.remove("aim");
  if(index===steps.length)return end();
  const [t,selector,title,copy]=steps[index++];go(t);
  const target=$(selector)||main.querySelector("h1")||main;
  target.classList.add("aim");target.scrollIntoView({block:"nearest"});
  tip.innerHTML="<small>"+index+" / "+steps.length+"</small><h3>"+title+"</h3><p>"+copy+'</p><div class=row><button>Skip</button><button class=primary>'+(index===steps.length?"Done":"Next")+"</button></div>";
  tip.style.top=target.getBoundingClientRect().top>innerHeight*.5?"12vh":"auto";
  tip.querySelector("button").onclick=end;tip.querySelector(".primary").onclick=step;
 }
 step();
}
window.addEventListener("load",()=>{
 if(location.protocol==="file:"||window.initialData||!document.querySelector("main"))return;
 const first=newShelf&&!localStorage.getItem("readify-welcome");
 if(first){
  localStorage.setItem("readify-welcome","1");
  requestAnimationFrame(()=>{if(!modal.open)tourStart()});
 }
});
