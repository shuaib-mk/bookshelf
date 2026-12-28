const {webkit,chromium}=require("playwright");
const assert=require("node:assert/strict");
(async()=>{
 for(const engine of [chromium,webkit]){
  const browser=await engine.launch(engine===chromium?{channel:"msedge"}:{});
  try{
   const page=await browser.newPage({viewport:{width:412,height:866}});
   const errors=[];
   page.on("pageerror",e=>errors.push(e.message));
   await page.route("http://localhost:9123/**",r=>r.request().isNavigationRequest()?r.fulfill({path:"web-preview/reader.html",contentType:"text/html"}):r.abort());
   await page.addInitScript(()=>localStorage.setItem("readify-welcome","1"));
   await page.goto("http://localhost:9123/");
   const results=await page.evaluate(()=>{
    const books=[{title:"الأَيَّـام",author:"طه حسين",isbn:"978-1-23456789-0"},{title:"Emma",author:"Jane Austen"}];
    window.fetch=async url=>{
     const term=new URL(url).searchParams.get("q").includes("old")?"old":"new";
     await new Promise(resolve=>setTimeout(resolve,term==="old"?900:10));
     return Response.json({response:{numFound:1,docs:[{identifier:term,title:term}]}});
    };
    exploreShelf();
    return ["حسين الايام","٩٧٨١٢٣٤٥٦٧٨٩٠","aus em"].map(q=>rankShelf(books,q)[0].title);
   });
   assert.deepEqual(results,["الأَيَّـام","الأَيَّـام","Emma"]);
   const field=page.locator("#archiveSearch input[type=search]");
   await field.fill("old");await page.waitForTimeout(410);await field.fill("new");
   await page.waitForSelector("#hits strong");
   await page.waitForTimeout(900);
   assert.equal(await page.locator("#hits strong").textContent(),"new");
   await field.fill("");
   assert.equal(await page.locator("#hits").textContent(),"");
   await page.evaluate(()=>modal.close());
   await page.waitForTimeout(500);
   await page.evaluate(()=>{
    const b=db.books[0];b.paperText="هذا كتاب باللغة العربية وفيه قصص وحكايات جميلة. ".repeat(500);
    b.paperOffset=0;b.paperIndex=0;showPaper(b);
   });
   await page.waitForSelector("#leaf");
   await page.waitForTimeout(700);
   const tap=async (id,f)=>{const box=await page.locator(id).boundingBox();await page.mouse.click(box.x+box.width*f,box.y+box.height*.5)};
   const number=()=>page.locator("#folioNumber").textContent().then(s=>parseInt(s));
   assert.equal(await number(),1);
   await tap("#leaf",.12);
   await page.waitForFunction(()=>parseInt(document.querySelector("#folioNumber").textContent)===2);
   await page.evaluate(()=>[...document.querySelectorAll("#readingPrefs button")].find(b=>b.textContent==="Two pages").click());
   await page.waitForSelector("#spreadView");
   await page.waitForTimeout(400);
   await tap("#spreadView",.15);
   await page.waitForFunction(()=>parseInt(document.querySelector("#folioNumber").textContent)===4);
   await tap("#spreadView",.85);
   await page.waitForFunction(()=>parseInt(document.querySelector("#folioNumber").textContent)===2);
   assert.deepEqual(errors,[]);
   console.log(engine.name(),"live search, delayed responses and RTL page turns passed");
  }finally{await browser.close()}
 }
})().catch(e=>{console.error(e);process.exitCode=1});
