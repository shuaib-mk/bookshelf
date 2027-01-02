package app.q04ti.shelf.compose
import androidx.activity.compose.*
import androidx.compose.ui.semantics.*
import androidx.activity.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.outlined.MoreHoriz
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

internal fun overModel(landscape:Boolean,x:Float,y:Float,width:Int,height:Int)=
 x in 0f..width.toFloat() && y in 0f..height.toFloat() &&
  (if(landscape)x<width*.5f else y<height*.66f)

@Composable fun Inspect(lib:Library,b:JSONObject,prepared:Pair<JSONObject,Volume>,origin:Rect,visibleOrigin:Rect?,side:Boolean,startLean:Float,startEdge:androidx.compose.ui.geometry.Offset,shelfPreview:Boolean,directRead:Boolean,progress:androidx.compose.runtime.State<Float>,close:()->Unit,panel:(String)->Unit){
 val art=artLocal.current
 val bridge=readingMotion.current
 val lighting=lampLocal.current
 val shadow=remember{android.graphics.Paint().apply{
 shader=android.graphics.RadialGradient(0f,0f,1f,0xb0000000.toInt(),0,android.graphics.Shader.TileMode.CLAMP)
 }}
 var draft by remember(b.id()){mutableStateOf<JSONObject?>(null)}
 val split by animateFloatAsState(if(draft!=null)1f else 0f,spring(.82f,132f),label="Binding")
 BackHandler(draft!=null){draft=null}
 // Updating the reading position must not rebuild the hidden 3D model on every turn.
 val frozen=remember(bridge){derivedStateOf{bridge.open>=1f}}
 val sample=draft?:if(frozen.value)prepared.first else b
 val vol by produceState(prepared.second,sample,prepared){
 value=if(prepared.first===sample)prepared.second else withContext(Dispatchers.Default){
 Volume(art,sample).also{v->
 v.front.prepareToDraw();v.spine.prepareToDraw();v.back.prepareToDraw()
 v.preparePickup()
 v.clearance=prepared.second.clearance
 v.decorMask=prepared.second.decorMask
 v.shelfJacket=if(sample.str("image")==prepared.first.str("image"))prepared.second.shelfJacket else null
 }
 }
 }
 val weight=remember(b){b.weightProfile()}
 val path=remember{PickupPath()}
 val handling=handlingLocal.current
 val motionMs=motionDuration.current
 var turn by remember{mutableFloatStateOf(42f)}
 val scope=rememberCoroutineScope()
 var momentum by remember{mutableStateOf<Job?>(null)}
 var drag by remember{mutableFloatStateOf(0f)}
 var pitch by remember{mutableFloatStateOf(if(shelfPreview)-16f else -2.4f)}
 var zoom by remember{mutableFloatStateOf(1f)}
 fun rotate(to:Float){
 momentum?.cancel()
 momentum=scope.launch{
 val now=turn+drag
 val oldPitch=pitch;val oldZoom=zoom
 val restingPitch=when{
  !shelfPreview||to==0f||to==180f->0f
  to==90f->-13f
  else->-16f
 }
 val target=to+360*round((now-to)/360)
 drag=0f
 turn=now
 animate(0f,1f,animationSpec=tween((motionMs*430f/310f*weight.time).toInt())){u,_->
 turn=now+(target-now)*u
 pitch=oldPitch+(restingPitch-oldPitch)*u;zoom=1f+(oldZoom-1f)*(1-u)
 }
 }
 }
 val window=androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
 val screenDensity=androidx.compose.ui.platform.LocalDensity.current
 val landscape=window.width>=with(screenDensity){560.dp.toPx()} && window.width>window.height*1.1f

 val backgroundOpacity=remember(progress){derivedStateOf{(progress.value*1.8f).coerceIn(0f,1f)}}
 Box(Modifier.fillMaxSize().drawWithCache{
 val light=Brush.radialGradient(listOf(Color(0xff444444),Color(0xff282828),Color(0xff111111)),center=androidx.compose.ui.geometry.Offset(size.width*.5f,size.height*.31f),radius=size.height*.59f)
 val fade=Brush.verticalGradient(listOf(Color(0x99000000),Color.Transparent),endY=size.height*.062f)
 onDrawBehind{
 val opacity=backgroundOpacity.value
 if(opacity<=0f)return@onDrawBehind
 drawRect(light,alpha=opacity)
 drawRect(fade,size=androidx.compose.ui.geometry.Size(size.width,size.height*.062f),alpha=opacity)
 }
 }.pointerInput(landscape,motionMs){detectTapGestures(onDoubleTap={if(progress.value>.98f && overModel(landscape,it.x,it.y,size.width,size.height))rotate(if(cos((turn+drag)*PI/180)>0)180f else 0f)})}.pointerInput(vol,landscape,motionMs){
 val tracker=androidx.compose.ui.input.pointer.util.VelocityTracker()
 val initialPass=androidx.compose.ui.input.pointer.PointerEventPass.Initial
 awaitEachGesture{
 val down=awaitFirstDown(requireUnconsumed=false,pass=initialPass)
 momentum?.cancel()
 tracker.resetTracking()
 tracker.addPosition(down.uptimeMillis,down.position)
 var pinched=false
 var moved=false
 var lastMovement=down.uptimeMillis
 var released=lastMovement
 do{
 val event=awaitPointerEvent(initialPass)
 if(event.changes.size>1)pinched=true
 val pt=event.changes.first()
 if((pt.position-down.position).getDistance()>viewConfiguration.touchSlop)moved=true
 if(pt.pressed){
 tracker.addPosition(pt.uptimeMillis,pt.position)
 lastMovement=pt.uptimeMillis
 }else released=pt.uptimeMillis
 }while(event.changes.any{it.pressed})
 if(motionMs>0&&!handling.held&&overModel(landscape,down.position.x,down.position.y,size.width,size.height)&&moved&&!pinched&&progress.value>=.99f&&released-lastMovement<120){
 val v=tracker.calculateVelocity()
 val mass=weight.mass.coerceAtMost(1.12f)
 val vx=((if(vol.rtl)-v.x else v.x)/density*.72f*weight.resistance).coerceIn(-920f,920f)
 val vy=(-v.y/density*.38f).coerceIn(-280f,280f)
 if(abs(vx)+abs(vy)>48f)momentum=scope.launch{
 val initial=drag;val tilt=pitch
 val k=5.6f/mass
 animate(0f,1f,animationSpec=tween((920*mass).toInt(),easing=LinearEasing)){f,_->
 val time=f*.92f*mass
 drag=initial+vx*(1-exp(-k*time))/k
 pitch=(tilt+vy*(1-exp(-9f*time))/9f).coerceIn(-85f,85f)
 }
 }
 }
 }
 }.pointerInput(landscape,motionMs){detectTransformGestures{point,pan,z,_->
 if(handling.held||progress.value<.98f||!overModel(landscape,point.x,point.y,size.width,size.height))return@detectTransformGestures
 if(draft==null&&z>1f&&zoom*z>1.38f&&progress.value>.98f&&!directRead){draft=b;rotate(49f)}
 else if(draft==null)zoom=(zoom*z).coerceIn(.55f,1.65f)
 else if(z<.92f){draft=null;rotate(42f)}
 drag+=(if(vol.rtl)-pan.x else pan.x)/density*.72f*weight.resistance;pitch=(pitch-pan.y/density*.52f*weight.resistance).coerceIn(-85f,85f)
 }}.then(if(side&&!directRead&&draft==null)Modifier.bookGrip(handling,b,true){point->
 progress.value>.99f&&bridge.open==0f&&point.y>=handling.height*.13f && overModel(landscape,point.x,point.y,handling.width.toInt(),handling.height.toInt())
 } else Modifier)){
 // Re-record just the model during rotation, keeping the backdrop and controls intact.
 val gripInk=remember{android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)}
 val jacketClip=remember{JacketClip()}
 val gripRect=remember{android.graphics.RectF()}
 Canvas(Modifier.fillMaxSize().graphicsLayer()){
 val raw=progress.value
 if(shelfPreview && raw<=0f)return@Canvas
 val t=if(shelfPreview)freeTravel(raw) else raw
 val c=drawContext.canvas.nativeCanvas
 val w=size.width
 val push=bridge.push
 val h=min(size.height*(if(landscape).73f-.352f*push else .378f),w*.83f)
 // Uncover a scrolled binding as it leaves the row, without resizing it.
 val reveal=exposedLength(raw)
 fun revealBinding(){
  val visible=visibleOrigin?:return
  if(!shelfPreview || reveal>=1f || visible.isEmpty)return
  val top=if(visible.top>origin.top+1f)visible.top*(1f-reveal) else 0f
  val bottom=if(visible.bottom<origin.bottom-1f)visible.bottom+(size.height-visible.bottom)*reveal else size.height
  if(top>0f || bottom<size.height)c.clipRect(0f,top,w,bottom)
 }
 // The book is still flush with the shelf. Blend just the visible face,
 // avoiding an offscreen buffer the size of the entire display.
 if(shelfPreview && raw<=gripEnd){
  c.save()
  revealBinding()
  c.translate(origin.center.x,origin.center.y)
  if(startLean!=0f)c.rotate(startLean,0f,origin.height*.5f)
  val sideways=side&&origin.width>origin.height
  if(sideways)c.rotate(90f)
  val hw=(if(sideways)origin.height else origin.width)*.5f
  val hh=(if(sideways)origin.width else origin.height)*.5f
  gripRect.set(-hw,-hh,hw,hh)
  gripInk.alpha=(255f*openingStep(raw,0f,gripEnd*.5f)).roundToInt()
  c.drawBitmap(if(side)vol.spine else vol.front,null,gripRect,gripInk)
  c.restore()
  return@Canvas
 }
 val pickup=if(side&&!directRead&&!bridge.ending)sin(PI*t.coerceIn(0f,.4f)/.4f).toFloat().let{it*it} else 0f
 path.update(raw,t,startEdge,startLean,origin.height,h,weight.resistance,vol.clearance,origin.width)
 val travel=if(shelfPreview)t else t*(1f-.38f*pickup)
 val x=origin.center.x+(w*(if(landscape).25f+.25f*push else .5f)-origin.center.x)*travel
 val y=origin.center.y+(size.height*(if(landscape).5f else .404f+.096f*push)-origin.center.y)*travel-(if(shelfPreview)path.lift else h*.028f*pickup)
 val flat=bridge.flatten
 val sideAngle=(turn+drag)*(1-flat)*PI/180.0
 val footprint=(abs(cos(sideAngle))+.30*abs(sin(sideAngle))).toFloat()
 val radius=min(w,h*1.3f)*.19f*t*zoom.coerceIn(.75f,1.2f)*(1-bridge.open)*(.42f+.58f*footprint)
 if(radius>1f){
 c.save()
 c.translate(x+w*(.02f-lighting.value.tilt*.09f)*t,y+h*(.492f+.05f*lighting.value.elevation)*t)
 c.scale(radius,radius*.16f)
 shadow.alpha=(255*t).toInt()
 c.drawCircle(0f,0f,1f,shadow)
 c.restore()
 }
 c.save();revealBinding()
 // Keep the ornament fixed in shelf coordinates until the board clears it.
 val occlusion=slotOcclusion(raw)
 if(shelfPreview && occlusion>0f)vol.decorMask?.let{mask->
  val dx=sign(startEdge.x)*w*(1f-occlusion)
  c.translate(dx,0f)
  c.clipOutPath(mask)
  c.translate(-dx,0f)
 }
 if(shelfPreview && reveal<1f && startEdge.x!=0f)vol.clearance?.adjacent?.let{mask->
  c.translate(origin.center.x,origin.bottom)
  val front=origin.width*path.widthScale*.5f+sign(startEdge.x)*path.normalShift
  val depth=startEdge.x*path.widthScale/(1f+.046f*reveal)
  c.clipOutPath(jacketClip.hidden(mask,startLean,front,depth,reveal,w+h+origin.height))
  c.translate(-origin.center.x,-origin.bottom)
 }
 c.translate(x-w/2+path.correction,y-h/2)
 val initial=if(side)vol.spine else vol.front
 val base=min(w/680f,h/930f)
 if(startLean!=0f)c.rotate(startLean*(1-t),w/2,(h+origin.height)/2)
 if(shelfPreview)c.extractFromRow(startEdge,raw,t,vol.clearance)
 val stacked=side&&origin.width>origin.height
 if(stacked)c.rotate(90f*(1-t),w/2,h/2)
 val sx=(if(stacked)origin.height else origin.width)/(base*(if(side)vol.depth else initial.width.toFloat()))
 val sy=(if(stacked)origin.width else origin.height)/(base*720f)
 val magnification=if(shelfPreview)path.scale else 1f+.06f*pickup
 c.translate(w/2,h/2);c.scale((sx+(1-sx)*travel)*(if(shelfPreview)path.widthScale else magnification),(sy+(1-sy)*travel)*magnification);c.translate(-w/2,-h/2)
 val start=if(side)90f else 0f
 val target=if(bridge.ending)180f else if(directRead)20f else turn+drag
 val nearest=start+360*round((target-start)/360)
 // The hand carries the weight before it turns the wrist, in either direction.
 val wrist=if(shelfPreview)path.wrist else travel
 val yaw=nearest+(target-nearest)*wrist
 val face=if(bridge.ending)yaw else yaw+(360f*round(yaw/360f)-yaw)*flat
 val lens=1+(w/(480*base)-1)*bridge.push
 vol.lighting=lighting.value
 vol.separation=split.coerceIn(0f,1f)*t
 if(bridge.open==0f)vol.drawPickup(c,w,h,face,pitch*t*(1-flat)+split*8,
  (1+(zoom-1)*t*(1-flat))*lens*(1-.29f*split),t*(1-flat),travel,startEdge,origin,side,if(shelfPreview)reveal else 1f)
 c.restore()
 }
 if(!directRead){
 Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end=14.dp).graphicsLayer{alpha=progress.value*(1-bridge.flatten)}){
 var options by remember{mutableStateOf(false)}
 if(draft!=null)TextButton({draft=null}){Text("Cancel",color=Color.White)}
 else{
 IconButton({if(progress.value>.98f)options=true}){Icon(androidx.compose.material.icons.Icons.Outlined.MoreHoriz,"Book options",tint=Color.White)}
 DropdownMenu(options,{options=false}){
 DropdownMenuItem(text={Text("Edit binding")},onClick={options=false;draft=b;rotate(49f)})
 DropdownMenuItem(text={Text("Photos")},onClick={options=false;panel("Photos")})
 HorizontalDivider(color=lineColor)
 DropdownMenuItem(text={Text("Hide from shelf")},onClick={options=false;panel("Remove")})
 }
 }
 }
 IconButton({if(draft!=null)draft=null else close()},Modifier.semantics{contentDescription="Close book"}.statusBarsPadding().align(Alignment.TopStart).padding(start=16.dp).graphicsLayer{alpha=if(directRead)0f else ((progress.value-.55f)/.45f).coerceIn(0f,1f)*(1-bridge.flatten)}){
 Canvas(Modifier.size(12.dp)){drawLine(Color.White,androidx.compose.ui.geometry.Offset.Zero,androidx.compose.ui.geometry.Offset(size.width,size.height),1.25.dp.toPx());drawLine(Color.White,androidx.compose.ui.geometry.Offset(size.width,0f),androidx.compose.ui.geometry.Offset(0f,size.height),1.25.dp.toPx())}
 }
 Box(Modifier.align(if(landscape)Alignment.CenterEnd else Alignment.BottomCenter)
 .then(if(landscape)Modifier.fillMaxWidth(.5f).statusBarsPadding().padding(top=44.dp) else Modifier.widthIn(max=560.dp).fillMaxWidth()).navigationBarsPadding()){
 val lower=if(landscape)0.dp else with(screenDensity){((window.height-WindowInsets.navigationBars.getBottom(this))*.065f).toDp().coerceIn(6.dp,60.dp)}
 Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start=19.dp,end=19.dp,bottom=lower).graphicsLayer{alpha=if(directRead)0f else ((progress.value-.55f)/.45f).coerceIn(0f,1f)*(1-bridge.flatten)},horizontalAlignment=Alignment.CenterHorizontally){
 if(draft!=null){
 BindingBench(draft!!,{draft=it},{lib.update(draft!!);draft=null;rotate(42f)})
 }else{
 Text(b.str("title"),fontSize=24.sp,lineHeight=28.sp,fontWeight=FontWeight.SemiBold,fontFamily=serif,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
 Spacer(Modifier.height(7.dp))
 Text(b.str("author"),color=Color(0xffededed),fontSize=14.sp,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
 Spacer(Modifier.height(15.dp))
 Row(Modifier.fillMaxWidth(.78f)){listOf("Front","Spine","Back").forEachIndexed{i,s->
 Box(Modifier.weight(1f).height(44.dp).clickable{if(!directRead && progress.value>.98f)rotate(i*90f)},contentAlignment=Alignment.Center){Text(s,color=Color(0xffaaaaaa),fontWeight=FontWeight.Medium,fontSize=13.sp)}
 }}
 Spacer(Modifier.height(10.dp))
 Row(Modifier.fillMaxWidth(.88f),horizontalArrangement=Arrangement.spacedBy(12.dp)){
 OutlinedButton({if(progress.value>.98f)panel("Details")},Modifier.weight(1f).heightIn(min=46.dp)){Text("Details")}
 Button({if(progress.value>.98f)panel("Read")},Modifier.weight(1f).heightIn(min=46.dp)){Text("Read")}

 }
 }
 }
}
}

}
}

