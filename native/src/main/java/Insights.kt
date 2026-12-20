package app.q04ti.shelf.compose
import androidx.activity.compose.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.geometry.Offset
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
 p.textSize=35f;c.drawText("q04ti Shelf",65f,1368f,p)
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
 Box(contentAlignment=Alignment.Center){
 val fraction by animateFloatAsState((completed.size.toFloat()/max(1,goal)).coerceIn(0f,1f),tween(550),label="Annual goal")
 CircularProgressIndicator(progress={fraction},modifier=Modifier.size(84.dp),strokeWidth=7.dp,trackColor=Color.DarkGray)
 Text("${completed.size}/$goal",fontSize=13.sp)
 }
 Column(Modifier.weight(1f)){Text("Annual goal",fontWeight=FontWeight.SemiBold);Hint(if(completed.size>=goal)"Goal reached" else "${goal-completed.size} books to go")}
 Action("Edit"){editGoal=true}
 }
 Hint("$current ${if(current==1)"day" else "days"} in a row · Best streak $best")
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
 listOf("First session" to lib.data.readingActivity().any{!it.optBoolean("readerDay")},"Seven days" to (best>=7),"Archivist" to (lib.notes.size>=10),"1,000 pages" to (lib.logs.sumOf{it.optInt("pages")}>=1000),"Book club" to lib.books.any{it.str("borrower").isNotBlank()}).forEach{(s,done)->Text((if(done)"✦  " else "○  ")+s,color=if(done)Color.White else muted)}
 if(detail.isNotEmpty())ShelfDialog(onDismissRequest={detail=""},text={Text(detail)},confirmButton={DialogAction({detail=""}){Text("Close")}},dismissButton={DialogAction({shareText(ctx,detail)}){Text("Share")}})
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
 val notes=lib.notes.filter{n->(selected.isBlank()||selected==n.id())&&(!only||n.str("kind")=="Quote")&&(n.str("text")+" "+lib.books.find{it.id()==n.id()}?.str("title")).contains(query.trim(),true)}
 val export=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/markdown")){uri->
 if(uri!=null)runCatching{requireNotNull(ctx.contentResolver.openOutputStream(uri)).bufferedWriter().use{out->
 notes.forEach{n->out.write("## "+lib.books.find{it.id()==n.id()}?.str("title")+" · "+n.str("date")+"\n\n"+n.str("text")+"\n\n")}
 }}.onFailure{lib.error="Could not export notes."}
 }
 var searching by remember{mutableStateOf(false)}
 val paper=ImageBitmap.imageResource(R.drawable.note_paper)
 val clip=ImageBitmap.imageResource(R.drawable.note_clip)
 val add={if(selected.isNotBlank())lib.selected=selected;panel("Note")}
 Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter){
 Box(Modifier.widthIn(max=570.dp).fillMaxSize()){
 LazyColumn(Modifier.fillMaxSize().padding(horizontal=17.dp),contentPadding=PaddingValues(bottom=tabClearance.current+74.dp)){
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
 item{Spacer(Modifier.height(38.dp))}
 if(notes.isEmpty())item{
 PaperEntry(paper,clip,0,"Notes",0,if(lib.notes.isEmpty())"Keep a passage you want to revisit." else "No matching notes.","",if(lib.books.isEmpty())"Add a book first" else "Write a note",add.takeIf{lib.books.isNotEmpty()}){}
 }
 itemsIndexed(notes){i,n->
 val book=lib.books.find{it.id()==n.id()}
 key(n){
 PaperEntry(paper,clip,i,book?.str("title")?:"Notes",n.optInt("page"),n.str("text"),book?.str("author").orEmpty(),n.str("date"),null){
 if(n.str("image").isNotBlank())remember(n){photo(n.str("image"))}?.let{Image(it.asImageBitmap(),"Note photo",Modifier.heightIn(max=230.dp))}
 CompositionLocalProvider(LocalContentColor provides Color(0xff39281b)){
 Row(Modifier.horizontalScroll(rememberScrollState())){
 TextButton({editing=n},colors=ButtonDefaults.textButtonColors(contentColor=LocalContentColor.current)){Text("Edit")}
 TextButton({shareCard(ctx,art,book?.str("title")?:"Notes",n.str("text"),emptyList())},colors=ButtonDefaults.textButtonColors(contentColor=LocalContentColor.current)){Text("Share")}
 TextButton({deleting=n},colors=ButtonDefaults.textButtonColors(contentColor=Color(0xff852817))){Text("Delete")}
 }
 }
 }
 }
 }
 }
 if(lib.books.isNotEmpty())SmallFloatingActionButton(add,Modifier.align(Alignment.BottomEnd).padding(end=17.dp,bottom=tabClearance.current+8.dp).size(50.dp),shape=androidx.compose.foundation.shape.CircleShape,containerColor=Color(0xfff5f1e9),contentColor=Color.Black){Icon(Icons.Outlined.Edit,"New entry")}
 }
 }
 deleting?.let{n->ShelfDialog(onDismissRequest={deleting=null},text={Text("Delete entry?")},confirmButton={DialogAction({lib.save(lib.data.with("notes" to JSONArray(lib.notes.filter{it!==n})));deleting=null}){Text("Delete")}},dismissButton={DialogAction({deleting=null}){Text("Cancel")}})}
 editing?.let{n->var text by remember(n){mutableStateOf(n.str("text"))}
 ShelfDialog(onDismissRequest={editing=null},text={Field("Text",text){text=it}},confirmButton={DialogAction({lib.save(lib.data.with("notes" to JSONArray(lib.notes.map{if(it===n)it.with("text" to text)else it})));editing=null},enabled=text.isNotBlank()||n.str("image").isNotBlank()){Text("Save")}},dismissButton={DialogAction({editing=null}){Text("Cancel")}})
 }
}


