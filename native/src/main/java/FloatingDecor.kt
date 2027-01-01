package app.q04ti.shelf.compose

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlin.math.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// Relative inertia by construction. Scale the response time with sqrt(mass).
internal val Ornament.inertia:Float get()=when(key){
 "bust","bookend1","bookend3"->1.58f
 "clock","elephant","bookend0","microscope"->1.32f
 "globe","lamp","bonsai","pothos","bookend2"->1.12f
 "fern","echeveria","candle"->.74f
 else->1f
}
internal fun dropDecor(distance:Float,speed:Float,height:Float):Boolean{
 val threshold=(height*.14f).coerceIn(58f,116f)
 return distance>8f && speed> -420f && distance+speed.coerceIn(-400f,1600f)*.095f>=threshold
}

internal class DecorAnchor { var rect by mutableStateOf(Rect.Zero) }
internal class DecorLift(val owner:Any,val anchor:DecorAnchor,val item:Ornament,val picture:android.graphics.Bitmap,val hinge:Float=0f,val leftSide:Boolean=false,val slotKey:String?=null,val roomLeft:Float=0f,val roomRight:Float=0f,val drop:Float=0f)
internal val liftLocal=staticCompositionLocalOf<MutableState<DecorLift?>>{mutableStateOf(null)}

