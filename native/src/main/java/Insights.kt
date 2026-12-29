package app.q04ti.shelf.compose
import androidx.activity.compose.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextOverflow
import androidx.activity.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import org.json.*
import kotlinx.coroutines.*
import kotlin.math.*

import java.time.LocalDate
import java.time.YearMonth
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import java.io.File
import androidx.core.content.FileProvider
import androidx.compose.foundation.lazy.grid.*

fun report(lib:Library,year:Int):String{
 val sessions=lib.data.readingActivity().filter{it.str("date").startsWith(year.toString())}
 val completed=finishedIn(lib.books,year)
 return "$year in books\n\n${completed.size} books finished\n${sessions.sumOf{it.optInt("pages")}} pages read\n${sessions.durationLabel()} of reading\n${sessions.map{it.str("date")}.distinct().size.let{if(it==1)"1 reading day" else "$it reading days"}}\n\n"+completed.joinToString("\n"){it.str("title")}
}
fun streak(logs:List<JSONObject>):Pair<Int,Int>{
 val dates=logs.mapNotNull{runCatching{LocalDate.parse(it.str("date"))}.getOrNull()}.distinct().sorted()
 var last:LocalDate?=null;var current=0;var best=0
 for(day in dates){current=if(day.minusDays(1)==last)current+1 else 1;best=maxOf(current,best);last=day}
 return (if(last?.isBefore(LocalDate.now().minusDays(1))!=false)0 else current) to best
}
fun shareText(ctx:android.content.Context,text:String){
 ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"Share"))
}
fun shareCard(ctx:android.content.Context,art:BookArt,title:String,body:String,books:List<JSONObject>){
 val out=Bitmap.createBitmap(1080,1440,Bitmap.Config.ARGB_8888)
 val c=android.graphics.Canvas(out);c.drawColor(0xff161616.toInt())
 val p=android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply{typeface=art.font;color=android.graphics.Color.WHITE;textSize=56f}
 c.drawText(title.take(34),65f,125f,p)
 p.textSize=43f
 val layout=android.text.StaticLayout.Builder.obtain(body,0,body.length,p,950).setMaxLines(if(books.isEmpty())18 else 6).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
 c.save();c.translate(65f,202f);layout.draw(c);c.restore()
 books.take(12).forEachIndexed{i,b->val x=58+(i%6)*162;val y=680+i/6*279;c.drawBitmap(art.face(b,"image"),null,android.graphics.Rect(x,y,x+146,y+221),null)}
 p.textSize=35f;c.drawText("Readify",65f,1368f,p)
 val file=File(ctx.cacheDir,"reading-card.png");file.outputStream().use{out.compress(Bitmap.CompressFormat.PNG,100,it)}
 val uri=FileProvider.getUriForFile(ctx,ctx.packageName+".files",file)
 ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),"Share image"))
}
@Composable fun Insights(lib:Library){
 var month by remember{mutableStateOf(YearMonth.now())}
 val year=month.year
 val activity=remember(lib.books,lib.logs){lib.data.readingActivity()}
 val entries=remember(activity,month){val prefix=month.toString();activity.filter{it.str("date").startsWith(prefix)}}
 val byDate=remember(entries){entries.groupBy{it.str("date")}}
 val completed=remember(lib.books,year){finishedIn(lib.books,year)}
 val ctx=LocalContext.current;val art=artLocal.current
 val (current,best)=remember(activity,java.time.LocalDate.now()){streak(activity)}
 val goal=lib.data.optJSONObject("goals")?.optInt(year.toString(),lib.data.optInt("goal",20))?:lib.data.optInt("goal",20)
 var detail by remember{mutableStateOf("")}
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
 TextButton({month=month.minusMonths(1)}){Text("‹")}
 Title(month.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy")),22)
 TextButton({month=month.plusMonths(1)}){Text("›")}
 }
 Title("$year in books",24)
 var editGoal by remember{mutableStateOf(false)}
 var wrapped by remember{mutableStateOf(false)}
 PanelCard{
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
 Box(Modifier.clickable(onClickLabel="Edit annual goal"){editGoal=true},contentAlignment=Alignment.Center){
 val fraction by animateFloatAsState((completed.size.toFloat()/max(1,goal)).coerceIn(0f,1f),tween(550),label="Annual goal")
 CircularProgressIndicator(progress={fraction},modifier=Modifier.size(84.dp),strokeWidth=7.dp,color=Color.White,trackColor=Color.DarkGray)
 Text("${completed.size}/$goal",fontSize=13.sp)
 }
 Column(Modifier.weight(1f)){Text("Annual goal",fontWeight=FontWeight.SemiBold);Hint(if(completed.size>=goal)"Goal reached" else "${goal-completed.size} books to go")}
 Action("Edit"){editGoal=true}
 }
 Hint("$current ${if(current==1)"day" else "days"} in a row · Best streak $best")
 PageStats(lib)
 PickerButton("Play $year Wrapped"){wrapped=true}
 }
 if(editGoal){
 var input by remember{mutableStateOf(goal.toString())}
 ShelfDialog(onDismissRequest={editGoal=false},title={Title("$year goal",23)},text={Field("Books",input){input=it}},confirmButton={
 TextButton({
 val goals=(lib.data.optJSONObject("goals")?:JSONObject()).with(year.toString() to input.toInt())
 lib.save(lib.data.with("goals" to goals));editGoal=false
 },enabled=(input.toIntOrNull()?:0) in 1..9999){Text("Save")}
 },dismissButton={DialogAction({editGoal=false}){Text("Cancel")}})
 }
 if(wrapped){
 val slides=report(lib,year).substringAfter("\n\n").substringBefore("\n\n").lines()+completed.map{it.str("title")}
 var index by remember{mutableIntStateOf(0)}
 ShelfDialog(onDismissRequest={wrapped=false},title={Title("$year in books",24)},text={Column{
 Meter((index+1f)/slides.size)
 AnimatedContent(index,label="Year in books"){n->
 Column(Modifier.padding(vertical=18.dp)){
 completed.getOrNull(n-4)?.let{book->Pic(book,false,Modifier.size(120.dp,180.dp)){ };Spacer(Modifier.height(16.dp))}
 Title(slides[n],28)
 }
 }
 }},confirmButton={TextButton({if(index==slides.lastIndex)wrapped=false else index++}){Text(if(index==slides.lastIndex)"Done" else "Next")}},dismissButton={TextButton({if(index==0)wrapped=false else index--}){Text(if(index==0)"Close" else "Previous")}})
 }
 Disclosure("Reading totals & formats"){Breakdown(lib)}
 Title("Calendar",24)
 Row(Modifier.fillMaxWidth()){for(day in listOf("S","M","T","W","T","F","S"))Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Hint(day)}}
 val start=month.atDay(1).dayOfWeek.value%7
 for(week in 0 until (start+month.lengthOfMonth()+6)/7){
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
 for(n in 1..7){
 val d=week*7+n-start
 val date=if(d in 1..month.lengthOfMonth())month.atDay(d).toString() else ""
 val sessions=byDate[date].orEmpty()
 val m=sessions.readingMinutes()
 Box(Modifier.weight(1f).aspectRatio(1f).background(if(date=="")Color.Transparent else if(sessions.isEmpty())card else Color.White.copy(alpha=(.3f+.7f*m/max(1,lib.data.optInt("daily",30))).coerceAtMost(1f)),RoundedCornerShape(9.dp)).clickable(enabled=date!=""){detail="$date\n"+(if(sessions.isEmpty())"No reading recorded." else if(sessions.any{it.readSeconds()>0})sessions.durationLabel()+" logged\n" else "")+sessions.joinToString("\n"){entry->(lib.books.find{it.id()==entry.id()}?.str("title")?:"")+(if(entry.optBoolean("readerDay"))" · In-app reading" else " · "+entry.optInt("pages")+" pages")}},contentAlignment=Alignment.Center){
 if(date!="")Text(d.toString(),color=if(sessions.isEmpty())muted else Color.Black,fontSize=13.sp)
 }
 }
 }
 }
 val days=byDate.size
 Hint("$days reading ${if(days==1)"day" else "days"} this month")
 if(entries.any{!it.optBoolean("readerDay")})Hint("${entries.durationLabel()} · ${entries.sumOf{it.optInt("pages")}} pages logged")
 Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
 Action("Year in review"){detail=report(lib,year)}
 Action("Share card"){shareCard(ctx,art,"$year in books",report(lib,year).substringAfter("\n\n").substringBefore("\n\n"),completed)}
 }
 Disclosure("Finished reads"){
 if(completed.isEmpty())Hint("Log a finish to see it here.")
 completed.sortedByDescending{it.str("finished")}.forEach{book->Text(book.str("title"));Hint(book.str("finished"))}
 }
 Disclosure("Monthly history"){
 val groups=lib.logs.groupBy{it.str("date").take(7)}.toSortedMap(reverseOrder())
 if(groups.isEmpty())Hint("Log a session to see it here.")
 groups.forEach{(m,logs)->Text(m);Hint("${logs.durationLabel()} · ${logs.sumOf{it.optInt("pages")}} pages")}
 }
 Title("Milestones",21)
 listOf("First session" to activity.any{!it.optBoolean("readerDay")},"Seven days" to (best>=7),"Archivist" to (lib.notes.size>=10),"1,000 pages" to (lib.logs.sumOf{it.optInt("pages")}>=1000),"Book club" to lib.books.any{it.str("borrower").isNotBlank()}).forEach{(s,done)->Text((if(done)"✦  " else "○  ")+s,color=if(done)Color.White else muted)}
 if(detail.isNotEmpty())ShelfDialog(onDismissRequest={detail=""},text={Text(detail)},confirmButton={DialogAction({detail=""}){Text("Close")}},dismissButton={TextButton({shareText(ctx,detail)}){Text("Share")}})
}
@Composable fun MoreDetails(lib:Library,b:JSONObject){
 var confirm by remember{mutableStateOf(false)}
 val ctx=LocalContext.current;val art=artLocal.current
 val logs=lib.logs.filter{it.id()==b.id()}
 val minutes=logs.readingMinutes();val pages=logs.sumOf{it.optInt("pages")}
 if(pages>0&&minutes>0)Hint("About ${max(0,b.optInt("total")-b.optInt("page"))*minutes/pages} minutes left")

 if(b.str("review").isNotEmpty())Text(b.str("review"))
 if(b.str("borrower").isNotBlank()&&b.str("returned").isEmpty()){
 Text("Lent to "+b.str("borrower")+" · "+b.str("due"))
 Action("Mark returned"){lib.update(b.with("returned" to LocalDate.now().toString()))}
 }
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Action("Read again"){confirm=true}
 Action("Share"){shareCard(ctx,art,b.str("title"),b.str("author")+"\n"+b.str("review"),listOf(b))}
 }
 if(confirm)ShelfDialog(onDismissRequest={confirm=false},text={Text("Archive this read and start again?")},confirmButton={DialogAction({
 val reads=b.optJSONArray("reads")?.objects()?:emptyList()
 val record=JSONObject().with("status" to b.str("status"),"page" to b.optInt("page"),"started" to b.str("started"),"finished" to b.str("finished"),"rating" to b.str("rating"),"review" to b.str("review"))
 lib.update(b.with("reads" to JSONArray(reads+record),"round" to b.optInt("round",1)+1,"page" to 0,"paperOffset" to 0,"started" to LocalDate.now().toString(),"status" to states[1],"finished" to "","rating" to "","review" to ""));confirm=false
 }){Text("Start again")}},dismissButton={DialogAction({confirm=false}){Text("Cancel")}})
 Title("Reading history",20)
 b.optJSONArray("reads")?.objects()?.forEach{Hint(it.str("finished")+" · ★ "+it.str("rating")+" "+it.str("review"))}
 logs.forEach{Hint(it.str("date")+" · "+listOf(it).durationLabel()+" · "+it.optInt("pages")+" pages")}
 lib.notes.filter{it.id()==b.id()}.forEach{Text(it.str("text"))}
}
@Composable fun Notebook(lib:Library,panel:(String)->Unit){
 var query by remember{mutableStateOf("")}
 var selected by remember{mutableStateOf("")}
 var only by remember{mutableStateOf(false)}
 var editing by remember{mutableStateOf<JSONObject?>(null)}
 var deleting by remember{mutableStateOf<JSONObject?>(null)}
 val ctx=LocalContext.current;val art=artLocal.current
 val byId=remember(lib.books){lib.books.associateBy{it.id()}}
 val notes=remember(lib.notes,byId,selected,only,query){
  val q=query.trim()
  lib.notes.filter{n->
   (selected.isBlank()||selected==n.id())&&(!only||n.str("kind")=="Quote")&&
    (q.isEmpty()||n.str("text").contains(q,true)||byId[n.id()]?.str("title")?.contains(q,true)==true)
  }
 }
 val export=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/markdown")){uri->
 if(uri!=null)runCatching{requireNotNull(ctx.contentResolver.openOutputStream(uri)).bufferedWriter().use{out->
 notes.forEach{n->out.write("## "+byId[n.id()]?.str("title")+" · "+n.str("date")+"\n\n"+n.str("text")+"\n\n")}
 }}.onFailure{lib.error="Could not export notes."}
 }
 var searching by remember{mutableStateOf(false)}
 val paper=shelfAsset(R.drawable.note_paper)
 val clip=shelfAsset(R.drawable.note_clip)
 if(paper==null||clip==null)return
 val add={if(selected.isNotBlank())lib.selected=selected;panel("Note")}
 val regular=remember(notes){notes.filter{it.optLong("pinnedAt")==0L}}
 val pinned=remember(notes){notes.filter{it.optLong("pinnedAt")>0}.sortedByDescending{it.optLong("pinnedAt")}}
 val list=rememberLazyListState()
 val strip=rememberLazyListState()
 val scope=rememberCoroutineScope()
 val haptic=LocalHapticFeedback.current
 val places=remember{mutableMapOf<JSONObject,Rect>()}
 val locations=remember{mutableMapOf<JSONObject,Rect>()}
 var flying by remember{mutableStateOf<JSONObject?>(null)}
 var origin by remember{mutableStateOf(Rect.Zero)}
 var root by remember{mutableStateOf(Offset.Zero)}
 val progress=remember{Animatable(0f)}
 var floating by remember{mutableStateOf<JSONObject?>(null)}
 val popup=remember{Animatable(0f)}
 fun closeCard(){scope.launch{popup.animateTo(0f,spring(.89f,310f));floating=null}}
 val shown by remember(lib){derivedStateOf{lib.tab==3}}
 LaunchedEffect(shown){if(!shown)floating=null}
 BackHandler(shown && floating!=null){closeCard()}
 fun move(n:JSONObject,dy:Float=0f){
 if(flying!=null)return
 val pin=n.optLong("pinnedAt")==0L

 val replacement=n.with("pinnedAt" to if(pin)System.currentTimeMillis() else 0L)
 origin=((if(floating===n)places[n] else null)?:locations[n]?:Rect.Zero).translate(Offset(0f,dy))
 floating=null
 flying=replacement
 val target=notes.takeWhile{it!==n}.count{it.optLong("pinnedAt")==0L}
 scope.launch{
 try{
 progress.snapTo(0f)
 lib.save(lib.data.with("notes" to JSONArray(lib.notes.map{if(it===n)replacement else it})))
 withFrameNanos{}
 if(pin){
 list.scrollToItem(0)
 if(pinned.isNotEmpty())strip.requestScrollToItem(0)
 }else if(target>=0){
 val idx=list.layoutInfo.totalItemsCount-regular.size-1+target
 if(idx>(list.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.minus(1)?:0))list.scrollToItem((idx-1).coerceAtLeast(0))
 }
 withFrameNanos{}
 progress.animateTo(1f,spring(.79f,160f))
 if(pin)haptic.performHapticFeedback(HapticFeedbackType.LongPress)
 }finally{flying=null;progress.snapTo(0f)}
 }
 }
 @Composable fun entry(n:JSONObject,i:Int,mod:Modifier,pin:Boolean=false,preview:Boolean=false,big:Boolean=false){
 val book=byId[n.id()]
 val track=if(preview)mod else mod.onGloballyPositioned{c->
 val at=c.positionInRoot()-root
 locations[n]=Rect(at,androidx.compose.ui.geometry.Size(c.size.width.toFloat(),c.size.height.toFloat()))
 }.graphicsLayer{alpha=if(flying===n||floating===n)0f else 1f}
 if(!preview)DisposableEffect(n){onDispose{locations.remove(n)}}
 PaperEntry(paper,clip,i,book?.str("title")?:"Notes",n.optInt("page"),n.str("text").ifBlank{"Photo"},book?.str("author").orEmpty(),n.str("date"),null,
 track,pin,pin&&pinned.size>1&&!big,big,flying===n,
 onPin={move(n,it)},onExpand={if(big)closeCard() else if(flying==null){floating=n;scope.launch{popup.snapTo(0f);popup.animateTo(1f,spring(.81f,195f))}}}){
 if(n.str("image").isNotBlank())produceState<Bitmap?>(null,n){value=withContext(Dispatchers.IO){photo(n.str("image"))}}.value?.let{Image(it.asImageBitmap(),"Note photo",Modifier.heightIn(max=230.dp))}
 Row(Modifier.horizontalScroll(rememberScrollState())){
 val colors=ButtonDefaults.textButtonColors(contentColor=Color(0xff39281b))
 TextButton({move(n)},colors=colors){Text(if(pin)"Unpin" else "Pin")}
 TextButton({floating=null;editing=n},colors=colors){Text("Edit")}
 TextButton({shareCard(ctx,art,book?.str("title")?:"Notes",n.str("text"),emptyList())},colors=colors){Text("Share")}
 TextButton({floating=null;deleting=n},colors=ButtonDefaults.textButtonColors(contentColor=Color(0xff852817))){Text("Delete")}
 }
 }
 }
 Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter){
 BoxWithConstraints(Modifier.widthIn(max=570.dp).fillMaxSize().onGloballyPositioned{root=it.positionInRoot()}){
 val available=maxWidth-34.dp
 val paneHeight=constraints.maxHeight
 LazyColumn(Modifier.fillMaxSize().padding(horizontal=17.dp),state=list,contentPadding=PaddingValues(bottom=tabClearance.current+74.dp)){
 item{Row(Modifier.fillMaxWidth().padding(top=10.dp),verticalAlignment=Alignment.CenterVertically){
 Title("Notes",36,Modifier.weight(1f))
 IconButton({searching=!searching;if(!searching){query="";only=false;selected=""}}){
 if(searching)Icon(Icons.Outlined.Close,"Clear filters") else Icon(Icons.Outlined.Search,"Search and export notes")
 }
 }}
 if(searching){
 item{Action("Export Markdown"){export.launch("notes.md")}}
 item{
 var menu by remember{mutableStateOf(false)}
 Box{
 PickerButton(lib.books.find{it.id()==selected}?.str("title")?:"All books"){menu=true}
 DropdownMenu(menu,{menu=false}){
 DropdownMenuItem(text={Text("All books")},onClick={selected="";menu=false})
 lib.books.forEach{book->DropdownMenuItem(text={Text(book.str("title"))},onClick={selected=book.id();menu=false})}
 }
 }
 }
 item{Field("Search notes",query){query=it};if(lib.notes.isNotEmpty())TextButton({only=!only}){Text(if(only)"All entries" else "Quotes only")}}
 }
 item("pinned"){
 val count=pinned.size.coerceIn(1,3)
 val width by animateDpAsState((available-16.dp)/count,spring(.81f,210f),label="Pin spacing")
 if(pinned.isNotEmpty())LazyRow(state=strip,contentPadding=PaddingValues(horizontal=8.dp,vertical=20.dp),verticalAlignment=Alignment.CenterVertically){
 itemsIndexed(pinned,key={_,n->n.str("uuid").ifBlank{System.identityHashCode(n).toString()}}){i,n->
 entry(n,i,Modifier.width(width).padding(horizontal=5.dp).animateItem(fadeInSpec=null,fadeOutSpec=null),pin=true)
 }
 }
 }
 item{Spacer(Modifier.height(38.dp))}
 if(notes.isEmpty())item{
 PaperEntry(paper,clip,0,"Notes",0,if(lib.notes.isEmpty())"Keep a passage you want to revisit." else "No matching notes.","",if(lib.books.isEmpty())"Add a book first" else "Write a note",add.takeIf{lib.books.isNotEmpty()}){}
 }
 itemsIndexed(regular,key={_,n->n.str("uuid").ifBlank{System.identityHashCode(n).toString()}}){i,n->
 entry(n,i,Modifier.fillMaxWidth().padding(horizontal=12.dp).animateItem(fadeInSpec=null,fadeOutSpec=null))
 }
 }
 if(lib.books.isNotEmpty())SmallFloatingActionButton(add,Modifier.align(Alignment.BottomEnd).padding(end=17.dp,bottom=tabClearance.current+8.dp).size(50.dp).guide("pencil"),shape=androidx.compose.foundation.shape.CircleShape,containerColor=Color(0xfff5f1e9),contentColor=Color.Black){Icon(Icons.Outlined.Edit,"New entry")}
 flying?.let{n->
 Box(Modifier.fillMaxSize().pointerInput(Unit){detectTapGestures{}}){
 entry(n,1,Modifier.fillMaxWidth().graphicsLayer{
 val t=progress.value.coerceIn(0f,1f)
 val end=locations[n]?:origin
 val rect=androidx.compose.ui.geometry.lerp(origin,end,t)
 val lift=sin(t*PI).toFloat()
 scaleX=rect.width/size.width*(1f+.08f*lift)
 scaleY=rect.height/size.height*(1f+.08f*lift)
 translationX=rect.center.x-size.width/2
 translationY=rect.center.y-size.height/2-24.dp.toPx()*lift
 rotationZ=-3f+6f*lift
 shadowElevation=14.dp.toPx()*lift.coerceAtLeast(0f)
 },preview=true)
 }
 }
 floating?.let{n->
 Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.48f*popup.value.coerceIn(0f,1f))).clickable(interactionSource=remember{androidx.compose.foundation.interaction.MutableInteractionSource()},indication=null){closeCard()},contentAlignment=Alignment.Center){
 Box(Modifier.padding(horizontal=22.dp,vertical=60.dp).graphicsLayer{
 val t=1-popup.value
 val from=locations[n]?:return@graphicsLayer
 scaleX=1+t*(from.width/size.width-1);scaleY=1+t*(from.height/size.height-1)
 translationX=t*(from.center.x-available.toPx()/2-17.dp.toPx())
 translationY=t*(from.center.y-paneHeight/2)
 }.verticalScroll(rememberScrollState())){
 entry(n,0,Modifier.fillMaxWidth().onGloballyPositioned{places.clear();places[n]=it.boundsInRoot().translate(-root)},pin=true,preview=true,big=true)
 }
 }
 }

 }
 }
 deleting?.let{n->ShelfDialog(onDismissRequest={deleting=null},text={Text("Delete entry?")},confirmButton={DialogAction({lib.save(lib.data.with("notes" to JSONArray(lib.notes.filter{it!==n})));deleting=null}){Text("Delete")}},dismissButton={DialogAction({deleting=null}){Text("Cancel")}})}
 editing?.let{n->var text by remember(n){mutableStateOf(n.str("text"))}
 ShelfDialog(onDismissRequest={editing=null},text={Field("Text",text){text=it}},confirmButton={DialogAction({lib.save(lib.data.with("notes" to JSONArray(lib.notes.map{if(it===n)it.with("text" to text)else it})));editing=null},enabled=text.isNotBlank()||n.str("image").isNotBlank()){Text("Save")}},dismissButton={DialogAction({editing=null}){Text("Cancel")}})
 }
}


