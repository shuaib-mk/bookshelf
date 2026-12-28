const {webkit,chromium}=require("playwright"),assert=require("node:assert/strict");
const url=require("node:url").pathToFileURL(require("node:path").resolve("web-preview/reader.html")).href;
(async()=>{
 for(const engine of [chromium,webkit]){
  const browser=await engine.launch(engine===chromium?{channel:"msedge"}:{});
  try{
   const p=await browser.newPage({viewport:{width:393,height:852}});
   const errors=[];p.on("pageerror",e=>{errors.push(e.message);console.log(e.message)});
   await p.goto(url);
   await p.evaluate(()=>{go(0);go(3);go(2);go(1)});
   await p.waitForFunction(()=>!outgoingTab,null,{timeout:4000});
   assert.ok(await p.evaluate(()=>!outgoingTab));
   for(const rtl of [false,true]){
    await p.evaluate(()=>viewBook(db.books[0].id));
    await p.waitForTimeout(700);
    await p.evaluate(rtl=>{
     const b=db.books[0];b.paperText=(rtl?"هذا كتاب فيه قصص جميلة عن البحر. ":"The ship sailed across a quiet sea. ").repeat(500);
     b.language=rtl?"ar":"en";b.paperOffset=0;
     enterReader(b,false);
    },rtl);
    await p.waitForTimeout(80);
    assert.ok(await p.evaluate(()=>!!document.querySelector("#leaf")?.style.transform));
    await p.waitForTimeout(510);
    await p.screenshot({path:"test-results/open-"+engine.name()+rtl+".png"});
    if(rtl)await p.mouse.click(200,420);
    await p.waitForTimeout(rtl?150:1600);
    assert.equal(await p.evaluate(()=>document.querySelector("#leaf").style.transform),"");
    await p.evaluate(()=>modal.close());
   }
   await p.emulateMedia({reducedMotion:"reduce"});
   await p.evaluate(()=>{go(4);go(0)});
   assert.ok(await p.evaluate(()=>!outgoingTab));
   assert.deepEqual(errors,[]);
   console.log(engine.name(),"switch, opening, RTL interruption and reduced motion passed");
  }finally{await browser.close()}
 }
})().catch(e=>{console.error(e);process.exitCode=1});
