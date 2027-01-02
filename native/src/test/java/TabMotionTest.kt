package app.q04ti.shelf.compose

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class TabMotionTest {
 private fun settled(m:TabMotion,selected:Int){
  assertFalse(m.running)
  assertEquals(selected,m.base)
  for(i in 0..4){
   assertEquals(if(i==selected)1f else 0f,m.opacity[i].floatValue,0f)
   assertEquals(when{selected<i->1f/22;selected>i->-1f/24;else->0f},m.offset[i].floatValue,0f)
  }
 }

 @Test fun instantSwitches()=runBlocking{
  val m=TabMotion(1)
  for(i in listOf(4,1,0,3,2)){
   m.switchTo(i,0)
   settled(m,i)
  }
 }

 private class Interrupt:RuntimeException()
 private fun checkLayers(m:TabMotion){
  var remaining=1f
  for(i in (0..4).sortedByDescending{when(it){m.foreground->6;m.base->-1;else->it}}){
   val alpha=m.layerAlpha[i].floatValue
   assertEquals(m.opacity[i].floatValue,remaining*alpha,.00001f)
   remaining*=1f-alpha
  }
  assertEquals(0f,remaining,.00001f)
 }
 @Test fun redirectedAndReversedSwipes(){
  for(target in listOf(1,2,4)){
   val m=TabMotion(1)
   val clock=object:MonotonicFrameClock{
    var now=0L
    var interrupt=true
    override suspend fun <R> withFrameNanos(onFrame:(Long)->R):R{
     now+=16_666_667L
     if(interrupt && now>120_000_000L)throw Interrupt()
     return onFrame(now).also{checkLayers(m)}
    }
   }
   runBlocking(clock){
    try{m.switchTo(4,310);fail()}catch(_:Interrupt){}
    assertTrue(m.opacity[4].floatValue in 0.001f..0.999f)
    assertEquals(0f,m.opacity[2].floatValue,0f)
    clock.interrupt=false
    m.switchTo(target,310)
    checkLayers(m)
    settled(m,target)
   }
  }
 }
}
