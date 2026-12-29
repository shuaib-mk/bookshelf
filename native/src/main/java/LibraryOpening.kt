package app.q04ti.shelf.compose

import android.graphics.*
import androidx.activity.compose.BackHandler
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.*

internal val openingClock=compositionLocalOf<State<Float>?>{null}
internal fun openingStep(t:Float,a:Float,b:Float)=easeBook((t-a)/(b-a))

// Keep the physical book at a uniform optical magnification. The aperture
// can overscan one screen axis. Anchor the shelf to the hinge throughout.
internal fun shelfFlight(t:Float):Float {
 val u=((t-FLIGHT_START)/.245f).coerceIn(0f,1f)
 return u*u*u*(10f+u*(6f*u-15f))
}
// Driven hinge with rotational inertia, gravity and a damped cloth joint.
// Solve once, independent of the display refresh rate. Stop at board contact.
internal object OpeningHinge {
 private val curve=FloatArray(241).also{samples->
  val dt=INTRO_MS*.001f*.212f/240
  var angle=0f
  var velocity=0f
  for(i in 1..240){
   val target=openingStep(i/240f,0f,.81f)
   val impulse=750f*(target-angle)-44f*velocity-4.5f*cos(PI.toFloat()*angle)-.38f*velocity*abs(velocity)
   velocity+=impulse*dt
   angle=(angle+velocity*dt).coerceIn(0f,1f)
   samples[i]=angle
  }
 }
 fun at(t:Float):Float{
  val frame=((t-.116f)/.212f).coerceIn(0f,1f)*240
  val i=min(239,frame.toInt())
  return curve[i]+(curve[i+1]-curve[i])*(frame-i)
 }
}
internal fun caseBow(u:Float,open:Float)=sin(PI.toFloat()*u)*(.034f-.011f*open+.009f*sin(PI.toFloat()*open))
internal fun cameraEase(t:Float):Float{
 val x=t.coerceIn(0f,1f)
 return x*x*x*(10+x*(6*x-15))
}
// Hold the joint above the paper until the fore edge clears the spine.
internal fun playOpening(first:Boolean,every:Boolean,shortcut:Boolean,motionMs:Int)=
 (first||every)&&!shortcut&&motionMs>0

internal const val INTRO_MS=3333
internal const val WAIT_FLIP=.65f
internal const val WAIT_TIME=.283f+.426f*WAIT_FLIP
internal const val EXTRA_TURNS=.68f
internal const val FLIGHT_START=.671f
internal const val FLIGHT_RATE=1.5f
internal val playbackMs=(INTRO_MS*(FLIGHT_START+(1f-FLIGHT_START)/FLIGHT_RATE)).roundToInt()
internal fun sceneTime(fraction:Float):Float{
 val elapsed=fraction*playbackMs/INTRO_MS
 return if(fraction>=1f)1f else elapsed+max(0f,elapsed-FLIGHT_START)*(FLIGHT_RATE-1f)
}
// Keep the last sheet on its own clock during the overlapping camera move.
internal fun sheetTime(t:Float)=min(t,FLIGHT_START)+max(0f,t-FLIGHT_START)/FLIGHT_RATE
internal fun hingeHeight(open:Float)=.014f-.004f*openingStep(open,.50f,1f)
internal fun boardAngle(open:Float)=open*PI.toFloat()+asin(.174f/1.026f)*openingStep(open,.50f,1f)
// Lift the free corner before the middle of the first sheet. The
// perturbation and its derivative vanish at both ends of this interval.
internal fun firstLift(t:Float,u:Float,row:Float):Float{
 val f=(t/.45f).coerceIn(0f,1f)
 val pulse=16*f*f*(1-f)*(1-f)
 return .31f*pulse*u*u*(.95f-row)
}
internal fun plateWidth(aspect:Float)=max(1f/.866f,1f/(1.34f*aspect))*1.09f
internal fun plateCenter(fly:Float,zoom:Float,full:Float):Float{
 // Follow the painted centre along a straight screen-space path.
 return .5f*fly*full/zoom.coerceAtLeast(.001f)
}

