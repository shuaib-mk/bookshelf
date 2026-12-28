const prefix="shelf-preview-"+self.registration.scope+"-";
const version=prefix+"VERSION";
const files=FILES;
self.addEventListener("message",event=>{if(event.data==="activate")self.skipWaiting()});
self.addEventListener("install",event=>event.waitUntil((async()=>{
  const cache=await caches.open(version);
  for(let i=0;i<files.length;i+=6)
    await cache.addAll(files.slice(i,i+6).map(file=>new Request(new URL(file,self.registration.scope),{cache:"reload"})));
})()));
self.addEventListener("activate",event=>event.waitUntil((async()=>{
  for(const key of await caches.keys()) if(key.startsWith(prefix)&&key!==version) await caches.delete(key);
  await self.clients.claim();
})()));
self.addEventListener("fetch",event=>{
  const url=new URL(event.request.url);
  if(event.request.method!=="GET"||!url.href.startsWith(self.registration.scope))return;
  const file=url.href.slice(self.registration.scope.length).split("?")[0]||"index.html";
  if(files.includes(file))event.respondWith(caches.open(version).then(c=>c.match(file)).then(hit=>hit||fetch(event.request)));
});
