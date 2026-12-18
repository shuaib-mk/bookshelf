package app.q04ti.shelf.compose

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.*
import org.json.*
import java.time.LocalDate
import kotlin.math.*

import androidx.compose.ui.layout.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.geometry.Rect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Keep single-finger scrolling and book taps with the shelf.
internal fun Modifier.libraryGestures(onZoom:()->Unit,onTime:(Float)->Unit)=pointerInput(Unit){
 awaitEachGesture{
 awaitFirstDown(requireUnconsumed=false)
 var factor=1f
 var travel=0f
 var triggered=false
 do{
 val e=awaitPointerEvent(PointerEventPass.Initial)
 if(e.changes.count{it.pressed}>=2){
 factor*=e.calculateZoom()
 travel+=e.calculatePan().x
 if(!triggered && factor<.82f){triggered=true;onZoom()}
 if(!triggered && abs(travel)>size.width*.12f){triggered=true;onTime(travel)}
 if(triggered)e.changes.forEach{it.consume()}
 }
 }while(e.changes.any{it.pressed})
 }
}

internal fun restoredBooks(frame:JSONObject,current:List<JSONObject>):List<JSONObject>{
 val index=current.associateBy{it.id()}
 return frame.getJSONArray("books").objects().mapNotNull{old->
 old.with("image" to index[old.id()]?.str("image").orEmpty(),"spine" to index[old.id()]?.str("spine").orEmpty())
 }
}
@Composable internal fun Explore(lib:Library,initial:String,shelf:String,inspecting:Boolean,exit:()->Unit,open:(JSONObject,Rect,Boolean)->Unit){
 var mode by remember{mutableStateOf(initial)}
 BackHandler(!inspecting){exit()}
 val ctx=LocalContext.current
 val entries by produceState<List<Passage>?>(null,lib.data){
 value=withContext(Dispatchers.IO){passages(ctx,lib.data)}
 }
 Surface(Modifier.fillMaxSize(),color=bg){
 Column(Modifier.safeDrawingPadding().padding(horizontal=14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
 Row(verticalAlignment=Alignment.CenterVertically){
 Title("Explore",30,Modifier.weight(1f))
 IconButton(exit){Icon(Icons.Outlined.Close,"Close")}
 }
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
 for(label in listOf("Rooms","Museum","Rewind","Gravity","Anthology"))FilterChip(mode==label,{mode=label},{Text(label)})
 }
 AnimatedContent(mode,modifier=Modifier.weight(1f),label="Explore library"){page->
 Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(10.dp)){
 Hint(when(page){
 "Museum"->"Swipe through finished books. Tap a cover to inspect it."
 "Rooms"->"Browse your collections as shelves. Tap a book to open it."
 "Rewind"->"Move through saved snapshots of your library."
 "Gravity"->"Explore how your books are connected. Drag a book to move it."
 else->"Turn saved notes and highlights into a book."
 })
 when(page){
 "Museum"->Museum(lib,entries.orEmpty(),open)
 "Rooms"->Rooms(lib,open)
 "Rewind"->Rewind(lib,shelf)
 "Gravity"->Gravity(lib,entries.orEmpty(),inspecting,open)
 else->{
 val list=entries
 if(list==null)CircularProgressIndicator()
 else if(list.isEmpty())Hint("Highlight a passage or save a note to start your anthology.")
 else{
 val book=remember(list){anthology(lib.data,list)}
 val art=artLocal.current
 val volume=remember(book){Volume(art,book)}
 var yaw by remember{mutableFloatStateOf(38f)}
 var bounds by remember{mutableStateOf(Rect.Zero)}
 Canvas(Modifier.fillMaxWidth().weight(1f).alpha(if(inspecting)0f else 1f).onGloballyPositioned{bounds=it.boundsInRoot()}.pointerInput(Unit){
 detectHorizontalDragGestures{change,x->change.consume();yaw+=180f*x/size.width}
 }){volume.draw(drawContext.canvas.nativeCanvas,size.width,size.height,yaw,-4f,1f,1f)}
 Title("Your Anthology",25)
 Hint("${list.size} passages from ${list.distinctBy{it.book}.size} books")
 Action(if(lib.books.any{it.id()==anthologyId})"Update & open" else "Bind & open"){
 if(lib.books.any{it.id()==anthologyId})lib.update(book)
 else lib.save(lib.data.with("books" to JSONArray(lib.books+book)))
 open(book,bounds,false)
 }
 Spacer(Modifier.height(18.dp))
 }
 }
 }
 }
 }
 }
 }
}

