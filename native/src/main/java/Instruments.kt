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
 val fraction=if(limit>0)(elapsed.toFloat()/limit).coerceIn(0f,1f) else (elapsed%3600000L)/3600000f
 var choose by remember{mutableStateOf(false)}
 var discard by remember{mutableStateOf(false)}
 val context=LocalContext.current
 val frame by produceState<ImageBitmap?>(null){
 value=withContext(Dispatchers.IO){context.assets.open("decor/hourglass.png").use{
 android.graphics.BitmapFactory.decodeStream(it,null,android.graphics.BitmapFactory.Options().apply{inSampleSize=2})!!.asImageBitmap()
 }}
 }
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
 val fill by animateFloatAsState(fraction,tween(900,easing=LinearEasing),label="Sand")
 val phase=remember{mutableFloatStateOf(0f)}
 LaunchedEffect(running){if(running)while(isActive){phase.floatValue=(System.currentTimeMillis()%500)/500f;delay(50)}}
 Canvas(Modifier.size(82.dp,123.dp)){
 val w=size.width;val h=size.height
 frame?.let{drawImage(it,dstSize=IntSize(w.toInt(),h.toInt()))}
 val sand=Brush.horizontalGradient(listOf(Color(0xff815429),Color(0xffe4be76),Color(0xffad7638)),.225f*w,.775f*w)
 val shape=Path().apply{
 moveTo(.5f*w,.492f*h)
 cubicTo(.49f*w,.441f*h,.16f*w,.32f*h,.245f*w,.156f*h)
 lineTo(.755f*w,.156f*h)
 cubicTo(.84f*w,.32f*h,.51f*w,.441f*h,.5f*w,.492f*h)
 close()
 }
 val top=.49f-.334f*sqrt(1-fill)
 val bottom=.895f-.31f*fill
 val cv=drawContext.canvas
 cv.save();cv.clipRect(0f,h*top,w,h*.5f);drawPath(shape,sand);cv.restore()
 val base=Path().apply{
 moveTo(w*.5f,h*.502f)
 cubicTo(.49f*w,h*.55f,.1f*w,h*.69f,.29f*w,h*.895f)
 lineTo(.71f*w,h*.895f)
 cubicTo(.9f*w,h*.69f,.51f*w,h*.55f,.5f*w,h*.502f)
 close()
 }
 cv.save();cv.clipPath(base)
 if(fill>0)drawPath(Path().apply{
 moveTo(0f,h*(bottom+.04f));lineTo(.5f*w,h*(bottom-min(.04f,fill*.4f)));lineTo(w,h*(bottom+.04f));lineTo(w,h);lineTo(0f,h);close()
 },sand)
 cv.restore()
 if(running&&fraction<1f)repeat(22){j->
 val t=(phase.floatValue+j/22f)%1f
 drawCircle(Color(0xffbb863d),.65.dp.toPx(),Offset(w*.5f+sin(j*4f)*.6f,h*(.49f+(bottom-.49f)*t*t)))
 }
 }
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
