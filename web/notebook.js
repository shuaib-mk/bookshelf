let noteTools=false,quotesOnly=false;
function journal(){
 return `<div class="notebook"><div class=row><h1 class=grow>Notes</h1><button aria-label="Search and export notes" aria-expanded="${noteTools}" onclick="noteTools=!noteTools;if(!noteTools){noteQuery=notesFilter='';quotesOnly=false}render()">${noteTools?'×':icon('search')}</button></div>
 ${noteTools?`<button onclick="backup('md',notesFilter)">Export Markdown</button>
 <select onchange="notesFilter=this.value;render()"><option value="">All books</option>${db.books.map(b=>'<option value="'+esc(b.id)+'" '+(b.id===notesFilter?'selected':'')+'>'+esc(b.title)+'</option>').join('')}</select>
 <input placeholder="Search notes" oninput="noteQuery=this.value;$('#cards').innerHTML=cards()" value="${esc(noteQuery)}">
 <button onclick="quotesOnly=!quotesOnly;render()">${quotesOnly?'All entries':'Quotes only'}</button>`:''}
 <div id=cards>${cards()}</div></div>
 ${book()?'<button class=writeEntry aria-label="New entry" onclick="addNote()">'+icon('edit')+'</button>':''}`;
}
function cards(){
 const pins=[],booksById=new Map(db.books.map(book=>[book.id,book])),query=noteQuery.trim().toLowerCase();
 const items=db.notes.map((n,i)=>{
  const b=booksById.get(n.id);
  if((notesFilter&&notesFilter!==n.id)||(quotesOnly&&n.kind!=='Quote')||!(n.text+' '+b?.title).toLowerCase().includes(query))return '';
  const html=`<div class=slip data-index="${i}" onpointerdown="pullNote(event,this)">
  <button class=excerpt aria-expanded=false onclick="expandNote(this)">
  <span class=byline><i dir=auto>${esc(b?.title||'Notes')}</i>${+n.page>0?'p. '+Number(n.page):''}</span>
  <span class=ruled><span dir=auto>${esc(n.text||'')}</span>${b?.author?'<em>— '+esc(b.author)+'</em>':''}</span></button>
  <div class=noteExtras><div>${esc(n.date||'')}${n.image?'<img alt="Note photo" src="'+esc(n.image)+'">':''}
  <div class=row><button onclick="pinEntry(this.closest('.slip'))">${n.pinnedAt?"Unpin":"Pin"}</button><button onclick="addNote(${i})">Edit entry</button>
  ${b?`<button onclick="poster(db.notes[${i}].text,find(db.notes[${i}].id))">Share</button>`:''}
  <button onclick="askUser('Delete entry?').then(ok=>{if(ok){db.notes.splice(${i},1);save();render()}})">Delete</button></div></div></div></div>`
  if(!n.pinnedAt)return html;
  pins.push({html,time:n.pinnedAt});return '';
 }).join('');
 if(pins.length)return '<div class="pinRail" style="--count:'+Math.min(3,pins.length)+'">'+pins.sort((a,b)=>b.time-a.time).map(p=>p.html).join('')+'</div><div class="regularStack">'+items+'</div>';
 return items||`<div class=slip><button class=excerpt ${book()?'onclick="addNote()"':'disabled'}><span class=byline>Notes</span><span class=ruled><span>${db.notes.length?'No matching notes.':'Keep a passage you want to revisit.'}</span><em>— ${book()?'Write a note':'Add a book first'}</em></span></button></div>`;
}
function expandNote(button){
 const card=button.closest('.slip');
 if(card.dragged)return;
 if(card.closest('.pinRail'))return inspectPin(card);
 if(card.closest('.pinModal'))return card.closest('dialog').close();
 button.setAttribute('aria-expanded',card.classList.toggle('expanded'));
}
function paperFlight(card,from){
 const end=card.getBoundingClientRect();
 if(!end.width||!end.height||!from.width||!motionTime(480))return;
 const x=from.left-end.left+(from.width-end.width)/2,y=from.top-end.top+(from.height-end.height)/2;
 const sx=from.width/end.width,sy=from.height/end.height;
 const pose=getComputedStyle(card).transform;
 const step=(t,lift)=>({transform:'translate('+x*t+'px,'+(y*t-lift)+'px) scale('+(1+(sx-1)*t)+','+(1+(sy-1)*t)+') '+(pose==='none'?'':pose)});
 return card.animate([step(1,0),{...step(.64,18),offset:.24},{...step(-.018,0),offset:.76},step(0,0)],{duration:motionTime(520),easing:'cubic-bezier(.32,.05,.22,1)'});
}
function pinEntry(card){
 const index=+card.dataset.index,n=db.notes[index],wasPinned=!!n.pinnedAt;
 const source=card.getBoundingClientRect();
 const area=$('#cards');
 const old=new Map([...area.querySelectorAll('.slip')].map(node=>[node.dataset.index,node.getBoundingClientRect()]));
 card.closest('dialog')?.close();
 n.pinnedAt=wasPinned?0:Date.now();
 save();
 area.innerHTML=cards();
 const dest=area.querySelector('[data-index="'+index+'"]');
 if(!dest)return;
 dest.scrollIntoView({block:"nearest",inline:"nearest",behavior:"instant"});
 for(const node of area.querySelectorAll('.slip')){
  const box=old.get(node.dataset.index);
  if(node!==dest&&box&&box.bottom>=0&&box.top<innerHeight)paperFlight(node,box);
 }
 const ghost=dest.cloneNode(true),box=dest.getBoundingClientRect();
 if(!wasPinned&&area.querySelectorAll('.pinRail .slip').length>1)ghost.classList.add('paperFlight');
 ghost.style.cssText='position:fixed;pointer-events:none;z-index:9999;margin:0;left:'+box.left+'px;top:'+box.top+'px;width:'+box.width+'px;height:'+box.height+'px;overflow:hidden;transform:none;--angle:0deg';
 document.body.append(ghost);
 dest.style.visibility='hidden';
 const land=()=>{
  ghost.remove();dest.style.visibility='';
  if(!wasPinned&&dest.isConnected){
   dest.classList.add('stamped');
   navigator.vibrate?.(16);
  }
 };
 const flight=paperFlight(ghost,source);
 if(flight)flight.finished.then(land,land);else land();
}
function inspectPin(card){
 const dialog=document.createElement("dialog");
 dialog.className="pinModal";
 const full=card.cloneNode(true);
 full.classList.add("expanded");
 full.querySelector(".excerpt").setAttribute('aria-expanded','true');
 dialog.append(full);
 dialog.addEventListener('close',()=>dialog.remove(),{once:true});
 dialog.onclick=e=>{if(e.target===dialog)dialog.close()};
 dialog.addEventListener('click',e=>{
  if(e.target.closest('.noteExtras button')&&e.target.closest('button').textContent!=='Unpin')dialog.close();
 },true);
 document.body.append(dialog);dialog.showModal();
 paperFlight(full,card.getBoundingClientRect());
}
function pullNote(e,card){
 if(!e.isPrimary||!e.target.closest('.excerpt'))return;
 card.oncontextmenu=event=>event.preventDefault();
 const pinned=!!db.notes[card.dataset.index].pinnedAt;
 card.dragged=false;
 const timer=setTimeout(()=>{card.dragged=true;if(card.isConnected)pinEntry(card)},530);
 let drop=0;
 card.onpointermove=move=>{
  const dx=move.clientX-e.clientX,dy=move.clientY-e.clientY;
  if(!card.dragged&&Math.hypot(dx,dy)<7)return;
  clearTimeout(timer);
  if(!card.dragged&&(pinned?Math.abs(dx)>Math.abs(dy):Math.abs(dy)>Math.abs(dx)))return;
  card.dragged=true;
  card.setPointerCapture(e.pointerId);
  drop=pinned?Math.max(0,dy):0;
  const offset=54*Math.tanh((pinned?drop:dx)/100);
  card.style.transition='none';
  card.style.transform=(pinned?'translateY(':'translateX(')+offset+'px) rotate('+(offset/11)+'deg) rotate(var(--angle))';
 };
 card.onpointerleave=card.onpointercancel=card.onpointerup=event=>{
  clearTimeout(timer);card.onpointermove=null;
  if(event.type==='pointerup'&&drop>48)return pinEntry(card);
  card.style.transition=card.style.transform='';
  setTimeout(()=>card.dragged=false,0);
 };
}
