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
 @Test fun tightRowFollowsTheHingeOnBothSides(){
  val books=listOf("a" to Place(20f,54f,24f,140f),"b" to Place(45f,60f,19f,134f),"c" to Place(65f,38f,23f,156f))
  val post=Place(122f,92f,56f,102f)
  fun Place.mirror()=copy(x=360f-x-width)
  for(tilt in listOf(0f,.08f,.22f,.38f)){
   val right=BookendRail(stop.copy(hinge=tilt),books,post)
   val left=BookendRail(stop.copy(leftSide=true,hinge=tilt),books.map{it.first to it.second.mirror()},post.mirror())
   for(i in 0..20){
    left.amount=i/20f;right.amount=i/20f
    assertEquals(360f,left.position("stop")+right.position("stop")+56f,.002f)
    for((key,b) in books){
     val r=right.contacts.value.getValue(key)
     val l=left.contacts.value.getValue(key)
     assertEquals(-r.degrees,l.degrees,.002f)
     assertEquals(360f,l.left+r.left+b.width,.002f)
     assertTrue(r.degrees*.017453293f>=right.hinge-.0001f)
    }
   }
  }
 }
 @Test fun opposingStopsNeverFightOverBooks(){
  val slots=listOf(stop.copy(key="left",leftSide=true))+List(4){Slot("b$it",listOf("$it"))}+stop
  val places=slots.mapIndexed{i,s->s.key to Place(i*60f,0f,25f,140f)}.toMap()
  val rails=bookendRails(slots,places)
  assertEquals(2,rails.size)
  assertEquals(listOf("b1","b0","left"),rails.first().keys)
  assertEquals(listOf("b2","b3","stop"),rails.last().keys)
  assertTrue(rails.first().contacts.value.values.all{it.degrees<0})
  assertTrue(rails.last().contacts.value.values.all{it.degrees>0})
  assertTrue(slots.first().json().getBoolean("leftSide"))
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