@Composable internal fun FloatingDecor(lib:Library,flight:DecorLift,ms:Int,finish:()->Unit){
 val item=flight.item
 val plant=if(item.plantDecor)plantNow(lib.data,flight.slotKey.orEmpty()) else Plant()
 val travel=remember(flight){Animatable(0f)}
 var closing by remember(flight){mutableStateOf(false)}
 var timer by remember(flight){mutableStateOf(false)}
 var root by remember{mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)}
 var displacement by remember(flight){mutableStateOf(Offset.Zero)}
 var rebound by remember(flight){mutableStateOf<Job?>(null)}
 val scope=rememberCoroutineScope()
 fun release(speed:Offset,drop:Boolean){
 rebound?.cancel()
 if(drop)closing=true
 if(ms==0){displacement=Offset.Zero;return}
 val start=displacement
 rebound=scope.launch{
 val stiffness=(if(drop)195f else 275f)/item.inertia
 val rate=(310f/ms).coerceIn(.65f,2.5f)
 val spring=Animatable(start,Offset.VectorConverter,Offset(.6f,.6f))
 spring.animateTo(Offset.Zero,spring(if(drop).97f else .78f,stiffness*rate*rate),initialVelocity=speed){
 displacement=value
 }
 }
 }
 BackHandler(!timer){closing=true}
 LaunchedEffect(closing){
 val end=if(closing)0f else 1f
 travel.animateTo(end,tween((ms*1.56f*sqrt(item.inertia)*abs(end-travel.value)).roundToInt(),easing=FastOutSlowInEasing))
 if(closing){rebound?.cancel();finish()}
 }
 BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned{root=it.positionInRoot()},contentAlignment=Alignment.Center){
 Box(Modifier.matchParentSize().clickable(interactionSource=null,indication=null,onClickLabel="Return to shelf"){closing=true})
 val edge=min(330f,min(maxWidth.value*.78f,maxHeight.value*(if(item.key=="pothos").31f else .62f))).toInt()
 // Keep the camera locked while trimming. Reserve at least the initial vine length.
 val fit=remember(flight){
 if(item.key=="pothos")min(1f,.42f/(.31f*(.22f+plant.length.coerceAtLeast(10f)*.153f))) else 1f
 }
 val hostWidth=constraints.maxWidth
 val hostHeight=constraints.maxHeight
 val light by animateFloatAsState(if(lib.data.optBoolean("deskLamp"))1f else 0f,tween(ms),label="Lamp glow")
 // Read input before the moving graphics layer so translation never feeds back into pointer deltas.
 Box(Modifier.size(item.width(edge).dp,item.height(edge).dp).pointerInput(flight,ms){
 awaitEachGesture{
 val down=awaitFirstDown(false,PointerEventPass.Initial)
 if(closing||timer||travel.value<.95f)return@awaitEachGesture
 val tracker=VelocityTracker()
 tracker.addPosition(down.uptimeMillis,down.position)
 var dragging=false
 var start=Offset.Zero
 try{
 while(true){
 val event=awaitPointerEvent(PointerEventPass.Initial)
 val change=event.changes.firstOrNull{it.id==down.id}?:break
 if(event.changes.size!=1)break
 val delta=change.position-down.position
 tracker.addPosition(change.uptimeMillis,change.position)
 if(!dragging){
 if(!change.pressed)break
 if(delta.getDistance()<=viewConfiguration.touchSlop)continue
 if(delta.y<=abs(delta.x)*.78f)break
 rebound?.cancel()
 start=displacement-delta*(viewConfiguration.touchSlop/delta.getDistance())
 dragging=true
 }
 change.consume()
 val shift=start+delta
 displacement=Offset(shift.x,if(shift.y<0)shift.y*.35f else shift.y)
 if(!change.pressed){
 val v=tracker.calculateVelocity()
 val speed=Offset(v.x,v.y).let{it*min(1f,2200f*density/max(1f,it.getDistance()))}
 val drop=dropDecor(displacement.y/density,speed.y/density,hostHeight/density)
 dragging=false
 release(if(drop)speed else speed*.36f,drop)
 break
 }
 }
 }finally{if(dragging)release(Offset.Zero,false)}
 }
 }.graphicsLayer{
 val from=flight.anchor.rect
 val t=travel.value
 val arc=sin(t*PI).toFloat()
 val shift=displacement*openingStep(t,0f,.72f)
 val pull=(shift.y/(hostHeight*.45f)).coerceIn(0f,1f)
 translationX=shift.x+(from.center.x-root.x-hostWidth*.5f)*(1f-t)
 translationY=shift.y-(if(item.key=="pothos")hostHeight*.17f*t else 0f)+(from.center.y-root.y-hostHeight*.5f)*(1f-t)-arc*22.dp.toPx()/sqrt(item.inertia)
 val liftScale=t*(1f-.23f*pull)
 scaleX=from.width/size.width*(1-liftScale)+liftScale*fit
 scaleY=from.height/size.height*(1-liftScale)+liftScale*fit
 rotationZ=(shift.x/hostWidth*12f/item.inertia).coerceIn(-6f,6f)*t
 rotationY=arc*if(from.center.x<hostWidth/2)9f else -9f
 cameraDistance=16*density
 }.semantics{contentDescription=item.label}.clickable(interactionSource=null,indication=null,onClickLabel=when(item.key){
 "lamp"->"Toggle lamp";"clock"->"Reading timer";else->"Return to shelf"
 }){
 when(item.key){
 "lamp"->lib.save(lib.data.with("deskLamp" to !lib.data.optBoolean("deskLamp")))
 "clock"->timer=true
 else->closing=true
 }
 }){
 if(item.key=="lamp")Canvas(Modifier.matchParentSize()){
 val point=center.copy(y=size.height*.32f)
 val radius=size.height*.83f
 drawCircle(Brush.radialGradient(listOf(Color(0x99ffcf79),Color.Transparent),point,radius),radius,point,alpha=light)
 }
 val pot=remember(flight){PotPose()}
 CompositionLocalProvider(potPose provides pot){
 ObjectView(item,flight.picture,Modifier.fillMaxSize().then(if(flight.leftSide)Modifier.graphicsLayer{scaleX=-1f} else Modifier),true,if(item.plantDecor)plant else null,{flight.hinge}){travel.value}
 if(item.key=="pothos")Pothos(Modifier.fillMaxSize(),plant,flight.roomLeft,flight.roomRight,flight.drop,flight.slotKey.orEmpty().hashCode(),lift={travel.value}){VineLoad(anchor=(pot.turn.x*.23f+displacement.x/hostWidth)*travel.value+.26f*kotlin.math.sin(travel.value*3.141593f))}
 }
 }
 if(item.plantDecor&&!closing)PlantControls(lib,flight.slotKey.orEmpty(),Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp).widthIn(max=360.dp).fillMaxWidth().graphicsLayer{alpha=travel.value},pothos=item.key=="pothos")
 }
 if(timer)ShelfDialog(onDismissRequest={timer=false},title={Title("Reading timer",22)},text={
 Column(horizontalAlignment=Alignment.CenterHorizontally){SandClock(lib){timer=false;closing=true}}
 },confirmButton={DialogAction({timer=false}){Text("Done")}})
}
