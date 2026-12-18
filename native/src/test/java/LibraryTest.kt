package app.q04ti.shelf.compose
import org.junit.Test
import org.junit.Assert.*
import org.json.*
class LibraryTest {
 @Test fun goodreads(){
 val input="Title,Author,ISBN13,Exclusive Shelf,Number of Pages,Date Read\n\"Books, Vol 1\",Helen,9781234567890,read,432,2024/10/23\nSecond,Ann,9781234567890,to-read,13,\nThree,Ann,,currently-reading,11,"
 val (db,report)=importBooks(input,demo())
 assertEquals("2 new books, 0 notes, 1 skipped",report)
 val books=db.getJSONArray("books").objects()
 assertEquals("Books, Vol 1",books[8].str("title"))
 assertEquals(states[1],books.last().str("status"))
 assertEquals(432,books[8].optInt("page"))
 assertEquals("2024-10-23",db.getJSONArray("logs").getJSONObject(0).str("date"))
 assertEquals(10,importBooks(input,db).first.getJSONArray("books").length())
 }
 @Test fun highlights(){
 val txt="Jane Eyre (Charlotte Brontë)\n- Your Note on page 25 | Added today\n\nThe first line\nSecond line\n=========="
 val db=importBooks(txt,demo()).first
 assertEquals(8,db.getJSONArray("books").length())
 assertEquals(1,importBooks(txt,db).first.getJSONArray("notes").length())
 assertEquals("25",db.getJSONArray("notes").getJSONObject(0).str("page"))
 }
 @Test fun history(){
 val a=versioned(demo(),demo())
 val b=versioned(a,a.with("books" to JSONArray(a.getJSONArray("books").objects().drop(1))))
 val stamps=b.getJSONObject("versions")
 assertTrue(stamps.getJSONObject("books/sample0").isNull("hash"))
 assertEquals(a.getJSONObject("versions").getJSONObject("books/sample1").getLong("time"),stamps.getJSONObject("books/sample1").getLong("time"))
 }
 @Test fun multi(){
 val input="Title,Author,Number of Pages\n"+(1..100).joinToString("\n"){"Example $it,Reader,$it"}
 val db=importBooks(input,demo()).first
 assertEquals(108,db.getJSONArray("books").length())
 assertEquals(108,importBooks(input,db).first.getJSONArray("books").length())
 }

 @Test fun mixedSessionUnits(){
 val a=JSONObject().put("seconds",33)
 val b=JSONObject().put("minutes",1)
 val c=JSONObject().put("minutes",0).put("seconds",29)
 assertEquals("2m 2s",listOf(a,b,c).durationLabel())
 assertEquals(2,listOf(a,b,c).readingMinutes())
 assertEquals("0s",emptyList<JSONObject>().durationLabel())
 }
 @Test fun rereadsCountInTheirOwnYear(){
 val book=JSONObject().put("finished","2026-04-01").put("reads",JSONArray().put(JSONObject().put("finished","2025-01-20")).put(JSONObject().put("finished","2026-01-01")))
 assertEquals(2,finishedIn(listOf(book),2026).size)
 assertEquals(1,finishedIn(listOf(book),2025).size)
 assertEquals("2026-04-01",book.str("finished"))
 }

 @Test fun wearCanBeRemoved(){
 val b=JSONObject().put("total",300).put("page",150)
 assertEquals(0f,wearOf(b),0f)
 b.put("aging",true)
 val halfway=wearOf(b)
 assertTrue(halfway>0f)
 b.put("turns",999)
 assertEquals(1f,wearOf(b),0f)
 b.put("aging",false)
 assertEquals(0f,wearOf(b),0f)
 assertEquals(bookPaper(true,0f),bookPaper(true,1f))
 }

 @Test fun bookMotionStaysWithinBounds(){
 assertEquals(0f,easeBook(-.1f),0f)
 assertEquals(1f,easeBook(1.1f),0f)
 for(i in 0..99){
 val t=i/100f
 assertTrue(easeBook(t)<=easeBook(t+.01f))
 assertEquals(1f,easeBook(t)+easeBook(1-t),.0001f)
 }
 }

 @Test fun resistAccidentalPageSwipes(){
 assertFalse(commitTurn(.08f,1600f))
 assertFalse(commitTurn(.24f,350f))
 assertFalse(commitTurn(.39f,-720f))
 assertTrue(commitTurn(.18f,950f))
 assertTrue(commitTurn(.34f,0f))
 }
 @Test fun wearDoesNotReverseOnEarlierPage(){
 val old=JSONObject().put("page",220).put("total",300).put("aging",true)
 val next=old.with("page" to 50)
 preserveWear(old,next)
 assertEquals(wearOf(old),wearOf(next),.001f)
 }

 @Test fun archiveInstallPreservesReadingStateAndDoesNotReinstall(){
 val old=demo()
 val entries=JSONArray(java.io.File("src/main/assets/archive.json").readText()).objects()
 assertEquals(50,entries.map{it.id()}.distinct().size)
 for(entry in entries){
 val id=entry.optInt("archiveId")
 assertTrue(java.io.File("src/main/assets/books/$id.txt").length()>50000)
 assertTrue(java.io.File("src/main/assets/books/$id.jpg").length()>4000)
 }
 val result=mergeClassics(old,entries)
 val books=result.getJSONArray("books").objects()
 assertEquals(50,books.count{it.optInt("archiveId")>0})
 assertEquals(94,books.first{it.id()=="sample0"}.optInt("page"))
 assertEquals(51,books.size)
 assertSame(result,mergeClassics(result,entries))
 }
 @Test fun realReadingDaysWithoutDoubleCounting(){
 val day=java.time.LocalDate.now()
 val book=JSONObject().with("id" to "abc").recordReadingDay(day).recordReadingDay(day)
 val empty=JSONObject().with("id" to "abc","date" to day.toString(),"seconds" to 0,"pages" to 0)
 val db=demo().with("logs" to JSONArray(listOf(empty)))
 assertTrue(db.readingActivity().isEmpty())
 val active=db.with("books" to JSONArray(listOf(book)))
 assertTrue(active.readingActivity().single().optBoolean("readerDay"))
 assertEquals(1,streak(active.readingActivity()).first)
 val logged=active.with("logs" to JSONArray(listOf(empty.with("seconds" to 42))))
 assertEquals(42L,logged.readingActivity().single().readSeconds())
 }
 @Test fun completionRetainsDateAndUnknownPageCount(){
 val book=JSONObject().with("page" to 83,"total" to 0,"finished" to "2023-06-03")
 book.applyReadingStatus(states[2])
 assertEquals(83,book.optInt("page"))
 assertEquals("2023-06-03",book.str("finished"))
 book.applyReadingStatus(states[1])
 assertEquals("",book.str("finished"))
 book.put("total",120).applyReadingStatus(states[2])
 assertEquals(120,book.optInt("page"))
 }
}
