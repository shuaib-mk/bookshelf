const {webkit,chromium}=require("playwright");
const assert=require("node:assert/strict"),fs=require("node:fs");
const text=process.env.SHELF_TEST_VOLUME?fs.readFileSync(process.env.SHELF_TEST_VOLUME,"utf8"):"كتاب ".repeat(240000);
(async()=>{
 for(const engine of [chromium,webkit]){
  const browser=await engine.launch(engine===chromium?{channel:"msedge"}:{});
  try{
   const page=await browser.newPage();
   await page.route("http://localhost:9123/**",r=>r.request().isNavigationRequest()?r.fulfill({path:"web-preview/reader.html",contentType:"text/html"}):r.abort());
   await page.addInitScript(()=>localStorage.setItem("readify-welcome","1"));
 await page.goto("http://localhost:9123/");
   await page.evaluate(body=>{
    window.fetch=async url=>url.includes("advancedsearch")?Response.json({response:{numFound:1,docs:[{identifier:"fixture",title:"Volume"}]}}):url.includes("metadata")?Response.json({metadata:{},files:[{name:"book_djvu.txt",size:body.length}]}):new Response(body);
    exploreShelf();
   },text);
   await page.fill("#archiveSearch input[type=search]","Book");
   await page.click("#archiveSearch button");
   await page.click("#hits button:last-child");
   await page.waitForSelector('#hits button:text("Saved offline")');
   assert.equal(await page.evaluate(async()=>archiveStore(db.books.at(-1).id)),text);
   await page.evaluate(()=>{db.books.at(-1).paperText="My edited text";exploreShelf()});
   await page.fill("#archiveSearch input[type=search]","Book");
   await page.click("#archiveSearch button");
   await page.click("#hits button:last-child");
   await page.waitForSelector(".model");
   assert.equal(await page.evaluate(()=>db.books.at(-1).paperText),"My edited text");
   console.log(engine.name(),text.length,"characters and repeat import passed");
  }finally{await browser.close()}
 }
})().catch(e=>{console.error(e);process.exitCode=1});
