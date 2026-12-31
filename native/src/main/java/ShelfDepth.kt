package app.q04ti.shelf.compose

import android.graphics.*
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.nativeCanvas
import org.json.JSONObject
import kotlin.math.*

// Last rendered extrusion in local pixels. Reading it on tap avoids sampling
// a newer sensor event between the shelf frame and the pickup frame.
internal class ShelfEdges { val offsets=mutableMapOf<String,Offset>() }
internal val shelfEdges=staticCompositionLocalOf<ShelfEdges?>{null}

internal fun pickupBlend(progress:Float):Float{
 return openingStep(progress,.065f,.14f)
}

private class DepthItem(val slot:Slot,val box:Place,val contact:ShelfContact?,book:JSONObject?){
 val ink=runCatching{Color.parseColor(book?.str("color"))}.getOrDefault(0xff392819.toInt())
 val board=androidx.core.graphics.ColorUtils.blendARGB(ink,Color.BLACK,.42f)
 val depth=if(slot.face) .32f else .91f+(slot.key.hashCode() and 15)*.006f
 var angle=Float.NaN
 var sine=0f
 var cosine=1f
 fun rotateTo(degrees:Float){
  if(angle==degrees)return
  angle=degrees
  val radians=degrees*(PI/180).toFloat()
  sine=sin(radians)
  cosine=cos(radians)
 }
}

