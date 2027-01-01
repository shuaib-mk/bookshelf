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

// Both renderers meet at the plane of the spines. Only the exposed length
// of the cover belongs in front of the neighboring books.
internal const val gripEnd=.05f
internal const val clearShelf=.22f
internal fun exposedLength(progress:Float)=openingStep(progress,gripEnd,clearShelf)
internal fun shelfContactAlpha(progress:Float)=1f-exposedLength(progress)

// Shared, feathered shadows. A narrow spine spreads more light than a wide cover.
internal fun penumbraMask(wide:Boolean):Bitmap{
 val n=64
 val pixels=IntArray(n*n)
 for(y in 0 until n){
  val v=y/(n-1f)
  val vertical=openingStep(v,0f,.28f)*(1f-openingStep(v,.74f,1f))
  for(x in 0 until n){
   val distance=abs(x/(n-1f)-.5f)*2f
   val horizontal=1f-openingStep(distance,if(wide).47f else 0f,1f)
   pixels[y*n+x]=Color.argb((255*vertical*horizontal).roundToInt(),22,10,3)
  }
 }
 return Bitmap.createBitmap(pixels,n,n,Bitmap.Config.ARGB_8888)
}
private val narrowShade by lazy{penumbraMask(false)}
private val wideShade by lazy{penumbraMask(true)}
// Fade the shelf spine only after the matching model is opaque.
internal fun pickupBlend(progress:Float)=openingStep(progress,gripEnd*.5f,gripEnd)

// Give the short slide its own clock. exposedLength eases both ends of the
// slide, then the free book starts from rest. Reverse the same path on return.
internal fun shelfTimeline(time:Float):Float{
 val t=time.coerceIn(0f,1f)
 val slide=.34f
 return if(t<slide)clearShelf*t/slide
 else clearShelf+(1f-clearShelf)*easeBook((t-slide)/(1f-slide))
}
internal fun freeTravel(progress:Float):Float =
 ((progress-clearShelf)/(1f-clearShelf)).coerceIn(0f,1f)

internal fun visiblePageRise(top:Float,depth:Float):Float =
 min(12f*depth,(top-9f).coerceAtLeast(0f))

