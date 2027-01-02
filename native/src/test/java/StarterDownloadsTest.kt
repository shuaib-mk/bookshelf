package app.q04ti.shelf.compose

import java.io.*
import org.json.*
import org.junit.Assert.*
import org.junit.Test

class StarterDownloadsTest {
 private val catalog=starterLibrary(mergeClassics(demo(),JSONArray(File("src/main/assets/archive.json").readText()).objects()))
 private val originals=catalog.getJSONArray("books").objects()
 @Test fun clearAndRestorePreservePersonalRecords(){
  val mine=originals.first().with("id" to "my-copy")
  val edited=originals[1].with("paperText" to "My own text")
  val active=originals[0].with("page" to 123)
  val data=catalog.with("books" to JSONArray(listOf(mine,active,edited)+originals.drop(2)),
   "notes" to JSONArray().put(JSONObject().put("id",active.id())))
  val clear=changeStarters(data,originals,false)
  assertEquals(listOf(mine,edited),clear.getJSONArray("books").objects())
  assertSame(data.get("notes"),clear.get("notes"))
  val back=changeStarters(clear,originals,true)
  assertSame(data.get("layouts"),back.get("layouts"))
  assertTrue(back.getJSONArray("books").objects().contains(active))
  assertEquals(originals.size+1,changeStarters(back,originals,true).getJSONArray("books").length())
 }
 @Test fun onlyDownloadTextsStillOnShelf(){
  assertTrue(starterTextIds(emptyList()).isEmpty())
  val one=JSONObject().put("archiveId",24)
  assertEquals(listOf(24),starterTextIds(listOf(one,one,JSONObject())))
  assertEquals(50,starterTextIds(originals).size)
 }
 @Test fun verifyEverySourceAndPreview(){
  val manifest=JSONObject(File("starter-assets/starter.json").readText())
  assertEquals(50,manifest.length())
  originals.filter{it.optInt("archiveId")>0}.forEach{
   val id=it.str("archiveId")
   val spec=manifest.getJSONArray(id)
   assertTrue(File("starter-assets/books/$id.jpg").length()>0)
   File("src/main/assets/books/$id.txt").inputStream().use{input->
    copyEdition(input,ByteArrayOutputStream(),spec.getInt(0),spec.getString(1)){}
   }
  }
 }
 @Test fun rejectsTruncatedAndCorruptedFiles(){
  for(length in 2..4)assertThrows(IOException::class.java){
   copyEdition("bad".byteInputStream(),ByteArrayOutputStream(),length,"0".repeat(64)){}
  }
 }
}
