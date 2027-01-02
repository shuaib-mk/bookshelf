package app.q04ti.shelf.compose
import androidx.activity.compose.*
import kotlinx.coroutines.flow.first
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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.ui.zIndex
import android.graphics.Bitmap
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.window.Dialog

data class Slot(val key:String,val ids:List<String> = emptyList(),val decor:String="",val size:Int=54,val face:Boolean=false,val opening:Float=.6f,val support:Boolean=false,val hinge:Float=0f,val leftSide:Boolean=false,val atRight:Boolean=false,val placement:Float=-1f,val rowStart:Boolean=false){
 fun json()=JSONObject().with("key" to key,"ids" to JSONArray(ids),"d" to decor,"size" to size,"face" to face,"opening" to opening,"support" to support,"hinge" to hinge,"leftSide" to leftSide,"atRight" to atRight,"placement" to placement,"rowStart" to rowStart)
}
fun JSONArray.strings()=List(length()){optString(it)}
fun JSONObject.belongs(name:String):Boolean{
 return name.isBlank()||name=="All books"||str("shelf")==name||str("format")==name||str("status")==name||optJSONArray("shelves")?.strings()?.contains(name)==true||name.endsWith(" Finished")&&str("status")==states[2]&&str("finished").startsWith(name.take(4))
}
fun Library.layout(s:String)=data.optJSONObject("layouts")?.optJSONObject(s.ifBlank{"All books"})?:JSONObject()
fun Library.slots(s:String,books:List<JSONObject>,data:JSONObject=this.data):List<Slot>{
 val layout=data.optJSONObject("layouts")?.optJSONObject(s.ifBlank{"All books"})?:JSONObject()
 val remaining=books.associateBy{it.id()}.toMutableMap()
 layout.optJSONArray("hidden")?.strings()?.forEach{remaining.remove(it)}
 val units=mutableListOf<Slot>()
 val raw=layout.optJSONArray("items")
 if(raw==null&&s.isBlank()){
 val decor=data.optJSONArray("decor")?.strings()?:emptyList()
 decor.forEachIndexed{i,x->units.add(Slot("decor$i",decor=x))}
 }
 val cleared=layout.has("starterCount") && (data.optJSONObject("storedStarters")?.length()?:0)>0
 raw?.objects()?.forEach{o->
 if(cleared && o.str("key").startsWith("studio-") && o.str("d").startsWith("studio:"))return@forEach
 val ids=o.optJSONArray("ids")?.strings()?.filter{remaining.remove(it)!=null}?:emptyList()
 if(ids.isNotEmpty()||o.str("d").isNotEmpty())units.add(Slot(o.str("key"),ids,o.str("d"),o.optInt("size",54),o.optBoolean("face"),o.optDouble("opening",.6).toFloat().coerceIn(0f,1f),o.optBoolean("support"),o.optDouble("hinge",0.0).toFloat().coerceIn(0f,.38f),o.optBoolean("leftSide"),o.optBoolean("atRight"),o.optDouble("placement",-1.0).toFloat(),o.optBoolean("rowStart")))
 }
 remaining.values.forEach{units.add(Slot(it.id(),listOf(it.id()),face=it.optBoolean("face")||data.optBoolean("face")))}
 return units
}
fun Library.commitShelf(name:String,items:List<Slot>,hidden:List<String> = layout(name).optJSONArray("hidden")?.strings()?:emptyList()){
 val layouts=data.optJSONObject("layouts")?:JSONObject()
 val details=layout(name).with("items" to JSONArray(items.map{it.json()}),"hidden" to JSONArray(hidden)).apply{remove("starterCount")}
 save(data.with("layouts" to layouts.with(name.ifBlank{"All books"} to details)))
}
internal fun reorderedStack(data:JSONObject,pick:StackPickup):JSONObject{
 val name=pick.shelf.ifBlank{"All books"}
 val layouts=data.optJSONObject("layouts")?:return data
 val layout=layouts.optJSONObject(name)?:return data
 val items=layout.optJSONArray("items")?.objects()?:return data
 val changed=items.map{item->
  if(item.str("key")!=pick.key)item else{
   val ids=item.optJSONArray("ids")?.strings()?:return data
   if(pick.id !in ids || ids.first()==pick.id)return data
   item.with("ids" to JSONArray(listOf(pick.id)+(ids-pick.id)))
  }
 }
 if(changed==items)return data
 return data.with("layouts" to layouts.with(name to layout.with("items" to JSONArray(changed))))
}
internal fun Library.landOnStack(pick:StackPickup){
 val next=reorderedStack(data,pick)
 if(next!==data)save(next)
}
internal fun stackVacancy(index:Int,returning:Boolean,progress:Float):Float =
 if(returning || index==0)openingStep(progress,.14f,.30f) else stackFall(progress)

// Reposition the hidden source while the book is fully out, before it fades in.
internal fun stackOffset(index:Int,picked:Int,returning:Boolean,progress:Float):Float=when{
 returning && index==picked -> -picked.toFloat()
 index<picked -> if(returning)1f else stackFall(progress)
 else -> 0f
}

internal fun stackFall(progress:Float):Float{
 val t=((progress-.27f)/.25f).coerceIn(0f,1f)
 if(t<.78f)return (t/.78f)*(t/.78f)
 val rebound=(t-.78f)/.22f
 return 1f-.16f*rebound*(1f-rebound)
}
class Decor(val art:BookArt){
 private val stops by lazy{bookendImages(art.context)}
 val shapes by lazy{JSONArray(art.context.assets.open("ornaments.json").bufferedReader().use{it.readText()})}
 private val cache=object:android.util.LruCache<String,Bitmap>((if(art.constrained)12 else 24)*1024*1024){
  override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
 }
 fun cached(code:String)=cache.get(code)
 @Synchronized
 fun image(code:String):Bitmap{
 cache.get(code)?.let{return it}
 studioByCode[code]?.let{item->
 val index=bookends.indexOf(item)
 val source=if(index>=0)stops[index] else art.context.assets.open("decor/"+item.key+".png").use{checkNotNull(android.graphics.BitmapFactory.decodeStream(it))}
 // The pothos cutout includes a transparent strip below its ceramic base.
 val bitmap=if(item.key=="pothos"&&source.height==450)Bitmap.createBitmap(source,0,0,source.width,432) else source
 bitmap.prepareToDraw()
 cache.put(code,bitmap)
 return bitmap
 }
 val uri=if(code.startsWith("ornament:"))shapes.optString(code.substringAfter(":").toIntOrNull()?:0) else code
 val bitmap=if(uri.startsWith("data:image/svg"))Bitmap.createBitmap(162,162,Bitmap.Config.ARGB_8888).also{bmp->
 runCatching{val svg=com.caverock.androidsvg.SVG.getFromString(UriDecode(uri));svg.documentWidth=162f;svg.documentHeight=162f;svg.renderToCanvas(android.graphics.Canvas(bmp))}
 }else photo(uri)?:Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888)
 cache.put(code,bitmap);return bitmap
 }
 private fun UriDecode(uri:String)=android.net.Uri.decode(uri.substringAfter(","))
}
data class Place(val x:Float,val y:Float,val width:Float,val height:Float)
// Leave room for the minimum gap between books.
internal fun alignRightEdges(items:List<Slot>,raw:Map<String,Place>,edge:Float):Map<String,Place>{
 if(items.none{it.atRight||it.placement>=0f})return raw
 val out=raw.toMutableMap()
 var start=0
 while(start<items.size){
 val first=raw.getValue(items[start].key)
 var end=start
 while(end<items.lastIndex){
 val next=raw.getValue(items[end+1].key)
 if(abs(next.y+next.height-first.y-first.height)>2f)break
 end++
 }
 val last=raw.getValue(items[end].key)
 val spare=max(0f,edge-3f-last.x-last.width)
 // Shift earlier books only when an anchor needs space.
 val limits=FloatArray(end-start+1)
 var cap=spare
 for(i in end downTo start){
 val item=items[i];val p=raw.getValue(item.key)
 if(!item.atRight&&item.placement>=0f)cap=min(cap,(item.placement*(edge-3f-p.width)-p.x).coerceAtLeast(0f))
 limits[i-start]=cap
 }
 var shift=0f
 for(i in start..end){
 val slot=items[i]
 val place=raw.getValue(slot.key)
 val desired=if(slot.atRight)spare else slot.placement*(edge-3f-place.width)
 shift=max(shift,desired-place.x).coerceAtMost(spare)
 if(slot.atRight)shift=spare
 shift=min(shift,limits[i-start])
 if(shift>0f)out[slot.key]=place.copy(x=place.x+shift)
 }
 start=end+1
 }
 return out
}

internal fun List<Slot>.withoutSlots(keys:Set<String>):List<Slot>{
 var boundary=false
 val kept=mutableListOf<Slot>()
 for(item in this){
 boundary=boundary||item.rowStart
 if(item.key in keys)continue
 kept.add(item.copy(rowStart=boundary&&kept.isNotEmpty()))
 boundary=false
 }
 return kept
}

internal fun reorderAt(items:List<Slot>,base:Map<String,Place>,key:String,x:Float,floor:Float,edge:Float):List<Slot>{
 val from=items.indexOfFirst{it.key==key}
 if(from<0)return items
 val origin=base[key]?:return items
 if(items.any{it.key !in base})return items
 val width=origin.width
 val row=base.values.minByOrNull{abs(it.y+it.height-floor)}?:return items
 val limit=max(1f,edge-3f-width)
 val right=x>=limit-8f
 val next=items.toMutableList()
 val moving=next.removeAt(from).copy(atRight=right,placement=if(x<=24f)-1f else (x/limit).coerceIn(0f,1f))
 val target=next.indexOfFirst{
 val r=base.getValue(it.key)
 val dy=r.y+r.height-row.y-row.height
 dy>2f||(abs(dy)<=2f&&!right&&(x<=24f||r.x+r.width*.5f>x+width*.5f))
 }
 val to=if(target<0)next.size else target
 val level=row.y+row.height
 val source=origin.y+origin.height
 // Keep row breaks around edited rows, including a new first item.
 next.add(to,moving)
 var previous=Float.NEGATIVE_INFINITY
 for(i in next.indices){
 val item=next[i]
 val bounds=base.getValue(item.key)
 val floorY=if(item.key==key)level else bounds.y+bounds.height
 val first=abs(floorY-previous)>2f
 val local=abs(floorY-level)<2f||abs(floorY-source)<2f
 if(local||first&&(abs(previous-level)<2f||abs(previous-source)<2f)){
 val displaced=i<to&&abs(floorY-level)<2f&&bounds.x+ bounds.width>x
 next[i]=item.copy(rowStart=i>0&&first,atRight=item.atRight&&!displaced,placement=if(displaced)-1f else item.placement)
 }
 previous=floorY
 }
 return next
}

