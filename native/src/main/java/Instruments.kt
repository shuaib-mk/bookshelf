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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.*

@Composable internal fun minuteClock()=produceState(0){
 while(true){
 val now=java.time.LocalTime.now()
 value=now.hour*60+now.minute
 delay(60000-System.currentTimeMillis()%60000)
 }
}

@Composable internal fun SandClock(lib:Library,onFinish:()->Unit){
 val running=lib.data.optLong("timerStart")>0
 val limit=lib.data.optLong("limit")
 val books=remember(lib.data){lib.books}
 var selected by remember{mutableStateOf(lib.data.str("timerId").ifBlank{books.firstOrNull{it.str("status")==states[1]}?.id()?:lib.book?.id().orEmpty()})}
 val book=books.find{it.id()==selected}?:books.firstOrNull()?:return
 val elapsed by produceState(lib.elapsed(System.currentTimeMillis()),lib.data){
 do{value=lib.elapsed(System.currentTimeMillis());if(running)delay(1000)}while(running)
 }
 val seconds=clockSeconds(limit,elapsed)
 val active=running||elapsed>0
 var choose by remember{mutableStateOf(false)}
 var discard by remember{mutableStateOf(false)}
 HorizontalDivider(color=Color(0xff373737))
 Box{
 TextButton({choose=true},enabled=!active){
 Text(book.str("title")+if(active)"" else "  ▾",color=Color.White,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
 }
 DropdownMenu(choose,{choose=false},Modifier.heightIn(max=260.dp)){
 books.forEach{b->DropdownMenuItem({Text(b.str("title"),maxLines=1)},{selected=b.id();choose=false})}
 }
 }
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){
 ReadingGlass(lib,lib.data.optLong("timerStart"),limit,Modifier.size(82.dp,123.dp))
 Column(horizontalAlignment=Alignment.CenterHorizontally){
 Title("%02d:%02d".format(seconds/60,seconds%60),29)
 Hint(if(limit==0L)"Elapsed" else if(elapsed>=limit)"Complete" else if(running)"Remaining" else if(active)"Paused" else "Minutes")
 if(limit>0)Hint("${limit/60000} min session")
 }
 }
 if(!active)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
 for(m in listOf(0,15,25,45))TextButton({lib.save(lib.data.with("limit" to m*60000L))},contentPadding=PaddingValues(3.dp)){
 Text(if(m==0)"Open" else "${m}m",color=if(limit==m*60000L)Color.White else Color.Gray)
 }
 }
 Spacer(Modifier.height(10.dp))
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 if(limit==0L||elapsed<limit)Action(if(running)"Pause" else if(active)"Resume" else "Start session"){
 lib.selected=book.id()
 if(!active)lib.save(lib.data.with("timerId" to book.id()))
 lib.toggle()
 }
 if(active)Action("Finish"){onFinish();lib.command="stop"}
 }
 if(active)TextButton({discard=true}){Text("Discard session",color=Color.LightGray)}
 if(discard)ShelfDialog(onDismissRequest={discard=false},text={Text("Discard this session?")},confirmButton={DialogAction({lib.save(lib.data.with("timerId" to "","elapsed" to 0L,"timerStart" to 0L));discard=false}){Text("Discard")}},dismissButton={DialogAction({discard=false}){Text("Cancel")}})
}

