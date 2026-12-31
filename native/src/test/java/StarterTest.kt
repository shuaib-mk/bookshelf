package app.q04ti.shelf.compose

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class StarterTest {
 @Test fun missingFinishUsesOakButExplicitMonochromeSurvives(){
  val db=demo()
  assertEquals("preset:1",db.shelfFinish("").background)
  assertEquals(100,db.shelfFinish("Classics").color)
  val mono=ShelfFinish("",0,50)
  db.put("shelfFinishes",JSONObject().put("",mono.json()))
  assertEquals(mono,db.shelfFinish("Classics"))
  assertEquals("#123456",demo().put("wood","#123456").shelfFinish("").wood)
 }

 @Test fun completeAndOrganized(){
 val assets=File("src/main/assets")
 val catalog=JSONArray(File(assets,"archive.json").readText()).objects()
 val original=mergeClassics(demo(),catalog)
 val result=starterLibrary(original)
 assertFalse(original.has("layouts"))
 assertEquals(1,result.shelfFinish("").preset)
 val slots=result.getJSONObject("layouts").getJSONObject("All books").getJSONArray("items").objects()
 val books=result.getJSONArray("books").objects()
 val byId=books.associateBy{it.id()}
 val order=slots.map{Slot(it.str("key"),it.getJSONArray("ids").strings(),it.str("d"),it.optInt("size"),it.optBoolean("face"))}
 for(width in listOf(360f,411f,600f,760f,800f,1100f)){
  val edge=width-57f
  val balanced=balanceStarter(order,byId,edge)
  assertEquals(order.map{it.key},balanced.map{it.key})
  val (places,last)=shelfLayout(balanced,byId,edge)
  assertTrue(places.values.groupBy{((it.y+it.height)/213f).toInt()}.values.all{it.size>=3})
  assertEquals(order.size,places.size)
  for(place in places.values){
   assertTrue(place.x>=0f && place.x+place.width<=edge+.1f)
   assertTrue(place.y>=0f && place.y+place.height<=(last+1)*213f)
  }
 }
 assertEquals(books.map{it.id()}.sorted(),slots.flatMap{it.getJSONArray("ids").strings()}.sorted())
 assertEquals(5,slots.count{it.optBoolean("face")})
 val decor=slots.filter{it.str("d").isNotEmpty()}
 assertEquals(6,decor.size)
 for(slot in decor){
 val item=studioByCode.getValue(slot.str("d"))
 assertTrue(File(assets,"decor/"+item.key+".png").isFile)
 }
 for(book in catalog)assertTrue(File(assets,"books/"+book.optInt("archiveId")+".jpg").isFile)
 }
}
