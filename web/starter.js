const newShelf=!db.shelfEditionVersion&&!window.initialData&&!localStorage.getItem("q04ti-shelf")&&!localStorage.getItem("folio");
if(newShelf){
 const order=[11,16,113,236,55,45,120,74,76,521,215,829,2701,1342,158,105,161,141,121,514,1260,768,174,84,345,43,209,1661,2852,244,35,36,5230,159,46,1400,730,766,98,1184,1257,135,1399,2600,2554,28054,996,2265,205,60];
 const colors=["#284E46","#6F3434","#233D59","#865132","#384D41","#542E42","#3A4953","#976A33"];
 const accents={3:["pothos",89],11:["globe",90],19:["clock",83],27:["bust",97],36:["camera",73],44:["cat",83]};
 const items=[];
 order.forEach((n,i)=>{
  const b=db.books.find(b=>b.archiveId===n);if(!b)return;
  const j=[0,7,0,1,3,0,2,8,0,6,4,0][i%12];
  Object.assign(b,{jacketStyle:j,color:colors[i%8],spineMaterial:["Leather","Paper","Cloth","Linen","Cloth","Cloth","Paper","Cloth","Linen"][j]});
  if(accents[i]){const [d,size]=accents[i];items.push({key:"studio-"+d,d,size})}
  items.push({ids:[b.id],key:b.id,face:[11,1342,1661,1400,2600].includes(n)});
 });
 Object.assign(db,{layouts:{"All books":{items,hidden:[],preset:1}},homeDecor:["fern",""],decor:[],light:false,defaultPreset:1});
}
