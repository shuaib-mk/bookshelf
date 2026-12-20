package app.q04ti.shelf.compose
import org.junit.Test
import org.junit.Assert.*

class GlassMotionTest{
 @Test fun flipAndSettle(){
  val s=SandMotion()
  repeat(35){s.step(.05f,1f,false,false,0f)}
  assertEquals(.75f,s.bottom,.002f)
  repeat(80){s.step(.05f,.1f,false,false,0f)}
  assertEquals(.75f,s.bottom,.002f)
  repeat(200){s.step(.05f,1f,false,false,0f)}
  assertEquals(0f,s.bottom,0f)
  repeat(200){s.step(.05f,-1f,false,false,0f)}
  assertEquals(1f,s.bottom,0f)
 }
 @Test fun preserveTimeAndPause(){
  val s=SandMotion()
  s.step(.03f,-1f,true,true,.4f)
  assertEquals(.4f,s.bottom,.0001f)
  repeat(50){s.step(.03f,1f,true,false,.4f)}
  assertEquals(.4f,s.bottom,.0001f)
  assertEquals(0f,s.flow,0f)
  repeat(20){s.step(.03f,1f,true,true,.4f)}
  assertTrue(s.bottom<.4f)
  repeat(120){s.step(.03f,-1f,true,true,.5f)}
  assertEquals(.5f,s.bottom,.0001f)
  s.step(.03f,-1f,true,false,1f)
  assertEquals(1f,s.bottom,0f)
 }
}
