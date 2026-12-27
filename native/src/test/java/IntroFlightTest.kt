package app.q04ti.shelf.compose

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class IntroFlightTest {
 @Test fun coldLaunchIsOptInAfterFirstRun(){
  assertTrue(playOpening(true,false,false,310))
  assertFalse(playOpening(false,false,false,310))
  assertTrue(playOpening(false,true,false,310))
  assertFalse(playOpening(false,true,true,310))
  assertFalse(playOpening(false,true,false,0))
 }
 @Test fun waitingLoopReturnsToSameSpread(){
  val start=FloatArray(5)
  val phases=FloatArray(5)
  val before=openingStack(start,WAIT_FLIP,0f)
  for(i in 1..1000){
   val stack=openingStack(phases,WAIT_FLIP,i/1000f)
   val left=stack/10-1
   val right=stack%10-1
   assertTrue(left in 0..4 && right in 0..4 && left!=right)
   assertEquals(1f,phases[left],.0001f)
   assertEquals(0f,phases[right],.0001f)
   assertTrue(phases.any{it>0f && it<1f})
   if(i==1000){
    assertEquals(before,stack)
    assertArrayEquals(start,phases,.00001f)
   }
  }
 }
 @Test fun onlyCameraAccelerates(){
  assertEquals(2967,playbackMs)
  for(ms in 0 until playbackMs){
   val t=sceneTime(ms.toFloat()/playbackMs)
   val elapsed=ms.toFloat()/INTRO_MS
   assertEquals(elapsed,sheetTime(t),.00001f)
   if(elapsed<FLIGHT_START)assertEquals(elapsed,t,.00001f)
   else assertEquals((elapsed-FLIGHT_START)*1.5f,t-FLIGHT_START,.00001f)
  }
  assertEquals(1f,sceneTime(1f),0f)
 }
 @Test fun anchoredCaseAndDampedStop(){
  var previous=0f
  for(k in 0..1000){
   val t=k/1000f
   val open=OpeningHinge.at(t)
   assertTrue(open>=previous && open<=1f)
   assertEquals(0f,caseBow(0f,open),.00001f)
   assertEquals(0f,caseBow(1f,open),.00001f)
   if(t>=.334f)assertEquals(1f,open,.00001f)
   previous=open
  }
 }
 @Test fun coverClearsTheTextBlock(){
  var last=.014f
  for(i in 0..1000){
   val height=hingeHeight(i/1000f)
   if(i<=500)assertEquals(.014f,height,0f)
   assertTrue(height<=last)
   last=height
  }
  assertEquals(.010f,last,.00001f)
  assertEquals(-.164f,last+1.026f*sin(boardAngle(1f)),.00001f)
  assertEquals(3333,INTRO_MS)
 }
 @Test fun firstCornerRemainsBound(){
  for(i in 0..100){
   val u=i/100f
   assertEquals(0f,firstLift(u,0f,0f),0f)
   assertEquals(0f,firstLift(0f,u,0f),0f)
   assertEquals(0f,firstLift(1f,u,0f),0f)
  }
  assertTrue(firstLift(.2f,1f,0f)>firstLift(.2f,1f,1f))
 }
 @Test fun noBounceOrGaps(){
  for((w,h) in listOf(1080f to 2340f,1600f to 2560f,2560f to 1600f,1024f to 1024f)){
   val span=min(w*.42f,h*.52f)
   var previous=0f
   for(i in 0..1000){
    val f=shelfFlight(i/1000f)
    assertTrue(f>=previous-.000002f && f<=1.000002f)
    val full=plateWidth(w/h)
    val zoom=span/w*(1-f)+full*f
    val center=plateCenter(f,zoom,full)
    assertTrue(center in 0f..0.50001f)
    if(f==1f){
     assertTrue(.5f+(.067f-center)*zoom <= 0)
     assertTrue(.5f+(.933f-center)*zoom >= 1)
     assertTrue(.67f*zoom*w/h >= .5f)
     for(x in listOf(0f,.5f,1f)){
      val u=center+(x-.5f)/zoom
      val v=.5f+(x-.5f)/(zoom*1.5f*w/h)
      assertEquals(x,(u-.5f)*full+.5f,.00001f)
      assertEquals(x,(v-.5f)*full*1.5f*w/h+.5f,.00001f)
     }
    }
    previous=f
   }
   assertEquals(1f,previous,0f)

  }
 }
}
