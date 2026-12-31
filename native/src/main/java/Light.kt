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

import android.hardware.*
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import android.content.Context
import androidx.lifecycle.*
import androidx.activity.compose.LocalActivity

internal data class Lamp(val tilt:Float=0f,val brightness:Float=.5f,val elevation:Float=0f,val lux:Float=-1f,val ready:Boolean=false,val parallax:Float=0f)

@Composable internal fun rememberLamp(active:Boolean,reportLux:Boolean=false,preserve:Boolean=false):State<Lamp>{
 val ctx=LocalContext.current
 val state=remember{mutableStateOf(Lamp())}
 val lifecycle=(LocalActivity.current as androidx.activity.ComponentActivity).lifecycle
 DisposableEffect(active,lifecycle,reportLux,preserve){
 val sensors=ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
 val listener=object:SensorEventListener{
 override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
 override fun onSensorChanged(event:SensorEvent){
 val old=state.value
 val next=if(event.sensor.type==Sensor.TYPE_LIGHT){
 old.copy(brightness=(ln(1f+event.values[0])/7.4f).coerceIn(.05f,1f),lux=event.values[0])
 }else{
 old.orient(event.values[0],event.values[2])
 }
 // Keep lux readouts current without redrawing the shelf for sub-pixel changes.
 if(next.ready!=old.ready||(reportLux&&next.lux!=old.lux)||(old.lux<0f&&next.lux>=0f)||abs(next.brightness-old.brightness)>.009f||abs(next.tilt-old.tilt)>.012f||abs(next.elevation-old.elevation)>.014f)state.value=next
 }
 }
 val observer=LifecycleEventObserver{_,e->
 if(e==Lifecycle.Event.ON_RESUME && active){
 val tilt=sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)?:sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
 listOfNotNull(tilt,sensors.getDefaultSensor(Sensor.TYPE_LIGHT)).forEach{sensors.registerListener(listener,it,SensorManager.SENSOR_DELAY_UI)}
 }else if(e==Lifecycle.Event.ON_PAUSE)sensors.unregisterListener(listener)
 }
 lifecycle.addObserver(observer)
 if(!active&&!preserve)state.value=Lamp()
 onDispose{lifecycle.removeObserver(observer);sensors.unregisterListener(listener)}
 }
 return state
}
internal val lampLocal=staticCompositionLocalOf<State<Lamp>>{mutableStateOf(Lamp())}


@Composable internal fun LightStatus(){
 val lamp by rememberLamp(true,reportLux=true)
 val level=if(lamp.lux>=0f)"${lamp.lux.roundToInt()} lux" else "No lux reading"
 Hint(if(lamp.ready)"$level   ·   Tilt ${(lamp.tilt*100).roundToInt()}%   ·   Pitch ${(lamp.elevation*100).roundToInt()}%" else "Waiting for tilt sensor")
 Canvas(Modifier.fillMaxWidth().height(32.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xff3c3022))){
 val x=size.width*(.5f+.46f*lamp.tilt)
 drawRect(Brush.horizontalGradient(listOf(Color.Transparent,Color(0xffffdc92),Color.Transparent),x-size.width*.2f,x+size.width*.2f),alpha=.35f+lamp.brightness*.65f)
 }
}

internal fun Lamp.orient(x:Float,z:Float)=copy(
 tilt=tilt*.62f+(-x/6.5f).coerceIn(-1f,1f)*.38f,
 elevation=elevation*.62f+(z/9.81f).coerceIn(-1f,1f)*.38f,
 ready=true
)


// Observe even consumed presses without taking ownership of the gesture.
// Keep sensor sampling alive so tilting works normally after release.
internal class ShelfTouch : NestedScrollConnection {
 private var locked by mutableStateOf<Lamp?>(null)
 private var lastScroll=0L
 private var recovery:Job?=null
 fun light(live:State<Lamp>)=locked?:live.value
 override fun onPostScroll(consumed:Offset,available:Offset,source:NestedScrollSource):Offset{
  if(consumed.y!=0f)lastScroll=android.os.SystemClock.uptimeMillis()
  return Offset.Zero
 }
 fun observe(mod:Modifier,live:State<Lamp>)=mod.nestedScroll(this).pointerInput(this,live){
  coroutineScope{
   val scope=this
   try{
    awaitEachGesture{
     awaitFirstDown(false,PointerEventPass.Initial)
     recovery?.cancel()
     val start=light(live)
     locked=start
     do{
      val e=awaitPointerEvent(PointerEventPass.Initial)
     }while(e.changes.any{it.pressed})
     recovery=scope.launch{
      delay(200)
      while(android.os.SystemClock.uptimeMillis()-lastScroll<160L)delay(80)
      if((start.ready || start.parallax!=0f) && start!=live.value){
       animate(0f,1f,animationSpec=tween(360)){t,_ ->
        val now=live.value
        fun blend(a:Float,b:Float)=a+(b-a)*t
        locked=now.copy(parallax=blend(start.parallax,now.parallax),tilt=blend(start.tilt,now.tilt),
         brightness=blend(start.brightness,now.brightness),
         elevation=blend(start.elevation,now.elevation))
       }
      }
      locked=null
     }
    }
   }finally{recovery?.cancel();locked=null}
  }
 }
}
