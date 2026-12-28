const fs=require("node:fs"),hash=require("node:crypto").createHash("sha256");
const out="web-preview/",assets="native/src/main/assets/",files=[];
function emit(name,data){
 fs.mkdirSync(require("node:path").dirname(out+name),{recursive:true});
 fs.writeFileSync(out+name,data);hash.update(name).update(data);files.push(name);
}
for(const [folder,prefix,ext] of [["native/src/main/res/raw/","",".wav"],[assets+"decor/","decor/",".png"]])
 for(const f of fs.readdirSync(folder).filter(f=>f.endsWith(ext)))emit(prefix+f,fs.readFileSync(folder+f));
for(const [name,source] of Object.entries({"barcode.js":"dist/iife/reader/index.js","barcode.wasm":"dist/reader/zxing_reader.wasm","barcode-license.txt":"LICENSE"}))
 emit(name,fs.readFileSync("node_modules/zxing-wasm/"+source));
emit("decor/land.geojson",fs.readFileSync(assets+"decor/land.geojson"));
const drawables="native/src/main/res/drawable-nodpi/";
for(const name of ["shelf_collection","support_forest","bookends","bound_readify","week_bindings","note_paper","note_clip"])emit(name+".webp",fs.readFileSync(drawables+name+".webp"));
emit("decor/hourglass.webp",fs.readFileSync(assets+"decor/hourglass.webp"));
emit("gutenberg.tsv.gz",fs.readFileSync(assets+"gutenberg.tsv.gz"));
emit("fflate.js",fs.readFileSync("web/node_modules/fflate/umd/index.js"));
for(const file of ["pdf","pdf.worker"])emit(file+".mjs",fs.readFileSync("web/node_modules/pdfjs-dist/legacy/build/"+file+".min.mjs"));
for(const pkg of ["fflate","pdfjs-dist"])emit(pkg+"-license.txt",fs.readFileSync("web/node_modules/"+pkg+"/LICENSE"));
emit("glass.bin",fs.readFileSync(assets+"glass.bin"));
const books=require("../"+assets+"archive.json").map(b=>{
 const path="books/"+b.archiveId;
 const text=fs.readFileSync(assets+path+".txt","utf8");
 emit(path+".txt",text);emit(path+".jpg",fs.readFileSync(assets+path+".jpg"));
 return {...b,paperOffset:require("./edition.cjs").opening(b,text),total:b.estimatedPages,image:path+".jpg"};
});
const head='<script src="fflate.js"></script><link rel="manifest" href="app.webmanifest"><link rel="apple-touch-icon" href="icon.png"><meta name="theme-color" content="#151515"><script defer src="install.js"></script>';
const read=name=>fs.readFileSync("web/"+name,"utf8");
emit("install.html",read("index.html").replace("<!--install-->",head));
let html=require("../build.cjs");
function patch(key,value){
 const next=html.replace(key,()=>value);
 if(html===next)throw Error("Missing web integration point "+key);
 html=next;
}
patch("</style>",read("room.css")+read("standard.css")+"</style>");
patch("decor: [ornament(4, 26)]",'decor: ["bonsai"]');
patch("const w = Math.min(53, Math.max(15, 8 + (b.total || 220) * 0.087));","const w = volumeDepth(b);");
patch('function backup(kind = "json", id = "") {',`async function backup(kind = "json", id = "") {
  if(kind==="json"){
   try{download(JSON.stringify(await portableLibrary()),kind)}
   catch(err){alert("Could not complete backup. "+err.message)}
   return;
  }`);
patch('        db = v;','        await restorePortable(v);');
patch('!/^\\w+$/.test(b.id) || !b.title','!b.title');
patch("round: (b.round || 1) + 1,", "round: (b.round || 1) + 1, paperIndex:0, paperOffset:0, progressText:0, furthest:0, visitedOffsets:[],");
patch(' maxlength=1000000',' maxlength=16777216');
patch('f.size > 4000000','f.size > volumeLimit');
patch('t.length > 1000000','t.length > volumeLimit');
patch('under one million characters','up to 16 MiB');
patch('$("#startPaper").onclick = () => {','$("#startPaper").onclick = async () => {');
patch('        b.paperText = text;',`        if(text.length>1000000){
          const key="local_"+uid();
          try{await archiveStore(key,text)}catch{return alert("Could not save text. Check free storage and retry.")}
          b.textKey=key;b.offlineText=true;
          Object.defineProperty(b,"paperText",{value:text,configurable:true,writable:true,enumerable:false});
        }else{
          delete b.paperText;delete b.textKey;delete b.offlineText;b.paperText=text;
        }`);
