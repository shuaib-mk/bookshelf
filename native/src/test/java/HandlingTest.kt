package app.q04ti.shelf.compose
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class HandlingTest {
 @Test fun massAndResistance(){
 val light=JSONObject().put("total",100).put("binding","Paperback").put("height",210).weightProfile()
 val heavy=JSONObject().put("total",1200).put("binding","Leather").put("height",210).weightProfile()
 assertTrue(heavy.mass>light.mass)
 assertTrue(heavy.time>light.time)
 assertTrue(heavy.time<=1f && heavy.time-light.time<.12f)
 assertTrue(heavy.resistance<light.resistance)
 assertTrue(pullDistance(90f,360f,heavy)<pullDistance(90f,360f,light))
 assertTrue(pullDistance(9000f,360f,heavy)<1f)
 }
 @Test fun edgeTravel(){
 for(side in listOf(-1,1)){
 val pages=(0..100).map{edgePage(411,1900,.5f,it/100f,side)}
 assertTrue(pages.zipWithNext().all{(it.first-it.second)*side>=0})
 assertEquals(411f,pages[50],.01f)
 assertEquals(0f,pages.minOrNull()!!,.01f)
 assertEquals(1900f,pages.maxOrNull()!!,.01f)
 assertTrue(kotlin.math.abs(pages[49]-411)<1)
 }
 assertEquals(0f,edgePage(0,0,.2f,.5f,1),0f)
 }
}
