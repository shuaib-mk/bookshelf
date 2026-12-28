package app.q04ti.shelf.compose

import kotlinx.coroutines.*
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
}
