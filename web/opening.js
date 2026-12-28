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
function playIntro(first){
 if(!motionTime(310)){if(first)tourStart();return}
 const shell=document.createElement("div");shell.className="film";
 shell.innerHTML='<div class=volume><div class=picture></div></div>';
 const volume=shell.firstChild,windowPage=volume.firstChild;
 const room=main.querySelector(".case")||main;
 const r=room.getBoundingClientRect();
 const image=room.cloneNode(true);image.inert=true;image.querySelectorAll("[id]").forEach(x=>x.removeAttribute("id"));
 image.style.cssText+=";width:"+r.width+"px;height:"+r.height+"px;margin:0;position:absolute;left:0;top:0;transform-origin:0 0";
 windowPage.append(image);
 const lines=["A library of your own","Make room for stories","Leave a note in the margins","A few pages each day","Return to the shelf"];
 for(let i=4;i>=0;i--){
  const sheet=document.createElement("div");sheet.className="chapter";sheet.innerHTML="<small>READIFY</small><h2>"+lines[i]+"</h2><p>"+["Books collected over a lifetime begin with a single choice.","Arrange the spines, choose the wood, and place a plant beside your favorite book.","Keep a thought close to the words that inspired it.","A little time, a quiet corner and the book waiting where you left it.","The next story is already waiting for you."][i]+"</p>";volume.append(sheet);
 }
 const cover=document.createElement("div");cover.className="board";volume.append(cover);
 document.body.append(shell);
 if(!first){const skip=document.createElement("button");skip.textContent="Skip";shell.append(skip);skip.onclick=()=>shell.remove()}
 const w=volume.clientWidth,h=volume.clientHeight,scale=w/Math.max(1,r.width);
 image.style.transform="scale("+scale+")";
 const duration=motionTime(3000);
 const timing={duration,fill:"forwards",easing:"linear"};
 const start=volume.getBoundingClientRect();
 volume.animate([{transform:"rotateX(9deg) rotateY(-26deg) rotateZ(4deg)"},{transform:"translateX(25%) scale(.76)",offset:.3},{transform:"translateX(25%) scale(.76)",offset:.76},{transform:"translate("+(r.x-start.x)+"px,"+(r.y-start.y)+"px) scale("+1/scale+")"}],timing);
 [...volume.children].slice(1).reverse().forEach((page,i)=>{
  const delay=i?duration*(.22+i*.077):0;
  const frames=[0,.16,.38,.6,.82,1].map(t=>({transform:"rotateY("+(-172*t)+"deg) skewY("+(i?Math.sin(Math.PI*t)*3:0)+"deg)",filter:"brightness("+(1-.26*Math.sin(Math.PI*t))+")"}));
  page.animate(frames,{delay,duration:duration*(i?.21:.27),easing:"ease-in-out",fill:"forwards"});
 });
 shell.animate([{opacity:1},{opacity:1,offset:.91},{opacity:0}],timing).finished.then(()=>{shell.remove();if(first)tourStart()});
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
 if(first||db.everyOpening){
  localStorage.setItem("readify-welcome","1");requestAnimationFrame(()=>requestAnimationFrame(()=>playIntro(first)));
 }
});
