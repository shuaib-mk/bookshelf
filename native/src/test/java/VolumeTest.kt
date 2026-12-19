package app.q04ti.shelf.compose
import org.junit.Test
import org.junit.Assert.*
import org.json.*

class VolumeTest {
 @Test fun largeVolume(){
 val body="كتاب طويل يحتوي على نصوص عربية كثيرة.\n".repeat(35000)+"نهاية الكتاب"
 assertTrue(body.length>1_000_000)
 val parsed=decodeArchive(body.toByteArray())
 assertTrue(parsed.body.endsWith("نهاية الكتاب"))
 val b=JSONObject().with("id" to "one","paperText" to parsed.body)
 fun state(book:JSONObject)=CatalogSave(JSONObject().with("books" to JSONArray(listOf(book))))
 val first=state(b)
 assertTrue(first.catalog.toString().length<200)
 assertSame(parsed.body,first.texts["one"])
 assertTrue(state(b.with("page" to 12)).changed(first.texts).isEmpty())
 assertEquals(1,state(b.with("paperText" to body)).changed(first.texts).size)
 }
 @Test fun multipleVolumes(){
 val entries=listOf(7000000,2290283,2261548,1649039,995819,maxText+1).mapIndexed{i,n->JSONObject().with("name" to "part"+i+"_djvu.txt","size" to n)}
 val item=JSONObject().with("metadata" to JSONObject(),"files" to JSONArray(entries))
 assertEquals(5,archiveFiles(item).size)
 }
 @Test fun optionalArchiveSample(){
 val path=System.getenv("SHELF_TEST_VOLUME")?:return
 val raw=java.io.File(path).readBytes()
 assertTrue(String(raw,Charsets.UTF_8).length>1_000_000)
 assertTrue(decodeArchive(raw).body.length>900000)
 }
}