// The back edges share one vanishing point. Draw them before the actual
// spines so adjacent books occlude the projections, regardless of draw order.
internal fun Modifier.shelfDepth(slots:List<Slot>,places:Map<String,Place>,books:Map<String,JSONObject>,
 contacts:Map<String,ShelfContact>,rails:Map<String,BookendRail>,base:Float,
 light:State<Lamp>,missing:State<String?>,art:BookArt,jackets:Map<String,Bitmap>,edges:ShelfEdges,flight:ShelfFlight?)=drawWithCache{
 val entries=slots.map{DepthItem(it,places.getValue(it.key),contacts[it.key],books[it.ids.firstOrNull()])}
 val rect=RectF()
 val shadow=Paint(Paint.FILTER_BITMAP_FLAG).apply{colorFilter=PorterDuffColorFilter(0xff1b0a02.toInt(),PorterDuff.Mode.SRC_IN)}
 val cover=Paint(Paint.FILTER_BITMAP_FLAG).apply{alpha=115}
 val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 val unit=density
 val mid=size.width/(2*unit)
 val paper=LinearGradient(0f,-12f,0f,0f,intArrayOf(0xff8a6848.toInt(),0xffdfc39c.toInt(),0xfff6e6c4.toInt()),null,Shader.TileMode.CLAMP)
 val gloss=LinearGradient(0f,0f,0f,150f,0x440c0500,0x9a0e0600.toInt(),Shader.TileMode.CLAMP)
 val depthProgress=androidx.compose.runtime.derivedStateOf{
  if(flight!=null && missing.value!=null && flight.key.value==missing.value)
   flight.progress.value.coerceAtMost(leanSettled) else 1f
 }
 onDrawBehind{
  val c=drawContext.canvas.nativeCanvas
  val eye=light.value.parallax
  val removed=missing.value
  val gap=removed?.let{places[it]}
  val progress=depthProgress.value
  val blend=pickupBlend(progress)
  c.save()
  c.scale(unit,unit)
  c.clipRect(6f,5f,2*mid-6f,194f)
  for(pass in 0..1)for(i in entries.indices){
   val item=entries[i]
   val slot=item.slot
   val r=item.box
   val key=slot.key
   if(key==removed && (slot.ids.isEmpty() || if(pass==0)progress>=.35f else blend>=1f))continue
   if(slot.ids.isEmpty()){
    if(pass==0 && !slot.isStop){
     val bitmap=art.decor.cached(slot.decor)?:continue
     val offset=12f-5f*light.value.tilt
     shadow.alpha=66
     rect.set(r.x+offset,r.y-base+5,r.x+offset+r.width,r.y-base+5+r.height)
     c.drawBitmap(bitmap,null,rect,shadow)
     shadow.alpha=29
     rect.offset(2f,1f)
     c.drawBitmap(bitmap,null,rect,shadow)
    }
    continue
   }
   val contact=rails[key]?.contacts?.value?.get(key)?:item.contact
   val rest=contact?.degrees?:0f
   val degrees=if(gap!=null&&key!=removed&&slot.ids.size==1&&!slot.face&&contact!=null&&rails[key]===rails[removed])
    flightLean(rest,gapResponse(r,gap),progress) else rest
   item.rotateTo(degrees)
   val sin=item.sine;val cos=item.cosine
   val w=r.width;val h=r.height
   val x=contact?.left?:r.x
   val y=r.y-base-w*.5f*abs(sin)
   val reach=((mid-x-w*.5f-h*sin)/mid*14f+eye*8f)*item.depth
   c.save()
   c.translate(x,y)
   c.rotate(degrees,w*.5f,h)
   if(pass==0){
    // Penumbra on the recessed wood, independent of the floor contact.
    val shift=reach*.55f+19f-6f*light.value.tilt
    c.translate(shift*cos+sin*9f,9f*cos-shift*sin)
    for(k in 3 downTo 0){
     val f=k*1.8f
     paint.color=if(k==0)0x530f0600 else 0x200f0600
     if(key==removed)paint.alpha=(paint.alpha*(1f-openingStep(progress,0f,.35f))).roundToInt()
     c.drawRoundRect(-f,-f,w+f,h+f,2f+f,2f+f,paint)
    }
   }else{
    val rise=min(12f*item.depth,(y+h*(1-cos)-w*.5f*abs(sin)-9f).coerceAtLeast(0f))
    val dx=reach*cos-rise*sin
    val dy=-rise*cos-reach*sin
    if(slot.ids.size==1){
     val offset=Offset(dx*unit,dy*unit)
     if(edges.offsets[key]!=offset)edges.offsets[key]=offset
    }
    val fading=key==removed && blend>0f
    if(fading)c.saveLayerAlpha(min(dx,0f)-1f,min(dy,0f)-1f,w+max(dx,0f)+1f,h+max(dy,0f)+1f,((1f-blend)*255).roundToInt())
    val a=if(dx>=0)w else 0f
    // Skew cached rectangles instead of tessellating a new path for each sensor sample.
    if(abs(dx)>.15f){
     c.save()
     c.translate(a,0f)
     c.skew(0f,dy/dx)
     rect.set(min(0f,dx),0f,max(0f,dx),h)
     paint.color=item.board
     c.drawRect(rect,paint)
     if(abs(dx)>1.2f && !slot.face && slot.ids.size==1){
      jackets[key]?.let{c.drawBitmap(it,null,rect,cover)}
      paint.strokeWidth=.65f
      paint.color=0x70ffeecc
      c.drawLine(dx,0f,dx,h,paint)
      paint.color=0x770a0300
      c.drawLine(.12f*dx,0f,.12f*dx,h,paint)
     }
     paint.alpha=255;paint.shader=gloss;c.drawRect(rect,paint);paint.shader=null
     c.restore()
    }
    if(dy<-.15f){
     c.save()
     c.skew(dx/dy,0f)
     paint.color=item.board
     c.drawRect(0f,dy,w,.25f,paint)
     if(!slot.face){
      val b=min(1.45f,w*.09f)
      paint.shader=paper;c.drawRect(b,dy+.35f,w-b,0f,paint);paint.shader=null
      paint.color=0x42593316;paint.strokeWidth=.27f
      if(slot.ids.size==1)for(j in 1..6){
       val u=b+(w-2*b)*j/7f
       c.drawLine(u,0f,u,dy+.35f,paint)
      }
     }else{
      paint.color=0xffdbc49d.toInt();paint.strokeWidth=1.15f
      c.drawLine(0f,dy*.5f,w,dy*.5f,paint)
     }
     c.restore()
    }
    if(fading)c.restore()
   }
   c.restore()
  }
  c.restore()
 }
}

internal fun Modifier.bindingRelief(spine:Boolean,cloth:Boolean)=drawWithCache{
 val w=size.width;val h=size.height
 val edge=if(spine).18f else .048f
 val paint=Paint().apply{
  shader=LinearGradient(0f,0f,w,0f,intArrayOf(0x68100500,0x14fff7cb,0x29fff5cf,0,0x06000000,0x40090100,0x80090200.toInt()),
   floatArrayOf(0f,edge*.38f,edge,.42f,.65f,1f-edge*.4f,1f),Shader.TileMode.CLAMP)
  alpha=if(cloth)172 else 235
 }
 onDrawWithContent{
  drawContent()
  drawContext.canvas.nativeCanvas.drawRect(0f,0f,w,h,paint)
 }
}
