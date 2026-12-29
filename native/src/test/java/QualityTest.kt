package app.q04ti.shelf.compose
import org.junit.Assert.*
import org.junit.Test
import org.json.*
import java.time.*
import com.google.zxing.*

class QualityTest {
 private val slots=listOf("a","b","c").map{Slot(it,listOf(it))}
 private val positions=slots.mapIndexed{i,s->s.key to Place(22f+i*31,54f,30f,140f)}.toMap()
 @Test fun pinDoesNotDisableNeighbors(){
 val row=slots.map{if(it.key=="c")it.copy(atRight=true) else it}
 val result=restingContacts(row,alignRightEdges(row,positions,210f),210f)
 assertTrue(result.getValue("a").degrees>0)
 assertFalse("c" in result)
 }
 @Test fun rowsRemainSeparate(){
 val base=positions+("c" to Place(22f,267f,30f,140f))
 val row=reorderAt(slots,base,"a",160f,194f,300f)
 assertEquals(listOf("b","a","c"),row.map{it.key})
 assertTrue(row.last().rowStart)
 assertTrue(row.last().json().getBoolean("rowStart"))
 }
 @Test fun removingRowLeaderKeepsBoundary(){
 val next=slots.map{it.copy(rowStart=it.key=="b")}.withoutSlots(setOf("b"))
 assertTrue(next.last().rowStart)
 }
 @Test fun wideDecorCanReachLeft(){
 val base=positions+("d" to Place(120f,94f,110f,100f))
 assertEquals("d",reorderAt(slots+Slot("d",decor="pot"),base,"d",22f,194f,300f).first().key)
 }
 @Test fun moveCollectionPreservesSourceData(){
 val db=demo()
 val b=db.getJSONArray("books").getJSONObject(0).put("shelf","Old").put("shelves",JSONArray(listOf("Also")))
 val copy=db.relocate(setOf(b.id()),"Old","New").getJSONArray("books").getJSONObject(0)
 assertTrue(copy.belongs("New")&&copy.belongs("Also")&&!copy.belongs("Old"))
 assertTrue(b.belongs("Old"))
 }
 @Test fun barcodeVariants(){
 for(isbn in listOf("9780141439518","4006381333931")){
 val m=MultiFormatWriter().encode(isbn,BarcodeFormat.EAN_13,480,210)
 for(vertical in listOf(false,true))for(inverse in listOf(false,true)){
 val w=if(vertical)m.height else m.width
 val h=if(vertical)m.width else m.height
 val bytes=ByteArray(w*h){i->
 val ink=if(vertical)m[i/w,i%w] else m[i%w,i/w]
 if(ink!=inverse)0 else -1
 }
 assertEquals(if(isbn.startsWith("978"))isbn else null,detectIsbn(PlanarYUVLuminanceSource(bytes,w,h,0,0,w,h,false)))
 }
 }
 }
 @Test fun goodreadsExport(){
 val input="\uFEFFBook Id,Title,Author,ISBN,ISBN13,Exclusive Shelf,Bookshelves,Date Read,My Review\n123,Special Book,Test,=\"0141439513\",=\"\",read,\"classics, favorites\",2024/2/9,\"First\n==========\nLast\""
 val db=importBooks(input,demo()).first
 val b=db.getJSONArray("books").objects().last()
 assertEquals("0141439513",b.str("isbn"))
 assertTrue(b.belongs("classics")&&b.belongs("favorites"))
 assertEquals("2024-02-09",b.str("finished"))
 assertTrue(b.str("review").endsWith("Last"))
 assertEquals(9,importBooks(input,db).first.getJSONArray("books").length())
 }
 @Test fun forwardAndManualCounts(){
 val date=LocalDate.now()
 val b=JSONObject().put("id","a").readPages(0,2,date).readPages(2,1,date).readPages(1,2,date)
 val log=JSONObject().put("id","a").put("pages",1).put("date",date.toString())
 assertEquals(2,dailyPages(listOf(b),listOf(log))[date.toString()])
 }
 @Test fun userGenreTakesPriority(){
 val book=JSONObject().put("archiveId",35)
 assertEquals("science fiction",book.genreLabel())
 assertEquals("adventure",book.put("genre","Adventure").genreLabel())
 }
 @Test fun localSchedule(){
 val now=ZonedDateTime.parse("2026-03-07T21:00:00-05:00[America/New_York]")
 assertEquals(now.plusDays(1).withHour(20),nextReadingTime(now,1200))
 }
}
