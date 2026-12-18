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

@Composable internal fun BindingBench(b:JSONObject,change:(JSONObject)->Unit,apply:()->Unit){
 var part by remember{mutableStateOf("Cover")}
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
 Title("Binding",21,Modifier.weight(1f))
 TextButton(apply){Text("Reassemble",color=Color.White)}
 }
 Row(Modifier.horizontalScroll(rememberScrollState())){
 for(label in listOf("Cover","Spine","Pages","Back","Restore","Light"))
 TextButton({part=label}){Text(label,color=if(part==label)Color.White else Color.Gray)}
 }
 val key=when(part){"Cover"->"binding";"Spine"->"spineMaterial";"Back"->"color";else->"edgeTone"}
 val choices=when(part){
 "Cover"->listOf("Hardcover","Paperback","Leather")
 "Spine"->spineMaterials
 "Back"->listOf("#294235","#672e32","#314365","#885832","#232222")
 else->listOf("White","Ivory","Honey")
 }
 when(part){
 "Restore"->{
 var mode by remember{mutableStateOf("Clean")}
 Row{for(m in listOf("Clean","Corners","Polish"))TextButton({mode=m}){Text(m,color=if(m==mode)Color.White else Color.Gray)}}
 var distance by remember(mode){mutableFloatStateOf(0f)}
 val current by rememberUpdatedState(b)
 Box(Modifier.fillMaxWidth().height(55.dp).background(Color(0xff292929),RoundedCornerShape(12.dp)).pointerInput(mode){
 detectDragGestures(onDragEnd={
 val book=current
 val level=(distance*100).roundToInt()
 change(when(mode){
 "Clean"->book.with("aging" to true,"restored" to (book.optDouble("restored",0.0)+wearOf(book.with("aging" to true))*distance))
 else->book.with(mode.lowercase() to min(100,book.optInt(mode.lowercase())+level))
 })
 distance=0f
 }){p,delta->p.consume();distance=min(1f,distance+delta.getDistance()/size.width/2)}
 },contentAlignment=Alignment.Center){
 Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(distance).fillMaxHeight().background(Color(0x4440bba1)))
 Text("Rub here to "+mode.lowercase()+" · "+(distance*100).toInt()+"%")
 }
 }
 "Light"->Row(verticalAlignment=Alignment.CenterVertically){
 Text("Remember reading light",Modifier.weight(1f))
 Switch(b.optBoolean("rememberLight",true),{change(b.with("rememberLight" to it))})
 }
 else->{
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
 for(option in choices)FilterChip(b.str(key).ifBlank{choices.first()}==option,{change(b.with(key to option))},{
 if(part=="Back")Box(Modifier.size(32.dp,20.dp).background(Color(android.graphics.Color.parseColor(option)))) else Text(option)
 })
 }
 if(part=="Back")Hint("Cloth colour beneath the jacket. Change artwork in Photos.")
 }
 }
}