// Only the rear portion of a board can still be behind the neighbouring
// book. Sweep the boundary parallel to the spine, in shelf coordinates.
internal class JacketClip {
 private val rear=android.graphics.Path()
 private val result=android.graphics.Path()
 fun hidden(neighbour:android.graphics.Path,lean:Float,front:Float,edge:Float,
            reveal:Float,extent:Float):android.graphics.Path {
  result.rewind()
  if(reveal>=1f || edge==0f)return result
  val radians=lean*.017453293f
  val nx=cos(radians)*sign(edge)
  val ny=sin(radians)*sign(edge)
  val depth=front+abs(edge)*reveal
  val x=depth*nx
  val y=depth*ny
  val u=extent*nx
  val v=extent*ny
  rear.rewind()
  rear.moveTo(x-v,y+u)
  rear.lineTo(x+v,y-u)
  rear.lineTo(x+v+u,y-u+v)
  rear.lineTo(x-v+u,y+u+v)
  rear.close()
  if(!result.op(neighbour,rear,android.graphics.Path.Op.INTERSECT))return neighbour
  return result
 }
}

// Shelf objects can occlude the rear board only while it is in the slot.
// Release before translation toward the viewer, in either direction.
internal fun slotOcclusion(raw:Float)=1f-openingStep(raw,clearShelf*.74f,clearShelf)
internal fun pullDistance(raw:Float,t:Float)=exposedLength(raw)*(1f-openingStep(t,0f,.78f))

