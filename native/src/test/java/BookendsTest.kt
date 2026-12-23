package app.q04ti.shelf.compose

import org.junit.Assert.*
import org.junit.Test
import org.json.*
import kotlin.math.*

class BookendsTest{
 private val stop=Slot("stop",decor="studio:bookend0")
 @Test fun dragKeepsContactAndOrder(){
 for(n in 1..14)for(h in listOf(44f,102f,124f)){
  var x=22f
  val books=(1..n).map{
   val w=14f+(it*11)%28
   val height=120f+(it*13)%52
   val p=Place(x,194-height,w,height)
   x+=w+.8f
   "b$it" to p
  }
  val post=Place(x+34,194-h,h*.55f,h)
  val rail=BookendRail(stop,books,post)
  var angle=0f
  for(step in 0..100){
   rail.amount=step/100f
   val poses=rail.contacts.value
   var edge=0f
   var previous=0f
   for((key,b) in books){
    val c=poses.getValue(key)
    val a=c.degrees*.017453293f
    if(step==0)assertEquals(0f,a,0f)
    assertTrue(a>=angle)
    angle=a
    val pivot=c.left+b.width*(1+cos(a))*.5f
    if(previous>0)assertEquals(b.width,(pivot-previous)*cos(a),.002f)
    previous=pivot
    edge=max(edge,pivot+min(b.height,h/cos(a))*sin(a))
    assertTrue(pivot+b.height*sin(a)<=post.x+post.width+.002f)
   }
   assertEquals(rail.position("stop"),edge,.002f)
  }
 }
 }
 @Test fun hingedPostTracksBookAndKeepsFootFlat(){
 for(item in bookends){
  val mesh=ObjectMesh(item)
  val rail=BookendRail(stop,listOf("b" to Place(0f,0f,28f,156f)),Place(62f,54f,56f,102f))
  for(step in 0..38){
   val angle=step*.01f
   rail.hinge=angle
   mesh.update(56f,102f,0f,0f,Lamp())
   mesh.hingePlate(56f,102f,angle)
   assertEquals(102f*sin(angle),mesh.vertices[0],.001f)
   assertEquals(102f,mesh.vertices.last(),.001f)
   assertEquals(56f,mesh.vertices[mesh.vertices.lastIndex-1],.001f)
   val pose=rail.contacts.value.getValue("b")
   val a=pose.degrees*.017453293f
   val pivot=pose.left+14f*(1f+cos(a))
   assertEquals(rail.position("stop"),pivot+max(0f,tan(a)-tan(angle))*102f*cos(angle),.004f)
   assertTrue(pivot+156f*sin(a)<118f)
  }
 }
 }
 @Test fun onlyAdjacentSpinesMove(){
 val slots=listOf(Slot("a",listOf("a")),Slot("f",listOf("f"),face=true),Slot("b",listOf("b")),stop)
 val map=slots.mapIndexed{i,s->s.key to Place(i*40f,0f,20f,140f)}.toMap()
 assertEquals(listOf("b","stop"),bookendRails(slots,map).single().keys)
 assertTrue(bookendRails(slots,map+("stop" to Place(20f,213f,20f,140f))).isEmpty())
 val bust=Slot("s",decor="studio:bust")
 assertFalse(bust.isStop)
 assertTrue(bust.copy(support=true).isStop)
 }
 @Test fun savePreservesUnseenTitles(){
 val shelf=JSONObject().put("items",JSONArray(listOf(Slot("hidden",listOf("b")).json(),stop.json())))
 val db=JSONObject().put("layouts",JSONObject().put("All books",shelf))
 val moved=db.adjustStop("","stop",.25f,.31f)
 val slots=moved.getJSONObject("layouts").getJSONObject("All books").getJSONArray("items")
 assertEquals("hidden",slots.getJSONObject(0).str("key"))
 assertEquals(.25,slots.getJSONObject(1).getDouble("opening"),0.0)
 assertEquals(.31,slots.getJSONObject(1).getDouble("hinge"),.0001)
 assertSame(db,db.adjustStop("","removed",1f))
 }
}
