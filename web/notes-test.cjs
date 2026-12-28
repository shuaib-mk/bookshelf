const {webkit,chromium}=require("playwright");
const assert=require("node:assert/strict");
(async()=>{
 for(const engine of [chromium,webkit]){
  const browser=await engine.launch(engine===chromium?{channel:"msedge"}:{});
  try{
   const page=await browser.newPage({viewport:{width:412,height:866}});
   const errors=[];
   page.on("pageerror",e=>errors.push(e.message));
   await page.route("**/*",r=>{
    const file=new URL(r.request().url()).pathname.slice(1)||"reader.html";
    return /^(?:decor\/)?[a-zA-Z_0-9.-]+$/.test(file)&&require("fs").existsSync("web-preview/"+file)?r.fulfill({path:"web-preview/"+file}):r.abort();
   });
   await page.addInitScript(()=>localStorage.setItem("readify-welcome","1"));
 await page.goto("http://localhost:9123/");
   await page.evaluate(()=>{
    db.notes=["I am not afraid of storms, for I am learning how to sail my ship.","I am no bird and no net ensnares me. I am a free human being with an independent will.","You must be the best judge of your own happiness."].map((text,i)=>({text,kind:"Quote",page:143+i,id:db.books.find(b=>b.title===["Little Women","Jane Eyre","Pride and Prejudice"][i]).id}));
    go(3);
   });
   await page.waitForTimeout(700);
   await page.screenshot({path:"test-results/notes-"+engine.name()+".png"});
   const first=page.locator(".excerpt").first();
   await first.click({timeout:3000});
   assert.equal(await first.getAttribute("aria-expanded"),"true");
   await page.click(".notebook button[aria-label]");
   await page.fill('[placeholder="Search notes"]',"storms");
   assert.equal(await page.locator(".excerpt").count(),1);
   assert.equal(await page.evaluate(()=>modelMarkup({...db.books[0],language:"ara"}).includes('data-rtl="true"')),true);
   await page.click(".notebook button[aria-label]");
   await page.evaluate(()=>{db.notes.push({...db.notes[0],text:"Fourth note"},{...db.notes[0],text:"Fifth note"});render()});
   page.setDefaultTimeout(4000);
   for(let i=1;i<=4;i++){
    const item=page.locator(".slip:not(.paperFlight)").filter({hasText:"Pin"}).last();
    await item.locator(".excerpt").click();
    await item.getByRole("button",{name:"Pin",exact:true}).click();
    await page.waitForTimeout(650);
    assert.equal(await page.locator(".pinRail .slip").count(),i);
   }
   await page.screenshot({path:"test-results/pins-"+engine.name()+".png"});
   await page.locator(".pinRail .excerpt").first().click();
   await page.locator(".pinModal button").filter({hasText:"Unpin"}).click();
   await page.waitForTimeout(650);
   assert.equal(await page.locator(".pinRail .slip").count(),3);
   const box=await page.locator(".pinRail .excerpt").first().boundingBox();
   await page.mouse.move(box.x+20,box.y+12);await page.mouse.down();
   await page.mouse.move(box.x+20,box.y+88,{steps:15});await page.mouse.up();
   await page.waitForTimeout(650);
   assert.equal(await page.locator(".pinRail .slip").count(),2);
   const regular=page.locator(".regularStack .excerpt").first();
   await regular.hover();await page.mouse.down();await page.waitForTimeout(750);await page.mouse.up();
   await page.waitForTimeout(630);
   assert.equal(await page.locator(".pinRail .slip").count(),3);
   await page.evaluate(()=>{db.chosen="";go(0)});
   await page.waitForTimeout(300);
   assert.equal(await page.locator('[aria-label="Home shelf"]').evaluate(n=>n.options[n.selectedIndex].text),"Reading & up next");
   assert.ok(await page.evaluate(()=>homeQueue().every(b=>statuses.slice(0,2).includes(b.status))&&homeQueue().filter(b=>b.status===statuses[0]).length<=4));
   await page.evaluate(()=>{db.timer={ms:300000,limit:600000,start:0,id:db.books[0].id};go(2)});
   await page.waitForTimeout(450);
   await page.screenshot({path:"test-results/sand-"+engine.name()+".png"});
   assert.equal(await page.locator(".sessionGlass canvas").count(),1);
   assert.ok(await page.locator(".sessionGlass img").evaluate(el=>el.naturalWidth>0));
   const snapshot=()=>page.locator(".sessionGlass canvas").evaluate(c=>c.toDataURL());
   // Let the surface settle against gravity before comparing stationary frames.
   await page.waitForFunction(()=>{
    const canvas=document.querySelector(".sessionGlass canvas");
    if(!canvas)return false;
    const next=canvas.toDataURL();
    const same=next===window.priorGlass;
    window.priorGlass=next;
    return same;
   },null,{polling:240,timeout:9000});
   const paused=await snapshot();
   await page.waitForTimeout(150);assert.equal(await snapshot()===paused,true);
   await page.evaluate(()=>{db.timer.start=Date.now();readingGlass()});
   await page.waitForTimeout(750);assert.equal(await snapshot()===paused,false);
   if(await page.locator(".sessionGlass.live").count()){
    await page.click(".sessionGlass");
    await page.waitForSelector(".sessionGlass.lifted");
    await page.waitForTimeout(620);
    await page.screenshot({path:"test-results/lift-"+engine.name()+".png"});
    await page.mouse.move(170,400);await page.mouse.down();await page.mouse.move(255,495,{steps:10});await page.mouse.up();
    await page.mouse.click(10,68);
    await page.waitForTimeout(1700);
    assert.equal(await page.locator(".sessionGlass.lifted").count(),0);
    console.log(engine.name(),"WebGL lifted");
   }else console.log(engine.name(),"canvas fallback");
   await page.evaluate(()=>{go(1);webRoom()});
   await page.click(".designs button:nth-child(3)");
   await page.waitForTimeout(500);
   assert.equal(await page.evaluate(()=>layout().preset),2);
   await page.screenshot({path:"test-results/design-"+engine.name()+".png"});
   assert.deepEqual(errors,[]);
   console.log(engine.name(),"Notes and binding passed");
  }finally{await browser.close()}
 }
})();