internal class PickupPath {
 var normalShift=0f
 var lift=0f
 var wrist=0f
 var scale=1f
 var widthScale=1f
 var correction=0f
 fun update(raw:Float,t:Float,edge:androidx.compose.ui.geometry.Offset,lean:Float,height:Float,h:Float,resistance:Float,room:SlotClearance?=null,width:Float=0f){
  val angle=lean*(1f-t)*.017453293f
  val slide=pullDistance(raw,t)
  val rise=(room.outward(edge.x)*sin(angle)-edge.y*cos(angle))*slide
  val arc=16f*t*t*(1f-t)*(1f-t)*resistance.coerceIn(.8f,1.13f)
  // Cancel the screen-space drop caused by pulling along a receding edge.
  // The base clears the wood before gravity takes the weight of the book.
  lift=rise+height*.031f*slide+h*.043f*arc
  wrist=t*(.42f+t*(1.35f-.77f*t))
  scale=1f+.046f*slide+.012f*arc
  widthScale=scale
  correction=0f
  normalShift=0f
  if(room!=null && width>0f && t<.16f){
   // A vertical lift also moves across a tilted spine. Constrain the
   // complete projected width until the board clears both neighbours.
   val lock=1f-openingStep(t,0f,.16f)
   val normal=room.outward(edge.x)*slide-lift*sin(angle)
   val extra=min(width*(scale-1f)*.5f,(room.left+room.right)*.5f)
   val low=extra-room.left
   val center=normal.coerceIn(low,max(low,room.right-extra))
   normalShift=normal+(center-normal)*lock
   correction=(center-normal)*lock/cos(angle).coerceAtLeast(.1f)
   widthScale=scale+(1f+2f*extra/width-scale)*lock
  }
 }
}

