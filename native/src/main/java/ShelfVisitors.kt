package app.q04ti.shelf.compose

import android.graphics.Bitmap
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first


import kotlin.math.*

// One visit at a time, even across navigation and process restarts.
internal fun nextVisit(now:Long, random:kotlin.random.Random=kotlin.random.Random.Default):Long =
 now+random.nextLong(36_000L,112_001L)

internal enum class Guest { RANDOM, BUTTERFLY, LADYBUG }
internal data class Visit(val host:String,val guest:Guest)
internal fun guestAt(index:Int)=when(index%21){
 2,9,16->Guest.BUTTERFLY
 5,13->Guest.LADYBUG
 else->Guest.RANDOM
}

internal class WildlifeTouch{
 var active:Visitor?=null
}

internal fun bookPerch(book:Place,degrees:Float):Pair<Float,Float>{
 val angle=degrees*.017453293f
 val x=book.x+book.width*.5f+book.height*sin(angle)
 val y=book.y+book.height*(1f-cos(angle))-book.width*.5f*abs(sin(angle))
 return x to y
}

internal fun pickHost(candidates:List<String>,recent:List<String>):String? {
 if(candidates.isEmpty())return null
 val fresh=candidates.filterNot{it in recent}
 return fresh.randomOrNull()?:recent.lastOrNull{it in candidates}
}

@Composable internal fun wildlifeTarget(items:List<Slot>,places:Map<String,Place>,
 viewport:State<IntRange>,scroll:ScrollState,home:Boolean,height:Int,density:Float):Visit?{
 val ctx=androidx.compose.ui.platform.LocalContext.current.applicationContext
 val focused=LocalWindowInfo.current.isWindowFocused
 var target by remember(items,places,focused){mutableStateOf<Visit?>(null)}
 LaunchedEffect(items,places,focused,viewport,scroll,home,height,density){
  if(!focused)return@LaunchedEffect
  val prefs=withContext(Dispatchers.IO){
   ctx.getSharedPreferences("shelf-visits",0).also{it.getLong("due",0)}
  }
  val hosts=items.filter{it.ids.size==1||studioByCode[it.decor]?.plantDecor==true}
  val rng=kotlin.random.Random.Default
  while(isActive){
   val now=System.currentTimeMillis()
   val due=prefs.getLong("due",0)
   if(due<=0||due-now>148_000L){
    prefs.edit().putLong("due",nextVisit(now)).apply()
    continue
   }
   if(due>now){delay(due-now);continue}
   // Never replay missed visits on launch, or spawn during a fling.
   if(now-due>25_000L){prefs.edit().putLong("due",nextVisit(now)).apply();continue}
   if(scroll.isScrollInProgress){delay(900);continue}
   val visible=hosts.filter{
    val p=places.getValue(it.key)
    val row=((p.y+p.height)/213).toInt()
    row in viewport.value && (home || (p.y+p.height*.5f)*density-scroll.value in 0f..height.toFloat())
   }
   val books=visible.filter{it.ids.size==1}
   val pots=visible.filter{it.decor.isNotBlank()}
   val index=prefs.getInt("visitIndex",0)
   val guest=guestAt(index)
   val pool=when{
    guest!=Guest.RANDOM && books.isNotEmpty()->books
    books.isEmpty()||pots.isNotEmpty()&&rng.nextFloat()<.36f->pots
    else->books
   }
   val recent=(0..3).mapNotNull{prefs.getString("host$it",null)}
   fun rowOf(key:String)=places.getValue(key).let{((it.y+it.height)/213).toInt()}
   val previous=prefs.getInt("lastRow",-1)
   val fresh=pool.filter{it.key !in recent && rowOf(it.key)!=previous}
   val selected=pickHost(fresh.ifEmpty{pool}.map{it.key},recent)
   val edit=prefs.edit().putLong("due",nextVisit(now))
   if(selected!=null){
    edit.putInt("lastRow",rowOf(selected)).putInt("visitIndex",(index+1)%21)
    (listOf(selected)+recent.filterNot{it==selected}).take(4).forEachIndexed{i,id->edit.putString("host$i",id)}
   }
   edit.apply()
   target=selected?.let{Visit(it,guest)}
   try{delay(22000)}finally{target=null}
  }
 }
 return target
}