private class DepthItem(val slot:Slot,val box:Place,val contact:ShelfContact?,book:JSONObject?){
 val body=if(slot.ids.size==1)book?.bindingBody() else null
 val paper=body?.takeUnless{slot.face}?.let{model->
  val strip=Bitmap.createBitmap(model.leaves,model.width,1,Bitmap.Config.ARGB_8888)
  BitmapShader(strip,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP).apply{
   setLocalMatrix(Matrix().apply{setScale(box.width/model.width,1f)})
  }
 }
 val ink=runCatching{Color.parseColor(book?.str("color"))}.getOrDefault(0xff392819.toInt())
 val board=androidx.core.graphics.ColorUtils.blendARGB(ink,Color.BLACK,.42f)
 val depth=if(slot.face) .32f else .91f+(slot.key.hashCode() and 15)*.006f
 var lastEdge=Offset.Unspecified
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

// A side projecting left lies behind its left neighbor. Walk inward from
// both ends, so the nearer page block always covers the receding board.
internal class ShelfDepthOrder(count:Int){
 private val indices=IntArray(count)
 private var left=0
 private var right=count
 fun reset(){left=0;right=indices.size}
 fun add(index:Int,dx:Float){
  if(dx<0f)indices[--right]=index else indices[left++]=index
 }
 val size get()=left+indices.size-right
 operator fun get(i:Int)=indices[if(i<left)i else right+(i-left)]
}

internal fun Modifier.shelfDepth(slots:List<Slot>,places:Map<String,Place>,books:Map<String,JSONObject>,
 contacts:Map<String,ShelfContact>,rails:Map<String,BookendRail>,base:Float,
 light:State<Lamp>,missing:State<String?>,art:BookArt,jackets:Map<String,Bitmap>,edges:ShelfEdges,flight:ShelfFlight?,release:State<Map<String,Pressure>>)=drawWithCache{
 val entries=slots.map{DepthItem(it,places.getValue(it.key),contacts[it.key],books[it.ids.firstOrNull()])}.sortedBy{it.box.x}
 val order=ShelfDepthOrder(entries.size)
 val rect=RectF()
 val shadow=Paint(Paint.FILTER_BITMAP_FLAG).apply{colorFilter=PorterDuffColorFilter(0xff1b0a02.toInt(),PorterDuff.Mode.SRC_IN)}
 val cover=Paint(Paint.FILTER_BITMAP_FLAG).apply{alpha=115}
 val cast=Paint(Paint.FILTER_BITMAP_FLAG)
 val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 val unit=density
 val mid=size.width/(2*unit)
 val paper=LinearGradient(0f,-12f,0f,0f,intArrayOf(0xff8a6848.toInt(),0xffdfc39c.toInt(),0xfff6e6c4.toInt()),null,Shader.TileMode.CLAMP)
 val gloss=LinearGradient(0f,0f,0f,150f,0x440c0500,0x9a0e0600.toInt(),Shader.TileMode.CLAMP)
 val depthProgress=androidx.compose.runtime.derivedStateOf{
  if(flight!=null && missing.value!=null && flight.key.value==missing.value)
   flight.progress.value.coerceAtMost(if(release.value.isEmpty()).35f else leanSettled) else 1f
 }
 onDrawBehind{
  val c=drawContext.canvas.nativeCanvas
  val eye=light.value.parallax
  val removed=missing.value
  val pressure=release.value
  val progress=depthProgress.value
  val remaining=1f-exposedLength(progress)
  c.save()
  c.scale(unit,unit)
  c.clipRect(6f,5f,2*mid-6f,194f)
  order.reset()
  for(pass in 0..1)for(i in 0 until (if(pass==0)entries.size else order.size)){
   val item=entries[if(pass==0)i else order[i]]
   val slot=item.slot
   val r=item.box
   val key=slot.key
   if(key==removed && (slot.ids.isEmpty() || if(pass==0)progress>=.35f else remaining<=0f))continue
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
   val degrees=pressure[key]?.angle(rest,progress)?:rest
   item.rotateTo(degrees)
   val sin=item.sine;val cos=item.cosine
   val w=r.width;val h=r.height
   val x=contact?.left?:r.x
   val y=r.y-base-w*.5f*abs(sin)
   val reach=((mid-x-w*.5f-h*sin)/mid*14f+eye*8f)*item.depth
   val rise=visiblePageRise(y+h*(1-cos)-w*.5f*abs(sin),item.depth)
   val across=reach*cos-rise*sin
   c.save()
   c.translate(x,y)
   c.rotate(degrees,w*.5f,h)
   if(pass==0){
    order.add(i,across)
    // Penumbra on the recessed wood, independent of the floor contact.
    val pull=if(key==removed)1f-remaining else 0f
    val shift=reach*(.58f-.3f*pull)+9f-5f*light.value.tilt+pull*5f
    c.translate(shift*cos+sin*6f,6f*cos-shift*sin)
    val blur=14f+pull*9f
    cast.alpha=(106f*(if(key==removed)1f-openingStep(progress,0f,.35f) else 1f)).roundToInt()
    rect.set(-blur,-blur,w+blur,h+blur)
    c.drawBitmap(if(w>50f)wideShade else narrowShade,null,rect,cast)
   }else{
    val length=if(key==removed)remaining else 1f
    val dx=across*length
    val dy=(-rise*cos-reach*sin)*length
    if(slot.ids.size==1&&key!=removed){
     val offset=Offset(dx*unit,dy*unit)
     if(item.lastEdge!=offset || key !in edges.offsets){
      edges.offsets[key]=offset
      item.lastEdge=offset
     }
    }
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
    if(dy<-.45f){
     c.save()
     c.skew(dx/dy,0f)
     paint.color=item.board
     c.drawRect(0f,dy,w,.25f,paint)
     if(!slot.face){
      val b=item.body?.let{(it.board*w/it.depth).coerceIn(.32f,w*.1f)}?:min(1.45f,w*.09f)
      paint.shader=item.paper?:paper;c.drawRect(b,dy+.35f,w-b,0f,paint);paint.shader=null
      if(item.paper!=null){
       paint.shader=paper;paint.alpha=84
       c.drawRect(b,dy+.35f,w-b,0f,paint);paint.shader=null
       paint.color=0x600f0904;paint.strokeWidth=.47f
       c.drawLine(b,dy+.35f,b,0f,paint);c.drawLine(w-b,dy+.35f,w-b,0f,paint)
      }
     }else{
      paint.color=0xffdbc49d.toInt();paint.strokeWidth=1.15f
      c.drawLine(0f,dy*.5f,w,dy*.5f,paint)
     }
     c.restore()
    }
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
