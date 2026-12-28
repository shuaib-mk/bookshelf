const {webkit,chromium}=require("playwright"),assert=require("node:assert/strict"),fs=require("node:fs");
(async()=>{
 for(const engine of [chromium,webkit]){
  const browser=await engine.launch(engine===chromium?{channel:"msedge"}:{});
  try{
   const p=await browser.newPage({viewport:{width:393,height:852}});
   p.setDefaultTimeout(8000);
   const errors=[];
   p.on("pageerror",e=>{errors.push(e.message);console.log(e.stack)});
   await p.route("**/*",route=>{
    const u=new URL(route.request().url()),name=u.pathname.slice(1)||"index.html";
    if(u.hostname==="archive.org"){
     if(name.includes("advancedsearch"))return route.fulfill({json:{response:{numFound:1,docs:[{identifier:"test",title:"Stream"}]}}});
     if(name.includes("metadata"))return route.fulfill({json:{metadata:{},files:[{name:"book_djvu.txt",size:80000}]}});
     if(name.includes("download"))return route.fulfill({body:"A streamed chapter with quiet words. ".repeat(3000),contentType:"text/plain"});
    }
    if(u.hostname==="localhost"&&/^(decor\/|books\/)?[\w.-]+$/.test(name)&&fs.existsSync("web-preview/"+name))return route.fulfill({path:"web-preview/"+name,...(name.endsWith(".mjs")?{contentType:"text/javascript"}:{})});
    return route.abort();
   });
   await p.goto("http://localhost:9431/");
   await p.waitForSelector(".tour");
   assert.equal(await p.locator(".film").count(),0);
   assert.equal(await p.evaluate(()=>typeof playIntro),"undefined");
   await p.click(".tour button");
   await p.waitForTimeout(400);
   await p.screenshot({path:"test-results/current-"+engine.name()+".png"});
   assert.equal(await p.evaluate(()=>db.books.length),50);
   await p.evaluate(()=>{go(0);db.chosen="All books";render()});
   await p.getByText("Edit Home decor",{exact:true}).click();
   const original=await p.evaluate(()=>JSON.stringify(db.layouts));
   for(let i=0;i<2;i++){
    await p.click("#homeTools button");
    await p.locator(".studio button").filter({hasText:"jade"}).click();
   }
   assert.equal(await p.evaluate(()=>accentList().length),3);
   const firstKey=await p.evaluate(()=>homeDraft[0].key);
   const start=await p.locator(".editing .unit").first().boundingBox();
   const end=await p.locator(".editing .unit").nth(2).boundingBox();
   await p.mouse.move(start.x+start.width/2,start.y+start.height/2);
   await p.mouse.down();
   await p.mouse.move(end.x+end.width/2,end.y+end.height/2,{steps:10});
   await p.mouse.up();
   assert.equal(await p.evaluate(()=>placeHome(accentList())[2].key),firstKey);
   await p.locator("#homeTools").getByText("Remove").click();
   assert.equal(await p.evaluate(()=>accentList().length),2);
   await p.click("#homeTools button");await p.locator(".studio button").first().click();
   assert.equal(await p.evaluate(()=>JSON.stringify(db.layouts)),original);
   await p.getByText("Done",{exact:true}).click();
   await p.waitForSelector("main [data-stop]");
   await p.evaluate(()=>{go(4);settings()});
   assert.equal(await p.locator(".coffee").getAttribute("href"),"https://buymeacoffee.com/q04ti");
   await p.evaluate(()=>exploreShelf());
   await p.selectOption("#provider","pg");
   await p.fill("#archiveSearch input[type=search]","Pride and Prejudice");
   await p.waitForSelector("#hits article",{timeout:15000});
   await p.selectOption("#provider","ia");
   await p.fill("#archiveSearch input[type=search]","Stream");
   await p.click("#archiveSearch button");
   await p.getByText("Read online",{exact:true}).click();
   await p.waitForSelector("#leaf");
   await p.evaluate(()=>document.querySelector("#nextLeaf").click());
   await p.waitForTimeout(600);
   await p.evaluate(()=>[...document.querySelectorAll("#readingPrefs button")].find(b=>b.textContent==="Two pages").click());
   await p.waitForSelector("#spreadView");await p.click(".spreadExit");
   await p.evaluate(()=>dismissSheet());
   await p.waitForSelector("#archiveSearch");
   assert.equal(await p.evaluate(()=>db.books.length),50);
   assert.ok(!await p.evaluate(()=>JSON.stringify(db).includes("A streamed chapter")));
   const pages=await p.evaluate(async()=>{
    const zip=fflate.zipSync(Object.fromEntries(Object.entries({
     "META-INF/container.xml":'<container><rootfile full-path="book.opf"/></container>',
     "book.opf":'<package><manifest><item id="one" href="1.xhtml"/></manifest><spine><itemref idref="one"/></spine></package>',
     "1.xhtml":'<html xmlns="http://www.w3.org/1999/xhtml"><body>Chapter</body></html>'
    }).map(([k,v])=>[k,fflate.strToU8(v)])));
    const el=document.createElement("div"),epub=await epubBook(new Blob([zip]));
    epub.draw(0,el);const chapter=el.firstChild.srcdoc.includes("Chapter");epub.dispose();
    const lines=["%PDF-1.4","1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj","2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj","3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 100 100] /Resources << >> >> endobj"];
    const body=lines.join("\n")+"\n";
    const offsets=[1,2,3].map(i=>String(body.indexOf(i+" 0 obj")).padStart(10,"0")+" 00000 n ").join("\n");
    const pdf=await pdfBook(new Blob([body+"xref\n0 4\n0000000000 65535 f \n"+offsets+"\ntrailer << /Size 4 /Root 1 0 R >>\nstartxref\n"+body.length+"\n%%EOF"]));
    await pdf.draw(0,el);await pdf.dispose();return [chapter,el.firstChild.width];
   });
   assert.deepEqual(pages,[true,100]);
   assert.ok(await p.evaluate(async()=>{
    const b=db.books[0];b.documentKey="fixture";b.documentType="pdf";
    await documentFile("fixture",new Blob(["%PDF-example"]));
    const snapshot=await portableLibrary();
    await documentFile("fixture",null);await restorePortable(snapshot);
    return db.books[0].documentKey!=="fixture"&&(await (await documentFile(db.books[0].documentKey)).text())==="%PDF-example";
   }));
   assert.deepEqual(errors,[]);
   console.log(engine.name(),"standard passed");
  }finally{await browser.close()}
 }
})().catch(e=>{console.error(e);process.exitCode=1})