// Keep elapsed time independent of visibility. No frame callbacks for distant rows.
@Composable internal fun visitClock(animal:Visitor,visible:State<Boolean>,disturbed:State<Boolean>?=null,touch:WildlifeTouch?=null,onEnd:()->Unit={}):State<Float>{
 val progress=remember(animal){mutableFloatStateOf(0f)}
 val end by rememberUpdatedState(onEnd)
 val shown by rememberUpdatedState(visible)
 DisposableEffect(animal,touch){
  touch?.active=animal
  onDispose{if(touch?.active===animal)touch.active=null}
 }
 LaunchedEffect(animal){
  val start=android.os.SystemClock.elapsedRealtime()
  val duration=animal.duration.toLong()
  var skip=0L
  while(isActive){
   val remaining=duration-skip-(android.os.SystemClock.elapsedRealtime()-start)
   if(remaining<=0)break
   if(!shown.value){
    withTimeoutOrNull(remaining){snapshotFlow{shown.value}.first{it}}
   }else withFrameNanos{
    val elapsed=android.os.SystemClock.elapsedRealtime()-start
    if((animal.alert || disturbed?.value==true) && skip==0L)skip=animal.startle(elapsed)
    progress.floatValue=((elapsed+skip).toFloat()/duration).coerceIn(0f,1f)
   }
  }
  progress.floatValue=1f
  end()
 }
 return progress
}

@Composable internal fun ShelfVisitors(slot:Slot,places:Map<String,Place>,contacts:Map<String,ShelfContact>,
 edge:Float,viewport:State<IntRange>,physics:Boolean,touch:WildlifeTouch,guest:Guest){
 val art=artLocal.current
 val p=places.getValue(slot.key)
 val index=((p.y+p.height)/213).toInt()
 val pose=if(physics&&!slot.face)contacts[slot.key] else null
 val book=slot.ids.size==1
 val perch=if(book)Place(edge*.5f-42,index*213+110f,84f,84f) else p
 val landing=remember(p,pose){bookPerch(p.copy(x=pose?.left?:p.x),pose?.degrees?:0f)}
 val flight=shelfFlight.current
 val disturbed=remember(flight,slot.key){derivedStateOf{flight?.key?.value==slot.key}}
 val insect=remember(slot,perch,pose,p,guest){
  Visitor(Habitat(perch,if(book)p.copy(x=pose?.left?:p.x) else null,false,pose?.degrees?:0f,null,edge),slot.key.hashCode()).apply{
   if(book && (guest==Guest.LADYBUG || guest==Guest.RANDOM && kotlin.random.Random.nextFloat()<.31f))visitBook() else next(false,0)
  }
 }
 val image by produceState<Bitmap?>(null,art){value=withContext(Dispatchers.IO){art.leafTexture.value}}
 val bitmap=image?:return
 val clock=visitClock(insect,remember(viewport,index){derivedStateOf{index in viewport.value}},disturbed,touch)
 val top=perch.y+perch.height-213f
 Canvas(Modifier.fillMaxWidth().offset(y=(top-134f).dp).height(374.dp).zIndex(47f)){
  val t=clock.value
  if(t>0f&&t<1f){
   val c=drawContext.canvas.nativeCanvas
   val h=perch.height*this.density
   c.save();c.translate(perch.x*this.density,(perch.y-top+134f)*this.density)
   if(book)insect.draw(c,(landing.first-perch.x)*density,(landing.second-perch.y)*density,0f,0f,t,h,bitmap)
   else insect.draw(c,perch.width*.5f*this.density,h*.21f,0f,h*.12f,t,h,bitmap)
   c.restore()
  }
 }
}
