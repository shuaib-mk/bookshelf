package app.q04ti.shelf.compose
import androidx.activity.compose.*
import kotlinx.coroutines.flow.collect
import androidx.activity.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.hideFromAccessibility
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
import androidx.compose.ui.geometry.Offset
import org.json.*
import kotlinx.coroutines.*
import androidx.lifecycle.lifecycleScope
import kotlin.math.*

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import android.os.Bundle
import androidx.compose.ui.res.painterResource

val serif=FontFamily(Font(R.font.serif))
val bg=Color(0xff151515)
val card=Color(0xff232323)
val muted=Color(0xffb3b3b3)
internal class NavigationPill {
 var bounds=Rect.Zero
 val books=linkedMapOf<Any,(Offset,Boolean)->(()->Boolean)?>()
 fun hit(point:Offset): (()->Boolean)? =
  books.values.firstNotNullOfOrNull{it(point,false)} ?: books.values.firstNotNullOfOrNull{it(point,true)}
 var next by mutableStateOf<Offset?>(null)
 var warm:((JSONObject)->Unit)?=null
 var stopWarm:((JSONObject)->Unit)?=null
}
internal val navigationPill=staticCompositionLocalOf{NavigationPill()}

// Local origin is the spine's bottom centre. Test the two projected faces
// separately so the empty corners of the bounding box remain scrollable.
internal fun onBindingDepth(x:Float,y:Float,width:Float,height:Float,edge:Offset):Boolean{
 val half=width*.5f
 if(edge.y<0f){
  val t=(y+height)/edge.y
  if(t in 0f..1f && abs(x-t*edge.x)<=half)return true
 }
 if(edge.x==0f)return false
 val t=(x-sign(edge.x)*half)/edge.x
 val backFoot=min(height*.058f,abs(edge.y)*.65f)
 return t in 0f..1f && y-t*edge.y in -height..(-t*backFoot)
}

internal fun touchesPill(book:Rect,lean:Float,pill:Rect):Boolean{
 if(pill.isEmpty || book.isEmpty)return false
 val radius=pill.height*.5f
 val left=pill.left+radius
 val right=pill.right-radius
 if(right<left)return pill.overlaps(book)
 val axis=pill.center.y
 val a=lean*.017453293f
 val s=sin(a);val c=cos(a)
 val half=book.width*.5f
 // The pill is a horizontal segment swept by a circle. Test the ends in
 // book space and the book edges against the straight section of the pill.
 for(end in listOf(left,right)){
  val x=end-book.center.x
  val y=axis-book.bottom
  val dx=max(0f,abs(x*c+y*s)-half)
  val v=y*c-x*s
  val dy=max(v,-book.height-v).coerceAtLeast(0f)
  if(dx*dx+dy*dy<radius*radius)return true
 }
 for(side in listOf(-half,half)){
  val x=book.center.x+c*side
  val y=book.bottom+s*side
  if(x in left..right && y>pill.top && y-book.height*c<pill.bottom)return true
  val cross=x+(y-axis)*s/c.coerceAtLeast(.001f)
  if(cross in left..right && axis in (y-book.height*c)..y)return true
 }
 return false
}

internal data class StackPickup(val shelf:String,val key:String,val id:String,val index:Int,val top:Float){
 var returning by mutableStateOf(false)
}
internal class PickPose(var angle:Float=0f,var shelfKey:String?=null,var edge:Offset=Offset.Zero,var visible:Rect?=null,var stack:StackPickup?=null,var jacket:android.graphics.Bitmap?=null,var room:SlotClearance?=null)
val shelfSlot=compositionLocalOf<String?>{null}
internal class ShelfFlight(val key:androidx.compose.runtime.State<String?>,val progress:androidx.compose.runtime.State<Float>,val stack:androidx.compose.runtime.State<StackPickup?>)
internal val shelfFlight=staticCompositionLocalOf<ShelfFlight?>{null}
internal val poseLocal=staticCompositionLocalOf{PickPose()}
internal val tabRendering=staticCompositionLocalOf<androidx.compose.runtime.State<Boolean>?>{null}
val tabClearance=compositionLocalOf{0.dp}

