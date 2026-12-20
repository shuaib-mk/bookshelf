function openPaper(b, edit = false) {
  if (b.paperText || !b.offlineText && !Number.isInteger(b.archiveId)) return enterReader(b, edit);
  const target = modal.querySelector(".stage");
  const button = modal.querySelector("#hide")?.previousElementSibling;
  if (button) { button.disabled = true; button.textContent = "Opening…"; }
  (b.offlineText ? archiveStore(b.textKey||b.id) : fetch("books/"+b.archiveId+".txt").then(response=>{
    if (!response.ok) throw Error();
    return response.text();
  })).then(text=>{
    if(!text)throw Error();
    if (!modal.open || !target?.isConnected) return;
    // Keep bundled text outside JSON backups and localStorage. User edits persist.
    b.bindingFlow=readingFlow(text,b.language);
    Object.defineProperty(b,"paperText",{configurable:true,get:()=>text,set(value){
      Object.defineProperty(this,"paperText",{value,writable:true,enumerable:true,configurable:true});
    }});
    enterReader(b,edit);
  }).catch(()=>{
    if(button?.isConnected){button.disabled=false;button.textContent="Retry";}
  });
}
function readingFlow(text,language){
 if(/^(?:ar|ara|arabic|العربية|fa|fas|ur|urd|he|heb)(?:$|[,-])/i.test(String(language||"").trim()))return -1;
 let score=0;
 for(let k=0;k<8;k++){
  const start=Math.floor(Math.max(0,text.length-1024)*k/8);
  for(const ch of text.slice(start,start+1024)){
   if(/\p{L}/u.test(ch))score+=/[\u0590-\u08ff\ufb1d-\ufefc]/u.test(ch)?-1:1;
  }
  if(text.length<=1024)break;
 }
 return score<0?-1:1;
}
function searchKey(value){
 return String(value||"").normalize("NFKD").toLowerCase().replace(/[\p{M}ـ]/gu,"").replace(/[ىی]/g,"ي").replace(/ک/g,"ك").replace(/[٠-٩۰-۹]/g,x=>String(x.charCodeAt(0)%16)).replace(/[^\p{L}\p{N}]+/gu," ").trim();
}
const shelfIndex=new WeakMap();
function rankShelf(books,input){
 if(!input.trim())return books;
 const q=searchKey(input),terms=q.split(" "),compact=q.replaceAll(" ","");
 if(!q)return [];
 const found=[];
 for(const b of books){
  const fields=[b.title,b.author,b.isbn,b.category,b.series,b.tags,b.publisher,b.year].join("\n");
  let e=shelfIndex.get(b);
  if(!e||e.fields!==fields){
   e={fields,title:searchKey(b.title),author:searchKey(b.author),isbn:searchKey(b.isbn).replaceAll(" ",""),words:searchKey(fields).split(" ")};
   shelfIndex.set(b,e);
  }
  const score=e.title===q||e.isbn===compact?0:e.title.startsWith(q)?1:e.author.startsWith(q)||e.isbn.startsWith(compact)?2:e.title.includes(q)||e.author.includes(q)?3:terms.every(t=>e.words.some(w=>w.startsWith(t)))?4:terms.every(t=>e.words.some(w=>w.includes(t)))?5:6;
  if(score<6)found.push({b,score});
 }
 return found.sort((a,b)=>a.score-b.score).map(x=>x.b);
}
function showPaper(b, edit = false) {
 const flow=readingFlow(b.paperText||"",b.language);
