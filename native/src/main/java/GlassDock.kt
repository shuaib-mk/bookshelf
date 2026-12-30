package app.q04ti.shelf.compose

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clipToBounds
import kotlin.math.*

internal class GlassDock {var opacity by mutableStateOf<State<Float>?>(null);var rect by mutableStateOf(Rect.Zero)}
internal val LocalDock=staticCompositionLocalOf{GlassDock()}

@Composable internal fun GlassSlot(mod:Modifier){
 val dock=LocalDock.current
 DisposableEffect(dock){onDispose{dock.rect=Rect.Zero}}
 Spacer(mod.onGloballyPositioned{
  dock.rect=Rect(it.positionInRoot(),it.size.toSize())
 })
}

// One GPU surface for the entire flight, preserving orientation and simulation.
@Composable internal fun GlassStage(lib:Library,dock:GlassDock,duration:Int){
 // Reusing the texture briefly avoids rebuilding shaders and a render
 // thread on rapid round trips. Park the view outside touch bounds.
 val visible by remember(dock){derivedStateOf{!dock.rect.isEmpty && (dock.opacity?.value?:1f)>0f}}
 var keep by remember{mutableStateOf(false)}
 LaunchedEffect(visible){
 if(!visible)kotlinx.coroutines.delay(8000)
 keep=visible
 }
 if(!visible&&!keep)return
 var large by remember{mutableStateOf(false)}
 var drag by remember{mutableFloatStateOf(0f)}
 val y by animateFloatAsState(drag,if(drag==0f)spring(.8f,240f) else snap(),label="Drop")
 val t by animateFloatAsState(if(large)1f else 0f,if(duration==0)snap() else spring(.82f,185f),label="Lift")
 // Observe the threshold once rather than rebuilding AndroidView on every return frame.
 val inFlight by remember{derivedStateOf{large||t>.001f}}
 BackHandler(large){large=false}
 BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()){
  val w=constraints.maxWidth.toFloat()
  val h=constraints.maxHeight.toFloat()
  val span=minOf(maxWidth*.57f,maxHeight*.38f,254.dp)
  val rendering by remember(dock,h){derivedStateOf{
   val bounds=dock.rect
   inFlight || (bounds.bottom>0f && bounds.top<h)
  }}
  if(inFlight)Box(Modifier.matchParentSize().pointerInput(Unit){detectTapGestures{large=false}}
   .draggable(rememberDraggableState{drag=max(0f,drag+it)},Orientation.Vertical,onDragStopped={speed->
    if(dropDecor(drag,speed,h))large=false
    drag=0f
   }))
  ReadingGlass(lib,lib.data.optLong("timerStart"),lib.data.optLong("limit"),Modifier.align(Alignment.Center).size(span,span*1.5f).graphicsLayer{
   val r=dock.rect
   val k=1f-t
   val zoom=if(!visible)1f else t+k*r.width/size.width
   scaleX=zoom;scaleY=zoom
   translationX=if(!visible)w*2f else k*(r.center.x-w/2)
   translationY=k*(r.center.y-h/2)+y
   alpha=if(!visible)0f else if(t<=0f&&(r.bottom<=0||r.top>=h))0f else dock.opacity?.value?:1f
  },enabled=visible&&rendering){large=!large}
 }
}