class ReadingMotion{
 internal var preload:ReaderLoad?=null
 internal var volume:Volume?=null
 var ending by mutableStateOf(false)
 val phase=Animatable(0f)
 // Start the camera push before the front board faces the reader.
 val flatten get()=easeBook(phase.value/.30f)
 val push get()=easeBook((phase.value-.11f)/.89f)
 val open get()=((phase.value-.30f)/.70f).coerceIn(0f,1f)
}
val readingMotion=staticCompositionLocalOf{ReadingMotion()}
val sourceLean=compositionLocalOf<androidx.compose.runtime.State<Float>>{mutableFloatStateOf(0f)}
val movingCover=compositionLocalOf<androidx.compose.runtime.State<Pair<String,Rect>?>>{mutableStateOf(null)}
val artLocal=staticCompositionLocalOf<BookArt>{error("Missing artwork")}
class MainActivity:ComponentActivity(){
 private val lib by viewModels<Library>()
 private lateinit var art:BookArt
 override fun onTrimMemory(level:Int){
 super.onTrimMemory(level)
 if(::art.isInitialized&&level>=android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)art.trimIdle()
 }
 private var fastUntil=0L
 private val restoreRate=object:Runnable{
  override fun run(){
   val delay=fastUntil-android.os.SystemClock.uptimeMillis()
   if(delay>0)window.decorView.postDelayed(this,delay)
   else{fastUntil=0L;window.attributes=window.attributes.apply{preferredRefreshRate=0f}}
  }
 }
 private fun requestInteractionRate(){
  val now=android.os.SystemClock.uptimeMillis()
  if(fastUntil!=0L){fastUntil=now+1800L;return}
  val screen=window.decorView.display?:return
  val mode=screen.mode
  val rate=screen.supportedModes.filter{it.physicalWidth==mode.physicalWidth && it.physicalHeight==mode.physicalHeight}.maxOfOrNull{it.refreshRate}?:return
  if(rate<85f || getSystemService(android.os.PowerManager::class.java).isPowerSaveMode)return
  fastUntil=now+1800L
  window.attributes=window.attributes.apply{preferredRefreshRate=rate}
  window.decorView.postDelayed(restoreRate,1800L)
 }
 internal var lastTouch=0L
 override fun dispatchTouchEvent(event:android.view.MotionEvent):Boolean{
 if(event.actionMasked==android.view.MotionEvent.ACTION_DOWN)requestInteractionRate()
 else if(fastUntil!=0L)fastUntil=android.os.SystemClock.uptimeMillis()+1800L
 lastTouch=if(event.actionMasked==android.view.MotionEvent.ACTION_UP||event.actionMasked==android.view.MotionEvent.ACTION_CANCEL)android.os.SystemClock.uptimeMillis() else Long.MAX_VALUE
 return super.dispatchTouchEvent(event)
 }
 private fun navigate(intent:android.content.Intent){if(intent.hasExtra("tab")){lib.showGuide=false;lib.introduction=false;lib.afterOpening=null;lib.tab=intent.getIntExtra("tab",1).coerceIn(0,4);lib.command=intent.getStringExtra("command")?:""}}
 override fun onNewIntent(intent:android.content.Intent){super.onNewIntent(intent);navigate(intent)}
 override fun onCreate(state:Bundle?){
 super.onCreate(state);enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(0),navigationBarStyle=SystemBarStyle.dark(0))
 if(android.os.Build.VERSION.SDK_INT>=29)window.isNavigationBarContrastEnforced=false
 if(state==null){
  val destination=lib.data.optInt("launchTab",1).coerceIn(0,4)
  lib.tab=destination
  if(playOpening(lib.showGuide,lib.everyOpening,intent.hasExtra("tab"),lib.data.optInt("motionMs",310))){
   lib.afterOpening=destination.takeIf{!lib.showGuide && it!=1}
   lib.tab=1
   lib.introduction=true
  }
  navigate(intent)
 }
 art=BookArt(this)
 val firstShelf=FirstShelf(window.decorView,lifecycleScope,art){android.os.SystemClock.uptimeMillis()-lastTouch>=550L}
 firstShelf.begin(lib)
 if(!BuildConfig.PLAY_STORE)ReadvynUpdates.schedule(this)
 setContent{
 MaterialTheme(colorScheme=readvynColors){
 val bridge=remember{ReadingMotion()}
 CompositionLocalProvider(handlingLocal provides rememberHandling(lib.data.optBoolean("bookSounds",false)),shelfLaunch provides firstShelf,artLocal provides art,readingMotion provides bridge,motionDuration provides lib.data.optInt("motionMs",310).coerceIn(0,600)){OnlineHost(lib){ShelfApp(lib)}}
 }
 }
 }
}
internal val readvynColors=darkColorScheme(onSurface=Color(0xffeeeeee),onBackground=Color(0xffeeeeee),primary=Color.White,onPrimary=bg,background=bg,surface=card,surfaceContainer=card)
@Composable fun Title(s:String,n:Int=28,mod:Modifier=Modifier){Text(s,mod,fontFamily=serif,fontSize=n.sp,lineHeight=(n+5).sp)}
@Composable fun Hint(s:String){Text(s,color=muted,fontSize=14.sp)}
@Composable fun Action(label:String,click:()->Unit){
 Surface(onClick=click,color=Color(0xff252525),border=BorderStroke(1.dp,Color(0xff383838)),shape=RoundedCornerShape(12.dp)){Text(label,Modifier.padding(10.dp,10.dp),fontWeight=FontWeight.Medium,fontSize=13.sp)}
}
private val coverWorkers=Dispatchers.Default.limitedParallelism(2)
// Coordinates follow their parent during scrolling. Resolve bounds only for a flight.
private class CoverPosition {
 var node:LayoutCoordinates?=null
 // Keep the full binding size even when a scroll viewport hides one end.
 fun bounds()=node?.takeIf{it.isAttached}?.let{
  it.findRootCoordinates().localBoundingBoxOf(it,clipBounds=false)
 }
}
@Composable fun Pic(b:JSONObject,spine:Boolean,mod:Modifier,pullable:Boolean=false,horizontal:Boolean=false,obstructed:(()->Unit)?=null,open:(Rect)->Unit){
 val art=artLocal.current
 val launch=shelfLaunch.current
 val side=if(spine)"spine" else "image"
 val cached=remember(art,b,side){art.cachedFace(b,side)?.asImageBitmap()}
 val bitmap=cached?:key(b,side){produceState<androidx.compose.ui.graphics.ImageBitmap?>(cached,art){
 if(value==null)value=launch?.obtain(b,side)?.asImageBitmap()?:withContext(coverWorkers){art.face(b,side).also{it.prepareToDraw()}.asImageBitmap()}
 }.value}
 if(bitmap==null){
 Box(mod.awaitShelfImage(launch))
 return
 }
 val position=remember{CoverPosition()}
 val lamp=lampLocal.current
 val moving=movingCover.current
 val angle=sourceLean.current
 val pose=poseLocal.current
 val slotKey=shelfSlot.current
 val edges=shelfEdges.current
 val flight=shelfFlight.current
 val handling=handlingLocal.current
 val pill=navigationPill.current
 val launchBook=rememberUpdatedState {
 val rect=position.bounds()
 if(rect!=null && obstructed!=null && touchesPill(rect,angle.value,pill.bounds)){
  obstructed()
  return@rememberUpdatedState false
 }
 if(rect!=null){pose.room=edges?.clearance?.get(slotKey);pose.jacket=edges?.jackets?.get(slotKey)?.get();pose.visible=position.node?.boundsInRoot();pose.angle=angle.value;pose.shelfKey=slotKey;pose.edge=slotKey?.let{edges?.offsets?.get(it)}?:Offset.Zero
 try{open(rect)}finally{pose.room=null;pose.jacket=null;pose.stack=null;pose.visible=null;pose.angle=0f;pose.shelfKey=null;pose.edge=Offset.Zero}}
 rect!=null
 }
 if(slotKey!=null)DisposableEffect(position,pill,slotKey,angle){
  val token=Any()
  pill.books[token]=hit@{point,depthOnly->
   // The original stack cell remains mounted while the books above it settle.
   if(horizontal && flight?.stack?.value?.id==b.id())return@hit null
   val node=position.node?.takeIf{it.isAttached}?:return@hit null
   val r=position.bounds()?:return@hit null
   val clipped=node.boundsInRoot()
   if(clipped.isEmpty || point.y<clipped.top && clipped.top>r.top+1f ||
      point.y>clipped.bottom && clipped.bottom<r.bottom-1f)return@hit null
   val a=angle.value*.017453293f
   val dx=point.x-r.center.x
   val dy=point.y-r.bottom
   val localX=dx*cos(a)+dy*sin(a)
   val localY=dy*cos(a)-dx*sin(a)
   if(depthOnly){
    val edge=edges?.offsets?.get(slotKey)?:return@hit null
    if(!onBindingDepth(localX,localY,r.width,r.height,edge))return@hit null
   }else if(abs(localX)>r.width*.5f || localY !in -r.height..0f)return@hit null
   val action:()->Boolean={position.node?.isAttached==true && launchBook.value()}
   action
  }
  onDispose{pill.books.remove(token)}
 }
 val grip=if(pullable)Modifier.semantics{onClick("Open book"){launchBook.value()}}.bookGrip(handling,b,false,{pill.warm?.invoke(it)},{pill.stopWarm?.invoke(it)}){launchBook.value()} else Modifier
 val id=b.id()
 val source=remember(moving,id){derivedStateOf{moving.value?.takeIf{it.first==id}?.second}}
 val lifted=remember(flight,slotKey){derivedStateOf{if(slotKey!=null&&flight!=null)pickupBlend(flight.progress.value) else 1f}}
 val target=mod.onPlaced{position.node=it}.graphicsLayer{alpha=if(source.value!=null&&(if(horizontal)flight?.key?.value==slotKey else source.value==position.bounds())){1f-lifted.value} else 1f;transformOrigin=TransformOrigin(.5f,1f);rotationZ=angle.value}.then(if(slotKey!=null)Modifier.roomPart(Part.BOOK){angle.value} else Modifier).then(grip).clickable(interactionSource=null,indication=null){launchBook.value()}
 val surface=Modifier.then(if(slotKey!=null)Modifier.bindingRelief(spine,b.material()!="Leather") else Modifier).shadow(if(spine)1.dp else 4.dp,RoundedCornerShape(if(spine)1.dp else 3.dp)).drawWithCache{
 val foil=if(spine)Foil.mask(bitmap.asAndroidBitmap()) else null
 val maskBounds=android.graphics.RectF(0f,0f,size.width,size.height)
 val span=size.width*(if(spine).36f else .22f)
 val highlight=android.graphics.LinearGradient(-span,0f,span,0f,intArrayOf(0x00ffffff,-1,0x00ffffff),null,android.graphics.Shader.TileMode.CLAMP)
 val shade=android.graphics.LinearGradient(0f,0f,0f,size.height,0,android.graphics.Color.BLACK,android.graphics.Shader.TileMode.CLAMP)
 val matrix=android.graphics.Matrix()
 val paint=android.graphics.Paint()
 onDrawWithContent{
 drawContent()
 val light=lamp.value
 if(light.ready){
 val center=size.width*(.46f+.49f*light.tilt)
 val slope=(light.elevation-.5f)*.15f*size.width/(2f*span)
 matrix.setRotate(Math.toDegrees(kotlin.math.atan(slope).toDouble()).toFloat())
 matrix.postTranslate(center,0f)
 highlight.setLocalMatrix(matrix)
 val c=drawContext.canvas.nativeCanvas
 paint.shader=highlight
 paint.alpha=(255*(.085f+.21f*light.brightness)*(if(spine)1f else .66f)).toInt()
 c.drawRect(0f,0f,size.width,size.height,paint)
 if(foil!=null){
  paint.alpha=(70+light.brightness*95).toInt().coerceIn(0,255)
  c.drawBitmap(foil,null,maskBounds,paint)
 }
 paint.shader=shade
 paint.alpha=(255*(.11f*(1-light.brightness)+.09f*abs(light.elevation))).toInt()
 c.drawRect(0f,0f,size.width,size.height,paint)
 }
 }
 }
 if(horizontal){
  // Only the paint rotates. The hit box is the actual horizontal strip.
  Box(target.clipToBounds(),contentAlignment=Alignment.Center){
   Image(bitmap,b.str("title"),Modifier.requiredSize(22.dp,140.dp).rotate(90f).then(surface),contentScale=ContentScale.FillBounds)
  }
 }else Image(bitmap,b.str("title"),target.then(surface),contentScale=ContentScale.FillBounds)
}
@Composable fun ShelfApp(lib:Library){
 var explore by remember{mutableStateOf("")}
 var overlay by remember{mutableStateOf("")}
 var parent by remember{mutableStateOf("")}
 val tour=remember(lib.showGuide,lib.introduction){if(lib.showGuide&&!lib.introduction)TourTargets() else null}
 val panelScroll=remember{mutableMapOf<String,ScrollState>()}
 fun leavePanel(){
 overlay=parent
 parent=""
 if(overlay.isEmpty())panelScroll.clear()
 }
 fun navigatePanel(to:String){
 if(to.isEmpty()){leavePanel();return}
 parent=when{
 to==parent->""
 overlay=="Details"||overlay=="Settings"->overlay
 else->""
 }
 overlay=to
 }
 var origin by remember{mutableStateOf(Rect.Zero)}
 val picked=remember{PickPose()}
 val pickupRoom=remember{arrayOfNulls<SlotClearance>(1)}
 val pickupJacket=remember{arrayOfNulls<android.graphics.Bitmap>(1)}
 val stackPickup=remember{mutableStateOf<StackPickup?>(null)}
 var flightKey by remember{mutableStateOf<String?>(null)}
 var visibleOrigin by remember{mutableStateOf<Rect?>(null)}
 var startEdge by remember{mutableStateOf(Offset.Zero)}
 var startLean by remember{mutableFloatStateOf(0f)}
 var spine by remember{mutableStateOf(false)}
 var opening by remember{mutableStateOf(false)}
 var active by remember{mutableStateOf(false)}
 // Taps, interrupted returns and releases all drive the same shelf clock.
 val motion=remember{Animatable(0f)}
 val pickupProgress=remember{derivedStateOf{
  if(flightKey==null)motion.value else shelfTimeline(motion.value)
 }}
 val handling=handlingLocal.current
 var directRead by remember{mutableStateOf(false)}
 var sort by remember{mutableStateOf("Custom")}

 var query by remember{mutableStateOf("")}
 var shelf by remember{mutableStateOf("")}
 var list by remember{mutableStateOf(false)}
 var showDecor by remember{mutableStateOf(false)}
 var editing by remember{mutableStateOf(false)}
 LaunchedEffect(lib.introduction){
 if(lib.introduction){
 lib.tab=1;list=false;editing=false;overlay="";parent="";explore="";query=""
 }
 }
 val scroll=key(query,shelf,sort){rememberLazyListState()}
 val snack=remember{SnackbarHostState()}
 val scope=rememberCoroutineScope()
 fun hideBook(){
 val id=lib.selected
 val s=if(lib.tab==0)lib.data.str("chosen") else shelf
 val units=lib.slots(s,lib.books.filter{it.belongs(s)})
 val hidden=lib.layout(s).optJSONArray("hidden")?.strings().orEmpty()
 val changed=units.mapNotNull{slot->if(id !in slot.ids)slot else if(slot.ids.size==1)null else slot.copy(ids=slot.ids-id)}
 active=false;opening=false
 lib.commitShelf(s,changed,hidden+id)
 val updated=lib.data
 scope.launch{if(snack.showSnackbar("Removed from shelf","Undo",duration=SnackbarDuration.Short)==SnackbarResult.ActionPerformed&&lib.data===updated)lib.commitShelf(s,units,hidden)}
 }
 fun show(b:JSONObject,rect:Rect,side:Boolean){
 if(active)return
 handling.dropped=false
 pickupRoom[0]=picked.room;pickupJacket[0]=picked.jacket;stackPickup.value=picked.stack;visibleOrigin=picked.visible;flightKey=picked.shelfKey;startEdge=picked.edge;startLean=picked.angle;lib.selected=b.id();origin=rect;spine=side;active=true;opening=true
 }
 val bridge=readingMotion.current
 val art=artLocal.current
 val pill=remember{NavigationPill()}
 val warmBook=remember(art){arrayOfNulls<Pair<JSONObject,Deferred<Volume?>>>(1)}
 SideEffect{
  pill.stopWarm={book->
   if(warmBook[0]?.first===book){
    warmBook[0]?.second?.cancel()
    warmBook[0]=null
   }
  }
  pill.warm={book->
   if(!active && warmBook[0]?.first!==book){
    warmBook[0]?.second?.cancel()
    warmBook[0]=book to scope.async(coverWorkers){
     try{
      val jacket=if(art.constrained)null else async{art.face(book,"image").also{it.prepareToDraw()}}
      val back=art.face(book,"back").also{it.prepareToDraw()}
      ensureActive()
      val front=jacket?.await()?:art.face(book,"image").also{it.prepareToDraw()}
      ensureActive()
      Volume(art,book,front=front,back=back).also{
       it.preparePickup()
       it.spine.prepareToDraw();it.fore.prepareToDraw();it.page.prepareToDraw()
      }
     }catch(e:Exception){currentCoroutineContext().ensureActive();null}
    }
   }
  }
 }
 val b=lib.book
 var prepared by remember{mutableStateOf<Pair<JSONObject,Volume>?>(null)}
 LaunchedEffect(active){
 if(active){
 if(b==null){
  opening=false
  active=false
  return@LaunchedEffect
 }
 if(opening && prepared==null){
 bridge.ending=false
 // Keep the source visible while decoding and uploading the three faces.
 val room=pickupRoom[0]
 val ornament=room?.decor
 val startBounds=origin
 val pending=warmBook[0]?.takeIf{it.first===b}?.second
 warmBook[0]=null
 val model=try{
 // A completed touch-down job can be consumed in this frame. Only
 // missing artwork and bitmap silhouettes require a worker.
 val volume=pending?.await()?:withContext(coverWorkers){
 // Start uploading the jacket while the page block and other faces are built.
 val front=if(art.constrained)null else async{art.face(b,"image").also{it.prepareToDraw()}}
 val back=art.face(b,"back").also{it.prepareToDraw()}
 ensureActive()
 val jacket=front?.await()?:art.face(b,"image").also{it.prepareToDraw()}
 val volume=Volume(art,b,front=jacket,back=back)
 volume.spine.prepareToDraw()
 volume.fore.prepareToDraw()
 volume.page.prepareToDraw()
 volume.preparePickup()
 volume
 }
 volume.shelfJacket=pickupJacket[0]
 volume.clearance=room
 volume.decorMask=if(ornament==null)null else withContext(coverWorkers){ornament.silhouette(startBounds)}
 b to volume
 }catch(e:Exception){
  currentCoroutineContext().ensureActive()
  android.util.Log.e("Readvyn","Book preparation failed",e)
  opening=false
  active=false
  directRead=false
  handling.dropped=false
  scope.launch{snack.showSnackbar("Couldn’t open this book. Try again.")}
  return@LaunchedEffect
 }
 if(opening&&lib.book?.id()==b.id())prepared=model
 else {opening=false;active=false;directRead=false;handling.dropped=false}
 }

 }
 }
 DisposableEffect(bridge,prepared){
  bridge.volume=prepared?.second
  onDispose{bridge.volume=null}
 }
 val expedite=active && !opening && pill.next!=null
 LaunchedEffect(opening,active,prepared,handling.held,expedite){
 if(!active){
 stackPickup.value=null
 pickupRoom[0]=null
 pickupJacket[0]=null
 directRead=false
 prepared=null
 motion.snapTo(0f)
 return@LaunchedEffect
 }
 if(prepared==null){
 if(!opening){handling.dropped=false;active=false}
 return@LaunchedEffect
 }
 val weight=prepared!!.first.weightProfile()
 if(handling.held&&opening){
 snapshotFlow{handling.target}.collect{motion.snapTo(it)}
 return@LaunchedEffect
 }
 val duration=lib.data.optInt("motionMs",310).coerceIn(0,600)
 val target=if(opening)1f else 0f
 val dropped=handling.dropped
 handling.dropped=false
 if(!dropped){
 handling.releaseSpeed=0f
 if(spine)handling.slide(weight,1f)
 }
 if(dropped&&duration>0&&!expedite){
 val stiffness=(if(flightKey!=null)128f else 200f)*(310f/duration).let{it*it}/weight.mass.coerceAtMost(1.14f)
 val velocity=handling.releaseSpeed
 motion.updateBounds(0f,1f)
 try{motion.animateTo(target,spring(if(flightKey!=null).94f else .88f,stiffness,.001f),initialVelocity=velocity)}
 finally{motion.updateBounds(null,null)}
 }else{
 val fresh=opening && flightKey!=null && motion.value==0f && !dropped && duration>0
 if(fresh)motion.snapTo(.13f)
 val distance=abs(target-motion.value)
 val shelf=flightKey!=null
 val easing=when{
  !shelf->FastOutSlowInEasing
  fresh->androidx.compose.animation.core.CubicBezierEasing(.23f,.35f,.7f,.85f)
  distance<.999f->androidx.compose.animation.core.CubicBezierEasing(.36f,0f,.64f,1f)
  else->LinearEasing
 }
 val scale=if(shelf)1.52f else 1.56f
 val millis=(duration*scale*weight.time*(if(shelf && distance<.999f)sqrt(distance) else distance)).toInt()
 motion.animateTo(target,tween(if(expedite)minOf(millis,115) else millis,easing=easing))
 }
 if(opening){
  // Once fully out, the vacant space is on top. A cancelled pull
  // never reaches this point and retraces the original path.
  stackPickup.value?.let{stack->
   stack.returning=true
   origin=origin.translate(Offset(0f,stack.top-origin.top))
   visibleOrigin=null
  }
 }
 if(!opening){
 stackPickup.value?.takeIf{it.returning}?.let{lib.landOnStack(it)}
 stackPickup.value=null
 if(spine)handling.land(weight)
 active=false;directRead=false;prepared=null
 }else if(directRead)overlay="Read"
 }
 LaunchedEffect(lib.account){while(lib.account!=null){delay(60000);lib.sync()}}
 TimerEvents(lib){overlay=it}
 // Keep the source shelf fixed during pickup and reading. Progress still saves immediately.
 val heldScene=remember(lib,active){if(active)lib.data to lib.books else null}
 val shelfBooks=heldScene?.second?:lib.books
 val shelfScene=heldScene?.first?:lib.data
 val index=remember(shelfBooks,shelf){BookIndex(shelfBooks.filter{it.belongs(shelf)})}
 val matches=remember(index,query){index.find(query)}
 val books=remember(matches,sort){when(sort){"Title"->matches.sortedBy{it.str("title")};"Author"->matches.sortedBy{it.str("author")};"Rating"->matches.sortedByDescending{it.optDouble("rating",0.0)};else->matches}}
 val transfer=if(overlay=="Read" && b!=null)starterTransfer(b) else null
 fun cancelTransfer(){
  directRead=false
  leavePanel()
 }
 SideEffect{handling.close={
  if(transfer!=null)cancelTransfer()
  opening=false
 }}
 NavigationBack(lib,overlay!=""||active||editing||query.isNotEmpty()){
 when{transfer!=null->cancelTransfer();overlay!=""->leavePanel();active->opening=false;editing->editing=false;query.isNotEmpty()->query="";else->lib.tab=1}
 }
 val wall=when(lib.data.str("theme")){"slate"->Color(0xff222327);"ink"->Color.Black;"automatic"->if(java.time.LocalTime.now().hour in 7..17)Color(0xff292929)else bg;else->bg}
 Surface(color=wall,modifier=Modifier.fillMaxSize()){
 CompositionLocalProvider(localTour provides tour){
 LibraryOpening(lib){
 Box{
 var barHeight by remember{mutableStateOf(86.dp)}
 val dynamic=lib.data.optBoolean("dynamicLight",false)
 val onShelf by remember(lib){derivedStateOf{lib.tab<=1}}
 val parallax=lib.data.optBoolean("shelfParallax",false)&&lib.data.optInt("motionMs",310)>0
 val needsLamp=(dynamic||parallax)&&(overlay.isBlank()||transfer!=null)&&(active||(explore.isBlank()&&onShelf))
 // Avoid sensor teardown and binder work during rapid navigation.
 var keepLamp by remember{mutableStateOf(needsLamp)}
 LaunchedEffect(needsLamp){
  if(!needsLamp)kotlinx.coroutines.delay(1200)
  keepLamp=needsLamp
 }
 val sensor=rememberLamp((dynamic||parallax)&&(needsLamp||keepLamp),preserve=dynamic||parallax)
 val lamp=remember(sensor,dynamic,parallax){derivedStateOf{
  val sample=sensor.value
  val source=if(dynamic)sample else Lamp()
  if(parallax)source.copy(parallax=kotlin.math.round(sample.tilt*48f)/48f) else source
 }}
 val glassDock=remember{GlassDock()}
 val lifted=remember{mutableStateOf<DecorLift?>(null)}
 // Keep the providers stable during pickup and landing. Only the draw layers
 // observe lamp samples and the one slot that leaves the shelf.
 val shelfTouch=remember{ShelfTouch()}
 val frozenLight=rememberUpdatedState(remember(lamp,active){
 androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation{shelfTouch.light(lamp)}
 })
 val shelfLight=remember(lamp){derivedStateOf{if(active)frozenLight.value else shelfTouch.light(lamp)}}
 val movingOrigin=remember{derivedStateOf{if(active)prepared?.let{it.first.id() to origin} else null}}
 val flight=remember{ShelfFlight(derivedStateOf{if(movingOrigin.value!=null)flightKey else null},pickupProgress,stackPickup)}
 // Keep the shelf mounted for the return flight, but cull the entire layer when covered.
 val covered=remember{derivedStateOf{(active&&prepared!=null&&pickupProgress.value>=1f/1.8f)||bridge.open>=1f}}
 Box(Modifier.fillMaxSize().graphicsLayer{
 alpha=if(covered.value)0f else 1f
 compositingStrategy=if(!covered.value&&(lifted.value!=null||overlay.isNotEmpty()))CompositingStrategy.Offscreen else CompositingStrategy.Auto
 }){
 CompositionLocalProvider(navigationPill provides pill,LocalDock provides glassDock,liftLocal provides lifted,lampLocal provides shelfLight,poseLocal provides picked,shelfFlight provides flight,movingCover provides movingOrigin){
 val duration=lib.data.optInt("motionMs",310).coerceIn(0,600)
 val density=LocalDensity.current
 val bottom=with(density){WindowInsets.safeDrawing.getBottom(this).toDp()}
 CompositionLocalProvider(tabClearance provides (bottom+barHeight)){
 Column(Modifier.align(Alignment.TopCenter).widthIn(max=shelfWidthLimit.dp).fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top+WindowInsetsSides.Horizontal))){
 ShelfTabs(lib,duration,glassDock,wall,shelfTouch.observe(Modifier.weight(1f).fillMaxWidth(),lamp)){tab->
 when(tab){
 1->Column(Modifier.padding(horizontal=18.dp).then(if(editing)Modifier else Modifier.libraryGestures({explore="Rooms"},{explore="Rewind"}))){
 val revealClock=openingClock.current
 Row(if(revealClock==null)Modifier else Modifier.graphicsLayer{alpha=openingStep(revealClock.value,.83f,.985f)},verticalAlignment=Alignment.CenterVertically){
 Column(Modifier.weight(1f).clickable{overlay="Collections"}.padding(vertical=9.dp)){
 Text("Library",fontFamily=serif,fontSize=30.sp,lineHeight=36.sp,maxLines=1)
 Row(verticalAlignment=Alignment.CenterVertically){
 Text(shelf.ifBlank{"All books"}+" · "+books.size,Modifier.weight(1f,false),color=muted,fontSize=13.sp,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
 Icon(Icons.Outlined.KeyboardArrowDown,"Choose collection",Modifier.size(16.dp),tint=muted)
 }
 }
 if(editing)TextButton({editing=false}){Text("Done")} else{
 IconButton({overlay="Add book"},Modifier.guide("add")){Icon(Icons.Outlined.Add,"Add book")}
 IconButton({overlay="Search"},Modifier.guide("search")){Icon(Icons.Outlined.Search,"Search library and online catalogs")}

 IconButton({overlay="Library options"},Modifier.guide("organize")){Icon(Icons.Outlined.MoreHoriz,"Library options")}
 }
 }
 if(query.isNotBlank())Action("×  "+if(query.length>32)query.take(31)+"…" else query){query=""}
 if(books.isEmpty()&&!editing&&lib.slots(shelf,books).none{it.decor.isNotBlank()})Title(if(query.isNotBlank())"No matches in this collection." else "No books here yet.",20)
 else if(list)LazyColumn(state=scroll,contentPadding=PaddingValues(bottom=tabClearance.current)){
 items(books,key={it.id()}){item->
 Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
 Pic(item,false,Modifier.size(60.dp,90.dp)){show(item,it,false)}
 Column(Modifier.weight(1f).clickable{lib.selected=item.id();overlay="Details"}){Title(item.str("title"),20);Hint(item.str("author"));Hint(item.str("status"))}
 if(editing){
 fun move(dir:Int){val l=lib.books.toMutableList();val i=l.indexOf(item);if(i+dir in l.indices){java.util.Collections.swap(l,i,i+dir);lib.save(lib.data.with("books" to JSONArray(l)))}}
 IconButton({move(-1)}){Icon(Icons.Outlined.ArrowUpward,"Earlier")}
 IconButton({move(1)}){Icon(Icons.Outlined.ArrowDownward,"Later")}
 }
 }
 }
 }else key(query,shelf,sort){Bookcase(lib,books,shelf,editing,sort!="Custom",scene=shelfScene,openDecor=showDecor,consumeDecor={showDecor=false}){item,r,side->show(item,r,side)}}
 }
 0->Dashboard(lib,shelfBooks,shelfScene,{overlay=it},{shelf=it;query="";editing=false;lib.tab=1},{book,rect->
 if(book.readable()&&!rect.isEmpty){
 directRead=true;show(book,rect,false)
 }else{lib.selected=book.id();overlay="Read"}
 }){item,r,side->show(item,r,side)}
 3->Notebook(lib){overlay=it}
 else->Journal(lib,tab){overlay=it}
 }
 }
 }
 }
 TabBar(lib,duration,wall){barHeight=it}
 }
 GlassStage(lib,glassDock,lib.data.optInt("motionMs",310))
 if(explore.isNotBlank())CompositionLocalProvider(movingCover provides movingOrigin){
 Explore(lib,explore,shelf,active,{explore=""}){item,r,side->
 show(item,r,side)
 }
 }
 }
 CompositionLocalProvider(lampLocal provides lamp){
 // Let pickup build and upload its textures before competing with pagination.
 if(active&&b!=null&&b.readable()&&!b.linked())PrepareReader(b,lib.data,bridge,if(directRead)null else pickupProgress)
 val underReader=remember{derivedStateOf{bridge.open>=1f}}
 if(active&&b!=null&&prepared!=null)Box(Modifier.fillMaxSize().graphicsLayer{alpha=if(underReader.value)0f else 1f}){
 Inspect(lib,b,prepared!!,origin,visibleOrigin,spine,startLean,startEdge,flightKey!=null,directRead&&transfer?.visible!=true,pickupProgress,transfer?.takeIf{it.visible},::cancelTransfer,{
  if(transfer!=null)cancelTransfer()
  opening=false
 }){
  if(transfer==null || it!="Read"){
   if(transfer!=null)cancelTransfer()
   if(it=="Remove")hideBook() else overlay=it
  }
 }
 }
 }
 // Keep the hit target alive if the returning model lands between down and up.
 var trackingReturn by remember{mutableStateOf(false)}
 val returning=active && !opening && flightKey!=null && !directRead && overlay.isEmpty() && explore.isEmpty()
 if(returning || trackingReturn)Spacer(Modifier.fillMaxSize().pointerInput(pill){
  awaitEachGesture{
   val down=awaitFirstDown()
   trackingReturn=true
   try{
    val p=down.position
    down.consume()
    val up=waitForUpOrCancellation()
    if(up!=null && (up.position-p).getDistance()<=viewConfiguration.touchSlop &&
       !pill.bounds.contains(p)){
     up.consume()
     // A stack can replace its cells on landing. Resolve the actual hit after layout.
     if(active)pill.next=p else pill.hit(p)?.invoke()
    }
   }finally{trackingReturn=false}
  }
 })
 LaunchedEffect(active){
  if(!active){
   val next=pill.next
   pill.next=null
   if(next!=null && overlay.isEmpty() && explore.isEmpty()){
    val tab=lib.tab
    withFrameNanos{}
    if(lib.tab==tab && !active && overlay.isEmpty() && explore.isEmpty() && !editing && lifted.value==null && !pill.bounds.contains(next))pill.hit(next)?.invoke()
   }
  }
 }
 val free=overlay.isEmpty()&&!active&&!lib.introduction&&!lib.showGuide
 if(!BuildConfig.PLAY_STORE)UpdateNotice(free)
 SnackbarHost(snack,Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom=barHeight))
 val ms=lib.data.optInt("motionMs",310).coerceIn(0,600)
 val sheetMs=ms
 AnimatedContent(targetState=overlay,modifier=Modifier.fillMaxSize(),transitionSpec={
 val reader=(targetState=="Read"||initialState=="Read")&&lib.book?.readable()==true
 if(reader||targetState=="Library options"||initialState=="Library options"||isSheet(targetState)||isSheet(initialState))EnterTransition.None togetherWith ExitTransition.None
 else (fadeIn(tween(ms))+slideInVertically(tween(ms)){it/22}) togetherWith (fadeOut(tween(ms*3/4))+slideOutVertically(tween(ms)){it/30})
 },label="Library panel"){panel->
 if(panel=="Library options"&&overlay==panel)LibraryOptions(lib,shelf,books,list,sort,{list=!list;overlay=""},{sort=it;overlay=""},{if(it=="Explore"){overlay="";explore="Rooms"}else overlay=it},{decor->showDecor=decor;editing=true;list=false;query="";sort="Custom";overlay=""})
 else if(panel!=""&&panel!="Library options" && !(panel=="Read" && overlay!=panel && b?.readable()==true)){
 val amount=transition.animateFloat(transitionSpec={tween(if(targetState==EnterExitState.Visible)sheetMs*5/4 else sheetMs, easing=FastOutSlowInEasing)},label="Sheet travel"){state->if(state==EnterExitState.Visible)1f else 0f}
 Box(Modifier.fillMaxSize()){
 if(panel=="Read" && transfer!=null){
  if(!active&&transfer.visible)Snackbar(
   modifier=Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom=barHeight),
   action={if(transfer.failed)TextButton({transfer.retry()}){Text("Retry")}},
   dismissAction={TextButton(::cancelTransfer){Text("Cancel")}}
  ){Text(if(transfer.failed)"Download failed. Check connection and storage." else "Downloading for offline reading…")}
 }else Panels(lib,{book,bounds->show(book,bounds,false)},panel,amount,remember(panel){panelScroll.getOrPut(panel){ScrollState(0)}},{if(overlay==panel){if(panel=="Read"&&it.isEmpty()&&(directRead||bridge.ending))opening=false;navigatePanel(it)}},{query=it},{shelf=it},{active=false;opening=false;parent="";panelScroll.clear();overlay=""})
 }
 }else Spacer(Modifier.fillMaxSize())
 }
 lifted.value?.let{flight->
 CompositionLocalProvider(lampLocal provides lamp){
 FloatingDecor(lib,flight,ms){lifted.value=null}
 }
 }
 if(tour!=null){
 val previousTab=remember{lib.tab}
 val previousPanel=remember{overlay}
 Walkthrough(tour,lib.books.isNotEmpty(),barHeight,{step->
 lib.tab=step.tab
 overlay=step.panel
 },{
 lib.tab=previousTab
 overlay=previousPanel
 lib.showGuide=false
 })
 }
 }
 }
 if(lib.error.isNotBlank())ShelfDialog(onDismissRequest={lib.error=""},confirmButton={DialogAction({lib.error=""}){Text("OK")}},text={Text(lib.error)})
 }
 }
}
@Composable fun Wood(books:List<JSONObject>,mod:Modifier=Modifier,open:(JSONObject,Rect,Boolean)->Unit){
 BoxWithConstraints(mod.fillMaxWidth().clip(RoundedCornerShape(10.dp))){
 val limit=maxWidth.value-54
 val rows=mutableListOf(mutableListOf<JSONObject>())
 var used=0f
 fun width(b:JSONObject)=if(b.optBoolean("face"))89f else b.shelfWidth()
 for(b in books){val w=width(b)+5;if(used+w>limit){rows.add(mutableListOf());used=0f};rows.last().add(b);used+=w}
 LazyColumn{
 items(rows){row->
 Box(Modifier.fillMaxWidth().height(213.dp)){
 Image(painterResource(R.drawable.walnut),null,Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds,colorFilter=ColorFilter.colorMatrix(ColorMatrix().apply{setToSaturation(0f)}))
 Row(Modifier.align(Alignment.BottomStart).padding(start=25.dp,bottom=20.dp),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(5.dp)){
 for(b in row){
 val side=!b.optBoolean("face")
 Pic(b,side,Modifier.size(width(b).dp,if(side)b.shelfHeight().dp else 136.dp)){open(b,it,side)}
 }
 }
 }
 }
 }
 }
 }



