package app.q04ti.shelf.compose

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import kotlin.math.*

internal data class Ornament(val key:String,val label:String,val width:Int,val height:Int,val size:Int,val code:String="studio:$key"){
 fun width(edge:Int)=edge*width.toFloat()/max(width,height)
 fun height(edge:Int)=edge*height.toFloat()/max(width,height)
}
internal val bookends=listOf("Brass","Marble","Walnut","Cast iron").mapIndexed{i,title->
 Ornament("bookend$i","$title stop",55,100,102)
}
internal val studio=bookends+listOf(
 Ornament("pothos","Trailing pothos",396,432,93),
 Ornament("jade","Jade plant",237,282,84),Ornament("fern","Fern",301,279,94),
 Ornament("bonsai","Bonsai",286,269,94),Ornament("echeveria","Succulent",243,262,54),
 Ornament("globe","Globe",195,298,114),Ornament("camera","Camera",286,188,74),
 Ornament("clock","Mantel clock",271,249,84),Ornament("lamp","Banker’s lamp",242,280,124),
 Ornament("bust","Marble bust",193,290,104),Ornament("cat","Bronze cat",164,294,94),
 Ornament("knight","Knight",160,283,74),Ornament("elephant","Elephant",270,233,74),
 Ornament("vase","Porcelain",219,283,94),Ornament("candle","Amber candle",213,240,54),
 Ornament("mug","Stoneware",273,226,64),Ornament("microscope","Microscope",197,291,104)
)
internal val studioByCode=studio.associateBy{it.code}
private const val N=28
// Relief in units of object width. Coordinates are normalized to the photographed outline.
private fun relief(key:String,x:Float,y:Float):Float{
 fun dome(cx:Float,cy:Float,rx:Float,ry:Float):Float{
 val a=(x-cx)/rx;val b=(y-cy)/ry
 return (1f-a*a-b*b).coerceAtLeast(0f).pow(.68f)
 }
 fun cylinder(cx:Float,r:Float)=dome(cx,.5f,r,8f)
 return when(key){
 "bookend0","bookend1","bookend2","bookend3"->{
 val post=.085f*cylinder(.07f,.10f)
 val knob=.17f*dome(.16f,.416f,.115f,.078f)
 val foot=.09f*dome(.50f,.958f,.62f,.054f)
 val strut=.06f*cylinder(.14f+1.39f*(y-.44f),.10f)
 max(max(post,knob),max(foot,strut))
 }
 "pothos"->max(.24f*dome(.49f,.35f,.49f,.40f),.27f*dome(.5f,.74f,.29f,.36f))
 "globe"->max(.48f*dome(.5f,.326f,.50f,.322f),.21f*dome(.5f,.92f,.41f,.1f))
 "camera"->.085f+.24f*dome(.54f,.63f,.285f,.42f)+.035f*cylinder(.5f,.53f)
 "lamp"->max(.29f*dome(.5f,.15f,.54f,.20f),max(.07f*cylinder(.5f,.09f),.29f*dome(.5f,.94f,.35f,.115f)))
 "clock"->.08f+.16f*dome(.5f,.41f,.425f,.45f)
 "candle"->.40f*cylinder(.5f,.51f)*(y*14).coerceAtMost(1f)
 "mug"->max(.36f*cylinder(.37f,.381f),.065f*dome(.86f,.43f,.16f,.32f))
 "vase"->max(.26f*cylinder(.5f,.29f),.46f*dome(.5f,.59f,.51f,.48f))
 "fern","jade","bonsai","echeveria"->{
 val base=when(key){"bonsai"->.23f;"fern"->.25f;else->.36f}
 val canopy=if(key=="bonsai").25f else .32f
 max(.24f*dome(.50f,canopy,.55f,canopy+.07f),base*cylinder(.5f,base)*((y-.45f)*6).coerceIn(0f,1f))
 }
 "microscope"->max(.24f*dome(.51f,.91f,.50f,.1f),.13f*cylinder(.38f,.15f))
 "bust"->max(.38f*dome(.5f,.32f,.5f,.36f),.22f*cylinder(.5f,.37f))
 else->.08f+.26f*dome(.5f,.51f,.50f,.6f)
 }
}
internal class ObjectMesh(val item:Ornament){
 val vertices=FloatArray(2*(N+1)*(N+1))
 val colors=IntArray(vertices.size/2)
 val depths=FloatArray(colors.size){relief(item.key,(it%(N+1))/N.toFloat(),(it/(N+1))/N.toFloat())}
 private val normalsX=FloatArray(colors.size){i->
 val col=i%(N+1)
 (depths[if(col==0)i else i-1]-depths[if(col==N)i else i+1])*N*.5f
 }
 private val normalsY=FloatArray(colors.size){i->
 val row=i/(N+1)
 (depths[if(row==0)i else i-N-1]-depths[if(row==N)i else i+N+1])*N*.5f
 }
 // Rotate the upright around the toe. The brace shortens toward its
 // fixed foot and the bottom two mesh rows stay on the shelf.
 fun hingePlate(w:Float,h:Float,angle:Float){
  if(angle==0f||!item.key.startsWith("bookend"))return
  val s=sin(angle);val c=cos(angle)
  for(row in 0..N-2){
   val y=row.toFloat()/N
   val rise=h*(1-y)
   val brace=((1-y)*2.6f).coerceIn(0f,1f)
   for(col in 0..N){
    val x=col.toFloat()/N
    val k=(row*(N+1)+col)*2
    val weight=if(x<.26f)1f else brace
    val across=w*min(x,.22f)
    vertices[k]+=(rise*s+across*(c-1))*weight
    vertices[k+1]+=(rise*(1-c)+across*s)*weight
   }
  }
 }
 fun foliage(w:Float,h:Float,growth:Float,dry:Float,seed:Int=0){
 val lean=.115f*trait(seed,21)
 val spread=.21f*trait(seed,22)
 val height=.09f*trait(seed,23)
 val slope=.16f*trait(seed,24)
 val rim=when(item.key){"pothos"->.52f;"bonsai"->.74f;"echeveria"->.44f;else->.56f}
 for(i in colors.indices){
 val u=(i%(N+1))/N.toFloat()-.5f
 val y=(i/(N+1))/N.toFloat()
 val v=(1-y/rim).coerceIn(0f,1f)
 if(v==0f)break
 vertices[i*2]+=w*v*(lean+u*(spread+.24f*growth))
 vertices[i*2+1]+=h*v*(.22f*dry*abs(u)-growth*.16f+height+slope*u)
 }
 }
 val paint by lazy{Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)}
 val gloss=when(item.key){"lamp","globe","camera","vase","cat","candle","mug"->.20f;else->.065f}
 fun update(w:Float,h:Float,yaw:Float,pitch:Float,lamp:Lamp){
 val turn=sin(yaw);val tilt=sin(pitch)
 val sx=cos(yaw);val sy=cos(pitch)
 val pitchScale=tilt*w
 val light=.35f+.33f*lamp.tilt-.32f*turn
 for(i in colors.indices){
 val col=i%(N+1);val row=i/(N+1)
 val x=col/N.toFloat();val y=row/N.toFloat()
 val z=depths[i]
 vertices[2*i]=w*(.5f+sx*(x-.5f)+turn*z)
 vertices[2*i+1]=h*(1f+(y-1f)*sy)+pitchScale*z*min(1f,(1-y)*6)
 val nx=normalsX[i]
 val ny=normalsY[i]
 val shine=(1f-abs(x-light+.12f*y)/.21f).coerceAtLeast(0f)
 val intensity=.88f+.08f*lamp.brightness+gloss*shine*shine+
 nx.coerceIn(-1f,1f)*(.20f*lamp.tilt-.21f*turn-.045f)+ny.coerceIn(-1f,1f)*(.12f*lamp.elevation-.1f*tilt-.055f)
 val value=(255*intensity).toInt().coerceIn(120,255)
 colors[i]=0xff000000.toInt() or (value*0x010101)
 }
 }
}
internal class PotPose {
 var turn by mutableStateOf(Offset.Zero)
}
internal val potPose=staticCompositionLocalOf<PotPose?>{null}
private val rimDepth=relief("pothos",.49f,.545f)
internal fun stemAnchor(w:Float,h:Float,yaw:Float,pitch:Float)=Offset(
 w*(.5f-.01f*cos(yaw)+sin(yaw)*rimDepth),
 h*(1f-.455f*cos(pitch))+w*sin(pitch)*rimDepth
)
@Composable internal fun ObjectView(item:Ornament,bitmap:Bitmap,modifier:Modifier,interactive:Boolean=false,plant:Plant?=null,hinge:()->Float={0f},lift:()->Float={1f}){
 val lamp=lampLocal.current
 val mesh=remember(item){ObjectMesh(item)}
 val pose=potPose.current?:remember(item){PotPose()}
 var drag by pose::turn
 val gestures=if(!interactive||item.key=="clock")Modifier else Modifier.pointerInput(item){
 detectDragGestures{change,delta->
 change.consume()
 drag=Offset((drag.x+delta.x/size.width*1.1f).coerceIn(-.43f,.43f),(drag.y+delta.y/size.height*.6f).coerceIn(-.22f,.22f))
 }
 }
 if(item.key=="globe"&&interactive){
 Box(modifier){
 ObjectView(item,bitmap,Modifier.fillMaxSize().graphicsLayer{alpha=1f-lift()})
 Atlas(bitmap,Modifier.fillMaxSize().graphicsLayer{alpha=lift()})
 }
 return
 }
 val growth=if(plant!=null)animateFloatAsState((plant.length-10f)/28f,tween(if(motionDuration.current==0)0 else 460),label="Foliage") else null
 val time=if(item.key=="clock")minuteClock() else null
 Canvas(modifier.graphicsLayer().then(gestures)){
 val light=lamp.value
 val w=size.width;val h=size.height
 val yaw=if(item.key=="clock")0f else drag.x*lift()+light.tilt*.085f
 val pitch=if(item.key=="clock")0f else drag.y*lift()+light.elevation*.035f
 val shadow=Offset(w*(.5f-.08f*light.tilt),h)
 withTransformScaleShadow(shadow,w)
 mesh.update(w,h,yaw,pitch,light)
 mesh.hingePlate(w,h,hinge())
 if(plant!=null)mesh.foliage(w,h,growth!!.value,1f-plant.moisture,plant.variant)
 drawContext.canvas.nativeCanvas.drawBitmapMesh(bitmap,N,N,mesh.vertices,0,mesh.colors,0,mesh.paint)
 if(time!=null){
 val pivot=Offset(w*137f/271f,h*109f/249f)
 val r=w*.239f
 drawCircle(Brush.radialGradient(listOf(Color(0xfff7eddb),Color(0xffd5bd9a)),pivot,r),r,pivot)
 fun tip(angle:Double,len:Float)=pivot+Offset(sin(angle).toFloat(),-cos(angle).toFloat())*len
 
 val digits=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{
 typeface=android.graphics.Typeface.SERIF
 textSize=r*.268f
 color=0xff36200f.toInt()
 textAlign=android.graphics.Paint.Align.CENTER
 }
 for(j in 1..60){
 val angle=j*PI/30
 drawLine(Color(0xff795431),tip(angle,r*.985f),tip(angle,if(j%5==0)r*.893f else r*.955f),r*.011f)
 if(j%5==0){
 val pos=tip(angle,r*.748f)
 drawContext.canvas.nativeCanvas.drawText((j/5).toString(),pos.x,pos.y+digits.textSize*.34f,digits)
 }
 }
 val m=time.value
 drawLine(Color.Black,pivot,tip(m*PI/360,r*.53f),r*.061f,StrokeCap.Round)
 drawLine(Color.Black,pivot,tip(m*PI/30,r*.79f),r*.037f,StrokeCap.Round)
 drawCircle(Color(0xff93682c),r*.07f,pivot)
 val glint=pivot+Offset(r*(-.39f+light.tilt*.5f),r*(-.48f+light.elevation*.22f))
 drawCircle(Brush.radialGradient(listOf(Color(0x40FFF9E6),Color.Transparent),glint,r*.48f),r,pivot)
 }
 }
}
private fun androidx.compose.ui.graphics.drawscope.DrawScope.withTransformScaleShadow(center:Offset,w:Float){
 val canvas=drawContext.canvas
 canvas.save()
 canvas.translate(center.x,center.y)
 canvas.scale(1f,.13f)
 drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha=.88f),Color.Transparent),Offset.Zero,w*.52f),w*.52f,Offset.Zero)
 canvas.restore()
}

@Composable internal fun StudioGrid(decor:Decor,choices:List<Ornament> = studio,add:(Ornament)->Unit){
 androidx.compose.foundation.lazy.grid.LazyVerticalGrid(androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),Modifier.heightIn(max=390.dp),
 horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
 items(choices.size){i->
 val item=choices[i]
 val bitmap by produceState<Bitmap?>(null,item){value=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){decor.image(item.code)}}
 Column(Modifier.clip(RoundedCornerShape(12.dp)).background(card).clickable{add(item)}.padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally){
 Box(Modifier.height(77.dp).fillMaxWidth(),contentAlignment=Alignment.Center){
 bitmap?.let{Image(it.asImageBitmap(),item.label,Modifier.fillMaxSize().padding(3.dp))}
 }
 Text(item.label,fontSize=11.sp,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
 }
 }
 }
}
