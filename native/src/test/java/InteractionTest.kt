package app.q04ti.shelf.compose
import org.junit.Assert.*
import org.junit.Test

class InteractionTest {
 @Test fun rotationStaysInTheBookPane(){
  assertFalse(overModel(true,900f,100f,1200,720))
  assertTrue(overModel(true,300f,640f,1200,720))
  assertTrue(overModel(false,620f,330f,720,1200))
  assertFalse(overModel(false,200f,990f,720,1200))
 }
 @Test fun pullThresholdAndFlick(){
 assertFalse(dismissPull(10f,2000f))
 assertFalse(dismissPull(42f,-1200f))
 assertTrue(dismissPull(22f,900f))
 assertTrue(dismissPull(74f,0f))
 }
 @Test fun attractiveAndOpposingLinks(){
 assertTrue(gravityScale(.4f,1f)>0)
 assertTrue(gravityScale(.4f,-1f)<gravityScale(.4f,0f))
 assertTrue(gravityScale(.04f,1f)<0)
 assertTrue(gravityScale(0f,0f).isFinite())
 }
 @Test fun tiltAndPitch(){
 val left=Lamp().orient(5f,9f)
 assertTrue(left.ready && left.tilt<0 && left.elevation>0)
 val right=left.orient(-5f,0f)
 assertTrue(right.tilt>0 && right.elevation<left.elevation)
 }
 @org.junit.Test fun moderateRollLeavesRoomForLargerTilts(){
 var lamp=Lamp()
 repeat(30){lamp=lamp.orient(-5f,8f)}
 assertTrue(lamp.tilt in .7f.. .85f)
 repeat(30){lamp=lamp.orient(-9.81f,0f)}
 assertTrue(lamp.tilt in .99f..1f)
 }
 @Test fun countdownPreviewAndLastSecond(){
 assertEquals(420L,clockSeconds(600000,0,"7"))
 assertEquals(60L,clockSeconds(60000,1))
 assertEquals(1L,clockSeconds(60000,59999))
 assertEquals(0L,clockSeconds(60000,60001))
 assertEquals(2L,clockSeconds(0,2999))
 }

 @org.junit.Test fun decorDismissal(){
 check(dropDecor(120f,0f,800f))
 check(dropDecor(35f,1050f,800f))
 check(!dropDecor(40f,0f,800f))
 check(!dropDecor(150f,-600f,800f))
 check(!dropDecor(3f,1800f,800f))
 }
}
