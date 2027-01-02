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
internal class DecorOutline(val bitmap:Bitmap,val x:Float,val y:Float,val width:Float,val height:Float,val flip:Boolean){
 // Only prepared for the book being lifted, on the cover worker.
 fun silhouette(origin:androidx.compose.ui.geometry.Rect):android.graphics.Path{
  val path=android.graphics.Path()
  val w=min(bitmap.width,160)
  val h=min(bitmap.height,192)
  val scaled=Bitmap.createScaledBitmap(bitmap,w,h,true)
  val pixels=IntArray(w*h)
  scaled.getPixels(pixels,0,w,0,0,w,h)
  for(row in 0 until h){
   var start=-1
   for(col in 0..w){
    val solid=col<w && (pixels[row*w+if(flip)w-1-col else col] ushr 24)>=104
    if(solid && start<0)start=col
    if(!solid && start>=0){
     val left=origin.center.x+x
     val top=origin.bottom+y
     path.addRect(left+width*start/w,top+height*row/h,left+width*col/w,top+height*(row+1)/h,android.graphics.Path.Direction.CW)
     start=-1
    }
   }
  }
  return path
 }
}
// The spine and page top share one edge. Keep both in a single outline
// so a passing board can never show through the seam between the faces.
internal fun android.graphics.Path.bindingOutline(
 footX:Float,footY:Float,half:Float,height:Float,s:Float,co:Float,
 edge:Offset,unit:Float
){
 val x=footX+height*s
 val y=footY-height*co
 val dx=half*co
 val dy=-half*s
 rewind()
 moveTo((footX-dx)*unit,(footY+dy)*unit)
 lineTo((x-dx)*unit,(y+dy)*unit)
 if(edge.y<-.45f){
  val rearX=x+co*edge.x-s*edge.y
  val rearY=y+s*edge.x+co*edge.y
  lineTo((rearX-dx)*unit,(rearY+dy)*unit)
  lineTo((rearX+dx)*unit,(rearY-dy)*unit)
 }
 lineTo((x+dx)*unit,(y-dy)*unit)
 lineTo((footX+dx)*unit,(footY-dy)*unit)
 close()
}

internal class SlotClearance {
 var decor:DecorOutline?=null
 // Project the adjacent spine in shelf pixels relative to the pickup pivot.
 var adjacent:android.graphics.Path?=null
 var pivotX=0f
 var pivotY=0f
 var left=Float.POSITIVE_INFINITY
 var right=Float.POSITIVE_INFINITY
 var leftHeight=0f
 var rightHeight=0f
 var leftSweep=0f
 var rightSweep=0f
 fun sweep(edgeX:Float)=if(edgeX<0f)leftSweep else rightSweep
}
internal class ShelfEdges {
 val clearance=mutableMapOf<String,SlotClearance>()
 val offsets=mutableMapOf<String,Offset>()
 val jackets=mutableMapOf<String,java.lang.ref.WeakReference<Bitmap>>()
}
internal val shelfEdges=staticCompositionLocalOf<ShelfEdges?>{null}

// Both renderers meet at the plane of the spines. Only the exposed length
// of the cover belongs in front of the neighboring books.
internal const val gripEnd=.05f
internal const val clearShelf=.22f
internal fun exposedLength(progress:Float)=openingStep(progress,gripEnd,clearShelf)
// Rotate the two bottom corners about their midpoint. As one lifts, the
// contact patch narrows toward the lower corner over the first few degrees.
internal fun contactBias(sine:Float,width:Float):Float{
 val gap=abs(sine)*width
 return sign(sine)*openingStep(gap,0f,5f)
}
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
 else {
  val u=(t-slide)/(1f-slide)
  // Start gently as the wrist takes over and approach the final pose at rest.
  clearShelf+(1f-clearShelf)*(easeBook(u)-.65f*u*u*(1f-u)*(1f-u))
 }
}
internal fun freeTravel(progress:Float):Float =
 ((progress-clearShelf)/(1f-clearShelf)).coerceIn(0f,1f)

// Preserve a thin page edge in binding space. When headroom runs out,
// reduce lateral perspective before it can invert the top or pierce the rail.
internal fun pageProjection(top:Float,depth:Float,reach:Float,sine:Float,cosine:Float):Offset{
 val budget=(top-9f).coerceAtLeast(0f)
 val minimum=min(4f*depth,budget*.75f)
 val rise=max(visiblePageRise(top,depth),minimum)
 val side=reach*cosine-rise*sine
 val across=when{
  side*sine<minimum*cosine-budget -> (minimum*cosine-budget)/sine
  side*sine>9f*depth*cosine -> 9f*depth*cosine/sine
  else -> side
 }
 val edge=((rise+across*sine)/cosine).coerceIn(minimum,9f*depth)
 return Offset(across,-edge)
}