internal fun shelfLayout(items:List<Slot>,byId:Map<String,JSONObject>,max:Float,expand:Boolean=false,homeEditor:Boolean=false,sorted:Boolean=false):Pair<Map<String,Place>,Int>{
 var x=22f;var row=0
 val rawPlaces=items.mapIndexed{index,slot->
 val book=byId[slot.ids.firstOrNull()]
 val w=slot.widthOf(book)
 val h=when{book==null->ornamentFor(slot.decor)?.height(slot.size)?:w;slot.ids.size>1->slot.ids.size*22f;slot.face->141f;else->book.shelfHeight()}
 // Keep the final binding with its stop even at a row break.
 val next=items.getOrNull(index+1)?.takeUnless{it.rowStart&&(!sorted||expand)}
 val leads=slot.isStop&&slot.leftSide&&next?.isBinding==true
 val following=if(leads)next!!.widthOf(byId[next.ids.first()]) else 0f
 val reserve=when{
 (expand||homeEditor)&&slot.ids.isNotEmpty()&&next!=null&&next.key.startsWith("home-")->next.widthOf(null)+.8f+if(next.isStop&&slot.isBinding)stopTravel else 0f
 leads->following+5f+stopTravel
 slot.isBinding&&next?.isStop==true&&!next.leftSide->next.widthOf(null)+.8f+stopTravel
 else->0f
 }
 if((x+w+reserve>max||slot.rowStart&&(!sorted||expand))&&x>22){x=22f;row++}
 if(slot.isStop&&!slot.leftSide&&items.getOrNull(index-1)?.isBinding==true&&x>22)
 x+=min(stopTravel,(max-x-w).coerceAtLeast(0f))
 val place=Place(x,213f*row+194-h,w,h);x+=w+if(book==null)5f else .8f
 if(leads)x+=min(stopTravel,(max-x-following).coerceAtLeast(0f))
 slot.key to place
 }.toMap()
 return alignRightEdges(items,rawPlaces,max) to row
}

// Keep the dragged item on its row. Overflow goes first on the next row.
internal fun availableDecorGap(items:List<Slot>,places:Map<String,Place>,width:Float,edge:Float,top:Float,bottom:Float):Int?{
 for((i,item) in items.withIndex()){
 val p=places[item.key]?:continue
 val floor=p.y+p.height
 if(floor<top+20f||floor>bottom+20f)continue
 val next=items.getOrNull(i+1)
 val q=next?.let{places[it.key]}?.takeIf{abs(it.y+it.height-floor)<2}
 if(q!=null&&(next?.isStop==true||item.isStop))continue
 if((q?.x?:edge)-p.x-p.width>=width+6f)return i+1
 }
 return null
}

internal fun fitEdit(sequence:List<Slot>,base:Map<String,Place>,key:String,floor:Float,
 byId:Map<String,JSONObject>,edge:Float,home:Boolean=false):List<Slot>{
 if(base.isEmpty()||sequence.any{it.key!=key&&it.key !in base})return sequence
 val target=base.values.minByOrNull{abs(it.y+it.height-floor)}?:return sequence
 fun level(p:Place)=((p.y+p.height)/213f).toInt()
 val board=level(target)
 val rows=sequence.groupBy{if(it.key==key)board else level(base.getValue(it.key))}.toSortedMap()
 val source=base[key]?.let(::level)
 fun rowSlots(group:List<Slot>)=group.map{if(it.rowStart)it.copy(rowStart=false) else it}
 fun spill(group:List<Slot>):Pair<List<Slot>,List<Slot>>{
 val row=rowSlots(group).toMutableList()
 val tail=ArrayDeque<Slot>()
 while(row.size>1){
 val (places,last)=shelfLayout(row,byId,edge,homeEditor=home)
 if(last==0)break
 val cut=row.indexOfFirst{level(places.getValue(it.key))>0}
 if(cut<1)break
 val held=row.indexOfFirst{it.key==key}
 if(held>=cut)tail.addFirst(row.removeAt(held-1))
 else{
 while(row.size>cut)tail.addFirst(row.removeAt(row.lastIndex))
 break
 }
 }
 return row to tail.map{it.copy(placement=-1f,atRight=false,rowStart=false)}
 }
 val (kept,displaced)=spill(rows.getValue(board))
 rows[board]=kept
 var pending=displaced
 // Try the old slot first.
 if(source!=null&&source!=board&&pending.isNotEmpty()){
 val old=rowSlots(rows[source].orEmpty()).toMutableList()
 val origin=base.getValue(key)
 val index=old.count{base.getValue(it.key).x<origin.x}
 old.addAll(index,pending)
 if(shelfLayout(old,byId,edge,homeEditor=home).second==0){
 rows[source]=old
 pending=emptyList()
 }
 }
 val result=ArrayList<Slot>(sequence.size)
 fun append(row:List<Slot>){
 row.forEachIndexed{i,item->
 val lead=i==0&&result.isNotEmpty()
 result.add(if(item.rowStart==lead)item else item.copy(rowStart=lead))
 }
 }
 for((number,group) in rows){
 if(number<=board||pending.isEmpty())append(group)
 else{
 val (next,tail)=spill(pending+group)
 append(next);pending=tail
 }
 }
 append(pending)
 return result
}

