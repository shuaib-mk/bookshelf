package app.q04ti.shelf.compose
import androidx.activity.compose.*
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

import android.graphics.Paint
import android.graphics.Path as InkPath
import android.text.StaticLayout
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.positionChange

fun wearOf(book:JSONObject):Float{
 if(!book.optBoolean("aging"))return 0f
 val fraction=max(book.optDouble("progressText",0.0),book.optInt("page").toDouble()/max(1,book.optInt("total"))).coerceIn(0.0,1.0)
 val rounds=book.optJSONArray("reads")?.length()?:0
 val turns=book.optInt("turns").coerceAtLeast(0)
 val use=max(fraction,book.optDouble("furthest",0.0))
 val growth=.025+.41*use+.24*rounds+.00135*turns
 return (growth*book.optDouble("wearRate",1.0).coerceIn(.4,1.8)-book.optDouble("restored",0.0)).toFloat().coerceIn(0f,1f)
}
fun bookPaper(night:Boolean,wear:Float):Int=if(night)0xff181818.toInt() else android.graphics.Color.rgb(246,246-(15*wear).toInt(),245-(40*wear).toInt())

// Anchor strokes to text positions so changes of size and margins move them with the passage.
class InkMap(val block:StaticLayout,val pad:Int,val top:Int,val density:Float,val start:Int,val end:Int){
 fun encode(p:Offset):JSONArray{
 val line=block.getLineForVertical((p.y-top).toInt())
 val pos=block.getOffsetForHorizontal(line,p.x-pad)
 return JSONArray().put(pos).put(((p.x-pad-block.getPrimaryHorizontal(pos))/density).toDouble()).put(((p.y-top-block.getLineBaseline(block.getLineForOffset(pos)))/density).toDouble())
 }
 fun decode(a:JSONArray):Offset{
 val pos=a.optInt(0).coerceIn(0,block.text.length)
 return Offset(pad+block.getPrimaryHorizontal(pos)+density*a.optDouble(1,0.0).toFloat(),top+block.getLineBaseline(block.getLineForOffset(pos))+density*a.optDouble(2,0.0).toFloat())
 }
 fun visible(item:JSONObject)=item.optInt("at") in start until end
 fun draw(c:android.graphics.Canvas,items:List<JSONObject>,night:Boolean){
 val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
 for(item in items){
 val type=item.str("kind")
 val pts=item.optJSONArray("points")?:continue
 if(pts.length()==0||!visible(item))continue
 val first=decode(pts.getJSONArray(0))
 when(type){
 "Sticky"->{
 val x=first.x.coerceIn(0f,max(0f,c.width-92*density))
 val y=first.y.coerceIn(0f,max(0f,c.height-55*density))
 pen.style=Paint.Style.FILL;pen.color=0x35000000
 c.drawRoundRect(x+2*density,y+3*density,x+92*density,y+53*density,3f,3f,pen)
 pen.color=0xffffeb9c.toInt()
 c.drawRect(x,y,x+90*density,y+50*density,pen)
 pen.color=0xffd1ae51.toInt()
 c.drawPath(InkPath().apply{moveTo(x+78*density,y+50*density);lineTo(x+78*density,y+38*density);lineTo(x+90*density,y+38*density);close()},pen)
 pen.color=0xff352c1b.toInt();pen.textSize=11*density
 item.str("text").replace("\n"," ").chunked(12).take(3).forEachIndexed{n,s->c.drawText(s,x+4*density,y+(14+n*13)*density,pen)}
 }
 else->{
 pen.style=Paint.Style.STROKE
 pen.color=when(type){"Highlight"->if(night)0x66ffce43 else 0x60ffbc00;"Thread"->0xffb94c42.toInt();else->if(night)0xffb1cff5.toInt() else 0xff25466c.toInt()}
 pen.strokeWidth=density*when(type){"Highlight"->17f;"Thread"->2f;else->1.9f}
 val path=InkPath().apply{moveTo(first.x,first.y)}
 if(type=="Pen"||type=="Pencil"){
 var pressure=pts.getJSONArray(0).optDouble(3,1.0).toFloat().coerceIn(.08f,1.5f)
 var a=first
 for(j in 1 until pts.length()){
 val pt=pts.getJSONArray(j)
 val z=if(pt.length()>=6)first+Offset(pt.optDouble(4).toFloat(),pt.optDouble(5).toFloat())*density else decode(pt)
 pressure+=.45f*(pt.optDouble(3,1.0).toFloat().coerceIn(.08f,1.5f)-pressure)
 if(pt.length()>=6||(z-a).getDistance()<density*42){
 val width=density*(.46f+1.43f*pressure)
 if(type=="Pencil"){
 pen.color=if(night)0xffebe8dd.toInt() else 0xff302f2b.toInt()
 pen.strokeWidth=width*.78f
 pen.alpha=(65+42*pressure).toInt()
 c.drawLine(a.x,a.y,z.x,z.y,pen)
 pen.strokeWidth=density*.36f
 for(k in 0..2){
 val grain=trait(j,k)
 pen.alpha=(53+grain*30+pressure*24).toInt()
 val off=width*grain*.54f
 c.drawLine(a.x+off,a.y+off,z.x+off,z.y+off,pen)
 }
 }else{
 pen.strokeWidth=width+density*.83f;pen.alpha=32
 c.drawLine(a.x,a.y,z.x,z.y,pen)
 pen.strokeWidth=width;pen.alpha=250
 c.drawLine(a.x,a.y,z.x,z.y,pen)
 }
 }
 a=z
 }
 continue
 }
 if(type=="Thread"){
 val last=decode(pts.getJSONArray(pts.length()-1))
 path.quadTo((first.x+last.x)/2,(first.y+last.y)/2+32*density,last.x,last.y)
 pen.style=Paint.Style.FILL
 for(point in listOf(first,last))c.drawCircle(point.x,point.y,4*density,pen)
 pen.style=Paint.Style.STROKE
 }else for(j in 1 until pts.length()){val p=decode(pts.getJSONArray(j));path.lineTo(p.x,p.y)}
 if(type=="Highlight"&&!night)pen.xfermode=android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DARKEN)
 c.drawPath(path,pen)
 pen.xfermode=null
 }
 }
 }
 }
}
@Composable fun BoxScope.Stationery(updateBook:(JSONObject)->Unit,book:JSONObject,map:InkMap,night:Boolean,exit:()->Unit){
 var tool by remember{mutableStateOf("Highlight")}
 val marks=book.optJSONArray("marks")?.objects().orEmpty()
 var draft by remember{mutableStateOf<JSONArray?>(null)}
 var revision by remember{mutableIntStateOf(0)}
 var peel by remember{mutableFloatStateOf(0f)}
 var note by remember{mutableStateOf("")}
 var sticky by remember{mutableStateOf<JSONObject?>(null)}
 var undo by remember{mutableStateOf<List<List<JSONObject>>>(emptyList())}
 fun save(value:List<JSONObject>){
 undo=(undo+listOf(marks)).takeLast(15)
 updateBook(book.with("marks" to JSONArray(value),"demo" to false))
 }
 fun mark(pts:JSONArray)=JSONObject().with("kind" to tool,"at" to pts.getJSONArray(0).getInt(0).coerceIn(map.start,map.end-1),"points" to pts)
 Canvas(Modifier.fillMaxSize().pointerInput(map,book){
 awaitEachGesture{
 val down=awaitFirstDown()
 down.consume()
 var last=down.position
 if(down.type==androidx.compose.ui.input.pointer.PointerType.Stylus&&tool=="Highlight")tool="Pen"
 val points=JSONArray().put(map.encode(last).put(down.pressure.toDouble()))
 draft=points
 val pick=if(tool=="Sticky")marks.lastOrNull{m->
 if(m.str("kind")!="Sticky"||!map.visible(m))false else{
 val anchor=map.decode(m.getJSONArray("points").getJSONArray(0))
 val x=anchor.x.coerceIn(0f,max(0f,size.width-92*density))
 val y=anchor.y.coerceIn(0f,max(0f,size.height-55*density))
 down.position.x in x..x+92*density&&down.position.y in y..y+52*density
 }
 }else null
 var erasing=marks
 do{
 val event=awaitPointerEvent()
 val p=event.changes.firstOrNull{it.id==down.id}?:break
 p.consume()
 if(pick!=null)peel=(p.position-down.position).getDistance()
 if(tool=="Erase"){
 erasing=erasing.filterNot{item->
 if(!map.visible(item))false else{
 val ps=item.getJSONArray("points")
 val a=map.decode(ps.getJSONArray(0))
 val z=map.decode(ps.getJSONArray(ps.length()-1))
 val t=when(item.str("kind")){
 "Sticky"->p.position.x in a.x..a.x+92*density&&p.position.y in a.y..a.y+52*density
 "Thread"->(0..40).any{n->val u=n/40f;(p.position-(a*(1-u)+z*u+Offset(0f,64*density*u*(1-u)))).getDistance()<15*density}
 else->(0 until ps.length()).any{
 val point=ps.getJSONArray(it)
 val z=if(point.length()>=6)a+Offset(point.optDouble(4).toFloat(),point.optDouble(5).toFloat())*density else map.decode(point)
 (p.position-z).getDistance()<18*density
 }
 }
 t
 }
 }
 }else if((p.position-last).getDistance()>density*1.4f){
 val sample=map.encode(p.position).put(p.pressure.toDouble())
 if(tool=="Pen"||tool=="Pencil"){
 val dx=(p.position-down.position)/density
 sample.put(dx.x.toDouble()).put(dx.y.toDouble())
 }
 points.put(sample);revision++;last=p.position
 }
 }while(p.pressed)
 draft=null
 when(tool){
 "Sticky"->{
 if(pick==null)sticky=mark(points)
 else if(peel>10*density)save(marks.map{if(it===pick)pick.with("at" to map.encode(last).getInt(0).coerceIn(map.start,map.end-1),"points" to JSONArray().put(map.encode(last))) else it})
 peel=0f
 }
 "Erase"->if(erasing.size!=marks.size)save(erasing)
 else->if(points.length()>1)save(marks+mark(points))
 }
 }
 }){
 revision
 if(peel>0f)draft?.let{points->
 val pt=map.decode(points.getJSONArray(points.length()-1))
 rotatePaper(pt,peel)
 }
 draft?.let{if(tool!="Erase"&&tool!="Sticky")map.draw(drawContext.canvas.nativeCanvas,listOf(mark(it)),night)}
 }
 val enter=remember{Animatable(0f)}
 var atTop by remember{mutableStateOf(false)}
 LaunchedEffect(Unit){enter.animateTo(1f,tween(330))}
 Column(Modifier.align(if(atTop)Alignment.TopCenter else Alignment.BottomCenter).safeDrawingPadding().fillMaxWidth().graphicsLayer{translationY=(1-enter.value)*size.height;alpha=enter.value}.background(bg,RoundedCornerShape(16.dp)).padding(8.dp)){
 Row(Modifier.horizontalScroll(rememberScrollState())){
 for(name in listOf("Highlight","Pen","Pencil","Sticky","Thread","Erase"))TextButton({tool=name}){Text(name,color=if(tool==name)Color.White else Color.Gray)}
 }
 Row(verticalAlignment=Alignment.CenterVertically){
 TextButton({updateBook(book.with("marks" to JSONArray(undo.last())));undo=undo.dropLast(1)},enabled=undo.isNotEmpty()){Text("Undo")}
 TextButton({atTop=!atTop}){Text(if(atTop)"Move down" else "Move up")}
 Spacer(Modifier.weight(1f))
 TextButton(exit){Text("Done")}
 }
 }
 sticky?.let{m->ShelfDialog(onDismissRequest={sticky=null},title={Title("Sticky note",21)},text={Field("Short note",note){note=it.take(36)}},confirmButton={DialogAction({save(marks+m.with("text" to note));sticky=null;note=""},enabled=note.isNotBlank()){Text("Place")}},dismissButton={DialogAction({sticky=null}){Text("Cancel")}})}
}


private fun androidx.compose.ui.graphics.drawscope.DrawScope.rotatePaper(pt:Offset,distance:Float){
 val w=90*density;val h=50*density
 val curl=min(24*density,distance*.25f)
 drawRect(Color(0x36000000),pt+Offset(3*density,5*density),androidx.compose.ui.geometry.Size(w,h))
 drawRect(Color(0xffffeb9c),pt,androidx.compose.ui.geometry.Size(w,h))
 drawPath(Path().apply{moveTo(pt.x,pt.y);lineTo(pt.x+curl,pt.y);lineTo(pt.x,pt.y+curl);close()},Color(0xffd3a754))
}