internal fun visiblePageRise(top:Float,depth:Float):Float =
 min(8.5f*depth,(top-15f).coerceAtLeast(0f))

// Screen-space projection along the floor. Keep collision and edit coordinates
// on the same physical baseline, including when the user reorders the books.
internal fun Slot.setback():Float{
 val id=ids.singleOrNull()?:return 0f
 if(face)return .45f
 val seed=id.hashCode()*-1640531527
 val grain=((seed ushr 24)+((seed ushr 8) and 255))/510f
 return .18f+3.45f*grain
}

private class DepthItem(val slot:Slot,val box:Place,val contact:ShelfContact?,book:JSONObject?){
 val body=if(slot.ids.size==1)book?.bindingBody() else null
 val grain=body?.takeUnless{slot.face}?.let{BindingFinish.sideGrain(it)}
 val paper=body?.takeUnless{slot.face}?.let{model->
  val strip=Bitmap.createBitmap(model.leaves,model.width,1,Bitmap.Config.ARGB_8888)
  BitmapShader(strip,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP).apply{
   setLocalMatrix(Matrix().apply{setScale(box.width/model.width,1f)})
  }
 }
 val ink=runCatching{Color.parseColor(book?.str("color"))}.getOrDefault(0xff392819.toInt())
 val board=androidx.core.graphics.ColorUtils.blendARGB(ink,Color.BLACK,.42f)
 val inset=slot.setback()
 val depth=if(slot.face).32f else 1f-inset*.042f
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
 light:State<Lamp>,missing:State<String?>,art:BookArt,jackets:Map<String,Bitmap>,edges:ShelfEdges,flight:ShelfFlight?,release:State<Map<String,Pressure>>,reactions:Map<String,ShelfReaction>)=drawWithCache{
 val entries=slots.map{DepthItem(it,places.getValue(it.key),contacts[it.key],books[it.ids.firstOrNull()])}.sortedBy{it.box.x}
 val order=ShelfDepthOrder(entries.size)
 val rect=RectF()
 val shadow=Paint(Paint.FILTER_BITMAP_FLAG).apply{colorFilter=PorterDuffColorFilter(0xff1b0a02.toInt(),PorterDuff.Mode.SRC_IN)}
 val cover=Paint(Paint.FILTER_BITMAP_FLAG).apply{alpha=115}
 val cast=Paint(Paint.FILTER_BITMAP_FLAG)
 val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 val sideMap=Matrix()
 val sourceQuad=FloatArray(8)
 val projectedQuad=FloatArray(8)
 val floorInk=Paint(Paint.FILTER_BITMAP_FLAG)
 val unit=density
 val mid=size.width/(2*unit)
 val paper=LinearGradient(0f,-12f,0f,0f,intArrayOf(0xff8a6848.toInt(),0xffdfc39c.toInt(),0xfff6e6c4.toInt()),null,Shader.TileMode.CLAMP)
 val gloss=LinearGradient(0f,0f,0f,150f,intArrayOf(0x64130400,0x18000000,0x300e0600,0x77110500),floatArrayOf(0f,.13f,.68f,1f),Shader.TileMode.CLAMP)
 val hinge=LinearGradient(0f,0f,1f,0f,intArrayOf(0x780b0300,0x42fff1cf,0x560b0300,0,0x24000000),floatArrayOf(0f,.045f,.105f,.27f,1f),Shader.TileMode.CLAMP)
 val stackGap=androidx.compose.runtime.derivedStateOf{
  val stack=flight?.stack?.value
  if(stack==null || slots.none{it.key==stack.key})0f
  else 22f*stackVacancy(stack.index,stack.returning,flight.progress.value)
 }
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
   if(key==removed && (slot.ids.isEmpty() || progress>=.35f))continue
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
   val reaction=reactions.getValue(key)
   val lean=pressure[key]?.angle(rest,progress)?:rest
   val degrees=lean+reaction.kick.value
   item.rotateTo(degrees)
   val sin=item.sine;val cos=item.cosine
   val gap=if(slot.ids.size>1 && flight?.stack?.value?.key==key)stackGap.value else 0f
   val w=r.width;val h=r.height-gap
   val x=contact?.left?:r.x
   val y=r.y-base+gap-item.inset-w*.5f*abs(kotlin.math.sin(lean*.017453293f))-reaction.rise()
   val reach=((mid-x-w*.5f-h*sin)/mid*14f+eye*8f)*item.depth
   val headroom=y+h*(1-cos)-w*.5f*abs(sin)
   val projection=pageProjection(headroom,item.depth,reach,sin,cos)
   val across=projection.x
   val rise=-projection.y*cos-across*sin
   // The back foot sits further into the shelf than the head appears to.
   // Contract the rear edge toward the vanishing point instead of shearing
   // a flat rectangle. Its offset along the spine varies with book height.
   val contraction=min(.058f*h,9f)*item.depth
   if(pass==0 && slot.ids.size==1 && removed==null){
    val room=edges.clearance.getOrPut(key){SlotClearance()}
    val adjacent=entries.getOrNull(i+if(across<0f)-1 else 1)
    val decor=adjacent?.takeIf{it.slot.ids.isEmpty() && !it.slot.isStop}
    val bmp=decor?.let{art.decor.cached(it.slot.decor)}
    if(bmp==null)room.decor=null
    else{
     val box=decor.box
     val dx=(box.x-x-w*.5f)*unit
     val dy=(box.y-base-y-h)*unit
     val old=room.decor
     if(old?.bitmap!==bmp || old.x!=dx || old.y!=dy || old.width!=box.width*unit || old.height!=box.height*unit)
      room.decor=DecorOutline(bmp,dx,dy,box.width*unit,box.height*unit,decor.slot.leftSide)
    }
    if(adjacent==null || adjacent.slot.ids.isEmpty())room.adjacent=null
    for(direction in -1..1 step 2){
     val other=entries.getOrNull(i+direction)
     val neighbor=other?.let{rails[it.slot.key]?.contacts?.value?.get(it.slot.key)?:it.contact}
     val height=other?.box?.height?:0f
     var opening=0f
     val gap=if(other==null)Float.POSITIVE_INFINITY else{
      val angle=(neighbor?.degrees?:0f)*.017453293f
      val otherCenter=(neighbor?.left?:other.box.x)+other.box.width*.5f
      if(other===adjacent && other.slot.ids.isNotEmpty()){
       val s=sin(angle);val co=cos(angle)
       val half=other.box.width*.5f
       val footX=otherCenter-x-w*.5f
       val footY=other.box.y-base+height-other.inset-half*abs(s)-y-h
       val headX=footX+height*s
       val headY=footY-height*co
       val mask=room.adjacent?:android.graphics.Path().also{room.adjacent=it}
       room.pivotX=(headX+footX)*.5f*unit
       room.pivotY=(headY+footY)*.5f*unit
       val otherReach=((mid-otherCenter-height*s)/mid*14f+eye*8f)*other.depth
       val otherTop=footY+y+h-height*co-half*abs(s)
       mask.bindingOutline(footX,footY,half,height,s,co,
        pageProjection(otherTop,other.depth,otherReach,s,co),unit)
      }
      val offset=(otherCenter-x-w*.5f)*direction
      val sweep=direction*(tan(angle)-sin/cos)*min(height,h)
      opening=sweep*cos*unit
      max(0f,(offset+min(0f,sweep)-other.box.width*.5f/cos(angle))*cos-w*.5f)
     }
     if(direction<0){room.leftSweep=opening;room.left=gap*unit;room.leftHeight=height*unit}
     else{room.rightSweep=opening;room.right=gap*unit;room.rightHeight=height*unit}
    }
   }
   if(pass==0 && slot.ids.size==1){
    val floor=r.y-base+h-item.inset
    val width=w*cos
    val length=(rise+contraction*cos).coerceAtLeast(2f)
    val recede=reach+sin*contraction
    val spread=4f+w*abs(sin)*.34f
    val pull=if(key==removed)1f-remaining else 0f
    c.save()
    c.translate(x+w*.5f,floor)
    c.skew(-recede/length,0f)
    rect.set(-width*.5f-spread,-length*1.24f,width*.5f+spread,length*.24f)
    floorInk.alpha=(161*(1f-pull)*(1f-.48f*abs(sin))*(.65f+.35f*reaction.contact())).roundToInt()
    if(floorInk.alpha!=0)c.drawBitmap(wideShade,null,rect,floorInk)
    c.restore()
   }
   c.save()
   c.translate(x,y)
   c.rotate(degrees,w*.5f,h)
   if(pass==0){
    if(key!=removed || progress<=gripEnd)order.add(i,across)
    // Penumbra on the recessed wood, independent of the floor contact.
    val pull=if(key==removed)1f-remaining else 0f
    val shift=reach*(.58f-.3f*pull)+9f-5f*light.value.tilt+pull*5f
    c.translate(shift*cos+sin*6f,6f*cos-shift*sin)
    val blur=15f-item.inset*1.25f+pull*9f
    cast.alpha=((99f+item.inset*6f)*(if(key==removed)1f-openingStep(progress,0f,.35f) else 1f)).roundToInt()
    rect.set(-blur,-blur,w+blur,h+blur)
    if(cast.alpha!=0)c.drawBitmap(if(w>50f)wideShade else narrowShade,null,rect,cast)
   }else{
    val length=1f
    val dx=across*length
    val dy=projection.y*length
    if(slot.ids.size==1&&key!=removed){
     val thumb=jackets[key]
     if(thumb==null)edges.jackets.remove(key)
     else if(edges.jackets[key]?.get()!==thumb)edges.jackets[key]=java.lang.ref.WeakReference(thumb)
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
     val rear=h-contraction*length
     sourceQuad[2]=dx;sourceQuad[4]=dx;sourceQuad[5]=h;sourceQuad[7]=h
     projectedQuad[2]=dx;projectedQuad[3]=dy
     projectedQuad[4]=dx;projectedQuad[5]=rear+dy;projectedQuad[7]=h
     if(sideMap.setPolyToPoly(sourceQuad,0,projectedQuad,0,4))c.concat(sideMap)
     else c.skew(0f,dy/dx)
     rect.set(min(0f,dx),0f,max(0f,dx),h)
     paint.color=item.board
     c.drawRect(rect,paint)
     if(abs(dx)>1.2f && !slot.face && slot.ids.size==1){
      jackets[key]?.let{c.drawBitmap(it,null,rect,cover)}
      item.grain?.let{c.drawRect(rect,it)}
      if(item.body?.soft==false){
       c.save()
       c.scale(dx,1f)
       paint.shader=hinge
       paint.alpha=if(item.body.material=="Leather")235 else 165
       c.drawRect(0f,0f,1f,h,paint)
       paint.shader=null
       c.restore()
      }
      paint.strokeWidth=.65f
      paint.color=0x70ffeecc
      c.drawLine(dx,0f,dx,h,paint)
      paint.color=0x8c100500.toInt()
      c.drawLine(0f,h-.3f,dx,h-.3f,paint)
     }
     paint.alpha=255;paint.shader=gloss;c.drawRect(rect,paint);paint.shader=null
     c.restore()
    }
    if(dy<-.45f){
     c.save()
     c.skew(dx/dy,0f)
     paint.color=item.board
     c.drawRect(0f,dy,w,.25f,paint)
     if(slot.ids.size>1){
      val pick=flight?.stack?.value?.takeIf{it.key==key}
      val topId=when{
       pick==null->slot.ids.first()
       pick.returning && gap<22f->pick.id
       pick.index==0 && gap>.35f->slot.ids[1]
       else->slot.ids.first()
      }
      jackets["stack:$topId"]?.let{image->
       c.save()
       c.translate(w,dy)
       c.scale(w/image.height,-dy/image.width)
       c.rotate(90f)
       c.drawBitmap(image,0f,0f,cover)
       c.restore()
      }
      paint.color=0x50140803
      c.drawRect(0f,dy,w,0f,paint)
      paint.color=0x54ffe4bf;paint.strokeWidth=.45f
      c.drawLine(0f,-.3f,w,-.3f,paint)
     }else if(!slot.face){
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
 val foot=Paint().apply{
  shader=LinearGradient(0f,h-min(h*.08f,10f*density),0f,h,
   intArrayOf(0,0x141e0e02,0x141e0e02,0x20100501),
   floatArrayOf(0f,.76f,.89f,1f),Shader.TileMode.CLAMP)
 }
 onDrawWithContent{
  drawContent()
  val c=drawContext.canvas.nativeCanvas
  c.drawRect(0f,0f,w,h,paint)
  c.drawRect(0f,h-min(h*.08f,10f*density),w,h,foot)
 }
}