@Composable private fun Rooms(lib:Library,open:(JSONObject,Rect,Boolean)->Unit){
 var zoom by remember{mutableFloatStateOf(.55f)}
 val scroller=rememberLazyListState()
 val scope=rememberCoroutineScope()
 val groups=remember(lib.data){
 val logs=lib.logs.groupBy{it.id()}
 lib.books.groupBy{b->b.str("finished").ifBlank{logs[b.id()]?.firstOrNull()?.str("date").orEmpty()}.ifBlank{b.str("started")}.take(4).ifBlank{"Undated"}}
 .toSortedMap(reverseOrder())
 }
 Row(verticalAlignment=Alignment.CenterVertically){
 Box(Modifier.weight(1f)){Hint(if(zoom<.44f)"Tap a room to enter" else "Pinch to zoom. Tap a book to open.")}
 TextButton({zoom=if(zoom<.44f).55f else .32f;scope.launch{scroller.scrollToItem(0)}}){Text(if(zoom<.44f)"Shelves" else "Floor plan")}
 }
 LazyColumn(Modifier.fillMaxSize().pointerInput(Unit){
 awaitEachGesture{
 awaitFirstDown(requireUnconsumed=false)
 do{
 val e=awaitPointerEvent(PointerEventPass.Initial)
 if(e.changes.count{it.pressed}>=2){
 zoom=(zoom*e.calculateZoom()).coerceIn(.32f,1.8f)
 e.changes.forEach{it.consume()}
 }
 }while(e.changes.any{it.pressed})
 }
 },state=scroller,verticalArrangement=Arrangement.spacedBy(12.dp)){
 var rowIndex=0
 groups.forEach{(year,books)->
 rowIndex++
 item{Title("$year  ·  ${books.size}",22)}
 books.groupBy{if(it.str("status")==states[1])"Reading desk" else it.str("shelf").ifBlank{"Main hall"}}.forEach{(name,row)->
 val index=rowIndex++
 item{
 if(zoom<.44f){
 Row(Modifier.fillMaxWidth().clickable{
 zoom=.72f
 scope.launch{scroller.animateScrollToItem(index)}
 }.padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
 RoomModel(row,Modifier.width(150.dp).height(94.dp))
 Column(Modifier.weight(1f)){
 Title(name,18)
 Hint(row.size.toString()+if(row.size==1)" book" else " books")
 }
 Text("›",fontSize=23.sp)
 }
 }else{
 Hint(name)
 BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical=5.dp).clip(RoundedCornerShape(9.dp))){
 val spineView=zoom<1.2f && name!="Reading desk"
 val span=if(spineView)36f else 86f
 val count=max(1,((maxWidth.value-24)/(span*zoom)).toInt())
 Column{
 row.chunked(count).forEach{group->
 Box(Modifier.fillMaxWidth().height((169*zoom).dp)){
 ShelfPanel(lib.data.shelfFinish(name),Modifier.matchParentSize())
 Row(Modifier.align(Alignment.BottomStart).padding(start=12.dp,bottom=(16*zoom).dp),verticalAlignment=Alignment.Bottom){
 group.forEach{b->
 val spine=spineView
 Pic(b,spine,Modifier.padding(end=2.dp).size((span*zoom-3).dp,(118*zoom).dp)){open(b,it,spine)}
 }
 }
 }
 }
 }
 }
 }
 }
 }
 }
}

}

