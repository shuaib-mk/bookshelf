// Upgrade the eight sample records once. Keep original identifiers wherever a
// note, loan, stack, timer or other saved record might refer to them.
function upgradeLibrary(db,editions){
 if(db.shelfEditionVersion===1)return;
 const legacy=db.books.some(b=>/^sample[0-7]$/.test(b.id));
 if(legacy&&!db.books.some(b=>b.archiveId)){
  const remaining=new Map(editions.map(b=>[b.title,b]));
  for(const b of db.books){
   const edition=remaining.get(b.title);
   if(!edition||edition.author!==b.author)continue;
   remaining.delete(b.title);
   b.archiveId=edition.archiveId;b.archiveKey=edition.archiveKey;
   b.image||=edition.image;b.binding||=edition.binding;
   if(!b.paperText&&b.paperOffset==null)b.paperOffset=edition.paperOffset;
   if(b.demo){
    b.format=edition.format;b.color=edition.color;
    if(!b.page)b.total=edition.total;
    b.demo=false;
   }
  }
  // The Odyssey is outside this catalog. Retain it whenever it has user data.
  db.books=db.books.filter(b=>!(b.id==="sample6"&&b.demo&&b.title==="The Odyssey"&&
   !b.page&&!b.image&&!b.paperText&&!b.spine&&!b.back&&!b.review&&!b.rating&&!b.borrower&&
   b.status==="Want to read"&&b.author==="Homer"&&b.total===541&&
   !JSON.stringify({...db,books:null}).includes('"sample6"')));
  db.books.push(...remaining.values());
  const old=ornament(4,26);
  db.decor=db.decor.map(d=>d===old?"bonsai":d);
  for(const l of Object.values(db.layouts||{}))for(const slot of l?.items||[])if(slot.d===old)slot.d="bonsai";
 }
 db.shelfEditionVersion=1;
}