@Composable fun Bookcase(lib:Library,books:List<JSONObject>,name:String,editing:Boolean,sorted:Boolean=false,expand:Boolean=false,scene:JSONObject=lib.data,historical:Boolean=false,openDecor:Boolean=false,consumeDecor:()->Unit={},homeEditor:Boolean=false,parentScroll:androidx.compose.foundation.ScrollState?=null,open:(JSONObject,Rect,Boolean)->Unit){
 val art=artLocal.current;val decor=art.decor
 val byId=remember(books){books.associateBy{it.id()}}
 val order=remember(books){books.map{it.id()}.withIndex().associate{it.value to it.index}}
 var arrangement by remember(name,scene,sorted,books){val list=lib.slots(name,books,scene);mutableStateOf(if(homeEditor)scene.homeShelf(name,list,books,0f).ifEmpty{scene.homeAccents()} else if(sorted)list.sortedBy{slot->order[slot.ids.firstOrNull()]?:-1} else list)}
 val items=arrangement
 var resizing by remember(name,editing){mutableStateOf(false)}
 var scaleSize by remember(name,editing){mutableIntStateOf(0)}
 var movingShelf by remember(name,editing){mutableStateOf(false)}
 var undo by remember(name,editing){mutableStateOf<Pair<JSONObject,JSONObject>?>(null)}
 fun snapshot(change:()->Unit){
 val before=lib.data
 change()
 if(before!==lib.data)undo=before to lib.data
 }
 var selected by remember(name,editing){mutableStateOf(setOf<String>())}
 val stackBounds=remember{mutableMapOf<String,Rect>()}
 var impulse by remember{mutableFloatStateOf(1f)}
 var dropCount by remember{mutableIntStateOf(0)}
 var dropped by remember{mutableStateOf("")}
 var stack by remember{mutableStateOf("")}
 var tray by remember{mutableStateOf(false)}
 val lifted=liftLocal.current
 val owner=remember{Any()}
 val liveLamp=lampLocal.current
 val still=lifted.value!=null||tray||stack.isNotBlank()
 val displayLamp=remember(liveLamp,still){
 if(still)mutableStateOf(androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation{liveLamp.value}) else liveLamp
 }
 val editPositions=remember{object{var current=emptyMap<String,Place>();var edge=0f}}
 var resizeBase by remember{mutableStateOf(emptyMap<String,Place>())}
 fun sized(list:List<Slot>,edge:Float):List<Slot>{
 val key=selected.singleOrNull()?:return list
 val p=resizeBase[key]?:return list
 return fitEdit(list.map{if(it.key==key)it.copy(size=scaleSize) else it},resizeBase,key,p.y+p.height,byId,edge,homeEditor)
 }
 val scroller=rememberScrollState()
 LaunchedEffect(openDecor){if(openDecor){tray=true;consumeDecor()}}
 val scope=rememberCoroutineScope()
 val snack=remember{SnackbarHostState()}
 fun commit(list:List<Slot>,booksMoved:Boolean=false){
 snapshot{if(homeEditor)lib.save(lib.data.editHome(name,list,booksMoved)) else lib.commitShelf(name,list)}
 selected=emptySet()
 }
 fun remove(keys:Set<String>){
 if(homeEditor){
 val old=lib.data
 commit(arrangement.withoutSlots(arrangement.filter{it.key in keys&&it.ids.isEmpty()}.map{it.key}.toSet()))
 val saved=lib.data
 scope.launch{if(snack.showSnackbar("Removed from Home","Undo",duration=SnackbarDuration.Short)==SnackbarResult.ActionPerformed&&saved===lib.data)lib.save(old)}
 return
 }
 val initial=arrangement;val hidden=lib.layout(name).optJSONArray("hidden")?.strings()?:emptyList()
 val removed=arrangement.filter{it.key in keys}
 snapshot{lib.commitShelf(name,arrangement.withoutSlots(keys),hidden+removed.flatMap{it.ids})};selected=emptySet()
 val saved=lib.data
 scope.launch{if(snack.showSnackbar("Removed from shelf","Undo",duration=SnackbarDuration.Short)==SnackbarResult.ActionPerformed&&saved===lib.data)lib.commitShelf(name,initial,hidden)}
 }
 val surfaceLamp=remember(displayLamp){derivedStateOf{
  val light=displayLamp.value
  if(light.parallax==0f)light else light.copy(parallax=0f)
 }}
 val edges=remember(items,editing,historical){ShelfEdges()}
 CompositionLocalProvider(lampLocal provides surfaceLamp,shelfEdges provides edges){
 Column{
 BoxWithConstraints(Modifier.fillMaxWidth().then(if(expand)Modifier else Modifier.weight(1f))){
 val unit=LocalDensity.current.density
 val max=maxWidth.value-21
 val items=if(expand)remember(name,arrangement,books,max,scene.optJSONArray("homeDecor"),scene.optJSONObject("homePositions"),scene.optJSONObject("homeStops"),scene.optJSONObject("homeOffsets"),scene.optJSONObject("homeBookOrder")){
  scene.homeShelf(name,arrangement,books,max-22f)
 }else if(resizing)remember(arrangement,selected,scaleSize,max){sized(arrangement,max)}
 else if(!sorted&&!homeEditor&&!historical&&name.isBlank()&&lib.layout(name).optInt("starterCount",-1)==arrangement.size)
  remember(arrangement,byId,max){balanceStarter(arrangement,byId,max)}
 else arrangement
 var grabbed by remember{mutableStateOf("")}
 var drag by remember{mutableStateOf(Offset.Zero)}
 var base by remember{mutableStateOf(mapOf<String,Place>())}
 var landing by remember(name,editing){mutableStateOf<Pair<String,Offset>?>(null)}
 var progress by remember{mutableFloatStateOf(1f)}
 LaunchedEffect(landing,dropCount){
 if(landing!=null){
 androidx.compose.animation.core.animate(0f,1f,animationSpec=spring(.92f,430f)){value,_->progress=value}
 landing=null
 }
 }
 fun drawPosition(key:String,x:Float,y:Float,inset:Float=0f):IntOffset{
 val release=landing
 val from=if(grabbed==key)base[key]?.let{Offset(it.x*unit,it.y*unit)+drag} else if(release?.first==key)release.second else null
 val u=if(grabbed==key)0f else progress
 return if(from==null)IntOffset((x*unit).roundToInt(),((y-inset)*unit).roundToInt())
 else IntOffset((from.x+(x*unit-from.x)*u).roundToInt(),(from.y+(y*unit-from.y)*u-inset*unit).roundToInt())
 }
 var downPoint by remember{mutableStateOf(Offset.Zero)}
 var cursor by remember{mutableStateOf(Offset.Zero)}
 var start by remember{mutableStateOf(Offset.Zero)}
 var pileTarget by remember{mutableStateOf("")}
 var original by remember{mutableStateOf(listOf<Slot>())}
 val (places,row)=remember(items,byId,max,expand,homeEditor,sorted){
 shelfLayout(items,byId,max,expand,homeEditor,sorted)
 }
 val reveal=androidx.compose.animation.core.animateFloatAsState(
 if(shelfLaunch.current?.ready==false)0f else 1f,
 androidx.compose.animation.core.tween(lib.data.optInt("motionMs",310).coerceIn(0,180)),label="Shelf arrival")
 var homeRow by remember{mutableIntStateOf(0)}
 val homeY=remember{mutableFloatStateOf(0f)}
 val height=if(expand)androidx.compose.ui.platform.LocalView.current.height else constraints.maxHeight
 val timing=motionDuration.current
 val drop=remember(name,max,sorted,row){Animatable(0f)}
 var built by remember(name,max,sorted){mutableIntStateOf(row)}
 var count by remember(name,max,sorted){mutableIntStateOf(lib.books.size)}
 var activeRow by remember(name,max,sorted){mutableIntStateOf(-1)}
 // Reserving the row later flashes the finished shelf for one frame.
 val pending=!editing&&shouldUnfold(built,row,count,lib.books.size,!expand&&!historical&&timing>0)&&lib.tab==1
 val building=if(pending)row else activeRow
 LaunchedEffect(row,lib.books.size,editing,name,max,sorted,timing){
  if(!editing){
   val grow=pending
   built=row;count=lib.books.size
   if(grow){
    activeRow=row
    try{
     drop.snapTo(0f)
     withFrameNanos{}
     val target=(row*213*unit).toInt().coerceAtMost(scroller.maxValue)
     if(target-scroller.value>213*unit){
      snapshotFlow{scroller.value+height>=unit*(row*213+32)}.first{it}
     }
     // Scrolling through every row would evict the destination textures.
     val first=(row-kotlin.math.ceil(height/(213f*unit)).toInt()).coerceAtLeast(0)
     withContext(Dispatchers.Default){
      for(slot in items){
       val place=places[slot.key]?:continue
       if(place.y+place.height<first*213f)continue
       for(id in slot.ids){
        kotlinx.coroutines.yield()
        val book=byId[id]?:continue
        art.face(book,if(slot.face)"image" else "spine").prepareToDraw()
       }
      }
     }
     withFrameNanos{}
     if(!scroller.isScrollInProgress&&target>scroller.value&&target-scroller.value<=213*unit)
      scroller.animateScrollTo(target,tween(timing))
     drop.animateTo(1f,tween(timing*4,easing=LinearEasing))
    }finally{activeRow=-1}
   }
  }
 }
 fun move(){
 val p=cursor+Offset(0f,scroller.value.toFloat())
 drag=p-start
 val heldSlot=original.find{it.key==grabbed}
 pileTarget=original.firstOrNull{candidate->
 val place=base[candidate.key]
 !homeEditor&&candidate.key!=grabbed&&candidate.ids.size in 2..5&&heldSlot?.ids?.size==1&&place!=null&&
 p.x/unit in (place.x+10)..(place.x+place.width-10)&&p.y/unit in (place.y-24)..(place.y+place.height)
 }?.key.orEmpty()
 if(pileTarget!=""){arrangement=original;return}
 val origin=base[grabbed]?:return
 val floor=origin.y+origin.height+drag.y/unit
 val x=origin.x+drag.x/unit
 val order=reorderAt(original,base,grabbed,x,floor,max)
 arrangement=fitEdit(order,base,grabbed,floor,byId,max,homeEditor)
 }
 LaunchedEffect(grabbed,height,max,unit){while(grabbed.isNotEmpty()){
 val margin=42f*unit
 val speed=((cursor.y-(height-margin)).coerceAtLeast(0f)-(margin-cursor.y).coerceAtLeast(0f))/margin
 if(speed!=0f&&scroller.scrollBy(speed.coerceIn(-1f,1f)*9f*unit)!=0f)move()
 delay(20)
 }}
 SideEffect{editPositions.current=places;editPositions.edge=max}
 val latest by rememberUpdatedState(places)
 val latestItems by rememberUpdatedState(items)
 Box(Modifier.fillMaxWidth().graphicsLayer{alpha=reveal.value}.then(if(expand)Modifier.height(((row+1)*213).dp).onGloballyPositioned{
 homeY.floatValue=it.positionInRoot().y
 homeRow=(-homeY.floatValue/(213f*unit)).toInt().coerceAtLeast(0)
 } else Modifier.fillMaxHeight()).clip(RoundedCornerShape(11.dp)).pointerInput(editing,resizing){
 if(editing&&!resizing)awaitEachGesture{
 downPoint=awaitFirstDown(false,androidx.compose.ui.input.pointer.PointerEventPass.Initial).position
 }
 }.pointerInput(editing,resizing,name,lib.data,books,max,height,unit){
 val velocity=androidx.compose.ui.input.pointer.util.VelocityTracker()
 if(editing&&!resizing)detectDragGestures(onDragStart={point->
 velocity.resetTracking()
 val p=(downPoint+Offset(0f,scroller.value.toFloat()))/unit
 cursor=point
 val hit=latest.entries.filter{(_,r)->p.x in r.x-3..r.x+r.width+3&&p.y in r.y-5..r.y+r.height+5}.minByOrNull{(_,r)->abs(p.x-r.x-r.width/2)}
 if(hit!=null){landing=null;base=latest;original=latestItems;grabbed=hit.key;start=p*unit;cursor=point;drag=Offset.Zero}
 },onDragEnd={if(grabbed.isNotEmpty()){
 val speed=velocity.calculateVelocity()
 impulse=(.65f+hypot(speed.x,speed.y)/(unit*1150f)).coerceIn(.65f,1.9f)
 dropCount++
 if(pileTarget!=""){
 val moving=original.first{it.key==grabbed}
 dropped=pileTarget
 commit(original.withoutSlots(setOf(grabbed)).map{if(it.key==pileTarget)it.copy(ids=moving.ids+it.ids) else it})
 }else{
 base[grabbed]?.let{progress=0f;landing=grabbed to (Offset(it.x*unit,it.y*unit)+drag)}
 dropped=grabbed;commit(arrangement,homeEditor)}
 pileTarget="";grabbed=""}},onDragCancel={if(grabbed.isNotEmpty()){arrangement=original;pileTarget="";grabbed=""}}){e,_->
 if(grabbed.isNotEmpty()){velocity.addPosition(e.uptimeMillis,e.position);e.consume();cursor=e.position;move()}else{scroller.dispatchRawDelta(cursor.y-e.position.y);cursor=e.position}
 }
 }.then(if(expand)Modifier else Modifier.verticalScroll(scroller,enabled=!editing||resizing).padding(bottom=if(editing)0.dp else tabClearance.current))){
 val wildlifeTouch=remember{WildlifeTouch()}
 Box(Modifier.fillMaxWidth().height(((row+1)*213).dp).pointerInput(wildlifeTouch){
  awaitPointerEventScope{
   while(true){
    val event=awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
    val animal=wildlifeTouch.active?:continue
    for(change in event.changes)if(change.pressed)
     animal.near(change.position.x/density,change.position.y/density)
   }
  }
 }){
 val finish=remember(scene,name){scene.shelfFinish(name)}
 // Keep adjacent rows and the held item mounted, even during autoscroll.
 val viewport=remember(scroller,unit,height,expand){
  derivedStateOf{
   val start=if(expand)homeRow else (scroller.value/(213f*unit)).toInt()
   start..(start+kotlin.math.ceil(height/(213f*unit)).toInt())
  }
 }
 val window=remember(viewport,row,max){derivedStateOf{
  val range=viewport.value
  if(row<6&&max<600f)0..row else (range.first-1).coerceIn(0,row)..(range.last+1).coerceAtMost(row)
 }}
 val visible by window
 // Editing and rewind need a shared coordinate space across rows.
 val layered=!editing&&!historical
 val rows=remember(items,places,layered){
 if(layered)items.groupBy{slot->places.getValue(slot.key).let{((it.y+it.height)/213f).toInt()}}
 else mapOf(0 to items)
 }
 if(!layered)for(n in visible)key(n){ShelfPanel(finish,Modifier.offset(y=(213*n).dp).fillMaxWidth().height(213.dp))}
 val lit by animateFloatAsState(if(scene.optBoolean("deskLamp"))1f else 0f,tween(460),label="Lamp")
 val flight=shelfFlight.current
 val source=if(grabbed.isNotBlank())grabbed else if(!layered)flight?.key?.value else null
 val gap=places[source]
 if(editing&&grabbed.isNotBlank()&&gap!=null&&pileTarget.isEmpty()){
 Box(Modifier.offset(gap.x.dp,gap.y.dp).size(gap.width.dp,gap.height.dp)
 .background(Color.White.copy(alpha=.10f),RoundedCornerShape(4.dp))
 .border(1.dp,Color.White.copy(alpha=.6f),RoundedCornerShape(4.dp)))
 }
 val physics=scene.optBoolean("leanBooks",true)
 val contacts=remember(items,places,max,physics,editing){
 if(physics&&!editing)restingContacts(items,places,max) else emptyMap()
 }
 val rails=remember(items,places,editing,physics){
 if(editing||!physics||items.none{it.isStop})emptyList() else bookendRails(items,places)
 }
 val supports=remember(rails){rails.flatMap{rail->rail.keys.map{it to rail}}.toMap()}
 val example=if(localTour.current!=null&&!expand&&!historical)items.firstOrNull{it.ids.size==1}?.key else null
 val intro=openingClock.current
 // Limit recomposition to the visible rows and their neighbors.
 val rendering=tabRendering.current?:remember(lib,expand){derivedStateOf{lib.tab==(if(expand)0 else 1)}}
 val groups=if(!layered)0..0 else if(row<32)0..row else visible
 for(group in groups)key(group){
 ShelfRowWindow(group,window,layered,!art.constrained&&row<12&&items.size<=90&&max<600f){
 val baseY=group*213f
 val rowModifier=if(layered)Modifier.offset(y=baseY.dp).fillMaxWidth().height(213.dp)
 else Modifier.matchParentSize()
 val growing=group==building&&layered
 val members=rows[group].orEmpty()
 val cacheRow=remember(group,viewport,flight,members,layered,expand,art,max,growing,intro,parentScroll,scroller,lib,rendering){
  derivedStateOf{
   layered && max<600f && group in viewport.value &&
    !growing && intro==null && rendering.value &&
    !(parentScroll?:scroller).isScrollInProgress &&
    flight?.key?.value.let{key->key==null || members.none{it.key==key}}
  }
 }
 // Reuse the contents layer budget for the complete stationary row,
 // including on Lite. Never cache both the parent and its children.
 Box(rowModifier.graphicsLayer{
  compositingStrategy=if(cacheRow.value)CompositingStrategy.Offscreen else CompositingStrategy.Auto
 }){
 val rowLamp=remember(displayLamp,window,group){derivedStateOf{
  if(group in window.value)displayLamp.value else Lamp()
 }}
 if(layered)ShelfPanel(finish,Modifier.matchParentSize().roomPart(Part.WOOD).graphicsLayer{
  // Keep visible cabinet meshes resident between taps. During a scroll
  // the perspective changes continuously, so draw straight to the screen.
  compositingStrategy=if(!cacheRow.value && !art.constrained && max<600f && group in viewport.value &&
    !growing && intro==null && rendering.value &&
    !(parentScroll?:scroller).isScrollInProgress)
   CompositingStrategy.Offscreen else CompositingStrategy.Auto
 }.then(
 if(growing)Modifier.unfoldShelf{drop.value} else Modifier),rowLamp){
  if(growing || timing==0 || intro!=null || group !in window.value)0f else {
    val scrollY=if(expand)-homeY.floatValue else scroller.value.toFloat()
    (2f*((group+.5f)*213f*unit-scrollY)/height.coerceAtLeast(1)-1f).coerceIn(-1f,1f)
   }
 }
 // Scroll changes the cabinet mesh. Only repaint the contents when a book,
 // decoration or light moves relative to the shelf.
 Box(if(layered && max<600f)Modifier.matchParentSize().graphicsLayer{
  // Retain layout for fast tab switches, not a GPU texture for every
  // previously visited row on both tabs.
  clip=true
  // Moving bindings invalidate the entire texture every frame. Render
  // that row directly while retaining the wood and stationary rows.
  compositingStrategy=if(!cacheRow.value && group in viewport.value && rendering.value &&
    flight?.key?.value.let{key->key==null || members.none{it.key==key}})
   CompositingStrategy.Offscreen else CompositingStrategy.Auto
 } else Modifier.matchParentSize()){
 val reactions=remember(members){members.associate{it.key to ShelfReaction()}}
 val release=remember(members,places,supports,byId,flight,physics,layered,growing,contacts,max){
  derivedStateOf{
   val key=flight?.key?.value
   if(key==null||!physics||!layered||growing||members.none{it.key==key}) emptyMap()
   else shelfPressure(members,places,key,supports,byId,contacts,max)
  }
 }
 if(layered&&!growing){
 val missing=remember(members,flight,owner){derivedStateOf{
  val pickup=flight?.key?.value?:lifted.value?.takeIf{it.owner===owner}?.slotKey
  pickup?.takeIf{key->members.any{it.key==key}}
 }}
 // Snapshot the jacket art once per row. Opening a book warms the thumbnail
 // cache and must not recolor its binding halfway through the return.
 val covers=remember(members,byId,art){
  buildMap{
   for(slot in members)for(id in slot.ids){
    val book=byId[id]?:continue
    val thumb=art.peekThumb(art.thumbKey(book))?:continue
    put(if(slot.ids.size>1)"stack:$id" else slot.key,thumb)
   }
  }
 }
 val missingArt=remember(covers,members){
  members.filter{it.ids.size>1}.flatMap{it.ids}.filterNot{"stack:$it" in covers}
 }
 val jackets=if(missingArt.isEmpty())covers else key(covers,missingArt,byId){
  produceState(covers,art){
   value=withContext(Dispatchers.Default){
    covers+missingArt.mapNotNull{id->byId[id]?.let{"stack:$id" to art.thumbnail(it)}}.toMap()
   }
  }.value
 }
 val pill=navigationPill.current
 val plane=remember{arrayOfNulls<LayoutCoordinates>(1)}
 val extraTap=if(editing||historical)Modifier else Modifier.onPlaced{plane[0]=it}.pointerInput(pill){
  awaitEachGesture{
   val down=awaitFirstDown()
   val up=waitForUpOrCancellation()?:return@awaitEachGesture
   if((up.position-down.position).getDistance()>viewConfiguration.touchSlop ||
      up.uptimeMillis-down.uptimeMillis>=viewConfiguration.longPressTimeoutMillis)return@awaitEachGesture
   val root=plane[0]?.takeIf{it.isAttached}?.localToRoot(down.position)?:return@awaitEachGesture
   if(!pill.bounds.contains(root) && pill.hit(root)?.invoke()==true)up.consume()
  }
 }
 val depthLayer=remember(members,places,byId,contacts,supports,baseY,rowLamp,missing,art,jackets,edges,flight,release,reactions){
  Modifier.shelfDepth(members,places,byId,contacts,supports,baseY,rowLamp,missing,art,jackets,edges,flight,release,reactions)
 }
 Spacer(Modifier.matchParentSize().then(extraTap).graphicsLayer().roomPart(Part.DEPTH).then(depthLayer))
 }
 rows[group].orEmpty().forEach{slot->
 val r=places.getValue(slot.key)
 if(!layered&&((r.y+r.height)/213f).toInt() !in visible && slot.key!=source)return@forEach
 key(slot.key){
 val held=grabbed==slot.key
 val rail=supports[slot.key]
 val contact=contacts[slot.key]
 val left by animateFloatAsState(contact?.left?:r.x,spring(1f,270f),label="Shelf column")
 val top by animateFloatAsState(r.y,spring(1f,245f),label="Shelf row")


 val binding=byId[slot.ids.singleOrNull()]
 val weight=remember(binding,r.width,slot.decor,slot.ids.size){
 when{
 binding!=null->binding.weightProfile().mass
 slot.ids.size>1->1.9f
 else->ornamentFor(slot.decor)?.inertia?:1f
 }
 }
 val normalTilt=contact?.degrees?:0f
 val upright=!physics||slot.ids.size!=1||slot.face||held
 val resting=animateFloatAsState(if(upright)0f else normalTilt,spring(.94f,210f/weight),label="Shelf contact")
 val rest=if(rail==null||upright)resting else remember(rail){derivedStateOf{rail.contacts.value.getValue(slot.key).degrees}}
 // Read progress in the two neighbouring graphics layers, never in the row layout.
 val lean=if(!upright&&flight!=null&&grabbed.isBlank()){
 val response=remember(release,slot.key){derivedStateOf{release.value[slot.key]}}
 remember(rest,response,flight){derivedStateOf{
  response.value?.angle(rest.value,flight.progress.value)?:rest.value
 }}
 }else rest
 val reaction=reactions.getValue(slot.key)
 val bounce=reaction.bounce
 val kick=reaction.kick
 // A recycled row can still have a spring running from the previous drop.
 val mountedAt=remember{dropCount}
 LaunchedEffect(dropCount){
 if(dropCount==mountedAt)return@LaunchedEffect
 bounce.snapTo(0f)
 kick.snapTo(0f)
 val impact=places[dropped]?:return@LaunchedEffect
 if(abs(impact.y+impact.height-r.y-r.height)>3f)return@LaunchedEffect
 val distance=r.x+r.width/2-impact.x-impact.width/2
 if(abs(distance)>195f)return@LaunchedEffect
 val strength=impulse*exp(-abs(distance)/78f)/sqrt(weight)
 delay((abs(distance)*.62f).toLong())
 if(dropped==slot.key&&landing==null){
 launch{
 bounce.snapTo(-min(17f,10f*strength))
 bounce.animateTo(0f,spring(.34f,355f/weight))
 }
 }
 if(physics&&slot.ids.isNotEmpty()){
 val speed=(if(distance<0f)-1 else 1)*min(60f,42f*strength)
 kick.animateTo(0f,spring(.28f,240f/weight),initialVelocity=speed)
 }
 }
 val lift by animateFloatAsState(if(held)1f else 0f,spring(.63f,300f),label="Lift")
 val pressure by animateFloatAsState(if(pileTarget==slot.key).93f else 1f,spring(.44f,305f),label="Stack compression")
 // A direct flight-key read in the draw pass invalidates every cached row.
 val contactOpacity=remember(flight,slot.key){derivedStateOf{
  if(flight!=null && flight.key.value==slot.key)shelfContactAlpha(flight.progress.value) else 1f
 }}
 val inset=remember(slot){slot.setback()}
 val tile=Modifier.offset{drawPosition(slot.key,if(rail!=null)r.x else left,top-baseY,inset)}.then(if(!growing)Modifier else Modifier.graphicsLayer{
 compositingStrategy=CompositingStrategy.ModulateAlpha
 val p=((drop.value-.45f-.045f*r.x/max)/.505f).coerceIn(0f,1f)
 val solo=slot.ids.size==1&&!slot.face&&rows[group]?.size==1
 val tip=openingStep(p,.44f,.91f)
 val tilt=if(solo)lean.value else 0f
 val approach=openingStep(p,0f,.64f)
 alpha=openingStep(p,0f,.28f)
 transformOrigin=TransformOrigin(.5f,1f)
 val fall=(p/.54f).coerceAtMost(1f)
 val rebound=((p-.54f)/.46f).coerceIn(0f,1f)
 val impact=sin(rebound*3.1415927f)*(1-rebound)
 val angle=tilt*.017453293f
 translationX=-sin(angle)*size.height*.22f*(1-approach)
 translationY=-min(18f*density,size.height*.105f)*(1-fall*fall)-impact*3f*density/weight+
 size.width*.5f*(abs(sin(angle))-abs(sin(angle*tip)))
 scaleX=1f+.025f*(1-approach);scaleY=scaleX
 rotationY=(if(r.x<max*.5f)9f else -9f)*(1-approach)
 rotationZ=tilt*(tip-1f)+impact*.85f/weight
 cameraDistance=size.height*6
 }).then(
 if(rail==null)Modifier else Modifier.graphicsLayer{translationX=(rail.position(slot.key)-r.x)*density}
 ).size(r.width.dp,r.height.dp).zIndex(if(held)3f else 1f).drawWithCache{
 val pad=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{
  shader=android.graphics.RadialGradient(0f,0f,1f,0xff160b04.toInt(),0x00160b04,android.graphics.Shader.TileMode.CLAMP)
 }
 val half=size.width*.5f
 val dp=density
 onDrawBehind{
  val opacity=contactOpacity.value*reaction.contact()
  if(!held && opacity>0f){
   val angle=lean.value*.017453293f
   val bias=contactBias(sin(angle),r.width)
   val patch=half*cos(angle)
   val dx=patch*bias
   val pull=1f-opacity
   val c=drawContext.canvas.nativeCanvas
   // Diffuse shadow extends back across the wood, under the boards.
   c.save()
   c.translate(half+dx*.34f,size.height-dp*(2.6f-2f*pull))
   c.scale(patch*1.45f+dp*4f,dp*(7f+pull*3f))
   pad.alpha=(104f*opacity).roundToInt()
   c.drawCircle(0f,0f,1f,pad)
   c.restore()
   // Only the supporting edge gets the narrow, dark contact shadow.
   c.save()
   c.translate(half+dx,size.height-.25f*dp)
   c.scale(patch*1.27f*(1f-abs(bias))+dp*4.5f,dp*1.9f)
   pad.alpha=(196f*opacity*opacity).roundToInt()
   c.drawCircle(0f,0f,1f,pad)
   c.restore()
  }
 }
 }.graphicsLayer{transformOrigin=TransformOrigin(.5f,1f);translationY=(-reaction.rise()-6f*lift-r.width*.5f*sin(abs(lean.value)*.017453293f))*density
 rotationZ=if(held)(drag.x/unit*.015f).coerceIn(-2f,2f) else kick.value
 scaleX=1f+.025f*lift
 scaleY=scaleX*pressure
 shadowElevation=lift*10*density
 }.then(if(slot.ids.size==1)Modifier else Modifier.roomPart(if(slot.ids.isEmpty())Part.OBJECT else Part.BOOK)).then(if(slot.key in selected||slot.key==pileTarget)Modifier.border(2.dp,Color.White,RoundedCornerShape(4.dp)) else Modifier)
 fun choose(){if(resizing)return
 if(editing)selected=if(slot.key in selected)selected-slot.key else if(slot.ids.isEmpty()||items.any{it.key in selected&&it.ids.isEmpty()})setOf(slot.key) else selected+slot.key else if(slot.ids.size>1)stack=slot.key}
 val ornament=ornamentFor(slot.decor)
 if(ornament!=null){
 val picture=rememberDecor(decor,ornament.code)
 if(picture==null)Box(tile.awaitShelfImage(shelfLaunch.current)) else {
 val anchor=remember{DecorAnchor()}
 val placed=remember{object{var node:LayoutCoordinates?=null}}
 fun locate(coordinates:LayoutCoordinates){
 val offset=coordinates.positionInRoot()
 anchor.rect=Rect(offset,androidx.compose.ui.geometry.Size(coordinates.size.width.toFloat(),coordinates.size.height.toFloat()))
 }
 val moving=lifted.value?.anchor===anchor
 if(ornament.key=="lamp"&&!held&&!moving){
 Canvas(Modifier.offset(left.dp,(top-baseY).dp).size(r.width.dp,r.height.dp).zIndex(3f)){
 if(lit<=0f)return@Canvas
 val point=Offset(size.width*.5f,size.height*.32f)
 val radius=size.height*1.42f
 drawCircle(Brush.radialGradient(listOf(Color(0x77ffdd83),Color.Transparent),point,radius),radius,point,alpha=lit,blendMode=BlendMode.Screen)
 }
 }
 val slide=if(rail!=null&&slot.isStop&&!historical&&(!sorted||expand))
 Modifier.slideStop(rail,unit){amount,angle->
 val updated=lib.data.adjustStop(name,slot.key,amount,angle)
 if(updated!==lib.data)lib.save(updated)
 } else Modifier
 Box(tile.then(slide).onGloballyPositioned{coordinates->
 placed.node=coordinates
 locate(coordinates)
 }.graphicsLayer{alpha=if(moving)0f else 1f}.clickable(interactionSource=null,indication=null,enabled=!historical,onClickLabel="Open "+ornament.label){
 // Layer translations do not always trigger a new layout callback.
 placed.node?.takeIf{it.isAttached}?.let{locate(it)}
 if(editing)choose() else if(lifted.value==null&&anchor.rect.width>0f)lifted.value=DecorLift(owner,anchor,ornament,picture,rail?.hinge?:slot.hinge,slot.leftSide,slot.key,(r.x+r.width*.49f-15f)/r.height,(max-r.x-r.width*.49f)/r.height,213f/r.height)
 }){
 ObjectView(ornament,picture,Modifier.fillMaxSize().then(if(slot.leftSide)Modifier.graphicsLayer{scaleX=-1f} else Modifier),plant=if(ornament.plantDecor)plantNow(scene,slot.key) else null,hinge={rail?.hinge?:slot.hinge})
 if(editing && ornament.key=="pothos"){
  // Share the pot's pivot, lift, rotation and landing spring during edits.
  val editorPlant=plantNow(scene,slot.key)
  Pothos(Modifier.fillMaxSize(),editorPlant,
   (r.x+r.width*.49f-15f)/r.height,(max-r.x-r.width*.49f)/r.height,
   213f/r.height,slot.key.hashCode()){runner->
   if(held)VineLoad(anchor=drag.x/(unit*r.height))
   else vineContact(r,base[grabbed]?.let{it.copy(x=it.x+drag.x/unit,y=it.y+drag.y/unit)},runner.nodes(editorPlant.length),runner=runner)
  }
 }
 }
 }
 }else if(slot.decor.isNotBlank()){
 val picture=rememberDecor(decor,slot.decor)
 if(picture==null)Box(tile.awaitShelfImage(shelfLaunch.current)) else Image(picture.asImageBitmap(),"Decoration",tile.clickable(interactionSource=null,indication=null){choose()})
 }
 else if(slot.ids.size>1){
  val pose=poseLocal.current
  val top=remember{arrayOfNulls<LayoutCoordinates>(1)}
  val falling=remember(slot,flight){derivedStateOf{
   flight?.stack?.value?.takeIf{it.key==slot.key && it.shelf==name}
  }}
  Column(tile.onPlaced{top[0]=it}){
   slot.ids.forEachIndexed{index,id->key(id){
    val b=byId.getValue(id)
    val memberKey="stack:${slot.key}:$id"
    val entry=Modifier.size(140.dp,22.dp).graphicsLayer{
     val picked=falling.value
     translationY=if(picked==null)0f else size.height*stackOffset(index,picked.index,
      picked.returning,if(picked.returning||index>=picked.index)0f else flight!!.progress.value)
    }.onGloballyPositioned{stackBounds[id]=it.boundsInRoot()}
    CompositionLocalProvider(shelfSlot provides memberKey){
     Pic(b,true,entry,pullable=!editing&&!historical,horizontal=true,
      obstructed=if(editing||historical)null else ({
       if(timing>0 && !bounce.isRunning)scope.launch{
        bounce.animateTo(0f,spring(.64f,510f/weight,.015f),initialVelocity=-185f/sqrt(weight))
       }
      })){rect->
       if(editing)choose() else{
        val start=top[0]?.takeIf{it.isAttached}?.positionInRoot()?.y?:rect.top-index*rect.height
        if(!historical)pose.stack=StackPickup(name,slot.key,id,index,start)
        open(b,rect,true)
       }
      }
    }
   }}
  }
 }
 else byId[slot.ids.first()]?.let{b->CompositionLocalProvider(shelfSlot provides slot.key,sourceLean provides lean){Pic(b,!slot.face,if(example==slot.key)tile.guide("book") else tile,pullable=!editing&&!historical&&!slot.face,
  obstructed=if(editing||historical)null else ({
   if(timing>0 && !bounce.isRunning)scope.launch{
    bounce.animateTo(0f,spring(.64f,510f/weight,.015f),initialVelocity=-185f/sqrt(weight))
   }
  })){if(editing)choose() else open(b,it,!slot.face)}}}
 }}
 }
 if(layered && !growing)ShelfOverhang(Modifier.align(Alignment.TopCenter).zIndex(2f),rowLamp)
 }
 }
 ShelfLife(lib,expand){activeShelf->
 val alive=remember(items){items.any{studioByCode[it.decor]?.plantDecor==true}}
 val target=if(alive&&layered&&!still&&timing>0&&intro==null&&building<0&&activeShelf)
  wildlifeTarget(items,places,viewport,scroller,expand,height,unit) else null
 if(target!=null)items.firstOrNull{it.key==target.host&&it.decor!="studio:pothos"}?.let{
  ShelfVisitors(it,places,contacts,max,viewport,physics,wildlifeTouch,target.guest)
 }
 for(slot in items)if(slot.decor=="studio:pothos")key("vine",slot.key){
 val pot=places.getValue(slot.key)
 val rowIndex=((pot.y+pot.height)/213f).toInt()
 val popup=lifted.value
 val pile=fallenLeaves(slot.key)
 val vineMounted by remember(rowIndex,window){derivedStateOf{rowIndex in (window.value.first-4)..window.value.last}}
 val visiting=target?.host==slot.key
 val habitatVisible=remember(rowIndex,viewport){derivedStateOf{rowIndex in (viewport.value.first-1)..viewport.value.last}}
 if(vineMounted&&pile.count>0&&rowIndex!=building){
 val fallen=remember(pot,row,max){Habitat(pot,null,rowIndex<row,0f,null,max)}
 val leaf=art.leafTexture
 val img by produceState<Bitmap?>(if(leaf.isInitialized())leaf.value else null,leaf){
 if(value==null)value=withContext(Dispatchers.IO){leaf.value}
 }
 val brush=remember{android.graphics.Paint(3)}
 val box=remember{android.graphics.RectF()}
 Canvas(Modifier.fillMaxWidth().offset(y=(pot.y+pot.height+(if(rowIndex<row)213f else 0f)-16f).dp).height(32.dp).zIndex(4f)){
 val h=pot.height*density
 img?.let{picture->for(i in 0 until pile.count){
 restingLeaf(drawContext.canvas.nativeCanvas,brush,box,picture,pot.x*density+fallen.landingX(i,h,slot.key.hashCode()),size.height*.5f,h,i)
 }}
 }
 }
 if(!editing&&rowIndex!=building&&(slot.key==grabbed||vineMounted||visiting)&&!(popup?.owner===owner&&popup?.slotKey==slot.key)&&rememberDecor(decor,slot.decor)!=null){
 val held=grabbed==slot.key
 val plant=plantNow(scene,slot.key)
  Pothos(Modifier.offset{
 drawPosition(slot.key,pot.x,pot.y)
 }.size(pot.width.dp,pot.height.dp).zIndex(5f).then(if(intro==null)Modifier else Modifier.graphicsLayer{
 alpha=openingStep(intro.value,.54f,.60f)
 }),plant,(pot.x+pot.width*.49f-15f)/pot.height,(max-pot.x-pot.width*.49f)/pot.height,213f/pot.height,slot.key.hashCode(),habitat=if((plant.growing||visiting||plant.shootDays>0f)&&!historical&&!editing&&intro==null)
 remember(pot,places,items,contacts,row){
 val decorEdge=items.asSequence().filter{it.key!=slot.key&&it.decor.isNotBlank()}
 .mapNotNull{places[it.key]}.filter{abs(it.y+it.height-pot.y-pot.height)<12f}
 .minByOrNull{abs(it.x-pot.x)}
 Habitat(pot,null,rowIndex<row,0f,decorEdge,max)
 }
 else null,touch=wildlifeTouch,pile=pile,flightArea=Modifier.fillMaxWidth().offset(y=(pot.y-pot.height*1.65f).dp).height((pot.height*3.1f+if(rowIndex<row)213f else 0f).dp).zIndex(7f),visiting=if(visiting)habitatVisible else null){runner->
 when{
 held->VineLoad(anchor=drag.x/(unit*pot.height))
 grabbed.isNotBlank()->vineContact(pot,base[grabbed]?.let{it.copy(x=it.x+drag.x/unit,y=it.y+drag.y/unit)},runner.nodes(plant.length),runner=runner)
 else->vineContact(pot,places[flight?.key?.value],runner.nodes(plant.length),((flight?.progress?.value?:0f)*4f).coerceIn(0f,1f),runner)
 }
 }
 }
 }
 }
 }
 }
 }
 SnackbarHost(snack,Modifier.align(Alignment.BottomCenter).padding(bottom=if(editing)0.dp else tabClearance.current))
 }
 if(editing&&resizing)Row(Modifier.fillMaxWidth().padding(bottom=tabClearance.current),verticalAlignment=Alignment.CenterVertically){
 TextButton({resizing=false}){Text("Cancel")}
 Slider(scaleSize.toFloat(),{scaleSize=it.roundToInt()},Modifier.weight(1f),valueRange=32f..154f)
 Text("$scaleSize",fontSize=12.sp)
 TextButton({
 val keep=selected
 commit(sized(items,editPositions.edge),homeEditor)
 selected=keep;resizing=false
 }){Text("Apply")}
 }
 if(editing&&!resizing)Row(Modifier.padding(bottom=tabClearance.current).horizontalScroll(rememberScrollState()).padding(vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
 val picked=items.filter{it.key in selected};val ids=picked.flatMap{it.ids}
 if(undo?.second===lib.data)Action("Undo"){undo?.let{if(it.second===lib.data)lib.save(it.first)};undo=null;selected=emptySet()}
 Action("Decor"){tray=true}
 if(!homeEditor&&ids.isNotEmpty())Action("Move to shelf"){movingShelf=true}
 if(picked.size==1){
 val item=picked.first()
 if(item.isBinding&&(item.atRight||item.placement>=0f))Action("Auto lean"){
 commit(items.map{if(it.key==item.key)it.copy(atRight=false,placement=-1f) else it})
 selected=setOf(item.key)
 }
 if(item.decor.isNotBlank())Action("Size"){resizeBase=editPositions.current;scaleSize=item.size.coerceIn(32,154);resizing=true}
 fun nudge(delta:Int){
 val i=items.indexOf(item)
 if(i+delta !in items.indices)return
 val next=items.toMutableList()
 for(j in listOf(i,i+delta))next[j]=items[2*i+delta-j].copy(rowStart=items[j].rowStart,placement=-1f,atRight=false)
 commit(next,item.ids.isNotEmpty());selected=setOf(item.key)
 }
 if(items.first()!=item)Action("←"){nudge(-1)}
 if(items.last()!=item)Action("→"){nudge(1)}
 }
 val end=picked.singleOrNull()?.takeIf{it.isStop}
 if(end!=null)Action(if(end.leftSide)"Move to right end" else "Move to left end"){
 val group=editPositions.current.takeIf{map->items.all{it.key in map}}?.let{bookendRails(items,it)}?.firstOrNull{it.stop.key==end.key}
 val target=group?.books?.firstOrNull()?.first
 val moved=items.toMutableList()
 val at=items.indexOf(end)
 moved.removeAt(at)
 val index=if(target==null)at else items.indexOfFirst{it.key==target}
 moved.add(index,end.copy(leftSide=!end.leftSide))
 commit(moved)
 }
 val bust=picked.singleOrNull()?.takeIf{it.decor=="studio:bust"}
 if(bust!=null)Action(if(bust.support)"Decor only" else "Use as bookend"){
 commit(items.map{if(it.key==bust.key)it.copy(support=!it.support) else it})
 }

 if(!homeEditor&&ids.isNotEmpty()){
 if(picked.size==1 && ids.size>1)Action("Edit stack"){stack=picked.first().key}
 Action("Stack / split"){
 if(ids.size !in 2..6||picked.any{it.ids.isEmpty()})lib.error="Select two to six books, or one stack."
 else{
 val result=items.filterNot{it.key in selected}.toMutableList()
 result.addAll(items.indexOf(picked.first()),if(picked.size==1)ids.map{Slot(it,listOf(it))} else listOf(Slot(uid(),ids)))
 commit(result)
 }
 }
 Action("Face"){commit(items.map{if(it.key in selected&&it.ids.size==1)it.copy(face=!it.face) else it})}
 }
 if(picked.isNotEmpty())Action(if(ids.isEmpty())"Remove" else "Hide"){if(selected.isNotEmpty())remove(selected)}
 if(!homeEditor&&lib.layout(name).optJSONArray("hidden")?.length()?.let{it>0}==true)Action("Restore"){snapshot{lib.commitShelf(name,items,emptyList())}}
 }
 }
 }
 DisposableEffect(owner){onDispose{if(lifted.value?.owner===owner)lifted.value=null}}
 if(movingShelf)MoveShelf(lib,name,{movingShelf=false}){target->
 val ids=items.filter{it.key in selected}.flatMap{it.ids}.toSet()
 snapshot{lib.save(lib.data.relocate(ids,name,target))}
 selected=emptySet();movingShelf=false
 }
 var addLeft by remember{mutableStateOf(false)}
 val densityForDrop=LocalDensity.current.density
 fun insertDecor(code:String,edge:Int){
 val slot=Slot(if(homeEditor)"home-"+uid() else uid(),decor=code,size=edge,leftSide=addLeft&&code.startsWith("studio:bookend"))
 val after=items.indexOfLast{it.key in selected}
 val gap=if(after<0&&!slot.isStop)availableDecorGap(items,editPositions.current,slot.widthOf(null),editPositions.edge,
 scroller.value/densityForDrop,(scroller.value+scroller.viewportSize)/densityForDrop) else null
 val index=gap?:if(slot.leftSide)items.indexOfFirst{it.key in selected}.coerceAtLeast(0) else if(slot.isStop&&after<0){
 val first=items.indexOfFirst{it.isBinding}
 if(first<0)0 else first+items.drop(first).take(4).takeWhile{it.isBinding}.size
 }else if(after<0)items.indexOfFirst{slot->editPositions.current[slot.key]?.let{it.y+it.height>=scroller.value/densityForDrop+20f}==true}.plus(1) else after+1
 val inserted=items.toMutableList().apply{
 val lead=slot.leftSide&&getOrNull(index)?.rowStart==true
 if(lead)this[index]=this[index].copy(rowStart=false)
 add(index,slot.copy(rowStart=lead))
 }
 val anchor=items.getOrNull(if(slot.leftSide)index else index-1)?:items.firstOrNull()
 val p=editPositions.current[anchor?.key]
 commit(if(p==null)inserted else fitEdit(inserted,editPositions.current,slot.key,p.y+p.height,byId,editPositions.edge,homeEditor),homeEditor)
 selected=setOf(slot.key)
 scope.launch{
 withFrameNanos{}
 val place=editPositions.current[slot.key]?:return@launch
 val floor=((place.y+place.height+16)*densityForDrop).roundToInt()
 val top=(floor-213*densityForDrop).roundToInt().coerceAtLeast(0)
 val target=when{top<scroller.value->top;floor>scroller.value+scroller.viewportSize->floor-scroller.viewportSize;else->scroller.value}
 scroller.animateScrollTo(target)
 }
 tray=false
 }
 if(tray)Dialog(onDismissRequest={tray=false}){
 Surface(shape=RoundedCornerShape(18.dp),color=bg){
 Column(Modifier.padding(16.dp)){
 Row(verticalAlignment=Alignment.CenterVertically){Title("Studio",24,Modifier.weight(1f));CloseButton{tray=false}}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 FilterChip(addLeft,{addLeft=true},{Text("Left end")})
 FilterChip(!addLeft,{addLeft=false},{Text("Right end")})
 }
 Hint("Tap Done, then drag the top to tilt or the base to slide.")
 Spacer(Modifier.height(12.dp))
 Row{ExtrasButton("decor"){insertDecor(it,88)};ImportDecoration(lib){insertDecor(it,88)}}
 StudioGrid(decor){insertDecor(it.code,it.size)}
 }
 }
 }
 items.firstOrNull{it.key==stack}?.let{pile->
 ShelfDialog(onDismissRequest={stack=""},title={Title("Stack",22)},text={Column{
 pile.ids.forEachIndexed{i,id->val b=byId.getValue(id)
 Row(verticalAlignment=Alignment.CenterVertically){
 Text(b.str("title"),Modifier.weight(1f).clickable{stack="";lib.selected=id;stackBounds[id]?.let{open(b,it,true)}})
 if(i>0)TextButton({val ids=pile.ids.toMutableList();java.util.Collections.swap(ids,i,i-1);commit(items.map{if(it==pile)pile.copy(ids=ids) else it})}){Text("↑")}
 TextButton({val rest=pile.ids-id;commit(items.flatMap{if(it!=pile)listOf(it) else listOf(pile.copy(ids=rest),Slot(id,listOf(id)))});if(rest.size==1)stack=""}){Text("Out")}
 }
 }
 }},confirmButton={DialogAction({stack=""}){Text("Done")}})
 }
}




