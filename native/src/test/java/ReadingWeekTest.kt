package app.q04ti.shelf.compose

import java.time.LocalDate
import org.json.*
import org.junit.Assert.*
import org.junit.Test

class ReadingWeekTest {
 private val start=LocalDate.of(2025,12,29)
 private fun session(i:Long,id:String,s:Int)=JSONObject().with("id" to id,"date" to start.plusDays(i).toString(),"seconds" to s,"pages" to 4)
 @Test fun separatesWeeksAndCountsRereads(){
  val book=JSONObject().with("finished" to "2026-01-04","reads" to JSONArray().put(JSONObject().with("finished" to "2025-12-29")))
  val week=readingWeek(start,listOf(session(-1,"a",90),session(0,"b",120),session(6,"b",240),session(7,"c",300),session(1,"a",345)),listOf(book))
  assertEquals(705L,week.total)
  assertEquals(90L,week.previous)
  assertEquals(2,week.finished)
  assertEquals(12,week.pages)
  assertEquals("b",week.ranking.first().key)
 }
 @Test fun untimedDaysDoNotInventMinutes(){
  val day=JSONObject().with("date" to start.toString(),"readerDay" to true,"id" to "b")
  val week=readingWeek(start,listOf(day),emptyList())
  assertEquals(0L,week.total)
  assertEquals(1,week.days.first().size)
  assertEquals(listOf(1,0,0,0,0,0,0),week.counts)
  assertEquals(7,week.days.size)
  assertTrue(week.days.last().isEmpty())
 }
}