// The right endpaper is the actual library layer. Its transform becomes the
// identity before the intro releases it, even for multi-window and tablets.
@Composable internal fun LibraryOpening(lib:Library,content:@Composable ()->Unit){
 val enabled=lib.introduction
 val resources=androidx.compose.ui.platform.LocalContext.current.resources
 val font=artLocal.current.font
 val audio=handlingLocal.current
 val time=remember{Animatable(0f)}
 val display=remember{arrayOfNulls<IntroView>(1)}
 val extra=remember{Animatable(0f)}
 val loader=shelfLaunch.current
 val atlas=rememberGraphicsLayer()
 val density=LocalDensity.current
 val room=remember(enabled){RoomMaterials()}
 val reveal=remember{derivedStateOf{.82f+.18f*openingStep(time.value,.72f,.90f)}}
 var ready by remember{mutableStateOf(false)}
 var fallback by remember{mutableStateOf(false)}
 var scene by remember{mutableStateOf<OpeningBook?>(null)}
 fun finish(){
  lib.introduction=false
  scene=null
  lib.afterOpening?.let{lib.tab=it}
  lib.afterOpening=null
 }
 val firstOpening=enabled&&lib.showGuide
 BackHandler(enabled){if(!firstOpening)finish()}
 LaunchedEffect(enabled){
 if(!enabled)return@LaunchedEffect
 if(lib.data.optInt("motionMs",310)==0||!android.animation.ValueAnimator.areAnimatorsEnabled()){finish();return@LaunchedEffect}
 ready=false;fallback=false
 time.snapTo(0f);extra.snapTo(0f)
 try{
 scene=loader?.takeOpening()?.await()?:withContext(Dispatchers.Default){OpeningBook(font,resources)}
 if(withTimeoutOrNull(1800L){snapshotFlow{ready||fallback}.first{it}}==null)fallback=true
 if(fallback)withContext(Dispatchers.Default){scene?.prepareCanvas()}
 var captured=false
 val capture=launch{
  snapshotFlow{time.value}.first{it>.095f}
  try{
   snapshotFlow{loader?.ready!=false}.first{it}
   // Allow layout and a complete draw of the newly decoded surfaces.
   withFrameNanos{};withFrameNanos{}
   if(fallback)return@launch
   val model=room.build(atlas,density)
   if(model!=null){scene?.cabinet=model;captured=true} else fallback=true
  }catch(e:CancellationException){throw e}catch(e:Exception){fallback=true}
 }
 var stage=0
 val gateMs=(WAIT_TIME*INTRO_MS).roundToInt()
 time.animateTo(WAIT_TIME,tween(gateMs,easing=LinearEasing)){
 display[0]?.seek(value)
 if(stage==0&&value>.19f){stage++;audio.play(R.raw.cover_open,.20f,.93f)}
 if(stage==1&&value>.343f){stage++;audio.play(R.raw.flutter,.18f,.96f)}
 }
 // Repeat a full overlapping signature only on a slow first load.
 // The last page stays covered until the shelf has a complete atlas.
 var loops=0
 while(!captured && !fallback && loops++<4){
  extra.animateTo(1f,tween((EXTRA_TURNS*.426f*INTRO_MS).roundToInt(),easing=LinearEasing)){display[0]?.seek(-value)}
  extra.snapTo(0f)
 }
 if(!captured){capture.cancel();fallback=true}
 time.animateTo(1f,tween(playbackMs-gateMs,easing=Easing { f->
  val elapsed=WAIT_TIME+(playbackMs.toFloat()/INTRO_MS-WAIT_TIME)*f
  val t=if(f>=1f)1f else sceneTime(elapsed*INTRO_MS/playbackMs)
  ((t-WAIT_TIME)/(1f-WAIT_TIME)).coerceIn(0f,1f)
 })){display[0]?.seek(value.coerceAtMost(.917f))}
 finish()
 }catch(e:CancellationException){throw e}catch(e:Exception){finish()}
 }
 Box(Modifier.fillMaxSize()){
 val layer=scene
 Box(if(!enabled)Modifier.fillMaxSize() else Modifier.fillMaxSize().clearAndSetSemantics{}.drawWithContent{
 val canvas=drawContext.canvas.nativeCanvas
 if(layer==null)canvas.drawColor(0xff121311.toInt())
 else if(!fallback){
 drawContent()
 }
 else if(time.value>=1f)drawContent()
 else {
 val t=time.value
 layer.draw(canvas,size.width,size.height,t){drawContent()}
 if(t<.075f)canvas.drawColor(Color.argb((255*(1-openingStep(t,0f,.075f))).roundToInt(),18,19,17))
 }
 }){
 CompositionLocalProvider(roomLocal provides (if(enabled)room else null),openingClock provides if(enabled)reveal else null){
 Box(if(enabled)Modifier.fillMaxSize().onGloballyPositioned{room.root=it}.graphicsLayer() else Modifier.fillMaxSize()){content()}
 }
 }
 if(enabled&&layer!=null&&!fallback){
 // Drive the renderer directly from animation frames, without recomposing AndroidView.
 AndroidView(factory={ctx->IntroView(ctx,layer,{ready=true},{fallback=true}).also{display[0]=it}},
 onRelease={if(display[0]===it)display[0]=null},onReset=null,
 modifier=Modifier.matchParentSize().graphicsLayer{
  alpha=1-openingStep(time.value,.918f,.985f)
 })
 Box(Modifier.matchParentSize().drawWithContent{
  if(time.value<.07f)drawRect(androidx.compose.ui.graphics.Color(0xff121311),alpha=1-openingStep(time.value,0f,.07f))
 })
 }
 // Intercept touches above the live library without exposing a skip action on first launch.
 if(firstOpening)Box(Modifier.matchParentSize().pointerInput(Unit){
  awaitPointerEventScope{while(true)awaitPointerEvent().changes.forEach{it.consume()}}
 })
 else if(enabled)Box(Modifier.matchParentSize().clickable(onClickLabel="Skip opening"){finish()}){
 Text("Skip",Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(22.dp).graphicsLayer{alpha=1-openingStep(time.value,.55f,.72f)},color=androidx.compose.ui.graphics.Color(0xffdedbd2),fontSize=14.sp)
 }
 }
}