@Composable private fun ColumnScope.Rewind(lib:Library,shelf:String){
 var generation by remember{mutableIntStateOf(0)}
 val scope=rememberCoroutineScope()
 val history by produceState<List<JSONObject>?>(null,generation){value=lib.history()}
 var confirm by remember{mutableStateOf(false)}
 val enabled=lib.data.optBoolean("keepTimeline",true)
 Row(verticalAlignment=Alignment.CenterVertically){
 Text("Keep local history",Modifier.weight(1f))
 Switch(enabled,{lib.save(lib.data.with("keepTimeline" to it))})
 }
 if(!history.isNullOrEmpty()){
 Row(verticalAlignment=Alignment.CenterVertically){
 Box(Modifier.weight(1f)){Hint("Recent changes and monthly snapshots, including removed titles.")}
 TextButton({confirm=true}){Text("Clear")}
 }
 }
 if(confirm)ShelfDialog(onDismissRequest={confirm=false},text={Text("Delete all local shelf history? Your books and progress will stay intact.")},
 confirmButton={DialogAction({confirm=false;scope.launch{lib.clearHistory();generation++}}){Text("Delete history")}},
 dismissButton={DialogAction({confirm=false}){Text("Cancel")}})
 
 val frames=history?:return
 if(frames.isEmpty()){Hint(if(enabled)"Your first shelf change will start the timeline." else "History paused.");return}
 var position by remember{mutableFloatStateOf(frames.lastIndex.toFloat())}
 var playing by remember(frames){mutableStateOf(false)}
 LaunchedEffect(playing){
 if(playing){
 if(position<.5f)position=frames.lastIndex.toFloat()
 while(position>.5f){delay(850);position=(position.roundToInt()-1).coerceAtLeast(0).toFloat()}
 playing=false
 }
 }
 val frame=frames[position.roundToInt().coerceIn(frames.indices)]
 val books=remember(frame){restoredBooks(frame,lib.books).filter{it.belongs(shelf)}}
 var info by remember(frame){mutableStateOf("")}
 Title(Instant.ofEpochMilli(frame.optLong("time")).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm:ss")),19)
 Hint(info.ifBlank{"${books.size} books · Drag with two fingers to rewind"})
 if(frames.size>1)Row(verticalAlignment=Alignment.CenterVertically){
 TextButton({playing=!playing}){Text(if(playing)"Pause" else "Rewind")}
 Slider(position,{playing=false;position=it},Modifier.weight(1f),valueRange=0f..frames.lastIndex.toFloat())
 TextButton({playing=false;position=frames.lastIndex.toFloat()}){Text("Latest")}
 }
 Box(Modifier.weight(1f).pointerInput(frames){
 awaitEachGesture{
 awaitFirstDown(false)
 do{
 val event=awaitPointerEvent(PointerEventPass.Initial)
 if(event.changes.count{it.pressed}>=2){
 playing=false;position=(position+event.calculatePan().x/size.width*frames.lastIndex).coerceIn(0f,frames.lastIndex.toFloat())
 event.changes.forEach{it.consume()}
 }
 }while(event.changes.any{it.pressed})
 }
 }){
 if(books.isEmpty())Hint("This shelf was empty.")
 else Bookcase(lib,books,shelf,false,scene=frame,historical=true){b,_,_->
 info=b.str("title")+" · "+max((b.optDouble("progressText",0.0)*100).toInt(),b.optInt("page")*100/max(1,b.optInt("total")))+"%"
 }
 }
}

@Composable private fun RoomModel(books:List<JSONObject>,mod:Modifier){
 Canvas(mod){
 val w=size.width
 val h=size.height
 fun pt(x:Float,y:Float,z:Float)=Offset(w*(.48f+.43f*x-.40f*y),h*(.44f+.26f*x+.25f*y-.40f*z))
 fun face(a:Offset,b:Offset,c:Offset,d:Offset,color:Color){
 val path=Path().apply{moveTo(a.x,a.y);lineTo(b.x,b.y);lineTo(c.x,c.y);lineTo(d.x,d.y);close()}
 drawPath(path,color)
 }
 face(pt(0f,0f,0f),pt(1f,0f,0f),pt(1f,1f,0f),pt(0f,1f,0f),Color(0xff42413f))
 for(i in 1..6)drawLine(Color(0xff323232),pt(i/7f,0f,0f),pt(i/7f,1f,0f))
 for(side in 0..1){
 fun wall(x:Float,y:Float)=if(side==0)pt(0f,x,y) else pt(x,0f,y)
 face(wall(0f,0f),wall(1f,0f),wall(1f,1f),wall(0f,1f),if(side==0)Color(0xff272727) else Color(0xff202020))
 for(i in 0..3)drawLine(Color(0xff77736b),wall(0f,i/3f),wall(1f,i/3f),1.dp.toPx())
 for(i in 0 until 36){
 val book=books.getOrNull(i*2+side)?:break
 val x=(i%12+.5f)/12f
 val y=(i/12)/3f+.03f
 val tone=runCatching{Color(android.graphics.Color.parseColor(book.str("color")))}.getOrDefault(Color.Gray)
 drawLine(tone,wall(x,y),wall(x,y+.21f+(i%3)*.02f),w*.026f)
 }
 }
 }
}

internal fun exhibits(books:List<JSONObject>)=books.filter{
 it.str("status")==states[2]||it.str("finished").isNotBlank()||it.optJSONArray("reads")?.length()?.let{n->n>0}==true
}.sortedByDescending{b->maxOf(b.str("finished"),b.optJSONArray("reads")?.objects().orEmpty().maxOfOrNull{it.str("finished")}.orEmpty())}

@Composable private fun Museum(lib:Library,entries:List<Passage>,open:(JSONObject,Rect,Boolean)->Unit){
 val books=remember(lib.data){exhibits(lib.books)}
 if(books.isEmpty()){Hint("Finish your first book to put it on display.");return}
 val pager=androidx.compose.foundation.pager.rememberPagerState{books.size}
 val art=artLocal.current
 androidx.compose.foundation.pager.HorizontalPager(pager,Modifier.fillMaxSize(),key={books[it].id()}){n->
 val b=books[n]
 val volume by produceState<Volume?>(null,b){value=withContext(Dispatchers.Default){Volume(art,b)}}
 val memories=remember(entries,b){entries.filter{it.book==b.id()}.sortedByDescending{it.text==b.str("museumFavourite")}}
 val sessions=remember(lib.data,b){lib.logs.filter{it.id()==b.id()}}
 var bounds by remember{mutableStateOf(Rect.Zero)}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
 Box(Modifier.fillMaxWidth().height(242.dp),contentAlignment=Alignment.Center){
 Canvas(Modifier.matchParentSize()){
 val f=pager.currentPage-n+pager.currentPageOffsetFraction
 val light=Offset(size.width*(.41f+f*.23f),size.height*.46f)
 drawRect(Brush.radialGradient(listOf(Color(0xff514738),Color.Transparent),light,size.height*.65f))
 drawOval(Color(0x88000000),Offset(size.width*.22f,size.height*.92f),androidx.compose.ui.geometry.Size(size.width*.56f,size.height*.07f))
 volume?.draw(drawContext.canvas.nativeCanvas,size.width,size.height,26f+f*63,-5f,1.06f-.17f*abs(f),1f)
 }
 Box(Modifier.size(132.dp,200.dp).onGloballyPositioned{bounds=it.boundsInRoot()}.clickable{open(b,bounds,false)})
 }
 Text("${n+1} / ${books.size}    ·    "+b.str("author"),color=Color.LightGray)
 Title(b.str("title"),22)
 val dates=(b.optJSONArray("reads")?.objects().orEmpty().map{it.str("finished")}+b.str("finished")).filter{it.isNotBlank()}
 Hint((dates.joinToString(" · ").ifBlank{"Completed"})+"    ·    "+sessions.durationLabel())
 if(b.str("review").isNotBlank())Text(b.str("review"))
 if(sessions.isNotEmpty()){
 val days=remember(sessions){sessions.groupBy{it.str("date")}.toSortedMap().mapValues{it.value.sumOf{row->row.readSeconds()}}}
 val peak=maxOf(1L,days.values.maxOrNull()?:1L)
 Canvas(Modifier.fillMaxWidth().height(40.dp)){
 val stride=size.width/days.size
 days.values.forEachIndexed{idx,value->
 val height=max(2f,size.height*value/peak)
 drawRect(Color(0xffbcab8e),Offset(idx*stride,size.height-height),androidx.compose.ui.geometry.Size(max(1f,stride*.78f),height))
 }
 }
 Hint("${days.size} reading days · ${sessions.size} sessions")
 }
 val ink=remember(b){b.optJSONArray("marks")?.objects().orEmpty().filter{it.str("kind")=="Pen"}}
 if(ink.isNotEmpty()){
 Hint("${ink.size} pen strokes")
 Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 for(group in ink.groupBy{it.optInt("at")/600}.values.take(16)){
 Canvas(Modifier.size(130.dp,92.dp).background(Color(0xffede7d6),RoundedCornerShape(8.dp))){
 val start=group.minOf{it.optInt("at")}
 for(mark in group){
 val points=mark.optJSONArray("points")?:continue
 var before:Offset?=null
 for(j in 0 until points.length()){
 val point=points.getJSONArray(j)
 val dx=point.optDouble(4,point.optDouble(1,0.0)).toFloat()
 val dy=point.optDouble(5,point.optDouble(2,0.0)).toFloat()
 val p=Offset(size.width*.15f+dx*density*.42f,size.height*.35f+dy*density*.42f+(mark.optInt("at")-start)*.11f)
 before?.let{drawLine(Color(0xff25466c),it,p,1.5f)}
 before=p
 }
 }
 }
 }
 }
 }
 for(m in memories){
 val favourite=b.str("museumFavourite")==m.text
 Surface(onClick={lib.update(b.with("museumFavourite" to if(favourite)"" else m.text))},color=Color(0xff272727),shape=RoundedCornerShape(14.dp)){
 Column(Modifier.fillMaxWidth().padding(16.dp)){
 Text(m.text,fontFamily=serif,fontSize=17.sp)
 Hint(if(favourite)"★  Favourite" else "☆  Save as favourite")
 }
 }
 }
 if(memories.isEmpty())Hint("Highlights, notes and letters from this book will appear here.")
 Spacer(Modifier.height(28.dp))
 }
 }
}