internal fun tabAtFinger(x:Float,width:Int,count:Int,rtl:Boolean):Float{
    val last=(count-1).toFloat()
    val position=(x*count/width.coerceAtLeast(1)-.5f).coerceIn(0f,last)
    return if(rtl)last-position else position
}


@Composable private fun NavigationBack(lib:Library,modal:Boolean,back:()->Unit){
 val outsideLibrary by remember(lib){derivedStateOf{lib.tab!=1}}
 BackHandler(modal||outsideLibrary,onBack=back)
}

// One eased clock for the complete stack. Sample interrupted layers at their
// current positions so a redirect never restarts the slide from the far edge.
internal class TabMotion(initial:Int){
 var foreground by mutableIntStateOf(initial)
  private set
 var base by mutableIntStateOf(initial)
  private set
 var running=false
  private set
 val opacity=Array(5){mutableFloatStateOf(if(it==initial)1f else 0f)}
 val layerAlpha=Array(5){mutableFloatStateOf(if(it==initial)1f else 0f)}
 val offset=Array(5){mutableFloatStateOf(rest(initial,it))}
 private fun rest(target:Int,index:Int)=when{
  target<index->1f/22
  target>index->-1f/24
  else->0f
 }
 suspend fun switchTo(target:Int,ms:Int){
  running=true
  val starts=FloatArray(5){opacity[it].floatValue}
  val positions=FloatArray(5){offset[it].floatValue}
  // Match TabLayer's back-to-front order. The opacity weights also drive
  // the hourglass, which lives outside the tab stack.
  val visible=(0..4).filter{it==target || starts[it]>0f}
   .sortedBy{when(it){target->6;base->-1;else->it}}
  fun frame(t:Float){
   var total=0f
   for(index in visible.indices){
    val i=visible[index]
    val weight=starts[i]*(1f-t)+if(i==target)t else 0f
    total+=weight
    opacity[i].floatValue=weight
    // Source-over already attenuates what is underneath. Fading both
    // surfaces independently would expose the window between them.
    layerAlpha[i].floatValue=if(total>0f)weight/total else 0f
    offset[i].floatValue=positions[i]+(rest(target,i)-positions[i])*t
   }
  }
  foreground=target
  if(ms>0){
   frame(0f)
   animate(0f,1f,animationSpec=tween(ms)){t,_->frame(t)}
  }
  frame(1f)
  for(i in 0..4)offset[i].floatValue=rest(target,i)
  base=target
  running=false
 }
}

