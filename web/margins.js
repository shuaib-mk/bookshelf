const marginButton=document.createElement("button");
marginButton.textContent="In the margins";
settings.prepend(marginButton);
marginButton.onclick=()=>{
 const panel=document.createElement("dialog");
 panel.innerHTML='<div class=row><h3>In the margins</h3><button aria-label="Close">×</button></div><textarea rows=4 placeholder="Write a note for this page"></textarea><button class=primary>Tuck away</button><div class=passages></div>';
 document.body.append(panel);panel.showModal();
 panel.onclose=()=>panel.remove();
 panel.querySelector("button").onclick=()=>panel.close();
 const field=panel.querySelector("textarea");
 panel.querySelector(".primary").onclick=()=>{
  if(!field.value.trim())return field.focus();
  (b.online?b.online.notes:db.notes).unshift({id:b.id,kind:"Note",text:field.value.trim(),date:day(),page:index+1,offset:offsets[index*rows]});
  save();panel.close();tools(false);
 };
 for(const note of (b.online?b.online.notes:db.notes).filter(n=>n.id===b.id)){
  const el=document.createElement("button");
  const target=note.offset==null?Math.max(0,(+note.page||1)-1):Math.floor(Math.max(0,offsets.findLastIndex(x=>x<=note.offset))/rows);
  el.textContent="Page "+(target+1)+" · "+note.text;
  el.onclick=()=>{jump(target);panel.close();tools(false)};
  panel.querySelector(".passages").append(el);
 }
};
const locationControl=document.createElement("input");
locationControl.type="range";locationControl.min=1;locationControl.max=count;locationControl.value=index+1;
locationControl.setAttribute("aria-label","Go to page");
locationControl.oninput=()=>{$("#folioNumber").textContent=locationControl.value+" / "+count};
locationControl.onchange=()=>jump(+locationControl.value-1);
settings.prepend(locationControl);
const locationObserver=new MutationObserver(()=>{locationControl.max=count;if(document.activeElement!==locationControl)locationControl.value=index+1});
locationObserver.observe($("#folioNumber"),{childList:true});
modal.addEventListener("close",()=>locationObserver.disconnect(),{once:true});
