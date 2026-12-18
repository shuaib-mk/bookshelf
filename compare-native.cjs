const {chromium}=require('playwright');
(async()=>{const browser=await chromium.launch({channel:"msedge"});try{
const page=await browser.newPage({viewport:{width:390,height:772}});
await page.goto(require("url").pathToFileURL(require("path").resolve("q04ti-shelf.html")).href)
for(const i of [0,1,2,3,4,'settings','edit']){
await page.evaluate(i=>{document.querySelector('dialog').close();typeof i==='number'?go(i):window[i]()},i)
await page.waitForTimeout(650)
await page.screenshot({path:'test-results/orig'+i+'.png'})
console.log(i,(await page.locator("body").innerText()).replace(/\s+/g,' ').slice(0,550))
}
}finally{await browser.close()}})()