patch("function scheduleSync() {\n  stamp();",`function scheduleSync(changedBook) {
  if(changedBook){
   const meta=db.versions??={},key="books/"+changedBook.id,hash=fingerprint(changedBook);
   if(meta[key]?.hash!==hash)meta[key]={hash,time:Math.max(Date.now(),(meta[key]?.time||0)+1)};
  }else stamp();`);
require("./inspection.cjs")(patch);
patch('${jacket(b, "image")}</div><div class=back>${jacket(b, "back")}</div>', '${jacket(b, "image")}${patina(b,"image")}</div><div class=back>${jacket(b, "back")}${patina(b,"back")}</div>');
patch("function room() {","function room() { return webRoom();");
patch(": esc(x.d)",`: studio.includes(x.d) ? '<img class=studioItem draggable=false src="'+studioURL(x.d)+'">' : esc(x.d)`);
patch("if (x.d) {","if (x.d) { if(studio.includes(x.d))return inspectStudio(source,x.d);");
patch("chosenBooks().slice(0, 8)","homeQueue()");
patch('options(["All books", ...statuses, ...collections(), ...new Set(db.logs','options(["Reading & up next","All books", ...statuses, ...collections(), ...new Set(db.logs');
patch('if (i === 1 && tab === 0) {\n    filter = db.chosen || "";','if (i === 1 && tab === 0) {\n    filter = "";');
patch('<button onclick="pause()">${t.start ? "Pause" : "Resume"}</button>', '<button ${t.limit&&elapsed()>=t.limit?"hidden":""} onclick="pause()">${t.start ? "Pause" : "Resume"}</button>');
patch('<div id=clock>', '<div class=sessionGlass><img src="decor/hourglass.webp" alt="Reading hourglass"></div><div id=clock>');
patch('<button onclick="companion()">Reading companion</button>','<button onclick="room()">Customize</button>');
patch('<h1 class=grow>Library</h1>','<h1 class=grow>Library</h1><button onclick="room()">Style</button><button onclick="edit()">＋</button>');
patch('Style</button>', 'Style</button><button onclick="libraryExplore()">Explore</button>');
patch("function width(b) {","function width(b) { return webWidth(b);");
patch("128 + (Math.abs(fingerprint(b.id)) % 30)",'(b.binding==="Paperback"?121:132)+Math.floor(editionSeed(b)/137)%41');
patch("space += w + 5;","space += w + (x.d?5:.8);");
patch('space + w + 5 > max','space + w > max');
patch('class="binding ${flat', 'data-edition="${editionSeed(b)%5}" class="binding ${flat');
patch('>${b.spine ?', '><i class=grain style="${fabric(b)}"></i>${b.spine ?');
patch('<div class=side>${jacket(b, "spine")}', '<div class=side>${jacket(b, "spine")}<i class=grain style="${fabric(b)}"></i>');
patch('<button id=turn>Spine</button>', '<button id=turn>Spine</button><button onclick="bindingPanel(book())">Binding</button>');
patch('<div class=menu><button onclick="modal.close();toggleEdit()">','<div class=menu><button onclick="gravityMap()">Reading gravity</button><button onclick="modal.close();toggleEdit()">');
patch('q04ti editions','Shelf editions');
patch("<title>",head+"<title>");
patch(/books: \[\s*"The Secret Garden[\s\S]*?  logs: \[\],/,"books: structuredClone(bundledCatalog), logs: [],");
patch("function openPaper(b, edit = false) {",["glass.js","patina.js","jackets.js","objects.js","photo.js","instruments.js","room.js","gravity.js","gallery.js","portable.js","memories.js","collection.js","bench.js","handling.js","binding.js","explore.js","stock.js","print.js","entrance.js","archive.js"].map(read).join("\n"));
patch("  let pendingFrame;",read("gestures.js").replace("/* spread surface */",()=>read("spread.js"))+"\n"+read("margins.js")+"\n"+read("desk.js")+"\n"+read("ink.js")+"\n  let pendingFrame;");
patch("function dismissSheet() {", 'function dismissSheet() { if($("#spreadView"))return $(".spreadExit").click(); if($("#leaf")&&returnSpot){playStock("cover_close");return viewBook(current,returnSpot.key)}');
patch("let db = JSON.parse(",read("upgrade.js")+"\nconst bundledCatalog="+JSON.stringify(books)+";\nlet db = JSON.parse(");
patch("let tab = 1,", "upgradeLibrary(db,bundledCatalog);let tab = [0,1,2,3,4].includes(db.launchTab)?db.launchTab:1,");
patch('  trackChanges();','  shelfHistory.record(); if(readingOnly===true&&current&&find(current))scheduleSync(find(current));else trackChanges();');
patch('}, reader.</h1>', '}, ${esc(db.readerName||"reader")}.</h1>');
patch("][tab]();","][tab](); syncHome();");
patch('<form onsubmit="event.preventDefault();(db.goals', '<button onclick="personalize()">Personalize</button><form onsubmit="event.preventDefault();(db.goals');
patch('duration: toDetails ? 395 : 380','duration: motionTime((toDetails ? 395 : 380)*bookMass(b))');
patch('duration: 390,','duration: motionTime(390),');
patch('const reduced = matchMedia("(prefers-reduced-motion:reduce)").matches;', 'const reduced = !motionTime(310);');
patch('preview ? (commit?470:280)', 'preview ? motionTime(commit?470:280)');
patch("const angle = (y * Math.PI) / 180;", "const angle = (y * Math.PI) / 180; projectFaces(m,y,x,z);jacketFinish(m,b);");
patch('m.style.transition = "transform 235ms ease-out";','m.style.transition = "transform "+motionTime(235)+"ms ease-out";');
patch('onclick="go(2)">▶ Read now','onclick="readSelected()">▶ Read now');
patch('onclick="go(2)">Read</button>','onclick="readSelected()">Read</button>');
patch('onclick="logEntry()">Manual log</button>', 'onclick="logEntry()">Manual log</button><button onclick="readSelected()">Read</button>');
patch('<input type=month value="${month}" onchange="if(this.value){month=this.value;render()}">','<div class=row><button aria-label="Previous month" onclick="stepMonth(-1)">‹</button><span>${new Date(month+"-01T12:00:00").toLocaleString(undefined,{month:"long",year:"numeric"})}</span><button aria-label="Next month" onclick="stepMonth(1)">›</button></div>');
patch('    c.font = face;', '    pageFinish(c,b,n,W/leaf.clientWidth,opts.night);c.font = face;');
patch('    return sheet;', `    c.globalAlpha=1;drawMarks(c,n);
    if(b.folds?.some(at=>at>=offsets[n*rows]&&at<(offsets[(n+1)*rows]??Infinity))){
     const w=W/leaf.clientWidth*34;
     c.fillStyle=opts.night?"#47433c":"#c7bea9";c.beginPath();c.moveTo(W-w,0);c.lineTo(W-w,w);c.lineTo(W,w);c.fill();
    }
    return sheet;`);
patch('b.paperOffset = offsets[index * rows];','b.paperOffset = offsets[index * rows];recordTurn(b,index,count);');
patch(/    x = 0;\s+z = 1;\s+y = deg [^;]+;\s+m.style.transition = [^;]+;\s+pose\(\);/,`    const end=deg+360*Math.round((y-deg)/360);
    const ax=x,ay=y,az=z,now=performance.now(),ms=motionTime(235);
    m.style.transition="none";
    cancelAnimationFrame(poseFrame);
    function rotateFrame(time){
      if(!m.isConnected)return;
      const t=ms?Math.min(1,Math.max(0,(time-now)/ms)):1;
      const u=1-(1-t)**3;
      x=ax*(1-u);y=ay+(end-ay)*u;z=az+(1-az)*u;
      pose();if(t<1)poseFrame=requestAnimationFrame(rotateFrame);
    }
    rotateFrame(now);`);
patch('    s.setPointerCapture(e.pointerId);','    cancelAnimationFrame(poseFrame);poseFrame=0;s.setPointerCapture(e.pointerId);');
patch('<button type=button onclick="editPhotos()">Book photos', '<label>ISBN scan<input type=file id=isbnPhoto accept="image/*" onchange="readISBN(this.files[0])"></label><button type=button onclick="editPhotos()">Book photos');
patch('<button onclick="room()">Customize room</button>', '<button onclick="room()">Shelf appearance</button><button onclick="personalize()">Home, lighting & motion</button><button onclick="room();document.querySelector(&quot;.studio&quot;).scrollIntoView()">Add decor</button>${layout().hidden.length?\'<button onclick="layout().hidden=[];save();render();modal.close()">Restore hidden items</button>\':""}');
patch('<button onclick="room()">Style</button>','');
patch('<button class=icon aria-label="Arrange books"', '<button class=icon aria-label="Shelf appearance" onclick="room()">◐</button><button class=icon aria-label="Arrange books"');
patch('<div id=filters ${query', '<div id=filters ${query.trim()');
patch('<input id=search type=search', '<button onclick="exploreShelf()">Internet Archive</button><input id=search type=search');
patch('onclick="logEntry(true)">Finish session</button>', 'onclick="logEntry(true)">Finish session</button><button onclick="readSelected()">Read</button>');
patch('<details><summary>Sound & clock</summary>${ambience()}</details>','<div class=ambient>${ambience()}</div>');
patch('<details><summary>Literary clock</summary><h3 id=literary>${literary()}</h3></details>', '<p id=literary>${literary()}</p>');
patch('function spine(b, flat = false) {', `function spine(b, flat = false) {
 if(!flat&&!b.spine){
  const w=webWidth(b),h=b.height?Math.max(110,Math.min(175,b.height*.7)):(b.binding==="Paperback"?121:132)+Math.floor(editionSeed(b)/137)%41;
  return '<div class="binding edition" style="width:'+w+'px;height:'+h+'px;--c:'+esc(b.color)+'">'+printedSpine(b,w,h)+patina(b,'spine')+'<i class="grain" style="'+fabric(b)+'"></i></div>';
 }`);
patch('<div class=side>${jacket(b, "spine")}', '<div class=side>${b.spine?jacket(b,"spine"):printedSpine(b,webWidth(b),150)}${patina(b,"spine")}');
patch('<button onclick="gravityMap()">Reading gravity</button>', '<button data-install onclick="installShelf()">Install Shelf</button><button onclick="gravityMap()">Reading gravity</button>');
patch('<button onclick="personalize()">Personalize</button>', '<button data-install onclick="installShelf()">Install Shelf</button><button onclick="personalize()">Personalize</button>');
patch("modal.showModal();", "modal.showModal();window.installButtons?.();");
patch('Math.floor(Math.min(innerWidth * 0.91, 954) * 0.875) - 3','Math.floor((main.clientWidth||Math.min(innerWidth*.91,954))*1.04*.88/shelfScale())-5');
patch('function showShelf(html = false) {\n  let a = db.books.filter(', 'function showShelf(html = false) {\n  let a = rankShelf(db.books,query).filter(');
patch(' &&\n      [b.title, b.author, b.category, b.series]\n        .join(" ")\n        .toLowerCase()\n        .includes(query.toLowerCase()),', ',');
patch('id=search type=search placeholder="Search books and authors"','id=search type=search dir=auto placeholder="Title, author or ISBN"');
patch('if (index + dir < 0 || index + dir >= count)', 'if (index + flow*dir < 0 || index + flow*dir >= count)');
patch('under: pageAt(index + dir)','under: pageAt(index + flow*dir)');
patch('index += d.dir;', 'index += flow*d.dir;');
patch('c.beginPath();c.moveTo(W-w,0);c.lineTo(W-w,w);c.lineTo(W,w);c.fill();','c.beginPath();const outer=flow<0?0:W;c.moveTo(outer-flow*w,0);c.lineTo(outer-flow*w,w);c.lineTo(outer,w);c.fill();');
patch('$("#prevLeaf").onclick = () => settle(start(-1));', 'if(flow<0){document.querySelector(".paperNav").style.flexDirection="row-reverse";$("#prevLeaf").textContent="›";$("#nextLeaf").textContent="‹"}\n  $("#prevLeaf").onclick = () => settle(start(-flow));');
patch('$("#nextLeaf").onclick = () => settle(start(1));','$("#nextLeaf").onclick = () => settle(start(flow));');

patch(html.slice(html.indexOf("function journal()"),html.indexOf("function addNote(i = -1)")),read("notebook.js")+"\n");
patch('<div class=model style="--depth:', '<div class=model data-rtl="${(b.bindingFlow??readingFlow(b.paperText||b.title||\'\',b.language))<0}" style="--depth:');
patch("GLASS_VERTEX_SOURCE",JSON.stringify(fs.readFileSync(assets+"glass.vert","utf8")));
patch("GLASS_FRAGMENT_SOURCE",JSON.stringify(fs.readFileSync(assets+"glass.frag","utf8")));
require("./standard.cjs")(patch,read);
html=html.replaceAll("q04ti Shelf","Readify").replaceAll("Install Shelf","Install Readify");
emit("index.html",html);
emit("reader.html",html);
for(const file of ["app.webmanifest","install.js","icon.png","icon192.png"])emit(file,fs.readFileSync("web/"+file));
const worker=read("worker.js");
fs.writeFileSync(out+"worker.js",worker.replace("VERSION",hash.update(worker).digest("hex")).replace("FILES",JSON.stringify(files)));