internal class World(context:android.content.Context){
 val map=android.graphics.Bitmap.createBitmap(1024,512,android.graphics.Bitmap.Config.ARGB_8888)
 val disk=android.graphics.Bitmap.createBitmap(384,384,android.graphics.Bitmap.Config.ARGB_8888)
 val page=android.graphics.Canvas(disk)
 val mesh=FloatArray(2*41*41)
 val paint=android.graphics.Paint(3)
 var last=Int.MIN_VALUE
 init{
 val canvas=android.graphics.Canvas(map)
 canvas.drawColor(0xffdfc592.toInt())
 val land=JSONObject(context.assets.open("decor/land.geojson").bufferedReader().use{it.readText()}).getJSONArray("features")
 paint.color=0xff86633f.toInt()
 for(feature in land.objects()){
 val polygon=feature.getJSONObject("geometry").getJSONArray("coordinates").getJSONArray(0)
 val path=android.graphics.Path()
 for(i in 0 until polygon.length()){
 val point=polygon.getJSONArray(i)
 val x=((point.getDouble(0)+180)*1024/360).toFloat()
 val y=((90-point.getDouble(1))*512/180).toFloat()
 if(i==0)path.moveTo(x,y) else path.lineTo(x,y)
 }
 path.close();canvas.drawPath(path,paint)
 }
 paint.color=0x55704424
 for(j in 0..24){val x=j*1024f/24;canvas.drawLine(x,0f,x,512f,paint);canvas.drawLine(0f,x,1024f,x,paint)}
 for(j in 0..40)for(i in 0..40){
 val k=(j*41+i)*2
 mesh[k]=192f+192f*sin(PI*j/40).toFloat()*sin(PI*(i-20)/40).toFloat()
 mesh[k+1]=192f-192f*cos(PI*j/40).toFloat()
 }
 paint.shader=android.graphics.BitmapShader(map,android.graphics.Shader.TileMode.REPEAT,android.graphics.Shader.TileMode.CLAMP)
 }
 fun draw(c:android.graphics.Canvas,x:Float,y:Float,r:Float,position:Float){
 val lon=position.roundToInt()%1024
 if(last!=lon){
 page.save();page.scale(.75f,.75f);page.translate(lon.toFloat(),0f)
 page.drawRect(-lon.toFloat(),0f,512f-lon,512f,paint);page.restore();last=lon
 }
 c.save();c.translate(x,y);c.rotate(23f);c.scale(r/192,r/192);c.translate(-192f,-192f)
 c.drawBitmapMesh(disk,40,40,mesh,0,null,0,null);c.restore()
 }
}
@Composable internal fun Atlas(bitmap:android.graphics.Bitmap,modifier:Modifier){
 val context=LocalContext.current
 val world by produceState<World?>(null){value=withContext(Dispatchers.Default){World(context)}}
 var position by remember{mutableFloatStateOf(-85f)}
 val scope=rememberCoroutineScope()
 var spin by remember{mutableStateOf<Job?>(null)}
 val tracker=remember{androidx.compose.ui.input.pointer.util.VelocityTracker()}
 Canvas(modifier.pointerInput(Unit){
 detectDragGestures(onDragStart={spin?.cancel();tracker.resetTracking()},onDragEnd={
 val velocity=(tracker.calculateVelocity().x*360/size.width).coerceIn(-2400f,2400f)
 spin=scope.launch{animateDecay(position,velocity,FloatExponentialDecaySpec(frictionMultiplier=1.2f)){x,_->position=x}}
 }){p,d->tracker.addPosition(p.uptimeMillis,p.position);position+=d.x*360/size.width;p.consume()}
 }){
 val c=drawContext.canvas.nativeCanvas
 c.drawBitmap(bitmap,null,android.graphics.RectF(0f,0f,size.width,size.height),null)
 val center=Offset(size.width*.46f,size.height*.362f)
 val r=size.width*.446f
 world?.draw(c,center.x,center.y,r,position)
 drawCircle(Brush.radialGradient(listOf(Color(0x55ffffff),Color.Transparent,Color(0x990e0802)),center-Offset(.28f*r,.32f*r),r*1.37f),r,center)
 }
}