internal class OpeningBook(font:Typeface,resources:android.content.res.Resources){
 @Volatile var cabinet:Cabinet?=null
 private val ink=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 private val board=LeafPainter(false)
 // Only the Canvas fallback needs mirrored bitmaps. GL reuses the reverse UVs.
 private val sheets by lazy {
  Array(5){i->TurningSheets(false,Bitmap.createBitmap(backs[i],0,0,360,540,Matrix().apply{setScale(-1f,1f)},true))}
 }
 fun prepareCanvas(){sheets.size}
 val leaves=Array(5){Bitmap.createBitmap(360,540,Bitmap.Config.ARGB_8888)}
 val backs=Array(5){Bitmap.createBitmap(360,540,Bitmap.Config.ARGB_8888)}
 private val projection=Matrix()
 private val source=FloatArray(8)
 private val corners=FloatArray(8)
 // Cut paper, with irregular signatures and a darker glued edge.
 val block=Bitmap.createBitmap(384,96,Bitmap.Config.ARGB_8888).apply{
 val r=java.util.Random(106)
 val grain=IntArray(width*height)
 for(y in 0 until height){
 val band=r.nextInt(22)+(if(y%17==0)14 else 0)
 for(x in 0 until width){
 val n=band+r.nextInt(10)+(48f*exp(-x/22f)+34f*exp(-y/15f)+19f*exp((y-height)/10f)).toInt()
 grain[y*width+x]=Color.rgb(252-n,241-n,217-n)
 }
 }
 setPixels(grain,0,width,0,0,width,height)

 }
 private val rect=RectF()
 private val deck=FloatArray(33*4)
 private val paper=PaperStock.tone(PaperStock.defaultKind,false,0f)
 private fun Canvas.layPaper(seed:Int){
  drawColor(paper)
  drawPaint(PaperStock.brush(seed,1f,false,PaperStock.defaultKind,PaperStock.defaultStrength))
 }
 val endpaper=Bitmap.createBitmap(360,540,Bitmap.Config.ARGB_8888).apply{
 val page=Canvas(this)
 page.layPaper(528)
 val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=0xff796746.toInt();style=Paint.Style.STROKE}
 page.drawRect(7f,7f,353f,533f,pen)
 page.drawRect(92f,175f,268f,307f,pen)
 page.drawRect(96f,179f,264f,303f,pen)
 pen.style=Paint.Style.FILL;pen.typeface=font;pen.textAlign=Paint.Align.CENTER
 pen.textSize=11f;page.drawText("E X   L I B R I S",180f,213f,pen)
 pen.textSize=29f;page.drawText("Readvyn",180f,256f,pen)
 page.drawLine(157f,277f,203f,277f,pen)

 }
 private val inner=Matrix()
 private val innerSource=floatArrayOf(360f,0f,0f,0f,0f,540f,360f,540f)

 private val cast=LinearGradient(0f,0f,1f,0f,intArrayOf(0x960f0904.toInt(),0x530f0904,0x120f0904,0),null,Shader.TileMode.CLAMP)
 private val boardLight=LinearGradient(0f,0f,1f,0f,intArrayOf(0x44000000,0x00ffffff,0x33ffffff,0x00000000,0x44000000),null,Shader.TileMode.CLAMP)
 val cover=BitmapFactory.decodeResource(resources,R.drawable.bound_readvyn,BitmapFactory.Options().apply{inMutable=true}).apply{
  // Keep the original weave and die relief in a neutral cloth finish.
  if(android.os.Build.VERSION.SDK_INT>=29)Canvas(this).drawColor(Color.GRAY,android.graphics.BlendMode.SATURATION)
  else {
   val original=copy(Bitmap.Config.ARGB_8888,false)
   val gray=android.graphics.ColorMatrix().apply{setSaturation(0f)}
   Canvas(this).drawBitmap(original,0f,0f,Paint().apply{colorFilter=android.graphics.ColorMatrixColorFilter(gray)})
   original.recycle()
  }
 }
 private val silk=LinearGradient(0f,0f,1f,0f,intArrayOf(0xff390d17.toInt(),0xff872536.toInt(),0xffab4350.toInt(),0xff571424.toInt()),null,Shader.TileMode.CLAMP)

 private val phases=FloatArray(5)
 private val crown=FloatArray(33){sin(PI.toFloat()*it/32)}
 private val path=Path()
 private val edges=LinearGradient(0f,0f,0f,1f,intArrayOf(0x59000000,0x08000000,0x40ffffff,0x66000000),null,Shader.TileMode.CLAMP)
 private val roll=FloatArray(17*4)
 private val shading=IntArray(34)
 // Bind the spine separately at print resolution. Sample unprinted cloth
 // without stretching the weave, then tool the raised bands and lettering.
 val cloth=Bitmap.createBitmap(112,1152,Bitmap.Config.ARGB_8888).apply{
 val canvas=Canvas(this)
 val strip=Bitmap.createBitmap(cover,1,0,24,cover.height)
 val pen=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 pen.shader=BitmapShader(strip,Shader.TileMode.MIRROR,Shader.TileMode.CLAMP)
 canvas.drawPaint(pen)
 pen.shader=null
 for(y in intArrayOf(58,191,958,1092)){
 pen.shader=LinearGradient(0f,y-10f,0f,y+11f,intArrayOf(0,0x99000000.toInt(),0x35ffffff,0x66000000,0),null,Shader.TileMode.CLAMP)
 canvas.drawRect(0f,y-10f,112f,y+11f,pen)
 pen.shader=null
 pen.color=0xffb9bdc1.toInt()
 pen.strokeWidth=2f
 canvas.drawLine(0f,y-13f,112f,y-13f,pen)
 canvas.drawLine(0f,y+14f,112f,y+14f,pen)
 }
 pen.textAlign=Paint.Align.CENTER;pen.typeface=font;pen.textSize=46f
 canvas.save();canvas.translate(74f,568f);canvas.rotate(-90f)
 pen.color=0xff121315.toInt();canvas.drawText("Readvyn",1f,24f,pen)
 pen.shader=LinearGradient(0f,-30f,0f,26f,intArrayOf(0xff888c90.toInt(),0xffe1e4e6.toInt(),0xff989da1.toInt()),null,Shader.TileMode.CLAMP)
 canvas.drawText("Readvyn",0f,22f,pen)
 canvas.restore();pen.shader=null
 // Reuse the oak sprig from the front die at the head and tail.
 for(y in intArrayOf(124,1025)){
 canvas.save();canvas.rotate(135f,56f,y.toFloat())
 canvas.drawBitmap(cover,Rect(47,47,135,133),RectF(24f,y-32f,88f,y+32f),pen)
 canvas.restore()
 }

 }
 private val lip=LinearGradient(0f,0f,0f,1f,intArrayOf(0xff101113.toInt(),0xff393b3e.toInt(),0xff191a1c.toInt()),null,Shader.TileMode.CLAMP)
 private val spot=RadialGradient(0f,0f,1f,0xff474239.toInt(),0xff101110.toInt(),Shader.TileMode.CLAMP)
 private val shade=RadialGradient(0f,0f,1f,0x99000000.toInt(),0,Shader.TileMode.CLAMP)
 private val hinge=LinearGradient(0f,0f,1f,0f,0x99000000.toInt(),0,Shader.TileMode.CLAMP)
 private val random=java.util.Random(528)
 private val motes=FloatArray(96){random.nextFloat()}
 init{
 PaperFlex.prepare()
 val c=Canvas(cover)
 // Press the joint into the cloth inside the unprinted margin.
 ink.shader=LinearGradient(0f,0f,30f,0f,intArrayOf(0x44000000,0x20ffffff,0x88000000.toInt(),0x24ffffff,0),floatArrayOf(0f,.22f,.51f,.72f,1f),Shader.TileMode.CLAMP)
 c.drawRect(0f,0f,30f,cover.height.toFloat(),ink)
 ink.shader=null
  val reflections=listOf(
 "A shelf is a portrait of its reader. It holds the books we know by heart, the ones we have lent to friends and the ones we keep meaning to begin.",
 "Pinch the page to see the whole open book. Follow a sentence into the next leaf, or pause to watch the small shadow where paper meets the spine.",
 "Gather favourite lines into a collection of your own. A sentence lifted from one book can find an unexpected companion in another.",
 "A reading day might be five minutes before breakfast or a whole afternoon lost in a story. Both leave a trace on your shelf.",
 "This is your library. Put the books in the order that feels right. There is no last page here, only another place to begin."
 )
 val chapters=listOf(
 "A place for books" to "Readvyn begins with an empty stretch of wood. Set down a book and the shelf starts to tell a story about you. Place a favourite beside a book you have always meant to read. Leave a little room for the one you will find tomorrow.",
 "The reading room" to "Open a cover and take a moment. Follow the grain of the paper into the fold. Readvyn keeps your place when the light fades and the rest of the day calls you away.",
 "In the margins" to "Some lines ask to be read twice. Keep a passage, make a note, or leave a thought for the next time you open the book. Years later, the handwriting in the margin may be the part you remember.",
 "A little time" to "Turn the hourglass. A handful of quiet minutes can carry you across a chapter. Readvyn gathers these small intervals into a history of the time you have spent among your books.",
 "A living library" to "Let a vine wander down from the shelf. Move a book to catch the light. Every cover, every small object and every space between them belongs to the room you make here."
 )
 fun print(image:Bitmap,i:Int,verso:Boolean){
 val p=Canvas(image)
 val seed=(i*2+if(verso)1 else 0)*0x61c88647
 p.layPaper(seed)
 val pen=android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply{
 typeface=font;color=0xff473b2e.toInt();textSize=11f;textAlign=Paint.Align.CENTER
 }
 p.drawText("R E A D I F Y",180f,48f,pen)
 pen.textSize=26f;p.drawText(chapters[i].first,180f,132f,pen)
 pen.textSize=17f;pen.textAlign=Paint.Align.LEFT
 val text=if(verso)reflections[i] else chapters[i].second
 val paragraph=android.text.StaticLayout.Builder.obtain(text,0,text.length,pen,272)
 .setLineSpacing(1f,1.15f).setJustificationMode(android.text.Layout.JUSTIFICATION_MODE_INTER_WORD).build()
 p.save();p.translate(44f,178f);paragraph.draw(p);p.restore()
 pen.textAlign=Paint.Align.CENTER;pen.textSize=12f
 p.drawText((i+1).toString(),180f,503f,pen)
 p.drawLine(160f,156f,200f,156f,pen)

 }
 for(i in 0..4){
 print(leaves[i],i,false);print(backs[i],i,true)
 }

 }
 fun draw(c:Canvas,w:Float,h:Float,t:Float,library:()->Unit){
 // Pull back as the hinge turns, then let the live endpaper fill the
 // viewport in one continuous move without overshooting the final zoom.
 val unfold=openingStep(t,.124f,.365f)
 val flip=((sheetTime(t)-.235f)/.466f).coerceIn(0f,1f)
 val fly=openingStep(t,.687f,.995f)
 for(i in phases.indices)phases[i]=OpeningLeaves.phase(i,flip)
 val boardPhase=openingStep(t,.129f,.346f)
 val rise=openingStep(t,0f,.19f)
 val start=min(w*.665f,h*.48f)*(.91f+.09f*rise)
 val width=start+(min(w*.425f,h*.485f)-start)*unfold
 val push=openingStep(t,.42f,.68f)
 val camera=width*(1f+.055f*push)
 val a=camera+(w-camera)*fly
 val b=camera*1.5f+(h-camera*1.5f)*fly
 val x=w*.5f-a*((.435f*(1-unfold)+.025f*push)*(1-fly)+.5f*fly)
 val y=(h-b)*.5f+(1-fly)*h*(.045f*(1-rise)-.014f*sin(PI.toFloat()*t))
 c.drawColor(0xff101110.toInt())
 c.save();c.translate(w*.24f,h*.29f);c.scale(h*.67f,h*.77f)
 ink.color=Color.WHITE;ink.shader=spot;c.drawCircle(0f,0f,1f,ink);c.restore();ink.shader=null
 for(i in 0 until 32){
 ink.color=Color.argb((motes[i]*65*(1-fly)).toInt(),246,219,159)
 c.drawCircle(w*(motes[i+32]+.04f*t),h*(motes[i+64]-.08f*t),w*.0018f,ink)
 }
 c.save();c.translate(w*.5f,y+b+a*.19f);c.scale(width*.89f,width*.10f)
 ink.color=Color.WHITE;ink.shader=shade;c.drawCircle(0f,0f,1f,ink);ink.shader=null;c.restore()
 c.save();c.translate(x,y)
 // Orbit a pinhole camera about the hinge, projecting both boards and
 // the page block through the same plane. Return to head-on for handoff.
 c.rotate((-7f+10f*rise-5f*unfold)*(1-fly),0f,b*.5f)
 val pitch=(.32f-.10f*rise-.09f*unfold)*(1-fly)
 val yaw=(.50f-.17f*rise-.39f*unfold)*(1-fly)
 val sy=sin(yaw);val cy=cos(yaw)
 val sp=sin(pitch);val cp=cos(pitch)
 source[2]=a;source[4]=a;source[5]=b;source[7]=b
 for(i in 0..6 step 2){
 val u=source[i];val v=source[i+1]-b*.5f
 val z=v*sp-u*sy*cp
 val lens=1f/(1f-z/(a*4.4f))
 corners[i]=cy*u*lens
 corners[i+1]=b*.5f+(cp*v+sp*sy*u)*lens
 }
 if(projection.setPolyToPoly(source,0,corners,0,4))c.concat(projection)
 // Front hinge is the origin. The page block recedes to the left
 // and down, so the spine, page ends and rear board share one vanishing direction.
 val depth=width*(.033f+.15f*sp)
 val retreat=width*(.039f+.21f*sy)*(1-openingStep(boardPhase,.08f,.55f))
 val boardEdge=width*.011f
 val inset=width*.016f
 ink.color=0xff1b1c1e.toInt()
 c.drawRoundRect(-retreat,depth,a-retreat,b+depth+boardEdge,boardEdge,boardEdge,ink)
 c.save();c.translate(-retreat,b+depth);c.scale(a,boardEdge)
 ink.color=Color.WHITE;ink.shader=lip;c.drawRect(0f,0f,1f,1f,ink);ink.shader=null;c.restore()
 c.save();c.translate(0f,b);c.skew(-retreat/depth,0f)
 rect.set(0f,0f,a-inset,depth)
 c.drawBitmap(block,null,rect,ink)
 c.scale(a-inset,depth)
 ink.shader=edges;c.drawRect(0f,0f,1f,1f,ink);ink.shader=null;c.restore()
 // Tessellate the folded cloth over the rounded back using the unprinted
 // strip of the actual jacket. The arc collapses as the hinge opens.
 val wrap=1-openingStep(boardPhase,.08f,.55f)
 if(wrap>0f){
 for(j in 0..16){
 val u=j/16f
 val arch=sin(PI.toFloat()*u)
 val xx=-retreat*(1-u)-width*.014f*arch*wrap
 val yy=depth*(1-u)*wrap
 roll[2*j]=xx;roll[2*j+1]=yy
 roll[34+2*j]=xx;roll[35+2*j]=b+yy+boardEdge*(1-u)*wrap
 val k=(124+42*u+103*arch).roundToInt().coerceAtMost(255)
 shading[j]=0xff000000.toInt() or (k*0x010101)
 shading[17+j]=shading[j]
 }
 c.drawBitmapMesh(cloth,16,1,roll,0,shading,0,ink)
 }
 // Only the leaves that have actually arrived build up on the left.
 var transfer=0f
 for(phase in phases)transfer+=openingStep(phase,.72f,1f)/phases.size
 val leftDepth=depth*.34f*transfer
 if(transfer>0f){
 c.save();c.scale(-b/(1.5f*a),1f)
 ink.color=0xff202123.toInt();c.drawRoundRect(0f,0f,a+inset*.45f,b+leftDepth+boardEdge,a*.009f,a*.009f,ink)
 rect.set(0f,b,a,b+leftDepth)
 ink.color=Color.WHITE;c.drawBitmap(block,null,rect,ink);c.restore()
 }
 // The ribbon is caught between signatures, then flexes freely below them.
 val ribbon=width*.21f-retreat*.61f
 val elapsed=(t-.17f).coerceAtLeast(0f)
 val sway=width*(.074f*sin(elapsed*25f)*exp(-4f*elapsed)-.026f)*(1-fly)
 val tail=width*.145f
 val silkWidth=width*.047f
 c.save();c.translate(ribbon,b+depth*.6f)
 c.scale(silkWidth,tail)
 val s=sway/silkWidth
 path.rewind();path.moveTo(0f,0f);path.lineTo(1f,0f)
 path.cubicTo(.94f,.35f,1f+s,.7f,1f+s,1f)
 path.lineTo(.55f+s,.88f);path.lineTo(s,1f)
 path.cubicTo(s,.7f,-.06f,.35f,0f,0f);path.close()
 ink.color=Color.WHITE;ink.shader=silk;c.drawPath(path,ink)
 ink.shader=edges;ink.alpha=145;c.drawPath(path,ink);ink.shader=null;ink.color=Color.WHITE;c.restore()
  // Extrude the cover along its rotating normal. The thin edge stays
 // visible at ninety degrees, when neither broad face has projected area.
 val angle=PI.toFloat()*boardPhase
 val out=sin(angle).coerceAtLeast(0f)
 // Resolve lift into the camera basis before the common homography.
 // The free corners rise towards the lens while both hinge corners stay fixed.
 val span=b/1.5f
 val lift=span*out/(cp*cy)
 val lens=1f/(1f-lift/(4.4f*a))
 val rim=(span*cos(angle)+sy*cp*lift)*lens
 val shift=-sp*lift*lens
 val top=b*(1f-lens)*.5f+shift
 val bottom=b*(1f+lens)*.5f+shift
 val dx=a*.016f*out
 val dy=-boardEdge*cos(angle)
 ink.color=0xff232528.toInt()
 path.rewind();path.moveTo(rim,top);path.lineTo(rim+dx,top-dy)
 path.lineTo(rim+dx,bottom-dy);path.lineTo(rim,bottom);path.close()
 c.drawPath(path,ink)
 path.rewind();path.moveTo(0f,b);path.lineTo(rim,bottom)
 path.lineTo(rim+dx,bottom-dy);path.lineTo(dx,b-dy);path.close()
 ink.color=0xff292b2e.toInt();c.drawPath(path,ink)
 if(rim<=0f){
 board.draw(c,null,a,b,paper,boardPhase,true,rim,top,bottom)
 if(rim< -1f&&phases[0]<1f&&inner.setPolyToPoly(innerSource,0,board.target,0,4)){
 ink.color=Color.WHITE;ink.alpha=(255f-65f*out).roundToInt()
 c.drawBitmap(endpaper,inner,ink)
 }
 c.save();c.scale(-1f,1f)
 ink.color=Color.WHITE;ink.shader=hinge;ink.alpha=145
 c.scale(a*.24f,1f);c.drawRect(0f,0f,min(1f,-rim/(a*.24f)),b,ink)
 ink.shader=null;c.restore()
 }
 val curve=openingStep(t,.226f,.356f)
 // The exposed edges follow the crown all the way to the fore edge.
 fun stack(side:Float,thickness:Float){
 c.save();c.scale(side,1f)
 for(j in 0..32){
 val u=j/32f
 val dy=a*curve*(.026f*(1-u)*(1-u)*(1-u)-.067f*crown[j])
 deck[2*j]=a*u;deck[2*j+1]=b+min(0f,dy)-.5f
 deck[66+2*j]=a*u;deck[67+2*j]=b+depth*thickness
 }
 ink.color=Color.WHITE
 c.drawBitmapMesh(block,32,1,deck,0,null,0,ink)
 c.restore()
 }
 if(curve>0f&&fly<1f)stack(1f,.56f)
 if(phases[0]>=1f){c.save();c.scale(b/(1.5f*a),1f);stack(-1f,.34f*transfer);c.restore()}
 if(flip>OpeningLeaves.starts.last()){
 val scale=max(a/w,b/h)
  c.save()
 c.clipRect(0f,0f,a,b)
 val release=openingStep(flip,.663f,.8f)
 if(release<1f){
 path.rewind();path.moveTo(0f,0f);path.lineTo(a,0f)
 for(j in 32 downTo 0){
 val u=j/32f
 path.lineTo(a*u,b-a*.067f*crown[j]*(1-release))
 }
 path.close();c.clipPath(path)
 }
 ink.color=0xff151515.toInt();c.drawRect(0f,0f,a,b,ink)
 c.translate((a-w*scale)*.5f,(b-h*scale)*.5f)
 c.scale(scale,scale)
 library()
 c.restore()
 }

 val landed=phases.indexOfLast{it>=1f}
 fun leaf(i:Int){
 // Once the last leaf has settled, the left board leaves the shot at
 // its bound aspect ratio while the live right endpaper opens to the viewport.
 val left=phases[i]>=1f&&fly>0f
 sheets[i].draw(c,leaves[i],if(left)b/1.5f else a,b,paper,phases[i],OpeningLeaves.corners[i],curve)
 }
 if(landed>=0)leaf(landed)
 val rest=phases.indexOfFirst{it<=0f}
 if(rest>=0&&t>.11f)leaf(rest)
 // Penumbra widens as the board lifts away from the first leaf.
 if(boardPhase>0f&&boardPhase<.71f){
 c.save()
 c.clipRect(0f,0f,a,b)
 c.translate(max(0f,rim-.025f*a),0f)
 c.skew(-.065f*out,0f)
 c.scale(a*(.04f+.61f*out),b)
 ink.shader=cast;ink.alpha=(255*(1-openingStep(boardPhase,.32f,.71f))).roundToInt()
 c.drawRect(0f,0f,1f,1f,ink)
 ink.shader=null;ink.color=Color.WHITE;c.restore()
 }
 if(unfold>0f&&fly<1f){
 for(sign in -1..1 step 2){
 c.save();c.scale(sign*a*.125f,1f)
 ink.shader=hinge;ink.alpha=(130*unfold*(1-fly)).toInt()
 c.drawRect(0f,0f,1f,b,ink);c.restore()
 }
 ink.shader=null;ink.color=Color.WHITE
 }
 for(i in phases.indices)if(phases[i]>=.5f&&phases[i]<1f)leaf(i)
 for(i in phases.indices.reversed())if(phases[i]>0f&&phases[i]<.5f)leaf(i)
 if(rim>0f)board.draw(c,cover,a,b,0xff202123.toInt(),boardPhase,true,rim,top,bottom)
 if(rim>0f){
 c.save();c.clipPath(board.outline)
 c.translate(rim*(-.39f+.56f*rise+.4f*out),top)
 c.scale(max(.1f,rim),bottom-top);ink.shader=boardLight;ink.alpha=((95+82*rise)*(1-openingStep(boardPhase,.1f,.43f))).toInt()
 c.drawRect(-1f,0f,2f,1f,ink);ink.shader=null;c.restore()
 }
 c.restore()
 }
}
