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

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.text.style.TextOverflow

@Composable internal fun MarginPages(related:List<Passage>){
 if(related.isNotEmpty()){
 Title("In the margins",21)
 related.forEach{p->
 var wide by remember(p){mutableStateOf(p==related.first())}
 val unfold by animateFloatAsState(if(wide)1f else 0f,tween(310),label="Unfold passage")
 Column(Modifier.fillMaxWidth().graphicsLayer{transformOrigin=TransformOrigin(1f,.5f);rotationY=(1-unfold)*-9;cameraDistance=density*14}.pointerInput(p){detectHorizontalDragGestures{e,dx->e.consume();wide=dx<0}}.animateContentSize().background(panelColor,RoundedCornerShape(12.dp)).clickable{wide=!wide}.padding(14.dp)){
 Hint(p.title)
 if(wide && p.surrounding.isNotBlank())Text(p.surrounding,color=muted,fontFamily=serif,fontSize=15.sp)
 Text(p.text,fontFamily=serif,fontSize=17.sp,maxLines=if(wide)Int.MAX_VALUE else 4,overflow=TextOverflow.Ellipsis)
 }
 }
 }
}

@Composable internal fun PageFan(layout:Pages,current:Int,book:JSONObject,jump:(Int)->Unit){
 var cursor by remember{mutableFloatStateOf(current.toFloat())}
 val target=cursor.roundToInt().coerceIn(layout.lines.indices)
 val haptic=LocalHapticFeedback.current
 val visited=remember(book,layout){
 book.optJSONArray("visitedOffsets")?.strings().orEmpty().mapNotNull{it.toIntOrNull()}.map{pos->layout.lines.binarySearchBy(pos){layout.block.getLineStart(it)}.let{if(it<0)-it-2 else it}}.toSet()
 }
 LaunchedEffect(target){if(target in visited)haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)}
 Hint("Drag the pages to fan through the book")
 Canvas(Modifier.fillMaxWidth().height(255.dp).pointerInput(layout){
 detectHorizontalDragGestures{e,dx->
 e.consume()
 cursor=(cursor-dx/size.width*(if(cursor.roundToInt() in visited)6 else 12)).coerceIn(0f,layout.lines.lastIndex.toFloat())
 }
 }){
 val c=drawContext.canvas.nativeCanvas
 val factor=min(size.height*.85f/layout.h,size.width*.5f/layout.w)
 val tint=android.graphics.Paint()
 for(n in ((target-4)..(target+4)).filter{it in layout.lines.indices}.sortedByDescending{abs(it-cursor)}){
 val x=n-cursor
 val block=layout.block
 val y=block.getLineTop(layout.lines[n])
 val end=block.getLineTop(layout.lines.getOrElse(n+1){block.lineCount})
 c.save()
 c.translate(size.width*(.5f+x*.115f),size.height*.53f)
 c.rotate(x*7)
 val scale=factor*(1f-.08f*abs(x))
 c.scale(scale,scale);c.translate(-layout.w*.5f,-layout.h*.5f)
 c.clipRect(0,0,layout.w,layout.h)
 c.drawColor(layout.paper)
 c.save()
 c.translate(layout.pad.toFloat(),layout.ink(n).top.toFloat())
 c.clipRect(0,y,layout.w,end);block.draw(c);c.restore()
 layout.ink(n).draw(c,layout.marks?.objects().orEmpty(),layout.night)
 tint.color=android.graphics.Color.BLACK;tint.alpha=(abs(x)*41).toInt()
 c.drawRect(0f,0f,layout.w.toFloat(),layout.h.toFloat(),tint)
 c.restore()
 }
 }
 if(layout.lines.size>1)Slider(cursor,{cursor=it},valueRange=0f..layout.lines.lastIndex.toFloat())
 Action("Open page "+(target+1)+" / "+layout.lines.size){jump(target)}
}

internal fun returnDue(last:String,today:LocalDate)=runCatching{!LocalDate.parse(last).plusDays(7).isAfter(today)}.getOrDefault(false)
@Composable internal fun ReturnSlip(book:JSONObject,excerpt:String,save:(String)->Unit){
 var flip by remember{mutableStateOf(false)}
 var note by remember{mutableStateOf(book.str("slipNote"))}
 val rotation by animateFloatAsState(if(flip)180f else 0f,tween(360),label="Turn slip")
 Column(Modifier.fillMaxWidth().pointerInput(Unit){
 var dx=0f
 detectHorizontalDragGestures(onDragStart={dx=0f},onDragEnd={if(abs(dx)>size.width*.16f)flip=!flip}){event,x->event.consume();dx+=x}
 }.graphicsLayer{rotationY=if(rotation>90)rotation-180 else rotation;cameraDistance=16*density}
 .background(Color(0xffe7dfcd),RoundedCornerShape(6.dp)).padding(18.dp)){
 Text("Last opened  "+book.str("lastOpened"),color=Color.DarkGray)
 if(rotation<=90f)Text(excerpt.take(360),fontFamily=serif,color=Color.Black,fontSize=18.sp)
 else BasicSlip(note){note=it}
 }
 Row(Modifier.horizontalScroll(rememberScrollState())){
 Action(if(flip)"Front" else "Write on back"){flip=!flip}
 Action("Tuck away"){save(note)}
 }
}
@Composable private fun BasicSlip(note:String,edit:(String)->Unit){
 androidx.compose.foundation.text.BasicTextField(value=note,onValueChange=edit,modifier=Modifier.fillMaxWidth().heightIn(min=110.dp),textStyle=androidx.compose.ui.text.TextStyle(color=Color.Black,fontFamily=serif,fontSize=18.sp))
}

