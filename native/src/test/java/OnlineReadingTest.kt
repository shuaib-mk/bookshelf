package app.q04ti.shelf.compose

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import org.junit.Test
import org.junit.Assert.*

class OnlineReadingTest {
 @Test fun deliversBeforeEofAndPreservesText()=runBlocking {
  val source="كتاب عربي\n\nEnglish text ".repeat(5000)
  val reader=source.reader()
  val blocks=mutableListOf<String>()
  readBlocks(reader){blocks.add(it)}
  assertTrue(blocks.size>5)
  assertEquals(source,blocks.joinToString(""))
 }
 @Test fun splitsLongRunsWithoutBreakingEmoji()=runBlocking {
  val source="a"+"😀".repeat(9000)
  readBlocks(source.reader()){assertFalse(it.last().isHighSurrogate())}
 }
 @Test fun stopsWhenPreviewCloses()=runBlocking {
  val reader="x".repeat(100000).reader()
  val job=launch{readBlocks(reader){cancel()}}
  job.join()
  assertTrue(job.isCancelled)
  assertEquals(120,reader.read())
 }
 @Test fun lateTurnKeepsNewTextAndNeverMutatesOriginal()=runBlocking {
  val original=JSONObject().put("id","session")
  val live=OnlineSession(null,{""},original)
  live.requested=Int.MAX_VALUE
  live.stream(flowOf("First","Second"))
  live.update(original.with("paperOffset" to 5,"paperText" to "First"))
  assertEquals("First\n\nSecond",live.book.str("paperText"))
  assertEquals(5,live.book.getInt("paperOffset"))
  assertEquals(1,original.length())
 }
 @Test fun reconnectSkipsPublishedText()=runBlocking {
  val live=OnlineSession(null,{""},JSONObject())
  live.requested=Int.MAX_VALUE
  live.stream(flow{emit("First");emit("Second");throw ArchiveProblem("Disconnected")})
  assertFalse(live.complete)
  assertEquals("Disconnected",live.error)
  live.stream(flowOf("First","Second","Third"))
  assertTrue(live.complete)
  assertEquals("First\n\nSecond\n\nThird",live.book.str("paperText"))
 }
 @Test fun waitsForReadingBeforeFetchingMore()=runBlocking {
  val live=OnlineSession(null,{""},JSONObject())
  val job=launch{live.stream(flowOf("First","Second"))}
  withTimeout(3000){while(live.book.str("paperText").isEmpty())yield()}
  assertEquals("First",live.book.str("paperText"))
  assertFalse(live.complete)
  job.cancelAndJoin()
 }
}
