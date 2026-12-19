const {webkit,chromium,devices}=require("playwright");
const {PNG}=require("pngjs");
const assert=require("node:assert/strict");
const url=require("node:url").pathToFileURL(require("node:path").resolve("web-preview/reader.html")).href;
(async()=>{
 for(const engine of [webkit,chromium]){
  const browser=await engine.launch(engine===chromium?{channel:"msedge"}:{});
  try{
   const page=await browser.newPage(devices[engine===chromium?"Pixel 5":"iPhone 13"]);
   await page.goto(url);
   await page.evaluate(()=>viewBook(db.books[0].id));
   for(const view of ["initial","backView","turn","frontView"]){
    if(view!=="initial")await page.locator("#"+view).click();
    await page.waitForTimeout(480);
    const bounds=await page.locator(view==="turn"?".model .side":".model").boundingBox();
    assert.ok(bounds.width>1);
    const shot=PNG.sync.read(await page.screenshot({scale:"css",clip:{
     x:bounds.x+bounds.width*.25,y:bounds.y+bounds.height*.2,width:bounds.width*.5,height:bounds.height*.6
    }}));
    const levels=new Set();
    for(let i=0;i<shot.data.length;i+=4)levels.add(shot.data[i]);
    console.log(engine.name(),view,levels.size);
    assert.ok(levels.size>30,"Flat or hidden book face");
   }
  }finally{await browser.close()}
 }
})().catch(e=>{console.error(e);process.exitCode=1});
