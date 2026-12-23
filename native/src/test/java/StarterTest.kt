package app.q04ti.shelf.compose

import java.io.File
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class StarterTest {
 @Test fun completeAndOrganized(){
 val assets=File("src/main/assets")
 val catalog=JSONArray(File(assets,"archive.json").readText()).objects()
 val original=mergeClassics(demo(),catalog)
 val result=starterLibrary(original)
 assertFalse(original.has("layouts"))
 assertEquals(1,result.shelfFinish("").preset)
 val slots=result.getJSONObject("layouts").getJSONObject("All books").getJSONArray("items").objects()
 val books=result.getJSONArray("books").objects()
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