// Keep a stable restart boundary between the changing outer layer and its list.
@Composable private fun TabBody(tab:Int,content:@Composable (Int)->Unit){content(tab)}

@Composable private fun ShelfTabs(lib:Library,ms:Int,dock:GlassDock,wall:Color,mod:Modifier,content:@Composable (Int)->Unit){
 val motion=remember(lib){TabMotion(lib.tab)}
 val keepWarm=!artLocal.current.constrained
 TabDriver(lib,motion,ms)
 Box(mod){
  for(tab in 0..4)key(tab){TabLayer(lib,tab,motion,keepWarm,dock,wall,content)}
 }
}

@Composable private fun TabDriver(lib:Library,motion:TabMotion,ms:Int){
 val selected=lib.tab
 val focus=androidx.compose.ui.platform.LocalFocusManager.current
 LaunchedEffect(selected,ms){
  if(motion.base!=selected || motion.running){
   focus.clearFocus()
   motion.switchTo(selected,ms)
  }
 }
}

@Composable private fun TabLayer(lib:Library,tab:Int,motion:TabMotion,keepWarm:Boolean,dock:GlassDock,wall:Color,content:@Composable (Int)->Unit){
 val on by remember(lib,tab){derivedStateOf{lib.tab==tab}}
 val base by remember(motion,tab){derivedStateOf{motion.base==tab}}
 val visited=remember{booleanArrayOf(on)}
 if(on&&!visited[0])SideEffect{visited[0]=true}
 // Prepare the heavy, retained lists one at a time after navigation settles.
 // Never start the clock or GL renderer while their tab is transparent.
 var ready by remember{mutableStateOf(false)}
 val host=LocalView.current.context as? MainActivity
 if(keepWarm && !visited[0] && !on && !ready &&
    !lib.introduction && androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused){
  LaunchedEffect(lib.tab){
   delay(when(tab){0->340L;1->590L;2->800L;3->1300L;else->1850L})
   // Stagger idle work even when multiple tabs were waiting for the same gesture.
   while(host!=null && android.os.SystemClock.uptimeMillis()-host.lastTouch<400L+tab*140L)delay(180L+tab*37L)
   val queue=android.os.Looper.myQueue()
   suspendCancellableCoroutine<Unit>{continuation->
    val idle=android.os.MessageQueue.IdleHandler{
     if(continuation.isActive)continuation.resumeWith(Result.success(Unit))
     false
    }
    queue.addIdleHandler(idle)
    continuation.invokeOnCancellation{queue.removeIdleHandler(idle)}
   }
   ready=true
  }
 }
 val opacity=motion.opacity[tab]
 val offset=motion.offset[tab]
 // Reuse the two lazy lists when memory permits. Hidden clocks stop
 // ticking and the GL view parks after the exit animation.
 val departing by remember(motion,tab){derivedStateOf{opacity.floatValue>0f}}
 if(on||(keepWarm&&ready)||(tab<2||tab==3||tab==4||keepWarm)&&visited[0]||base||departing){
 if(tab==2)SideEffect{dock.opacity=opacity}
 val front by remember(motion,tab){derivedStateOf{motion.foreground==tab}}
 Box(Modifier.fillMaxSize().zIndex(when{front->1f;base->-1f;else->0f}).semantics{if(!on)hideFromAccessibility()}.graphicsLayer{
 // All destinations share the same travel, easing and duration.
 alpha=motion.layerAlpha[tab].floatValue
 translationX=if(alpha==0f)size.width*2f else offset.floatValue*size.width
 }.background(wall)){
 // Park sensor subscriptions after the outgoing frame has finished.
 val light=lampLocal.current
 val activeLight=remember(light,lib,tab){derivedStateOf{
 if(lib.tab==tab)light.value
 else androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation{light.value}
 }}
 // Stretch overscroll resamples fine foil patterns even when scroll offset is zero.
 val overscroll=androidx.compose.foundation.LocalOverscrollFactory
 // Both shelves may contain the same ids. Only animate the visible source.
 val shared=shelfFlight.current
 val localFlight=remember(shared,lib,tab){shared?.let{source->
  ShelfFlight(derivedStateOf{if(lib.tab==tab)source.key.value else null},source.progress,
   derivedStateOf{if(lib.tab==tab)source.stack.value else null})
 }}
 val rendering=remember(lib,tab,motion){derivedStateOf{lib.tab==tab || opacity.floatValue>0f}}
 CompositionLocalProvider(tabRendering provides rendering,shelfFlight provides localFlight,overscroll provides null,lampLocal provides activeLight,roomLocal provides (if(tab==1)roomLocal.current else null)){TabBody(tab,content)}
 }
 }
}


