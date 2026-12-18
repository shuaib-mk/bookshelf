package app.q04ti.shelf.compose

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.*
import org.json.*
import java.time.LocalDate
import kotlin.math.*

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.*

internal fun ties(a:JSONObject,b:JSONObject,x:Set<String>,y:Set<String>):Float{
 val shared=x.count{it in y}.coerceAtMost(6)
 val author=a.str("author").isNotBlank()&&a.str("author")==b.str("author")
 return (if(author)1f else 0f)+shared*.28f
}

@Composable internal fun ColumnScope.Gravity(lib:Library,entries:List<Passage>,inspecting:Boolean,open:(JSONObject,Rect,Boolean)->Unit){
 val books=remember(lib.data){lib.books}
 if(books.isEmpty()){Hint("Add books to see connections.");return}
 val ids=remember(books){books.map{it.id()}}
 var focus by remember(ids){mutableIntStateOf(0)}
 var selected by remember(ids){mutableIntStateOf(-1)}
 val opposed=remember(lib.data){lib.data.optJSONArray("opposed")?.strings().orEmpty().toSet()}
 val edges=remember(books,entries,opposed){
 val groups=entries.groupBy{it.book}
 val keys=books.map{b->terms(b.str("tags")+" "+b.str("title")+" "+groups[b.id()].orEmpty().joinToString(" "){it.text}.take(3000))}
 val matrix=Array(books.size){FloatArray(books.size)}
 for(i in books.indices)for(j in 0 until i){
 val strength=if(opposed.isNotEmpty()&&pairKey(books[i],books[j]) in opposed)-1f else ties(books[i],books[j],keys[i],keys[j])
 matrix[i][j]=strength;matrix[j][i]=strength
 }
 matrix
 }
 val bounds=remember(ids){mutableMapOf<Int,Rect>()}
 val logs=remember(books){lib.logs.groupingBy{it.id()}.eachCount()}
 val pos=remember(ids){List(books.size){i->
 val radius=.36f*sqrt((i+1f)/books.size)
 mutableStateOf(Offset(.5f+radius*cos(i*2.4f),.5f+radius*sin(i*2.4f)))
 }}
 var grabbed by remember{mutableIntStateOf(-1)}
 var impulse by remember{mutableIntStateOf(0)}
 var comparing by remember(ids){mutableStateOf(false)}
 val velocity=remember(ids){Array(books.size){Offset.Zero}}
 Row(verticalAlignment=Alignment.CenterVertically){
 Box(Modifier.weight(1f)){Hint(if(comparing)"Tap a second book" else "Drag or flick a cover. Tap to focus.")}
 TextButton({pos.forEachIndexed{i,cell->
 val angle=2f*PI.toFloat()*i/books.size
 val v=Offset(cos(angle),sin(angle))
 cell.value=Offset(.5f,.5f)+v*.19f
 velocity[i]=v*.034f
 };impulse++}){Text("Scatter")}
 }

 BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xff1d1d1d))){
 val w=constraints.maxWidth.toFloat().coerceAtLeast(1f)
 val h=constraints.maxHeight.toFloat().coerceAtLeast(1f)
 val unit=(min(maxWidth.value,maxHeight.value)/sqrt(books.size.toFloat())*.59f).coerceIn(18f,55f)
 val density=LocalDensity.current.density
 val speed=velocity
 val massByIndex=remember(books,logs){FloatArray(books.size){1f+min(5,logs[books[it].id()]?:0)}}
 LaunchedEffect(impulse,edges,grabbed,w,h,focus,inspecting){
 if(inspecting)return@LaunchedEffect
 val dxMin=unit*density*1.12f/w
 val dyMin=unit*density*1.65f/h
 val locations=Array(books.size){pos[it].value}
 var previous=withFrameNanos{it}
 var quiet=0
 var ticks=0
 while(grabbed>=0 || ticks<240&&quiet<12){
 val now=withFrameNanos{it}
 val dt=((now-previous)/16666667f).coerceIn(.35f,1.8f)
 previous=now
 ticks++
 if(grabbed in books.indices)locations[grabbed]=pos[grabbed].value
 val damping=.83f.pow(dt)
 var peak=0f
 for(i in books.indices){
 if(i==grabbed)continue
 val p=locations[i]
 val mass=massByIndex[i]
 var force=(Offset(.5f,.5f)-p)*(if(i==focus).012f else .0014f*mass)
 for(j in books.indices){
 if(i==j)continue
 val delta=locations[j]-p
 val distance=delta.getDistance().coerceAtLeast(.0001f)
 val affinity=edges[i][j]
 val penetrationX=dxMin-abs(delta.x)
 val penetrationY=dyMin-abs(delta.y)
 if(penetrationX>0f&&penetrationY>0f){
 val fallback=if(i<j)-1f else 1f
 force+=if(penetrationX<penetrationY)Offset((if(delta.x==0f)fallback else -sign(delta.x))*penetrationX*.16f,0f)
 else Offset(0f,(if(delta.y==0f)fallback else -sign(delta.y))*penetrationY*.16f)
 }
 force+=delta*gravityScale(distance,affinity)
 }
 val next=(speed[i]+force*dt)*damping
 speed[i]=next/max(1f,next.getDistance()/.035f)
 val point=bounded(p+speed[i]*dt)
 peak=max(peak,(point-p).getDistance())
 locations[i]=point
 }
 // Separate settled covers after the forces have moved them.
 for(i in books.indices)for(j in 0 until i){
 val a=locations[i];val b=locations[j]
 val nx=dxMin-abs(a.x-b.x);val ny=dyMin-abs(a.y-b.y)
 if(nx<=0f||ny<=0f)continue
 val delta=if(nx<ny)Offset(if(a.x>=b.x)nx else -nx,0f) else Offset(0f,if(a.y>=b.y)ny else -ny)
 if(i!=grabbed)locations[i]=bounded(a+delta*(if(j==grabbed)1f else .5f))
 if(j!=grabbed)locations[j]=bounded(b-delta*(if(i==grabbed)1f else .5f))
 }
 for(i in books.indices)if(i!=grabbed)pos[i].value=locations[i]
 quiet=if(peak<.00035f)quiet+1 else 0
 }
 }
 Canvas(Modifier.fillMaxSize()){
 for(i in books.indices)for(j in 0 until i){
 val v=edges[i][j]
 if(v!=0f){
 val a=pos[i].value;val b=pos[j].value
 drawLine(if(v<0f)Color(0xaaff7363)else Color.White.copy(alpha=if(i==focus||j==focus).64f else .14f),Offset(a.x*w,a.y*h),Offset(b.x*w,b.y*h),1.dp.toPx())
 }
 }
 }
 books.forEachIndexed{i,b->
 val cell=pos[i]
 val bw=with(LocalDensity.current){unit.dp.toPx()}
 Box(Modifier.alpha(if(inspecting&&i==focus)0f else 1f).offset{IntOffset((cell.value.x*w-bw/2).roundToInt(),(cell.value.y*h-bw*.75f).roundToInt())}
 .zIndex(if(i==grabbed)3f else if(i==focus||i==selected)1f else 0f).onGloballyPositioned{bounds[i]=it.boundsInRoot()}.size(unit.dp,(unit*1.5f).dp).border(if(i==focus||i==selected)1.dp else 0.dp,if(i==focus||i==selected)Color.White else Color.Transparent)
 .pointerInput(w,h,ids){detectDragGestures(onDragStart={grabbed=i;speed[i]=Offset.Zero},onDragEnd={grabbed=-1;impulse++},onDragCancel={grabbed=-1}){event,d->
 event.consume()
 val step=Offset(d.x/w,d.y/h)
 speed[i]=speed[i]*.45f+step*.55f
 cell.value=bounded(cell.value+step)
 }}){
 GravityCover(b){if(comparing&&focus!=i){selected=i;comparing=false}else{focus=i;selected=-1;comparing=false;impulse++}}
 }
 }
 }
 val a=books[focus]
 Text(a.str("title")+if(selected>=0)" · "+books[selected].str("title") else "",maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
 val connected=edges[focus].count{it>0}
 Hint(if(selected<0)"${a.str("author")} · $connected connections" else when{
 edges[focus][selected]<0->"Opposing ideas"
 a.str("author").isNotEmpty()&&a.str("author")==books[selected].str("author")->"Same author"
 edges[focus][selected]>0->"Shared words in titles, tags or passages"
 else->"No shared words yet"
 })
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
 Action("Open"){bounds[focus]?.let{open(a,it,false)}}
 if(selected<0&&books.size>1)Action(if(comparing)"Cancel" else "Compare"){comparing=!comparing}
 if(selected>=0){
 val opposed=edges[focus][selected]<0
 Action(if(opposed)"Clear opposition" else "Opposing ideas"){
 val key=pairKey(a,books[selected])
 val set=lib.data.optJSONArray("opposed")?.strings().orEmpty().toMutableSet()
 if(!set.add(key))set.remove(key)
 lib.save(lib.data.with("opposed" to JSONArray(set)))
 }
 Action("Focus second"){focus=selected;selected=-1;comparing=false}
 }
 }
}
private fun pairKey(a:JSONObject,b:JSONObject)=listOf(a.id(),b.id()).sorted().joinToString("|")
private fun bounded(p:Offset)=Offset(p.x.coerceIn(.085f,.915f),p.y.coerceIn(.11f,.89f))


private val gravityLoader=Dispatchers.IO.limitedParallelism(2)
@Composable private fun GravityCover(book:JSONObject,click:()->Unit){
 val art=artLocal.current
 val face by produceState<android.graphics.Bitmap?>(null,book){
 value=withContext(gravityLoader){art.thumbnail(book)}
 }
 Box(Modifier.fillMaxSize().clip(RoundedCornerShape(2.dp)).background(panelColor).clickable(onClick=click)){
 val image=face
 if(image!=null)Image(image.asImageBitmap(),book.str("title"),Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
 }
}

internal fun gravityScale(separation:Float,affinity:Float):Float{
 val distance=separation.coerceAtLeast(.0001f)
 val coupling=if(affinity<0f)-max(0f,.8f-distance)*.022f else affinity*max(0f,distance-.135f)*.006f
 return (coupling-.000005f/(distance*distance+.001f))/distance
}
