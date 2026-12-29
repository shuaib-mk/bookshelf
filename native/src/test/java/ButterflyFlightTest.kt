package app.q04ti.shelf.compose
import org.junit.Assert.*
import org.junit.Test

class ButterflyFlightTest{
 @Test fun continuousFlightAndVariableExits(){
  val exits=mutableSetOf<Pair<Boolean,Boolean>>()
  for(i in 1..128){
   val p=ButterflyFlight(i,4f)
   exits.add(p.enterLeft to p.exitLeft)
   assertEquals(if(p.enterLeft)-2f else 3f,p.x(0f,-2f,3f),.001f)
   assertEquals(if(p.exitLeft)-2f else 3f,p.x(1f,-2f,3f),.001f)
   for(t in listOf(p.arrival,.5f,p.departure)){
    assertEquals(0f,p.x(t,-2f,3f),.0001f)
    assertEquals(0f,p.y(t),.0001f)
   }
   for(j in 0..999){
    val t=j*.001f
    assertTrue(kotlin.math.abs(p.x(t,-2f,3f)-p.x(t+.001f,-2f,3f))<.05f)
   }
  }
  assertEquals(4,exits.size)
 }
}