@Composable private fun BoxScope.TabBar(lib:Library,duration:Int,wall:Color,onHeight:(androidx.compose.ui.unit.Dp)->Unit){
 val density=LocalDensity.current
 val tabs=remember{listOf("Home","Library","Reading","Notes","Stats")}
 val icons=remember{listOf(Icons.Outlined.Home,Icons.Outlined.LibraryBooks,Icons.Outlined.MenuBook,Icons.Outlined.EditNote,Icons.Outlined.BarChart)}
 val pill=navigationPill.current
 val capsule=remember{RoundedCornerShape(50)}
 val tabPosition=remember{mutableFloatStateOf(lib.tab.toFloat())}
 var scrubbing by remember{mutableStateOf(false)}
 val rtl=LocalLayoutDirection.current==LayoutDirection.Rtl
 val preview=remember(lib){derivedStateOf{
     if(scrubbing)tabPosition.floatValue.roundToInt() else lib.tab
 }}
 FollowSelection(lib,tabPosition,scrubbing,duration)
 val barClock=openingClock.current
 Box(Modifier.align(Alignment.BottomCenter).then(if(barClock==null)Modifier else Modifier.graphicsLayer{
 alpha=openingStep(barClock.value,.82f,.985f)
 translationY=(1f-alpha)*size.height
 }).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom+WindowInsetsSides.Horizontal))
 .onSizeChanged{onHeight(with(density){it.height.toDp()})}
 .padding(horizontal=16.dp,vertical=10.dp).widthIn(max=470.dp)
 .onGloballyPositioned{pill.bounds=it.boundsInRoot()}
 .shadow(9.dp,capsule,clip=false).clip(capsule)
 .background(wall).border(1.dp,Color(0x38ffffff),capsule).padding(5.dp)){
 Spacer(Modifier.matchParentSize().graphicsLayer().drawBehind{
 val cell=size.width/tabs.size
 val x=if(layoutDirection==LayoutDirection.Rtl)tabs.lastIndex-tabPosition.floatValue else tabPosition.floatValue
 drawRoundRect(Color(0x38ffffff),androidx.compose.ui.geometry.Offset(cell*x,0f),
 androidx.compose.ui.geometry.Size(cell,size.height),androidx.compose.ui.geometry.CornerRadius(size.height/2))
 })
 Row(Modifier.fillMaxWidth().graphicsLayer().selectableGroup().pointerInput(rtl,tabs.size){
     fun follow(x:Float){
         tabPosition.floatValue=tabAtFinger(x,size.width,tabs.size,rtl)
     }
     detectHorizontalDragGestures(
         onDragStart={point->scrubbing=true;follow(point.x)},
         onHorizontalDrag={change,_->change.consume();follow(change.position.x)},
         onDragEnd={
             lib.tab=tabPosition.floatValue.roundToInt()
             scrubbing=false
         },
         onDragCancel={scrubbing=false}
     )
  }){
 tabs.forEachIndexed{i,label->
 TabButton(lib,i,label,icons[i],preview,duration,capsule)
 }
 }
 }
 }

