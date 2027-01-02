package app.q04ti.shelf.compose
import androidx.activity.compose.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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

import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import java.time.LocalDate

val lineColor=Color(0xff343434)
val panelColor=Color(0xff1e1e1e)

@Composable fun PanelCard(content:@Composable ColumnScope.()->Unit){
 Column(Modifier.fillMaxWidth().background(panelColor,RoundedCornerShape(16.dp))
 .border(1.dp,lineColor,RoundedCornerShape(16.dp)).padding(18.dp),
 verticalArrangement=Arrangement.spacedBy(13.dp),content=content)
}
@Composable fun PickerButton(text:String,onClick:()->Unit){
 Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(card)
 .border(1.dp,lineColor,RoundedCornerShape(12.dp)).clickable(onClick=onClick).padding(14.dp),
 verticalAlignment=Alignment.CenterVertically){
 Text(text,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=14.sp)
 Text("⌄")
 }
}
@Composable fun Meter(value:Float){
 val fill by animateFloatAsState(value.coerceIn(0f,1f),tween(470),label="Progress")
 Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xff505050),RoundedCornerShape(4.dp))){
 Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(Color.LightGray,RoundedCornerShape(4.dp)))
 }
}
@Composable fun Dashboard(lib:Library,shelfBooks:List<JSONObject>,shelfScene:JSONObject,route:(String)->Unit,viewAll:(String)->Unit,read:(JSONObject,Rect)->Unit,open:(JSONObject,Rect,Boolean)->Unit){
 val today=LocalDate.now()
 val chosen=lib.data.str("chosen")
 val hidden=lib.layout(chosen).optJSONArray("hidden")
 val preview=remember(shelfBooks,chosen,hidden){homeBooks(shelfBooks,chosen,hidden?.strings()?.toSet().orEmpty())}
 // Inspecting a shelf book changes selected. Keep the card and shelf origin
 // stable until the library or reading progress actually changes.
 val current=remember(lib.books){lib.books.firstOrNull{it.str("status")==states[1]}?:lib.book}
 val homeScroll=rememberScrollState()
 Column(Modifier.verticalScroll(homeScroll).padding(bottom=tabClearance.current).padding(horizontal=19.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
 Row(verticalAlignment=Alignment.CenterVertically){
 Text(today.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d")),Modifier.weight(1f),color=muted,fontSize=14.sp)
 IconButton({route("Settings")},Modifier.guide("settings")){Icon(Icons.Outlined.Tune,"Settings")}
 IconButton({route("Add book")}){Icon(Icons.Outlined.Add,"Add book")}
 }
 val greeting=when(java.time.LocalTime.now().hour){in 0..11->"morning";in 12..17->"afternoon";else->"evening"}
 Title("Good $greeting, "+lib.data.str("readerName").ifBlank{"reader"}+".",32)
 current?.let{b->
 PanelCard{
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){
 val coverNode=remember(b.id()){arrayOfNulls<LayoutCoordinates>(1)}
 Pic(b,false,Modifier.widthIn(max=400.dp).fillMaxWidth(.325f).aspectRatio(2f/3).onPlaced{coverNode[0]=it}){open(b,it,false)}
 Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(9.dp)){
 Text(b.str("status"),fontSize=12.sp,color=muted)
 Title(b.str("title"),21)
 Text(b.str("author"),fontSize=14.sp)
 val page=b.optInt("page");val total=b.optInt("total")
 val pct=page.toFloat()/max(1,total)
 Meter(pct)
 Text(if(total>0)"$page / $total pages · ${(pct*100).roundToInt()}%" else "$page pages",fontSize=13.sp,color=muted)
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
 Button({read(b,coverNode[0]?.takeIf{it.isAttached}?.let{it.findRootCoordinates().localBoundingBoxOf(it,clipBounds=false)}?:Rect.Zero)},Modifier.guide("resume")){Text("Read")}
 TextButton({lib.selected=b.id();route("Log pages")}){Text("Log")}
 }
 }
 }
 }
 }
 if(lib.data.optBoolean("showDaily",true)){
 val minutes=remember(lib.logs,today){lib.logs.filter{it.str("date")==today.toString()}.readingMinutes()}
 val streakDays=remember(lib.books,lib.logs,today){streak(lib.data.readingActivity()).first}
 val goal=lib.data.optInt("daily",30)
 Row(Modifier.fillMaxWidth().padding(vertical=2.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
 CircularProgressIndicator(progress={(minutes.toFloat()/max(1,goal)).coerceIn(0f,1f)},modifier=Modifier.size(25.dp),strokeWidth=3.dp,trackColor=Color.DarkGray)
 Text("$minutes / $goal min today",Modifier.weight(1f),fontSize=13.sp)
 Hint("$streakDays day streak")
 }
 }
 if(lib.data.optBoolean("showShelf",true)){
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
 var menu by remember{mutableStateOf(false)}
 Box(Modifier.weight(1f)){
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp).guide("queue").clickable{menu=true},verticalAlignment=Alignment.CenterVertically){
 Box(Modifier.weight(1f,fill=false)){Title(chosen.ifBlank{"Reading & up next"},23)}
 Text("  ⌄",color=muted)
 }
 DropdownMenu(menu,{menu=false}){
 (listOf("","All books")+states+lib.collections()).distinct().forEach{s->DropdownMenuItem(text={Text(s.ifBlank{"Reading & up next"})},onClick={lib.save(lib.data.with("chosen" to s));menu=false})}
 }
 }
 var options by remember{mutableStateOf(false)}
 var decorating by remember{mutableStateOf(false)}
 Box{
 IconButton({options=true}){Icon(Icons.Outlined.MoreHoriz,"Home shelf options")}
 DropdownMenu(options,{options=false}){
 DropdownMenuItem(text={Text("Edit Home decor")},onClick={options=false;decorating=true})
 DropdownMenuItem(text={Text("View library")},onClick={options=false;viewAll("")})
 DropdownMenuItem(text={Text("Customize Home")},onClick={options=false;route("Reading room")})
 DropdownMenuItem(text={Text("Scan spine")},onClick={options=false;route("Scan spine")})
 }
 }
 if(decorating)HomeDecor(lib,chosen,preview){decorating=false}
 }
 if(preview.isEmpty()&&chosen.isBlank())Hint("Mark a book Currently reading or Want to read to see it here.")
 else Bookcase(lib,preview,chosen,false,sorted=chosen.isBlank(),expand=true,scene=shelfScene,parentScroll=homeScroll,open=open)
 }
 if(lib.data.optBoolean("showJournal",true))lib.notes.getOrNull((today.toEpochDay()%max(1,lib.notes.size)).toInt())?.let{Title("From your journal",20);Text(it.str("text"))}
 }
}
@Composable fun Disclosure(label:String,initial:Boolean=false,content:@Composable ColumnScope.()->Unit){
 var expanded by remember{mutableStateOf(initial)}
 Column{
 Row(Modifier.fillMaxWidth().clickable{expanded=!expanded}.padding(vertical=13.dp),verticalAlignment=Alignment.CenterVertically){
 val angle by animateFloatAsState(if(expanded)90f else 0f,tween(260),label="Expand")
 Text("›",Modifier.rotate(angle),fontSize=19.sp)
 Spacer(Modifier.width(9.dp))
 Text(label,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
 }
 AnimatedVisibility(expanded){Column(Modifier.padding(bottom=12.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)}
 HorizontalDivider(color=lineColor,thickness=.7.dp)
 }
}
@Composable fun Choice(label:String,selected:String,options:List<String>,change:(String)->Unit){
 var menu by remember{mutableStateOf(false)}
 Column{
 Hint(label)
 Box{
 PickerButton(selected){menu=true}
 DropdownMenu(menu,{menu=false}){
 options.forEach{s->DropdownMenuItem(text={Text(s)},onClick={change(s);menu=false})}
 }
 }
 }
}

internal fun homeBooks(books:List<JSONObject>,chosen:String,hidden:Set<String> = emptySet()):List<JSONObject>{
 if(chosen.isNotBlank())return books.filter{it.belongs(chosen)}
 val visible=if(hidden.isEmpty())books else books.filterNot{it.id() in hidden}
 return visible.filter{it.str("status")==states[1]}+visible.asSequence().filter{it.str("status")==states[0]}.take(4)
}

// Home borrows artwork, never the Library's stack order or bookend controls.
// Fit the queue first. A decoration can only use otherwise empty shelf space.
internal fun queueShelf(slots:List<Slot>,books:List<JSONObject>,available:Float,accents:List<Slot> = emptyList()):List<Slot>{
 if(books.isEmpty())return emptyList()
 val faces=slots.asSequence().filter{it.face&&it.ids.size==1}.map{it.ids.first()}.toHashSet()
 val queue=books.map{Slot(it.id(),listOf(it.id()),face=it.id() in faces)}
 var spare=available
 for(i in books.indices)spare-=queue[i].widthOf(books[i])+.8f
 if(spare<=5f)return queue
 val result=queue.toMutableList()
 for(slot in accents.take(2)){
 val need=slot.widthOf(null)+5f
 if(slot.isStop||need>spare)continue
 spare-=need
 result.add(if(slot.leftSide)0 else result.size,slot)
 }
 return result
}

// Named shelves keep their book order and stacks. Home owns its decorations.
internal fun JSONObject.homeShelf(name:String,raw:List<Slot>,books:List<JSONObject>,width:Float):List<Slot>{
 val items=if(name.isBlank())queueShelf(raw,books,width) else raw.filter{it.ids.isNotEmpty()}
 if(items.isEmpty())return emptyList()
 val order=optJSONObject("homeBookOrder")?.optJSONArray(name)?.strings()?.withIndex()?.associate{it.value to it.index}
 val placed=placeAccents(name,if(order==null)items else items.sortedBy{order[it.key]?:Int.MAX_VALUE})
 val offsets=optJSONObject("homeOffsets")?.optJSONObject(name)?:return placed
 return placed.map{slot->
 val o=offsets.optJSONObject(slot.key)
 if(o==null)slot else slot.copy(placement=o.optDouble("x",-1.0).toFloat(),atRight=o.optBoolean("right"),rowStart=o.optBoolean("row"))
 }
}

// Positions are Home-only gaps in the visible book sequence. Anchor to a book
// when possible so adding another title earlier does not move a placed object.
internal fun JSONObject.placeAccents(name:String,books:List<Slot>):List<Slot>{
 val saved=optJSONObject("homePositions")?.optJSONArray(name)?.objects().orEmpty()
 val pending=homeAccents().associateBy{it.key}.toMutableMap()
 val gaps=List(books.size+1){mutableListOf<Slot>()}
 val anchors=books.mapIndexed{i,b->b.ids.first() to i}.toMap()
 for(row in saved){
 val item=pending.remove(row.str("key"))?:continue
 val pos=when(row.str("anchor")){
 "start"->0
 "end"->books.size
 else->anchors[row.str("before")]?:row.optInt("index").coerceIn(0,books.size)
 }
 gaps[pos].add(item)
 }
 for(item in pending.values.sortedByDescending{it.isStop}){
 val edge=if(item.leftSide)0 else books.size
 val pos=if(item.isStop||gaps[edge].isEmpty())edge else gaps.indices.minWith(compareBy<Int>{gaps[it].size}.thenByDescending{i->minOf(i,books.size-i)})
 if(pos==0)gaps[pos].add(0,item) else gaps[pos].add(item)
 }
 return buildList{for(i in gaps.indices){addAll(gaps[i]);books.getOrNull(i)?.let{add(it)}}}
}

internal fun JSONObject.positionHome(name:String,sequence:List<Slot>):JSONObject{
 val rows=JSONArray()
 var index=0
 val count=sequence.count{it.ids.isNotEmpty()}
 for((i,item) in sequence.withIndex()){
 if(item.ids.isNotEmpty()){index++;continue}
 val before=sequence.asSequence().drop(i+1).firstOrNull{it.ids.isNotEmpty()}?.ids?.first().orEmpty()
 rows.put(JSONObject().with("key" to item.key,"index" to index,"before" to before,
 "anchor" to when(index){0->"start";count->"end";else->"book"}))
 }
 return with("homePositions" to (optJSONObject("homePositions")?:JSONObject()).with(name to rows))
}

internal fun JSONObject.homeAccents():List<Slot> {
 val codes=optJSONArray("homeDecor")?:return emptyList()
 return (0 until codes.length()).mapNotNull{i->
 val record=codes.optJSONObject(i)
 val obj=ornamentFor(record?.str("d")?:codes.optString(i))?:return@mapNotNull null
 val key=record?.str("key")?.takeIf{it.startsWith("home-")}?:"home-$i"
 val pose=optJSONObject("homeStops")?.optJSONObject(key)
 Slot(key,decor=obj.code,size=record?.optInt("size",0)?.takeIf{it in 1..160}?:if(obj in bookends)obj.size else minOf(obj.size,72),support=record?.optBoolean("support")==true,leftSide=record?.optBoolean("leftSide")?:(i==0),
  opening=pose?.optDouble("opening",.6)?.toFloat()?:.6f,hinge=pose?.optDouble("hinge",0.0)?.toFloat()?:0f)
 }
}

internal fun JSONObject.changeHome(items:List<Slot>):JSONObject{
 val poses=optJSONObject("homeStops")?.with()?:JSONObject()
 val keys=items.map{it.key}.toSet()
 for(item in homeAccents())if(item.key !in keys)poses.remove(item.key)
 return with("homeDecor" to JSONArray(items.map{JSONObject().with("key" to it.key,"d" to it.decor,"size" to it.size,"support" to it.support,"leftSide" to it.leftSide)}),"homeStops" to poses)
}

internal fun JSONObject.editHome(name:String,sequence:List<Slot>,booksMoved:Boolean=false):JSONObject{
 val offsets=JSONObject()
 sequence.forEach{offsets.put(it.key,JSONObject().with("x" to it.placement,"right" to it.atRight,"row" to it.rowStart))}
 val result=changeHome(sequence.filter{it.ids.isEmpty()}).positionHome(name,sequence)
 .with("homeOffsets" to (optJSONObject("homeOffsets")?:JSONObject()).with(name to offsets))
 if(!booksMoved)return result
 val orders=optJSONObject("homeBookOrder")?:JSONObject()
 return result.with("homeBookOrder" to orders.with(name to JSONArray(sequence.filter{it.ids.isNotEmpty()}.map{it.key})))
}

@Composable private fun HomeDecor(lib:Library,name:String,books:List<JSONObject>,close:()->Unit){
 androidx.compose.ui.window.Dialog(onDismissRequest=close,properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)){
 Surface(Modifier.fillMaxSize(),color=bg){
 Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter){
 Column(Modifier.widthIn(max=shelfWidthLimit.dp).fillMaxWidth().safeDrawingPadding().padding(horizontal=19.dp)){
 Row(verticalAlignment=Alignment.CenterVertically){
 Title("Home shelf",24,Modifier.weight(1f))
 TextButton(close){Text("Done")}
 }
 Hint("Drag to rearrange. Tap a book to add decor beside it.")
 Spacer(Modifier.height(10.dp))
 CompositionLocalProvider(tabClearance provides 0.dp){
 Bookcase(lib,books,name,true,homeEditor=true){_,_,_->}
 }
 }
 }
 }
 }
}
