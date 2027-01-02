package app.q04ti.shelf.compose

import android.media.AudioAttributes
import android.media.SoundPool
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.*
import androidx.activity.compose.LocalActivity
import org.json.JSONObject
import kotlin.math.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.*

internal data class BookWeight(val mass:Float,val soft:Boolean,val leather:Boolean){
 val time=(.9f+.16f*(sqrt(mass)-1f)).coerceIn(.83f,.96f)
 val resistance=1f/sqrt(mass).coerceIn(.83f,1.26f)
}
internal fun JSONObject.weightProfile():BookWeight{
 val soft=str("binding")=="Paperback"
 val leather=material()=="Leather"
 val pages=optInt("total").takeIf{it>0}?:optInt("estimatedPages").takeIf{it>0}?:max(1,str("paperText").length/1700).let{if(it==1)280 else it}
 val board=if(soft).17f else if(leather).6f else .45f
 val area=(shelfHeight()/150f).let{it*it}
 return BookWeight((board+pages.coerceIn(24,1800)*.00165f*area).coerceIn(.52f,1.92f),soft,leather)
}
internal class Handling(private val view:View){
 var held by mutableStateOf(false)
 var target by mutableFloatStateOf(0f)
 var releaseSpeed=0f
 val height get()=view.height.toFloat()
 val width get()=view.width.coerceAtLeast(1).toFloat()
 var dropped=false
 var close:()->Unit={}

 private var pool:SoundPool?=null
 private val sounds=mutableMapOf<Int,Int>()
 private var lastTick=0L
 private var sequence=0
 fun start(){
 if(pool!=null)return
 val p=SoundPool.Builder().setMaxStreams(4).setAudioAttributes(AudioAttributes.Builder()
 .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
 pool=p
 for(res in intArrayOf(R.raw.cover_open,R.raw.cover_close,R.raw.flutter,R.raw.paper,R.raw.slide,R.raw.board,R.raw.softcover,R.raw.hinge,R.raw.riffle))
 sounds[res]=p.load(view.context,res,1)
 }
 fun stop(){pool?.release();pool=null;sounds.clear()}
 fun play(res:Int,volume:Float,rate:Float){
 val id=sounds[res]?:return
 val gain=volume.coerceIn(0f,.68f)
 val variation=1f+((sequence++*7%11)-5)*.009f
 pool?.play(id,gain,gain,1,0,(rate*variation).coerceIn(.65f,1.9f))
 }
 fun tick(){
 val now=android.os.SystemClock.uptimeMillis()
 if(now-lastTick<66)return
 lastTick=now
 view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
 }
 fun slide(weight:BookWeight,speed:Float){
 play(R.raw.slide,.19f+.14f*speed, (.85f+.14f*speed)*weight.resistance)
 if(weight.leather)play(R.raw.hinge,.24f,weight.resistance)
 }
 fun land(weight:BookWeight){
 play(if(weight.soft)R.raw.softcover else R.raw.board,.17f*weight.time+.025f*abs(releaseSpeed),.88f*weight.resistance)
 view.performHapticFeedback(if(weight.mass>1.22f)HapticFeedbackConstants.VIRTUAL_KEY else HapticFeedbackConstants.CLOCK_TICK)
 }
}
internal val handlingLocal=staticCompositionLocalOf<Handling>{error("No handling context")}
@Composable internal fun rememberHandling(sound:Boolean):Handling{
 val view=LocalView.current
 val lifecycle=(LocalActivity.current as androidx.activity.ComponentActivity).lifecycle
 val handling=remember(view){Handling(view)}
 DisposableEffect(sound,lifecycle,handling){
 val observer=LifecycleEventObserver{_,event->
 if(event==Lifecycle.Event.ON_RESUME&&sound)handling.start()
 if(event==Lifecycle.Event.ON_PAUSE)handling.stop()
 }
 lifecycle.addObserver(observer)
 onDispose{lifecycle.removeObserver(observer);handling.stop()}
 }
 return handling
}

internal fun pullDistance(distance:Float,width:Float,weight:BookWeight):Float{
 val x=(distance/(width*.47f*weight.time)).coerceAtLeast(0f)
 return if(x<.8f)x else .8f+.18f*(1-exp(-5f*(x-.8f)))
}

internal fun Modifier.bookGrip(handling:Handling,book:JSONObject,back:Boolean,warm:((JSONObject)->Unit)?=null,cancelWarm:((JSONObject)->Unit)?=null,begin:(Offset)->Boolean):Modifier=
 pointerInput(book,back,handling){
 val tracker=VelocityTracker()
 var travel=Offset.Zero
 var gripping=false
 val weight=book.weightProfile()
 fun finish(cancel:Boolean,briefTap:Boolean=false){
 if(!gripping)return
 gripping=false
 val speed=tracker.calculateVelocity()
 val v=if(travel.getDistance()>1f)(speed.x*travel.x+speed.y*travel.y)/travel.getDistance() else 0f
 val thrown=(v/(density*170f*weight.time)).coerceIn(-4f,4f)
 val distance=if(back)1f-handling.target else handling.target
 val commit=!cancel&&(briefTap||distance+thrown*.075f>.39f)
 handling.releaseSpeed=if(back)-thrown else thrown
 handling.dropped=true
 handling.held=false
 if(if(back)commit else !commit)handling.close()
 }
 try{
 awaitEachGesture{
 val down=awaitFirstDown(false,PointerEventPass.Initial)
 if(handling.held||!down.pressed)return@awaitEachGesture
 warm?.invoke(book)
 if(!holdStill(down){cancelWarm?.invoke(book)})return@awaitEachGesture
 if(!begin(down.position))return@awaitEachGesture
 gripping=true
 handling.target=if(back).98f else .055f
 handling.releaseSpeed=0f
 handling.held=true
 handling.tick()
 handling.slide(weight,.3f)
 travel=Offset.Zero
 tracker.resetTracking()
 tracker.addPosition(down.uptimeMillis,travel)
 var moved=false
 while(true){
 val event=awaitPointerEvent(PointerEventPass.Initial)
 val change=event.changes.firstOrNull{it.id==down.id}
 if(change==null||event.changes.size!=1){finish(true);break}
 change.consume()
 travel=change.position-down.position
 if(travel.getDistance()>viewConfiguration.touchSlop)moved=true
 tracker.addPosition(change.uptimeMillis,travel)
 val distance=pullDistance(travel.getDistance(),handling.width,weight)
 handling.target=if(back)1f-distance else .055f+distance*.94f
 if(!change.pressed){
  // A slow tap can cross the grip threshold before the finger lifts.
  finish(false,!back&&!moved&&change.uptimeMillis-down.uptimeMillis<viewConfiguration.longPressTimeoutMillis)
  break
 }
 }
 }
 }finally{finish(true)}
 }

// A move before the dwell time belongs to the scroll/turn recognizer.
// Once the hold wins, consume movement before any child can claim it.
internal suspend fun AwaitPointerEventScope.holdStill(down:PointerInputChange,onScroll:()->Unit={}):Boolean{
 return withTimeoutOrNull(325L){
 while(true){
 val event=awaitPointerEvent(PointerEventPass.Initial)
 val point=event.changes.singleOrNull()
 if(point==null || point.id!=down.id || (point.position-down.position).getDistance()>viewConfiguration.touchSlop){
  onScroll()
  break
 }
 if(!point.pressed)break
 }
 false
 }?:true
}
