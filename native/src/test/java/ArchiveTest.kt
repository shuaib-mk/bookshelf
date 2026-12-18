package app.q04ti.shelf.compose

import org.junit.Test
import org.junit.Assert.*
import org.json.*

class ArchiveTest {
 @Test fun reusableContents(){
 val raw="Table of Contents\r\nI.  Rivers .... 5\r\nII.  Snow .... 15\r\nIII.  Autumn .... 27\r\n\r\nChapter I\r\n\r\nIn the beginning."
 val rows=printedRows(archiveProse(raw).body)
 assertEquals(listOf("Rivers","Snow","Autumn"),rows.map{it.label})
 assertEquals("27",rows.last().page)
 assertTrue(printedRows("Chapter 1\nIn 1993 it was cold.").isEmpty())
 }

 @Test fun treasureContents(){
 val body=bookParagraphs(java.io.File("src/main/assets/books/120.txt").readText())
 val rows=printedRows(body)
 assertEquals(34,rows.size)
 assertEquals("11",rows.first().page)
 assertEquals("207",rows.last().page)
 assertTrue(rows[31].label.endsWith("THE TREES"))
 }

 @Test fun openingCredits(){
 val raw="Produced by A.\n\n\n\n\nTitle\n\nby\n\nAuthor\n\n\n\nLetter 1\n\n\nDate\n\nBody"
 val text=bookParagraphs(raw)
 assertEquals(raw.length,text.length)
 assertEquals(raw.indexOf("Letter"),editionStart(text,0,84))
 assertEquals(raw.indexOf("Title"),editionStart(text,0,12))
 assertEquals(raw.indexOf("Body"),text.indexOf("Body"))
 assertFalse(text.contains("\n\n\n"))
 assertFalse(text.contains("\u2003by"))
 }
 @Test fun reflow(){
 val prose=archiveProse("Google\n\nThis is a digital copy of a book\n\nINTRODUCTION.\n\nFirst sen- \ntence\n\ncontinues here.\n\nNext paragraph.")
 assertEquals("INTRODUCTION.\n\nFirst sentence continues here.\n\u2003Next paragraph.",prose.body.substring(prose.start))
 assertEquals("Title\u2060\u2060\nBody",bookParagraphs("Title\n \nBody"))
 assertEquals("Text.\u2060\n\nNext",bookParagraphs("Text.\n\n\nNext"))
 assertEquals("One.\n\u2003Two.",bookParagraphs("One.\n\nTwo."))
 }
 @Test fun files(){
 val file=JSONObject().with("name" to "book_djvu.txt","size" to 40000)
 val meta=JSONObject()
 val record=JSONObject().with("metadata" to meta,"files" to JSONArray(listOf(file)))
 assertEquals("book_djvu.txt",archiveFile(record))
 meta.put("access-restricted-item","true")
 assertNull(archiveFile(record))
 meta.remove("access-restricted-item")
 file.put("private",true)
 assertNull(archiveFile(record))
 file.put("private",false).put("name","../x_djvu.txt")
 assertNull(archiveFile(record))
 }
 @Test fun query(){
 assertTrue(archiveQuery("978-1234567890",false).contains("isbn:9781234567890"))
 assertTrue(archiveQuery("Austen",true).contains("NOT access-restricted-item:true"))
 }
 @Test fun cropFillsFrame(){
 val tall=ShelfCrop(1f,10f,-10f).bounded(.5f,2f)
 assertEquals(0f,tall.x,.001f)
 assertEquals(-1.5f,tall.y,.001f)
 val wide=ShelfCrop(2f,-20f,40f).bounded(4f,2f)
 assertEquals(-1.5f,wide.x,.001f)
 assertEquals(.5f,wide.y,.001f)
 }
}