internal data class ShelfFinish(val wood:String,val color:Int,val light:Int,val image:String="",val preset:Int=0){
 // A saved photo can remain available while a collection finish is active.
 val usesCabinet get()=preset in 1..4
 val background get()=if(usesCabinet)"preset:$preset" else image
 fun json()=JSONObject().put("wood",wood).put("color",color).put("light",light).put("image",image).put("preset",preset)
}
internal fun JSONObject.shelfFinish(name:String):ShelfFinish{
 val all=optJSONObject("shelfFinishes")
 val selected=all?.optJSONObject(name)?:all?.optJSONObject("")
 if(selected==null && str("wood").isBlank())return defaultShelfFinish
 if(selected!=null && selected.optInt("preset")==0 && selected.str("image").isEmpty() && selected.str("wood").isEmpty() && selected.optInt("color")==0)return defaultShelfFinish.copy(light=selected.optInt("light",50).coerceIn(0,100))
 return ShelfFinish(selected?.optString("wood")?:str("wood"),
     selected?.optInt("color",0)?.coerceIn(0,100)?:0,
     selected?.optInt("light",50)?.coerceIn(0,100)?:50,selected?.str("image").orEmpty(),selected?.optInt("preset")?:0)
}

// Match the oak recess, landing and rounded lip in the shelf and shared images.
internal val oakShading=listOf(
 0f to 0x0024110A, .04f to 0x0024110A, .13f to 0x16200E06, .42f to 0x08FFC580,
 .83f to 0x0C180702, .908f to 0x0A200900, .932f to 0x0AFFE1AE,
 .96f to 0x00301005, 1f to 0x00200B04)
