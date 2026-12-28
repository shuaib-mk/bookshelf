package app.q04ti.shelf.compose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.geometry.Offset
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
internal fun JSONObject.adjustStop(name:String,key:String,fraction:Float,hinge:Float=0f):JSONObject{
 if(key=="home-0"||key=="home-1"){
  if(homeAccents().none{it.key==key&&it.isStop})return this
  val poses=optJSONObject("homeStops")?:JSONObject()
  val pose=JSONObject().with("opening" to fraction.coerceIn(0f,1f),"hinge" to hinge.coerceIn(0f,.38f))
  return with("homeStops" to poses.with(key to pose))
 }
 val layouts=optJSONObject("layouts")?:return this
 val shelf=name.ifBlank{"All books"}
 val layout=layouts.optJSONObject(shelf)?:return this
 val items=layout.optJSONArray("items")?.objects()?:return this
 if(items.none{it.str("key")==key})return this
 val updated=JSONArray(items.map{if(it.str("key")==key)it.with("opening" to fraction.coerceIn(0f,1f),"hinge" to hinge.coerceIn(0f,.38f)) else it})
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
 val direction=if(stop.leftSide)-1f else 1f
 private fun project(x:Float,width:Float)=if(stop.leftSide)-x-width else x
 val start=books.first().second.let{project(it.x,it.width)}
 val tight=start+books.sumOf{it.second.width.toDouble()}.toFloat()
 val travel=(project(post.x,post.width)-tight).coerceAtLeast(0f)
 var amount by mutableFloatStateOf(stop.opening)
 val hinged=stop.decor.startsWith("studio:bookend")
 // Tilting widens the footprint by the projected thickness of the
 // inner bindings. Reserve that space even at the tight end of the slide.
 private val inner=(tight-start-books.first().second.width).coerceAtLeast(0f)
 val limit=minOf(.38f,acos((inner/(inner+max(.0001f,travel))).coerceIn(0f,1f)),
  asin(((post.width-2f)/books.maxOf{it.second.height}).coerceIn(0f,1f)))
 var hinge by mutableFloatStateOf(if(hinged)min(limit,stop.hinge) else 0f)
 private fun wall(f:Float):Float{
  val room=inner*(1f/cos(hinge)-1f)
  return tight+room+(travel-room)*f.coerceIn(0f,1f)
 }
 val contacts=derivedStateOf{solve(amount)}
 fun position(key:String)=if(key==stop.key)project(wall(amount),post.width) else contacts.value.getValue(key).left
 fun solve(fraction:Float):Map<String,ShelfContact>{
  val wall=wall(fraction)
  val first=start+books.first().second.width
  val slope=tan(hinge)
  val height=post.height*cos(hinge)
  var outer=first
  fun reach(a:Float):Float{
   outer=first
   val c=cos(a)
   val s=sin(a)
   var x=first
   var edge=x
   for(i in books.indices){
    val b=books[i].second
    if(i>0)x+=b.width/c
    edge=max(edge,x+min(b.height,height/c)*max(0f,s-c*slope))
    outer=max(outer,x+b.height*s)
   }
   return edge
  }
  var lo=hinge
  // Leave enough horizontal clearance above short stops for the next item.
  var hi=.5235988f
  if(fraction>0f||hinge>0f)repeat(15){
   val mid=(lo+hi)*.5f
   val edge=reach(mid)
   if(edge<=wall&&outer-edge<=post.width-2f)lo=mid else hi=mid
  }
  val c=cos(lo)
  var pivot=first+max(0f,wall-reach(lo))
  val result=HashMap<String,ShelfContact>(books.size)
  for(i in books.indices){
   val (key,b)=books[i]
   if(i>0)pivot+=b.width/c
   result[key]=ShelfContact(project(pivot-b.width*(1+c)*.5f,b.width),direction*lo*57.29578f)
  }
  return result
 }
}

internal fun bookendRails(items:List<Slot>,places:Map<String,Place>):List<BookendRail>{
 val result=mutableListOf<BookendRail>()
 var i=0
 fun sameRow(a:Slot,b:Slot):Boolean{
  val p=places.getValue(a.key);val q=places.getValue(b.key)
  return abs(p.y+p.height-q.y-q.height)<2f
 }
 while(i<items.size){
  if(!items[i].isBinding){i++;continue}
  val first=i++
  while(i<items.size&&items[i].isBinding&&sameRow(items[first],items[i]))i++
  val left=items.getOrNull(first-1)?.takeIf{it.isStop&&it.leftSide&&sameRow(it,items[first])}
  val right=items.getOrNull(i)?.takeIf{it.isStop&&!it.leftSide&&sameRow(it,items[first])}
  val split=when{left==null->first;right==null->i;else->first+(i-first)/2}
  fun attach(stop:Slot,group:List<Slot>){
   if(group.isNotEmpty())result.add(BookendRail(stop,group.map{it.key to places.getValue(it.key)},places.getValue(stop.key)))
  }
  if(left!=null)attach(left,items.subList(first,split).asReversed())
  if(right!=null)attach(right,items.subList(split,i))
 }
 return result
}