// The integral of cross-sectional area maps elapsed volume to a height in each bulb.
internal object Bulb {
 fun radius(t:Float):Float = .012f+.285f*sin(t*2.05f).coerceAtLeast(0f)
 private val volume=FloatArray(201).apply{
  for(i in 1..200){val r=radius((i-.5f)/200);this[i]=this[i-1]+r*r}
 }
 fun height(f:Float):Float{
  val v=f.coerceIn(0f,1f)*volume.last()
  val i=volume.binarySearch(v)
  if(i>=0)return i/200f
  val j=-i-1
  return (j-1+(v-volume[j-1])/(volume[j]-volume[j-1]))/200f
 }
}
@Composable internal fun ReadingGlass(lib:Library,start:Long,limit:Long,mod:Modifier){
 val context=LocalContext.current
 val frame by produceState<ImageBitmap?>(null){
 value=withContext(Dispatchers.IO){context.assets.open("decor/hourglass.png").use{
 android.graphics.BitmapFactory.decodeStream(it,null,android.graphics.BitmapFactory.Options().apply{inSampleSize=2})!!.asImageBitmap()
 }}
 }

 val tick=remember(start){mutableLongStateOf(System.currentTimeMillis())}
 LaunchedEffect(start,limit){
  do{
   tick.longValue=System.currentTimeMillis()
   if(start==0L||limit>0&&lib.elapsed(tick.longValue)>=limit)break
   delay(33)
  }while(isActive)
 }
 val path=remember{Path()}
 val bulb=remember{Path()}
 val shine=remember{Path()}
 val grain=remember{
  val noise=kotlin.random.Random(418)
  val pixels=IntArray(96*96){
   val a=noise.nextInt(76) shl 24
   a or if(noise.nextBoolean())0xffefd0 else 0x572902
  }
  val tile=android.graphics.Bitmap.createBitmap(pixels,96,96,android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
  ShaderBrush(ImageShader(tile,TileMode.Repeated,TileMode.Repeated))
 }
 Box(mod.graphicsLayer{rotationY=-5f;rotationX=3f;cameraDistance=18*density}){
 frame?.let{Image(it,null,Modifier.matchParentSize())}
 Canvas(Modifier.matchParentSize().drawWithCache{
  val w=size.width;val h=size.height
  val gold=Brush.horizontalGradient(listOf(Color(0xff76502d),Color(0xffc79758),Color(0xffe7c482),Color(0xffc29155),Color(0xff714627)),w*.2f,w*.8f)
  val rim=Brush.horizontalGradient(listOf(Color.Transparent,Color(0x70ffffff),Color.Transparent),w*.23f,w*.39f)
  bulb.reset()
  bulb.moveTo(w*.5f,h*.5f)
  for(sign in listOf(-1,1)){
   for(i in 0..36){val t=i/36f;bulb.lineTo(w*(.5f-Bulb.radius(t)),h*(.5f+sign*t*.39f))}
   for(i in 36 downTo 0){val t=i/36f;bulb.lineTo(w*(.5f+Bulb.radius(t)),h*(.5f+sign*t*.39f))}
   bulb.close();bulb.moveTo(w*.5f,h*.5f)
  }
  onDrawBehind{
   val ms=lib.elapsed(tick.longValue)
   val f=if(limit>0)(ms.toFloat()/limit).coerceIn(0f,1f) else (ms%3600000)/3600000f
   val top=.5f-.39f*Bulb.height(1-f)
   val bottom=.5f+.39f*Bulb.height(1-f)
   val mound=min(.058f,min(f*1.6f,(1-f)*.7f))
   val hit=bottom-mound
   val cv=drawContext.canvas
   cv.save();cv.clipPath(bulb)
   if(f<1){
    cv.save();cv.clipRect(0f,top*h,w,.5f*h);drawRect(gold);drawRect(grain);cv.restore()
    val r=Bulb.radius(Bulb.height(1-f))*w
    drawOval(Color(0xffffe1a1),Offset(.5f*w-r,top*h-r*.11f),androidx.compose.ui.geometry.Size(2*r,.22f*r))
    drawOval(Color(0xffb47d39),Offset(.5f*w-r*.31f,top*h-r*.06f),androidx.compose.ui.geometry.Size(.62f*r,.12f*r))
   }
   if(f>0){
    path.reset();path.moveTo(0f,h);path.lineTo(0f,h*(bottom+mound*2));path.lineTo(.5f*w,h*hit);path.lineTo(w,h*(bottom+mound*2));path.lineTo(w,h);path.close()
    drawPath(path,gold)
    shine.reset();shine.moveTo(.5f*w,h*hit);shine.lineTo(.85f*w,h*(bottom+mound*1.1f));shine.lineTo(.5f*w,h*(bottom+mound*.5f));shine.close()
    drawPath(shine,Color(0x33904a17))
    // Project a ring of sand around the impact point, shaded by its surface normal.
    val reach=min(Bulb.radius(Bulb.height(1-f)),mound*4.6f)
    if(reach>0f)for(k in 0 until 24){
     val a=k*PI.toFloat()/24;val b=(k+1)*PI.toFloat()/24
     shine.reset();shine.moveTo(w*.5f,h*hit)
     shine.lineTo(w*(.5f+reach*cos(a)),h*(bottom+reach*.05f*sin(a)))
     shine.lineTo(w*(.5f+reach*cos(b)),h*(bottom+reach*.05f*sin(b)))
     shine.close()
     drawPath(shine,Color(0xffffdf9d),alpha=(.42f-.31f*cos(a)))
    }
    drawPath(path,grain)
   }
   if(start>0&&f<1){
    repeat(38){j->
     val t=(ms%390/390f+j/38f)%1f
     drawCircle(if(j%3==0)Color(0xffffe7a3) else Color(0xffb27b38),w*.005f,Offset(w*(.5f+.004f*sin(j*4f)),h*(.493f+(hit-.493f)*t*t)))
    }
   }
   drawRect(rim,Offset(.23f*w,0f),androidx.compose.ui.geometry.Size(.16f*w,h))
   cv.restore()
  }
 }){}
 }
}