internal const val oakEdge=0x50210F08

// Place the lip in front of the resting bindings. Picked books are drawn
// above this layer and naturally leave its short band of shade.
@Composable private fun ShelfOverhang(modifier:Modifier,lamp:State<Lamp>){
 Spacer(modifier.fillMaxWidth().fillMaxHeight(.175f).roomPart(Part.LIP).drawWithCache{
  val w=size.width
  val h=size.height
  val front=h*(1f/32f)/.175f
  val inset=w/48f
  // The wood already contains the bevel. Fade the cast shadow in below it.
  val shade=Brush.verticalGradient(0f to Color.Transparent,
   .20f to Color(0x38150702),.52f to Color(0x20100702),1f to Color.Transparent,
   startY=front,endY=h)
  val shadowSize=androidx.compose.ui.geometry.Size(w-2*inset,h-front)
  onDrawBehind{
   drawRect(shade,Offset(inset,front),shadowSize,alpha=(1f-lamp.value.brightness*.26f).coerceIn(.65f,1f))
  }
 })
}

@Composable internal fun ShelfPanel(finish:ShelfFinish,modifier:Modifier,view:State<Lamp>?=null,shade:Boolean=true,sight:()->Float={0f}){
 val lamp=lampLocal.current
 Box(modifier){
 val bitmap=rememberShelfImage(if(finish.usesCabinet)finish.background else "preset:1")
 val wall=if(!finish.usesCabinet && finish.image.isNotEmpty())rememberShelfImage(finish.image) else null
 if(bitmap!=null){
  Spacer(Modifier.matchParentSize().graphicsLayer().drawWithCache{
   val cabinet=CabinetPlanes(bitmap.asAndroidBitmap(),size.width,size.height,finish.preset,finish.color,wall?.asAndroidBitmap())
   onDrawBehind{
    val eye=(view?:lamp).value
    cabinet.render(drawContext.canvas.nativeCanvas,eye.parallax,eye.elevation*.45f+sight()*.55f)
   }
  })

 }else Box(Modifier.matchParentSize().awaitShelfImage(shelfLaunch.current))
 if(shade)ShelfShade(finish)
 }
}
@Composable private fun BoxScope.ShelfShade(finish:ShelfFinish){
 val lamp=lampLocal.current
 val tone=remember(finish.wood){runCatching{Color(android.graphics.Color.parseColor(finish.wood)).copy(alpha=.30f)}.getOrDefault(Color.Transparent)}
 Spacer(Modifier.matchParentSize().drawWithCache{
 val h=size.height
 val oak=finish.background=="preset:1"
 val vertical=if(oak)Brush.verticalGradient(*oakShading.map{it.first to Color(it.second)}.toTypedArray(),endY=h)
 else if(finish.usesCabinet)Brush.verticalGradient(
  0f to Color.Transparent,.08f to Color(0x22000000),.46f to Color.Transparent,
  .91f to Color(0x46000000),1f to Color.Transparent,endY=h)
 else Brush.verticalGradient(0f to Color.Transparent,.06f to Color(0x67000000),
  .46f to Color.Transparent,.92f to Color(0x48000000),1f to Color.Transparent,endY=h)
 val edgeShade=if(oak)Color(oakEdge) else Color(0x66000000)
 val horizontal=Brush.horizontalGradient(listOf(edgeShade,Color.Transparent,Color.Transparent,edgeShade))
 val recess=Brush.horizontalGradient(0f to Color(0x7A180B02),.043f to Color(0x10000000),.069f to Color(0x70100000),.18f to Color.Transparent,.82f to Color.Transparent,.931f to Color(0x69100000),.957f to Color(0x10FFFFFF),1f to Color(0x62140000))
 val hood=Brush.verticalGradient(0f to Color.Transparent,.035f to Color.Transparent,.05f to Color(0x53130000),.13f to Color(0x6C100600),.36f to Color.Transparent)
 val glow=Brush.radialGradient(listOf(Color.White,Color.Transparent),Offset(size.width*.5f,h*.12f),max(size.width,h)*.86f)
 val rim=Brush.radialGradient(listOf(Color.White,Color.Transparent),Offset.Zero,size.width*.64f)
 onDrawBehind{
 if(tone.alpha>0f)drawRect(tone)
 drawRect(vertical)
 if(!finish.usesCabinet)drawRect(horizontal)
 if(finish.background.isEmpty()){
  drawRect(recess,topLeft=Offset(0f,h*.042f),size=androidx.compose.ui.geometry.Size(size.width,h*.873f))
  drawRect(hood)
 }
 val light=lamp.value
 val illumination=(finish.light-50)/50f+(light.brightness-.5f)*.42f
 if(abs(light.tilt)>.015f){
 val x=size.width*(.5f+.45f*light.tilt)
 drawContext.canvas.save()
 drawContext.canvas.translate(x,0f)
 drawRect(rim,Offset(-x,0f),size,alpha=.11f*abs(light.tilt))
 drawContext.canvas.restore()
 }
 if(illumination<0f)drawRect(Color.Black,alpha=-illumination*.58f)
 if(illumination>0f)drawRect(glow,alpha=illumination*.36f)
 }
 })
}