@Composable private fun PaperEntry(paper:ImageBitmap,clip:ImageBitmap,index:Int,title:String,page:Int,body:String,author:String,date:String,create:(()->Unit)?,mod:Modifier=Modifier.fillMaxWidth().padding(horizontal=12.dp),pin:Boolean=false,mini:Boolean=false,big:Boolean=false,waiting:Boolean=false,onPin:((Float)->Unit)?=null,onExpand:()->Unit={},actions:@Composable ()->Unit){
 var open by remember{mutableStateOf(big)}
 var pull by remember{mutableFloatStateOf(0f)}
 var held by remember{mutableStateOf(false)}
 val limit=with(LocalDensity.current){54.dp.toPx()}
 val shift by animateFloatAsState(pull,if(held)snap() else spring(.64f,245f),label="Paper return")
 val angle by animateFloatAsState(if(open)0f else when(index%3){0->-4f;1->3.5f;else->-2.8f},spring(.72f,210f),label="Paper tilt")
 val ink=Color(0xff30251f)
 val line=if(mini)17.sp else 25.sp
 val drag=if(pin&&!big)Orientation.Vertical else Orientation.Horizontal
 val stamp=remember{Animatable(if(pin)0f else 1f)}
 LaunchedEffect(pin,waiting){if(pin&&!waiting)stamp.animateTo(1f,spring(.48f,280f))}
 Box(mod.graphicsLayer{
 shadowElevation=if(held)10.dp.toPx() else 4.dp.toPx()
 if(drag==Orientation.Vertical)translationY=shift else translationX=shift
 rotationZ=angle+shift/limit*5f
 }.draggable(rememberDraggableState{pull=(pull+it*.74f).coerceIn(if(pin)0f else -limit,limit*1.5f)},drag,onDragStarted={held=true},onDragStopped={v->
 if(drag==Orientation.Vertical&&pull>limit*.18f&&(pull>limit*.66f||v>limit*8))onPin?.invoke(pull)
 held=false;pull=0f})
 .combinedClickable(interactionSource=remember{androidx.compose.foundation.interaction.MutableInteractionSource()},indication=null,onLongClickLabel=if(pin)"Unpin" else "Pin",onLongClick=onPin?.let{fn->{fn(0f)}}){if(create!=null)create() else if(pin)onExpand() else open=!open}
 .drawBehind{
 val dst=IntSize(size.width.roundToInt(),size.height.roundToInt())
 fun sheet(y:Int)=drawImage(paper,srcOffset=IntOffset(0,49),srcSize=IntSize(1536,942),dstOffset=IntOffset(0,y),dstSize=dst)
 if(!pin&&index==0)rotate(2f){sheet(3.dp.roundToPx())}
 sheet(0)
 }){
 Column(Modifier.fillMaxWidth().animateContentSize(spring(.87f,290f)).padding(horizontal=if(mini)9.dp else 23.dp,vertical=if(mini)17.dp else 24.dp)){
 Row(verticalAlignment=Alignment.CenterVertically){
 Text(title,Modifier.weight(1f),fontFamily=serif,fontStyle=FontStyle.Italic,fontSize=if(mini)12.sp else 14.sp,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
 if(page>0&&!mini)Text("  p. $page",fontFamily=serif,fontSize=13.sp,color=ink)
 }
 HorizontalDivider(Modifier.padding(top=5.dp),color=Color(0x88964432))
 Column(Modifier.fillMaxWidth().drawBehind{
 var y=line.toPx()
 while(y<=size.height+1){drawLine(Color(0x44657883),Offset(0f,y),Offset(size.width,y),.65.dp.toPx());y+=line.toPx()}
 }){
 Text(body,Modifier.fillMaxWidth(),fontFamily=serif,color=ink,fontSize=if(mini)13.sp else 17.sp,lineHeight=line,minLines=if(mini)4 else 2,maxLines=if(open)Int.MAX_VALUE else 4,overflow=TextOverflow.Ellipsis)
 if(!mini&&(author.isNotBlank()||create!=null))Text("— "+(if(create!=null)date else author),fontFamily=serif,fontSize=14.sp,lineHeight=line,color=ink)
 }
 if(open){Text(date,fontSize=12.sp,color=ink);actions()}
 }
 if(pin)Canvas(Modifier.align(Alignment.TopCenter).size(22.dp).graphicsLayer{
 scaleX=stamp.value;scaleY=stamp.value;rotationZ=(1-stamp.value)*28f;translationY=(stamp.value-1)*18.dp.toPx()
 }){
 val r=size.width*.37f
 drawCircle(Brush.radialGradient(listOf(Color(0x99000000),Color.Transparent),center+Offset(r*.33f,r*.55f),r*1.28f),r*1.28f,center+Offset(r*.33f,r*.55f))
 drawCircle(Color(0xff624019),r)
 drawCircle(Brush.radialGradient(listOf(Color(0xfffffae2),Color(0xffffd581),Color(0xffac6e25),Color(0xff633711),Color(0xffedbf75)),center-Offset(r*.28f,r*.36f),r*1.28f),r*.94f,center-Offset(0f,r*.13f))
 }else if(index==0)Image(clip,null,Modifier.align(Alignment.TopCenter).offset(y=(-29).dp).size(49.dp))
 }
}
