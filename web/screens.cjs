const {chromium,webkit,devices}=require("playwright"),fs=require("fs"),{pathToFileURL}=require("url");
(async()=>{
 const dir="test-results/";
 fs.mkdirSync(dir,{recursive:true});
 const names=["home","library","reading","notes","stats","settings","edit","book","room","explore","details","binding"];
 const refs=["vtab0","finalShelf","vtab2","vtab3","vtab4","nativeSettingsNew","nativeInput","nativeVolume","uioptions"];
 for(const engine of [chromium,webkit]){
  const browser=await engine.launch(engine===chromium?{channel:"msedge"}:{});
  try{
   const page=await browser.newPage(devices[engine===chromium?"Pixel 5":"iPhone 13"]);
   page.on("pageerror",e=>{console.error(e);process.exitCode=1});
   await page.addInitScript(()=>localStorage.setItem("readify-welcome","1"));
 await page.goto(pathToFileURL(require("path").resolve("web-preview/reader.html")).href);
   for(const [i,name] of names.entries()){
    await page.evaluate(i=>{
     modal.close();
     if(i<5)go(i);
     else [settings,()=>edit(),()=>viewBook(db.books[0].id),webRoom,()=>libraryExplore(),()=>detail(db.books[0].id),()=>bindingPanel(db.books[0])][i-5]();
    },i);
    await page.waitForTimeout(460);
    await page.screenshot({path:dir+engine.name()+name+".png",scale:"css"});
   }
   if(engine===webkit){
    for(let start=0;start<names.length;start+=4){
     const c=await browser.newPage({viewport:{width:800,height:1220}});
     const src=n=>fs.existsSync(dir+n+".png")?'<img src="data:image/png;base64,'+fs.readFileSync(dir+n+".png").toString("base64")+'">':'<div></div>';
     await c.setContent('<style>body{margin:0;display:grid;grid-template-columns:repeat(4,200px);background:#333}img,div{object-fit:contain;width:200px;height:405px}</style>'+["","chromium","webkit"].flatMap(prefix=>names.slice(start,start+4).map((n,i)=>src(prefix?prefix+n:refs[start+i]))).join(""));
     await c.screenshot({path:dir+"comparison"+start+".png"});
    }
   }
  }finally{await browser.close()}
 }
})().catch(e=>{console.error(e);process.exitCode=1});