// A gap only affects the binding immediately touching it. Keep the existing
// direction of support and clear the slot before the returning spine arrives.
internal fun gapResponse(book:Place,gap:Place):Float{
 val before=book.x<gap.x
 val distance=if(before)gap.x-book.x-book.width else book.x-gap.x-gap.width
 if(distance !in -0.1f..1.1f)return 0f
 return (if(before)1 else -1)*atan2(min(5f,gap.width*.18f),book.height)*57.29578f
}
internal class ShelfReaction {
 val bounce=Animatable(0f)
 val kick=Animatable(0f)
 fun rise()=abs(bounce.value)
 fun contact()=1f-openingStep(rise(),0f,4f)
}
internal const val leanSettled=.68f

internal data class Pressure(val degrees:Float,val delay:Float,val inertia:Float,val yieldDegrees:Float=0f){
 fun angle(rest:Float,progress:Float):Float{
  val start=clearShelf+delay
  val u=((progress-start)/(.29f*inertia)).coerceIn(0f,1f)
  // The covers press outwards before the gap opens. On return the same
  // clearance is established before the book re-enters the slot.
  val give=if(yieldDegrees==0f)0f else yieldDegrees*exposedLength(progress)*
   (1f-openingStep(progress,clearShelf,clearShelf+.12f))
  if(u<=0f)return rest+give
  // Critically damped rotational step, brought to rest at the support.
  val x=8f*u
  val settled=if(u>=1f)1f else (1f-(1f+x)*exp(-x))/(1f-9f*exp(-8f))
  val allowed=if(rest*degrees<0f)degrees.coerceIn(-abs(rest)*.45f,abs(rest)*.45f) else degrees
  return rest+give+allowed*settled.coerceIn(0f,1f)
 }
}

