package app.q04ti.shelf.compose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import kotlinx.coroutines.launch
import kotlin.math.*
import org.json.JSONArray
import org.json.JSONObject

// A filtered shelf may be missing titles. Patch the stop only, preserving every
// hidden or out-of-view item and any newer edits made while the spring settled.
internal fun JSONObject.adjustStop(name:String,key:String,fraction:Float):JSONObject{
 val layouts=optJSONObject("layouts")?:return this
 val shelf=name.ifBlank{"All books"}
 val layout=layouts.optJSONObject(shelf)?:return this
 val items=layout.optJSONArray("items")?.objects()?:return this
 if(items.none{it.str("key")==key})return this
 val updated=JSONArray(items.map{if(it.str("key")==key)it.with("opening" to fraction.coerceIn(0f,1f)) else it})
 return with("layouts" to layouts.with(shelf to layout.with("items" to updated)))
}


internal const val stopTravel=34f
internal val Slot.isStop get()=decor.startsWith("studio:bookend")||(decor=="studio:bust"&&support)
internal val Slot.isBinding get()=ids.size==1&&!face&&decor.isEmpty()

// Decode once per decor cache at half resolution and retain just the four cutouts.
internal fun bookendImages(context:Context):List<Bitmap>{
 val atlas=checkNotNull(BitmapFactory.decodeResource(context.resources,R.drawable.bookends,
  BitmapFactory.Options().apply{inSampleSize=2;inScaled=false}))
 return bookends.indices.map{index->
  val box=when(index){
   0->Rect(199,17,525,585)
   1->Rect(745,17,1074,587)
   2->Rect(190,643,532,1236)
   else->Rect(745,643,1078,1237)
  }
  box.scaleTo(atlas.width,atlas.height)
  Bitmap.createBitmap(atlas,box.left,box.top,box.width(),box.height())
 }
}

private fun Rect.scaleTo(w:Int,h:Int){
 set(left*w/1254,top*h/1254,right*w/1254,bottom*h/1254)
}

// Positions are solved in shelf dp. The rightmost side touches the post at
// its actual height. Taller pages can extend over its tip, never through it.
internal class BookendRail(val stop:Slot,val books:List<Pair<String,Place>>,val post:Place){
 val keys=books.map{it.first}+stop.key
 val start=books.first().second.x
 val tight=start+books.sumOf{it.second.width.toDouble()}.toFloat()
 val travel=(post.x-tight).coerceAtLeast(0f)
 var amount by mutableFloatStateOf(stop.opening)
 val contacts=derivedStateOf{solve(amount)}
 fun position(key:String)=if(key==stop.key)tight+travel*amount else contacts.value.getValue(key).left
 fun solve(fraction:Float):Map<String,ShelfContact>{
  val wall=tight+travel*fraction.coerceIn(0f,1f)
  val first=start+books.first().second.width
  fun reach(a:Float):Float{
   val c=cos(a)
   val s=sin(a)
   var x=first
   var edge=x
   for(i in books.indices){
    val b=books[i].second
    if(i>0)x+=b.width/c
    edge=max(edge,x+min(b.height,post.height/c)*s)
   }
   return edge
  }
  var lo=0f
  // Leave enough horizontal clearance above short stops for the next item.
  val overhang=max(1f,books.maxOf{it.second.height}-post.height)
  var hi=min(.5235988f,asin(((post.width-2f)/overhang).coerceIn(0f,1f)))
  if(fraction>0f)repeat(15){
   val mid=(lo+hi)*.5f
   if(reach(mid)<=wall)lo=mid else hi=mid
  }
  val c=cos(lo)
  var pivot=first+max(0f,wall-reach(lo))
  val result=HashMap<String,ShelfContact>(books.size)
  for(i in books.indices){
   val (key,b)=books[i]
   if(i>0)pivot+=b.width/c
   result[key]=ShelfContact(pivot-b.width*(1+c)*.5f,lo*57.29578f)
  }
  return result
 }
}

internal fun bookendRails(items:List<Slot>,places:Map<String,Place>):List<BookendRail>{
 val result=mutableListOf<BookendRail>()
 val row=mutableListOf<Pair<String,Place>>()
 var floor=Float.NaN
 for(slot in items){
  val p=places.getValue(slot.key)
  if(abs(floor-p.y-p.height)>2f)row.clear()
  floor=p.y+p.height
  if(slot.isBinding)row.add(slot.key to p) else{
   if(slot.isStop&&row.isNotEmpty())result.add(BookendRail(slot,row.toList(),p))
   row.clear()
  }
 }
 return result
}

internal fun Modifier.slideStop(rail:BookendRail,density:Float,save:(Float)->Unit)=composed{
 val haptic=LocalHapticFeedback.current
 val commit by rememberUpdatedState(save)
 val scope=rememberCoroutineScope()
 var settling by remember(rail){mutableStateOf<kotlinx.coroutines.Job?>(null)}
 val span=max(1f,rail.travel*density)
 val state=rememberDraggableState{pixels->
  val before=rail.amount
  val next=(before+pixels/span).coerceIn(0f,1f)
  rail.amount=next
  if(before!=next&&(next==0f||next==1f))haptic.performHapticFeedback(HapticFeedbackType.LongPress)
 }
 fun settle(target:Float,speed:Float){
  settling?.cancel()
  settling=scope.launch{
   val motion=Animatable(rail.amount)
   motion.updateBounds(0f,1f)
   motion.animateTo(target,spring(.86f,380f,.001f),initialVelocity=speed){rail.amount=value}
   commit(rail.amount)
  }
 }
 Modifier.semantics{
  stateDescription="Bookend, "+(rail.amount*100).roundToInt()+" percent open"
  customActions=listOf(CustomAccessibilityAction("Straighten books"){settle(0f,0f);true},
   CustomAccessibilityAction("Lean books"){settle(1f,0f);true})
 }.draggable(state,Orientation.Horizontal,onDragStarted={settling?.cancel()},onDragStopped={velocity->
  val v=(velocity/span).coerceIn(-4f,4f)
  val end=(rail.amount+v*.055f).coerceIn(0f,1f)
  settle(if(end<.05f)0f else if(end>.95f)1f else end,v)
 })
}