internal fun SlotClearance?.outward(edgeX:Float):Float {
 if(this==null)return -edgeX
 return (-edgeX).coerceIn(-left,right)
}

internal fun android.graphics.Canvas.extractFromRow(edge:androidx.compose.ui.geometry.Offset,progress:Float,travel:Float,room:SlotClearance?=null){
 val shift=pullDistance(progress,travel)
 val x=room.outward(edge.x)*shift
 val y=-edge.y*shift
 translate(x,y)
}

internal fun Volume.drawPickup(c:android.graphics.Canvas,w:Float,h:Float,face:Float,pitch:Float,
 zoom:Float,amount:Float,travel:Float,edge:androidx.compose.ui.geometry.Offset,origin:Rect,side:Boolean,exposed:Float){
 // Convert the shelf projection into model units before the pickup scale.
 val blend=(travel/.58f).coerceIn(0f,1f)
 val carry=1f-blend*blend*(3f-2f*blend)
 // Hold the projected board depth constant while the spine approaches.
 val visibleWidth=1f/(1f+.046f*exposed*(1f-openingStep(travel,0f,.25f)))
 val room=clearance
 val space=if(edge.x<0f)room?.left else room?.right
 val neighborHeight=if(edge.x<0f)room?.leftHeight else room?.rightHeight
 val freed=abs(room.outward(edge.x))*exposed
 // The approximate clearance is for slots without a measured outline.
 // Applying both cuts the exposed corner above shorter neighbours.
 val covered=room?.adjacent==null && decorMask==null && space!=null && space+freed<abs(edge.x) && travel<.16f
 val sweep=room?.sweep(edge.x)?:0f
 val release=openingStep(travel,0f,.16f)
 // Project the complete page block even in a tight slot. Neighbours occlude
 // the jacket without changing the perspective of the exposed top edge.
 val edgeX=visibleWidth*edge.x*(if(rtl)-1f else 1f)*carry*(if(side)depth else 480f)/origin.width.coerceAtLeast(1f)
 val edgeY=edge.y*carry*720f/origin.height.coerceAtLeast(1f)
 // The page block is most exposed while the spine passes the camera.
 val lift=if(edge==androidx.compose.ui.geometry.Offset.Zero)0f else 24f*travel*(1f-travel)
 shelfCoating=if(side && edge!=androidx.compose.ui.geometry.Offset.Zero)
  (1f-.68f*openingStep(exposed,0f,1f))*(1f-openingStep(travel,0f,.2f)) else 0f
 if(covered){
  val ratio=origin.width/(if(side)depth else 480f)
  val model=min(w/680f,h/930f)
  // Keep the cutout outside the complete spine, even as the book grows.
  val start=(origin.width*.5f+(space!!+freed)*visibleWidth)*model/ratio+w*release
  val top=h*.5f+(origin.height*.5f-neighborHeight!!+origin.height*.031f*exposed)*720f*model/origin.height
  c.save()
  // Follow the receding top of the adjacent book as the jacket slides past it.
  val direction=sign(edge.x)
  // Clearance changes along a leaning pair. Keep the mask parallel to
  // the adjacent binding instead of slicing a vertical strip off the jacket.
  val spread=sweep*visibleWidth*model/ratio
  val inner=w*.5f+direction*(start+max(0f,spread))
  val foot=w*.5f+direction*(start+max(0f,-spread))
  val bottom=h*.5f+(origin.height*.5f+origin.height*.031f*exposed)*720f*model/origin.height
  val outer=inner+direction*max(1f,abs(edgeX)*model)
  val far=if(direction<0f)-w else w*2f
  val rear=top+min(0f,edgeY)*model
  neighborMask.rewind()
  neighborMask.moveTo(inner,top)
  neighborMask.lineTo(outer,rear)
  neighborMask.lineTo(far,rear)
  neighborMask.lineTo(far,h*2f)
  neighborMask.lineTo(foot,h*2f)
  neighborMask.lineTo(foot,bottom)
  neighborMask.close()
  c.clipOutPath(neighborMask)
 }
 try{draw(c,w,h,face,pitch-lift,zoom,amount,edgeX,edgeY,side)}
 finally{if(covered)c.restore();shelfCoating=0f}
}
