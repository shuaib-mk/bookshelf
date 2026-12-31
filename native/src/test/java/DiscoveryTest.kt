package app.q04ti.shelf.compose
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DiscoveryTest {
 @Test fun searchAcrossFields(){
 val a=JSONObject().with("title" to "Emma","author" to "Jane Austen","isbn" to "978-1-23456789-0")
 val b=JSONObject().with("title" to "On Emma","author" to "Other")
 val c=JSONObject().with("title" to "الأَيَّـام","author" to "طه حسين")
 val index=BookIndex(listOf(b,c,a))
 assertEquals(listOf(b,c,a),index.find(" "))
 assertEquals(listOf(a,b),index.find("emma"))
 assertEquals(listOf(a),index.find("aus em"))
 assertEquals(listOf(a),index.find("٩٧٨١٢٣٤٥٦٧٨٩٠"))
 assertEquals(listOf(c),index.find("حسين الايام"))
 assertTrue(index.find("missing").isEmpty())
 }
 @Test fun directionSurvivesFrontMatter(){
 assertEquals(-1,readingFlow("Scan notice ".repeat(300)+"هذه حكاية جميلة ".repeat(2000)))
 assertEquals(1,readingFlow("This is an English book with a قصيدة in it."))
 assertEquals(-1,readingFlow("Title","ara"))
 assertEquals(1,readingFlow("12345"))
 }
}
