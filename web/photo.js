async function cropShelf(input){
 const file=input.files[0];if(!file)return;
 const image=new Image(),url=URL.createObjectURL(file);
 image.src=url;
 try{await image.decode()}catch{return askUser("Choose another image.","OK","")}
 finally{URL.revokeObjectURL(url)}
 const row=main.querySelector(".shelf"),frame=row?.getBoundingClientRect();
 const ratio=frame?.height?frame.width/frame.height:Math.min(innerWidth*.94,960)/213;
 const shelf=layout();
 pop("Fit shelf photo",'<canvas id=cropPreview style="width:100%;touch-action:none"></canvas><label>Zoom<input id=cropZoom type=range min=1 max=6 step=.01 value=1></label><button id=resetCrop>Reset crop</button><button onclick="webRoom()">Cancel</button><button id=useCrop>Use photo</button>');
 const target=$("#cropPreview"),c=target.getContext("2d"),slider=$("#cropZoom");
 target.width=1280;target.height=Math.round(1280/ratio);
 const {width:w,height:h}=target;
 let x=0,y=0,pinch=0;
 const points=new Map();
 function draw(){
  const scale=Math.max(w/image.width,h/image.height)*slider.value;
  const dw=image.width*scale,dh=image.height*scale;
  x=Math.max((w-dw)/2,Math.min((dw-w)/2,x));y=Math.max((h-dh)/2,Math.min((dh-h)/2,y));
  c.drawImage(image,(w-dw)/2+x,(h-dh)/2+y,dw,dh);
 }
 function distance(){const [a,b]=points.values();return Math.hypot(a.clientX-b.clientX,a.clientY-b.clientY)}
 target.onpointerdown=e=>{target.setPointerCapture(e.pointerId);points.set(e.pointerId,e);if(points.size===2)pinch=distance()};
 target.onpointermove=e=>{
  const last=points.get(e.pointerId);if(!last)return;points.set(e.pointerId,e);
  if(points.size===2){const next=distance();slider.value*=next/Math.max(1,pinch);pinch=next}
  else{x+=(e.clientX-last.clientX)*w/target.clientWidth;y+=(e.clientY-last.clientY)*h/target.clientHeight}
  draw();
 };
 target.onpointerup=target.onpointercancel=e=>points.delete(e.pointerId);
 slider.oninput=draw;$("#resetCrop").onclick=()=>{x=y=0;slider.value=1;draw()};
 $("#useCrop").onclick=()=>{
  const previous=shelf.photo;
  shelf.preset=5;
  shelf.photo=target.toDataURL("image/jpeg",.88);
  try{save()}catch{shelf.photo=previous;return}
  render();webRoom();
 };
 draw();
}
function finishShelf(row,s){
 if(s.preset==null&&!s.photo&&db.defaultPreset)s={...s,preset:db.defaultPreset};
 const photo=(s.preset==null||s.preset===5)&&s.photo?.startsWith("data:image/");
 const design=s.preset>=1&&s.preset<=4;
 row.style.removeProperty("--walnut");
 if(design)row.style.setProperty("--walnut","url(shelf_collection.webp)");
 row.style.setProperty("--woodPosition",design?((s.preset-1)%2*100)+"% "+(s.preset>2?100:0)+"%":"center");
 row.style.setProperty("--woodSize",design?"200% 200%":"100% 100%");
 if(photo)row.style.setProperty("--walnut",'url("'+s.photo+'")');
 const base=s.wood||"#484848";
 row.style.setProperty("--tint",/^#[\da-f]{6}$/i.test(base)?base:"#484848");
 row.style.setProperty("--colorAmount",String((s.colorAmount??0)/100));
 row.style.setProperty("--bright",String(.5+(s.lightAmount??50)/100));
 row.style.setProperty("--mono",photo||design?0:1);
}
function previewFinish(){
 const s=layout();
 s.wood=$("#woodTone").value;s.colorAmount=+$("#woodAmount").value;s.lightAmount=+$("#woodLight").value;
 for(const row of document.querySelectorAll(".case .shelf"))finishShelf(row,s);
}