internal fun Modifier.slideStop(rail:BookendRail,density:Float,save:(Float,Float)->Unit)=composed{
 val haptic=LocalHapticFeedback.current
 val commit by rememberUpdatedState(save)
 val scope=rememberCoroutineScope()
 var settling by remember(rail){mutableStateOf<kotlinx.coroutines.Job?>(null)}
 val span=max(1f,rail.travel*density)
 val node=remember{object{var coordinates:LayoutCoordinates?=null}}
 fun move(next:Float){
  val before=rail.amount
  rail.amount=next
  if(before!=next&&(next==0f||next==1f))haptic.performHapticFeedback(HapticFeedbackType.LongPress)
 }
 fun settle(target:Float,speed:Float,tilt:Boolean=false){
  settling?.cancel()
  settling=scope.launch{
   val motion=Animatable(if(tilt)rail.hinge else rail.amount)
   motion.updateBounds(0f,if(tilt)rail.limit else 1f)
   motion.animateTo(target,spring(.86f,380f,.001f),initialVelocity=speed){
    if(tilt)rail.hinge=value else rail.amount=value
   }
   commit(rail.amount,rail.hinge)
  }
 }
 Modifier.semantics{
  stateDescription="Bookend, "+(rail.amount*100).roundToInt()+" percent open"
  customActions=listOf(CustomAccessibilityAction("Straighten books"){settle(0f,0f);true},
   CustomAccessibilityAction("Lean books"){settle(1f,0f);true})+
   if(rail.hinged)listOf(CustomAccessibilityAction("Set plate upright"){settle(0f,0f,true);true},
    CustomAccessibilityAction("Tilt plate"){settle(min(.32f,rail.limit),0f,true);true}) else emptyList()
 }.onPlaced{node.coordinates=it}.pointerInput(rail,span){
  // The knob moves under the pointer. Use a fixed screen-space origin so a
  // frame of movement cannot feed back into the next drag sample.
  awaitEachGesture{
   val down=awaitFirstDown(requireUnconsumed=false)
   val coords=node.coordinates?:return@awaitEachGesture
   if(!coords.isAttached)return@awaitEachGesture
   val start=coords.localToRoot(down.position).x
   val grab=awaitHorizontalTouchSlopOrCancellation(down.id){change,_->change.consume()}
    ?:return@awaitEachGesture
   settling?.cancel()
   val tilt=rail.hinged&&down.position.y<coords.size.height*.35f
   val initialAngle=rail.hinge
   val lever=max(1f,coords.size.height-down.position.y)
   val initial=rail.amount
   val tracker=VelocityTracker()
   tracker.addPosition(down.uptimeMillis,Offset(start,0f))
   fun sample(change:androidx.compose.ui.input.pointer.PointerInputChange){
    val current=node.coordinates?:return
    if(!current.isAttached)return
    val x=current.localToRoot(change.position).x
    tracker.addPosition(change.uptimeMillis,Offset(x,0f))
    if(tilt){
     val a=asin((sin(initialAngle)+rail.direction*(x-start)/lever).coerceIn(0f,sin(rail.limit)))
     if(a==0f&&rail.hinge>0f)haptic.performHapticFeedback(HapticFeedbackType.LongPress)
     rail.hinge=a
    }else move((initial+rail.direction*(x-start)/span).coerceIn(0f,1f))
    change.consume()
   }
   sample(grab)
   val released=horizontalDrag(grab.id){sample(it)}
   if(tilt){
    val speed=if(released)(rail.direction*tracker.calculateVelocity().x/lever).coerceIn(-1.2f,1.2f) else 0f
    val target=(rail.hinge+speed*.035f).coerceIn(0f,rail.limit)
    settle(if(target<.035f)0f else target,speed,true)
    return@awaitEachGesture
   }
   val v=if(released)(rail.direction*tracker.calculateVelocity().x/span).coerceIn(-4f,4f) else 0f
   val end=(rail.amount+v*.055f).coerceIn(0f,1f)
   settle(if(end<.05f)0f else if(end>.95f)1f else end,v)
  }
 }
}