// Keep selection reads out of the bar and its layout. Only the two changed
// buttons need to refresh semantics, tint and their entrance animation.
@Composable private fun RowScope.TabButton(lib:Library,i:Int,label:String,
 icon:androidx.compose.ui.graphics.vector.ImageVector,preview:androidx.compose.runtime.State<Int>,
 duration:Int,capsule:RoundedCornerShape){
 val chosen by remember(lib,i){derivedStateOf{lib.tab==i}}
 val highlighted by remember(preview,i){derivedStateOf{preview.value==i}}
 val t=remember{Animatable(1f)}
 LaunchedEffect(chosen,duration){
 if(chosen&&duration>0){t.snapTo(0f);t.animateTo(1f,tween(duration))}
 else t.snapTo(1f)
 }
 Column(Modifier.weight(1f).guide(label).clip(capsule).selectable(selected=chosen,role=Role.Tab,interactionSource=null,indication=null){lib.tab=i}
 .heightIn(min=50.dp).padding(vertical=5.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
 val color=if(highlighted)Color.White else Color(0xffc9c9c9)
 Icon(icon,null,Modifier.graphicsLayer{
 val a=if(chosen)1-t.value else 0f
 if(i==4)scaleY=1-.6f*a else if(i==2)scaleX=1-.45f*a else if(i==1)rotationZ=-14*a else if(i==3)translationX=8*a else translationY=7*a
 },tint=color)
 Text(label,color=color,fontSize=11.sp,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
 }
}

@Composable private fun FollowSelection(lib:Library,position:MutableFloatState,scrubbing:Boolean,duration:Int){
 val selected=lib.tab
 LaunchedEffect(selected,scrubbing,duration){
  if(!scrubbing && position.floatValue!=selected.toFloat()){
   animate(position.floatValue,selected.toFloat(),animationSpec=tween(duration)){
    value,_->position.floatValue=value
   }
  }
 }
}
