const {webkit,chromium,devices}=require("playwright");
const assert=require("node:assert/strict");
const url=require("node:url").pathToFileURL(require("node:path").resolve("web-preview/reader.html")).href;
(async()=>{
 require("node:fs").mkdirSync("test-results",{recursive:true});
 for(const engine of [webkit,chromium]){
  const browser=await engine.launch(engine===chromium?{channel:"msedge"}:{});
  try{
   const page=await browser.newPage(devices[engine===chromium?"Pixel 5":"iPhone 13"]);
   await page.goto(url);
   assert.equal(await page.evaluate(()=>{
    const b={...db.books[0],turns:200,aging:true,corners:0};
    const worn=patina(b,"spine");
    return !!worn&&worn===patina(b,"spine")&&worn!==patina({...b,corners:100},"spine")&&!patina({...b,aging:false},"spine");
   }),true);
   const measurements=await page.evaluate(()=>{
    const b=db.books[0];
    return ["Paperback","Hardcover","Leather"].map(binding=>volumeDepth({...b,binding}));
   });
   assert.ok(measurements[0]<measurements[1]&&measurements[1]<measurements[2]);
   for(const [width,height] of [[393,852],[852,393],[1024,768]]){
    await page.setViewportSize({width,height});
    await page.evaluate(()=>viewBook(db.books[0].id));
    await page.waitForTimeout(480);
    const header=await page.locator("dialog:has(.inspectBinding)>.row button").evaluateAll(nodes=>nodes.map(n=>n.getBoundingClientRect().x));
    const stage=await page.locator(".stage").boundingBox();
    const buttons=await page.locator("dialog aside").boundingBox();
    console.log(engine.name(),width,header,stage.x,buttons.y+buttons.height);
    await page.screenshot({path:"test-results/volume-"+engine.name()+width+".png",scale:"css"});
    assert.ok(header[0]<width*.22&&header[1]>width*.65);
    assert.ok(buttons.y+buttons.height<=height);
    await page.click(".inspectBinding");
    await page.waitForSelector("#acceptBinding",{state:"attached"});
    await page.evaluate(()=>modal.close());
   }
  }finally{await browser.close()}
 }
})().catch(e=>{console.error(e);process.exitCode=1});
