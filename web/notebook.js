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
 const items=db.notes.map((n,i)=>{
  const b=find(n.id);
  if((notesFilter&&notesFilter!==n.id)||(quotesOnly&&n.kind!=='Quote')||!(n.text+' '+b?.title).toLowerCase().includes(noteQuery.trim().toLowerCase()))return '';
  return `<div class=slip onpointerdown="pullNote(event,this)">
  <button class=excerpt aria-expanded=false onclick="expandNote(this)">
  <span class=byline><i dir=auto>${esc(b?.title||'Notes')}</i>${+n.page>0?'p. '+Number(n.page):''}</span>
  <span class=ruled><span dir=auto>${esc(n.text||'')}</span>${b?.author?'<em>— '+esc(b.author)+'</em>':''}</span></button>
  <div class=noteExtras><div>${esc(n.date||'')}${n.image?'<img alt="Note photo" src="'+esc(n.image)+'">':''}
  <div class=row><button onclick="addNote(${i})">Edit entry</button>
  ${b?`<button onclick="poster(db.notes[${i}].text,find(db.notes[${i}].id))">Share</button>`:''}
  <button onclick="askUser('Delete entry?').then(ok=>{if(ok){db.notes.splice(${i},1);save();render()}})">Delete</button></div></div></div></div>`
 }).join('');
 return items||`<div class=slip><button class=excerpt ${book()?'onclick="addNote()"':'disabled'}><span class=byline>Notes</span><span class=ruled><span>${db.notes.length?'No matching notes.':'Keep a passage you want to revisit.'}</span><em>— ${book()?'Write a note':'Add a book first'}</em></span></button></div>`;
}
function expandNote(button){
 const card=button.closest('.slip');
 if(card.dragged)return;
 button.setAttribute('aria-expanded',card.classList.toggle('expanded'));
}
function pullNote(e,card){
 if(!e.isPrimary||!e.target.closest('.excerpt'))return;
 card.dragged=false;
 card.onpointermove=move=>{
  const dx=move.clientX-e.clientX;
  if(!card.dragged&&Math.abs(dx)<7)return;
  card.dragged=true;
  card.setPointerCapture(e.pointerId);
  const offset=54*Math.tanh(dx/100);
  card.style.transition='none';
  card.style.transform='translateX('+offset+'px) rotate('+(offset/11)+'deg) rotate(var(--angle))';
 };
 card.onpointerleave=card.onpointercancel=card.onpointerup=()=>{
  card.onpointermove=null;
  card.style.transition=card.style.transform='';
  setTimeout(()=>card.dragged=false,0);
 };
}