// A load travels through touching spines only. Each side may consume at
// most a third of the empty slot, leaving clearance at the upper corners.
internal fun shelfPressure(row:List<Slot>,places:Map<String,Place>,key:String,
 rails:Map<String,BookendRail>,books:Map<String,JSONObject>,
 contacts:Map<String,ShelfContact> = emptyMap(),edge:Float=Float.POSITIVE_INFINITY):Map<String,Pressure>{
 val line=row.sortedBy{places.getValue(it.key).x}
 val center=line.indexOfFirst{it.key==key}
 if(center<0||line[center].ids.size!=1)return emptyMap()
 val gap=places.getValue(key)
 val mass=books[line[center].ids.first()]?.weightProfile()?.mass?:1f
 val result=mutableMapOf<String,Pressure>()
 fun pose(slot:Slot)=rails[slot.key]?.contacts?.value?.get(slot.key)?:contacts[slot.key]
 fun centerX(slot:Slot):Float{
  val box=places.getValue(slot.key)
  return (pose(slot)?.left?:box.x)+box.width*.5f
 }
 for(direction in intArrayOf(-1,1)){
  var neighbor=gap
  var span=min(gap.width*.32f,7f*sqrt(mass))
  var lag=0f
  var i=center+direction
  val first=i
  val tilt=pose(line[center])?.degrees?:0f
  val cosine=cos(tilt*.017453293f)
  var give=Float.POSITIVE_INFINITY
  while(i in line.indices){
   val slot=line[i]
   if(slot.ids.size!=1||slot.face||rails[slot.key]!==rails[key])break
   val r=places.getValue(slot.key)
   if(abs(r.y+r.height-gap.y-gap.height)>2f)break
   val rest=pose(slot)?.degrees?:0f
   if(abs(rest-tilt)>.1f)break
   val space=direction*(centerX(slot)-centerX(line[i-direction]))*cosine-(r.width+neighbor.width)*.5f
   if(space>1.1f || space< -1f)break
   val inertia=sqrt(books[slot.ids.first()]?.weightProfile()?.mass?:1f).coerceIn(.84f,1.19f)
   val contact=min(r.height,neighbor.height)
   val force=min(gap.width*.13f,3.8f)*sqrt(mass)*(contact/max(r.height,neighbor.height))
   give=min(give,atan2((force-space.coerceAtLeast(0f)).coerceAtLeast(0f),r.height*inertia)*57.29578f)
   val limit=min(span,r.height*.065f)
   val angle=atan2(limit,r.height)*57.29578f
   result[slot.key]=Pressure(-direction*angle,lag,inertia)
   span=limit*.49f
   lag=min(.10f,lag+.023f)
   neighbor=r
   i+=direction
  }
  if(first==i || rails[key]!=null || !edge.isFinite())continue
  // A touching group shares one angular displacement. A wall, ornament,
  // or the next stationary book limits the entire group.
  val stop=line.getOrNull(i)
  val wall=if(stop==null) (if(direction>0)edge-3f else 22f)
   else centerX(stop)-direction*places.getValue(stop.key).width*.5f
  var j=first
  while(j!=i){
   val slot=line[j]
   val r=places.getValue(slot.key)
   val reach=direction*(wall-centerX(slot))-r.width*.5f
   val limit=asin((reach/r.height).coerceIn(0f,1f))*57.29578f
   give=min(give,(limit-direction*tilt).coerceAtLeast(0f))
   j+=direction
  }
  if(direction*tilt<0f)give=min(give,abs(tilt))
  if(give>0f){
   j=first
   while(j!=i){
    val id=line[j].key
    result[id]=result.getValue(id).copy(yieldDegrees=direction*give)
    j+=direction
   }
  }
 }
 return result
}
internal data class ShelfContact(val left:Float,val degrees:Float)

