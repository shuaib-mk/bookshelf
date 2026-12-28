const fs=require("node:fs"),assert=require("node:assert/strict"),{chromium}=require("playwright");
fs.mkdirSync("test-results",{recursive:true});
const server=require("node:http").createServer((req,res)=>{
 const path=new URL(req.url,"http://localhost").pathname;
 if(!/^\/shelf\/(?:books\/|decor\/)?[\w.-]*$/.test(path)){res.writeHead(404).end();return}
 const name=path.slice(7)||"index.html";
 const type={js:"application/javascript",wasm:"application/wasm",html:"text/html",png:"image/png",jpg:"image/jpeg",webmanifest:"application/manifest+json",wav:"audio/wav"};
 res.setHeader("Content-Type",type[name.split(".").pop()]||"text/plain");
 if(!fs.existsSync("web-preview/"+name)){res.writeHead(404).end();return}
 fs.createReadStream("web-preview/"+name).pipe(res);
});
server.listen(0,"127.0.0.1",async()=>{
 const url="http://127.0.0.1:"+server.address().port+"/shelf/";
 let browser;
 try{
  const executablePath=process.env.BRAVE_PATH||"C:/Program Files/BraveSoftware/Brave-Browser/Application/brave.exe";
  const brave=fs.existsSync(executablePath);
  browser=await chromium.launchPersistentContext("",brave?{executablePath}:{channel:"msedge"});
  const p=await browser.newPage();await p.setViewportSize({width:1916,height:980});
  const errors=[];
  p.on("pageerror",err=>{errors.push(err.message);console.error(err.message)});
  const cdp=await p.context().newCDPSession(p);
  await cdp.send("Page.enable");
  await p.addInitScript(()=>localStorage.setItem("readify-welcome","1"));
 await p.goto(url);
  await p.waitForFunction(()=>!!navigator.serviceWorker.controller);
  const manifest=await cdp.send("Page.getAppManifest");
  const install=await cdp.send("Page.getInstallabilityErrors");
  console.log(brave?"Brave desktop":"Edge desktop",manifest.url,manifest.errors,install.installabilityErrors);
  assert.equal(manifest.url,url+"app.webmanifest");
  assert.deepEqual(install.installabilityErrors,[]);
  assert.equal(await p.evaluate(()=>units(db.books).flatMap(u=>u.ids||[]).length),50);assert.equal(await p.locator(".unit .binding").count(),45);
  await p.screenshot({path:"test-results/shelf-brave.png"});
  await p.setViewportSize({width:393,height:852});
  await p.waitForTimeout(400);
  await p.screenshot({path:"test-results/shelf-mobile.png"});
  await p.evaluate(async()=>{
   const response=await fetch("./index.html");if(!response.ok)throw Error("No index");
  });
  const legacy=await browser.newPage();
  await legacy.goto(url+"install.html");await legacy.setContent(require("../build.cjs").replace("<script>","<script>window.initialData='null';</script><script>"));
  const previous=await legacy.evaluate(()=>JSON.parse(JSON.stringify(db)));
  assert.equal(previous.books.length,8);
  previous.notes.push({id:"sample0",text:"My saved note",kind:"Note"});
  await p.evaluate(old=>localStorage.setItem("q04ti-shelf",JSON.stringify(old)),previous);
  await p.context().setOffline(true);
  await p.reload();
  console.log(await p.evaluate(()=>[db.books.length,db.decor[0].slice(0,12),db.books[0].archiveId]));
  assert.equal(await p.evaluate(()=>db.books.length),50);
  assert.equal(await p.evaluate(()=>db.notes[0].text),"My saved note");
  assert.equal(await p.evaluate(()=>db.decor[0]),"bonsai");
  await p.evaluate(()=>{save();viewBook("sample0")});
  await p.locator(".stage ~ aside button").filter({hasText:"Read"}).click();
  await p.waitForSelector("#leaf");
  await p.reload();assert.equal(await p.evaluate(()=>db.books.length),50);
  assert.deepEqual(errors,[]);
  console.log("Offline restart and legacy migration passed");
 }catch(err){console.error(err);process.exitCode=1}
 finally{await browser?.close();server.close()}
});