@Composable private fun PaperEntry(paper:ImageBitmap,clip:ImageBitmap,index:Int,title:String,page:Int,body:String,author:String,date:String,create:(()->Unit)?,actions:@Composable ()->Unit){
 var open by remember{mutableStateOf(false)}
 var pull by remember{mutableFloatStateOf(0f)}
 var held by remember{mutableStateOf(false)}
 val limit=with(LocalDensity.current){54.dp.toPx()}
 val shift by animateFloatAsState(pull,if(held)snap() else spring(.64f,245f),label="Paper return")
 val angle by animateFloatAsState(if(open)0f else when(index%3){0->-4f;1->3.5f;else->-2.8f},spring(.72f,210f),label="Paper tilt")
 val ink=Color(0xff30251f)
 val line=25.sp
 Box(Modifier.fillMaxWidth().padding(horizontal=12.dp).graphicsLayer{
 translationX=shift;rotationZ=angle+shift/limit*5f
 }.draggable(rememberDraggableState{pull=(pull+it*.54f).coerceIn(-limit,limit)},Orientation.Horizontal,onDragStarted={held=true},onDragStopped={held=false;pull=0f})
 .clickable(interactionSource=remember{androidx.compose.foundation.interaction.MutableInteractionSource()},indication=null){if(create!=null)create() else open=!open}
 .drawBehind{
 val dst=IntSize(size.width.roundToInt(),size.height.roundToInt())
 fun sheet(y:Int)=drawImage(paper,srcOffset=IntOffset(0,49),srcSize=IntSize(1536,942),dstOffset=IntOffset(0,y),dstSize=dst)
 rotate(2f){sheet(3.dp.roundToPx())}
 sheet(0)
 }){
 Column(Modifier.fillMaxWidth().animateContentSize(spring(.87f,290f)).padding(horizontal=23.dp,vertical=24.dp)){
 Row(verticalAlignment=Alignment.CenterVertically){
 Text(title,Modifier.weight(1f),fontFamily=serif,fontStyle=FontStyle.Italic,fontSize=14.sp,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
 if(page>0)Text("  p. $page",fontFamily=serif,fontSize=13.sp,color=ink)
 }
 HorizontalDivider(Modifier.padding(top=5.dp),color=Color(0x88964432))
 Column(Modifier.fillMaxWidth().drawBehind{
 var y=line.toPx()
 while(y<=size.height+1){drawLine(Color(0x44657883),Offset(0f,y),Offset(size.width,y),.65.dp.toPx());y+=line.toPx()}
 }){
 Text(body,Modifier.fillMaxWidth(),fontFamily=serif,color=ink,fontSize=17.sp,lineHeight=line,minLines=2,maxLines=if(open)Int.MAX_VALUE else 4,overflow=TextOverflow.Ellipsis)
 if(author.isNotBlank()||create!=null)Text("— "+(if(create!=null)date else author),fontFamily=serif,fontSize=14.sp,lineHeight=line,color=ink)
 }
 if(open){Text(date,fontSize=12.sp,color=ink);actions()}
 }
 if(index==0)Image(clip,null,Modifier.align(Alignment.TopCenter).offset(y=(-29).dp).size(49.dp))
 }
}