// The lower right corner of each binding rests on the board. For parallel
// spines the distance between pivots projected onto the cover normal is
// exactly the thickness of the next binding. Test every top corner against
// the wall, including tall volumes behind a short final book.
internal fun restingContacts(items:List<Slot>,places:Map<String,Place>,edge:Float):Map<String,ShelfContact>{
 val result=mutableMapOf<String,ShelfContact>()
 val run=mutableListOf<Slot>()
 fun pack(group:List<Slot>,from:Float,to:Float,reverse:Boolean,support:Place?=null){
 val ordered=if(reverse)group.asReversed() else group
 val books=ordered.map{places.getValue(it.key)}
 val wall=to
 val start=from+books.first().width
 fun extent(angle:Float):Float{
 var right=start
 val sine=sin(angle)
 val cosine=cos(angle).coerceAtLeast(.00001f)
 var pivot=start
 for(i in books.indices){
 val book=books[i]
 if(i>0)pivot+=book.width/cosine
 // The sloping edge can pass above a short ornament. Reserve its far
 // edge for the next group, even when two groups lean towards each other.
 val reach=book.height*sine
 val required=if(reverse||support==null)reach else
 max(min(reach,support.height*sine/cosine),reach-support.width*.5f)
 right=max(right,pivot+required)
 }
 return right
 }
 var low=0f
 // Slide sparse groups closer to their support instead of balancing on a tip.
 val limit=30f*.017453293f
 var high=limit
 repeat(22){
 val mid=(low+high)*.5f
 if(extent(mid)<=wall)low=mid else high=mid
 }
 val cosine=cos(low).coerceAtLeast(.00001f)
 var pivot=start+max(0f,wall-extent(low))
 for(i in books.indices){
 val book=books[i]
 if(i>0)pivot+=book.width/cosine
 val left=pivot-book.width*(1f+cosine)*.5f
 // Reflect the solved pivots, never the cover artwork or reading order.
 val x=if(reverse)from+to-left-book.width else left
 result[ordered[i].key]=ShelfContact(x,(if(reverse)-low else low)*57.29578f)
 }
 }
 fun settle(wall:Float=edge-3f,support:Place?=null){
 if(run.isEmpty())return
 val first=places.getValue(run.first().key)
 val last=places.getValue(run.last().key)
 if(last.x+last.width<wall){
 val row=((first.y+first.height)/213f).toInt()
 if(row%3==2 && run.size>=6){
 // A pair of outward-leaning groups starts at adjacent feet near the centre.
 val split=run.size/2
 val unoccupied=wall-last.x-last.width
 val middle=places.getValue(run[split].key).x+unoccupied*.5f
 pack(run.subList(0,split),first.x,middle-.4f,true)
 pack(run.subList(split,run.size),middle+.4f,wall,false,support)
 }else pack(run,first.x,wall,row%3==1,support)
 }
 run.clear()
 }
 var floor=Float.NaN
 for(slot in items){
 val book=places.getValue(slot.key)
 if(abs(book.y+book.height-floor)>2f)settle()
 floor=book.y+book.height
 when {
 slot.face||slot.ids.size!=1 -> if(slot.isStop||run.lastOrNull()?.let{places.getValue(it.key)}?.let{book.x-it.x-it.width<=5.1f}!=false)run.clear() else settle(book.x,book)
 slot.atRight||slot.placement>=0f&&book.x>22.5f&&
 (run.isEmpty()||places.getValue(run.last().key).let{book.x-it.x-it.width>2f}) -> settle(book.x)
 else -> run.add(slot)
 }
 }
 settle()
 return result
}

internal fun restingAngles(items:List<Slot>,places:Map<String,Place>,edge:Float):Map<String,Float>{
 val contacts=restingContacts(items,places,edge)
 return items.associate{it.key to (contacts[it.key]?.degrees?:0f)}
}

@Composable private fun rememberDecor(decor:Decor,code:String):Bitmap?=key(decor,code){
 produceState(decor.cached(code)){
  if(value==null)value=withContext(Dispatchers.IO){decor.image(code)}
 }.value
}


// Keep tab and wildlife invalidations out of the shelf layout and book layers.
@Composable private fun ShelfLife(lib:Library,home:Boolean,content:@Composable (Boolean)->Unit){
 val active by remember(lib,home){derivedStateOf{lib.tab==(if(home)0 else 1)}}
 content(active)
}

@Composable private fun ShelfRowWindow(index:Int,window:State<IntRange>,layered:Boolean,retain:Boolean,content:@Composable ()->Unit){
 val near by remember(window,index){derivedStateOf{index in window.value}}
 var seen by remember(window,layered,retain){mutableStateOf(false)}
 if(!layered||seen||near){
  if(layered&&retain&&!seen)SideEffect{seen=true}
  content()
 }
}
