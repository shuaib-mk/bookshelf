const {chromium}=require("playwright"),assert=require("node:assert/strict");
(async()=>{
 const b=await chromium.launch({channel:"msedge"});
 try{
  for(const fallback of [false,true]){
   const p=await b.newPage({serviceWorkers:"block"});
   if(fallback)await p.addInitScript(()=>{
    const fn=HTMLCanvasElement.prototype.getContext;
    HTMLCanvasElement.prototype.getContext=function(t,...args){return t==="webgl"?null:fn.call(this,t,...args)};
   });
   await p.route("http://localhost/**",route=>{
    const file=new URL(route.request().url()).pathname.slice(1);
    if(!/^(decor\/|books\/)?[a-zA-Z0-9._-]+$/.test(file))return route.abort();
    return route.fulfill({path:"web-preview/"+file});
   });
   await p.addInitScript(()=>localStorage.setItem("readify-welcome","1"));
   await p.goto("http://localhost/reader.html");
   await p.locator('.studioItem[src*="bust"]').click();
   await p.waitForTimeout(900);
   const state=await p.evaluate(()=>({supported:!!document.createElement("canvas").getContext("webgl"),mesh:!!document.querySelector(".reliefView"),opacity:getComputedStyle(document.querySelector(".objectView img")).opacity}));
   console.log(state);
   assert.equal(state.mesh,!fallback);
   assert.equal(state.opacity,fallback?"1":"0");
   await p.close();
  }
 }finally{await b.close()}
})();
