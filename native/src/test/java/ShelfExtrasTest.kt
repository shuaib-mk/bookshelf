package app.q04ti.shelf.compose

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ShelfExtrasTest {
 @Test fun newEntriesAreNotLimitedToFirstHundred(){
  val rows=JSONArray()
  repeat(650){i->
   rows.put(JSONObject().put("id","new-$i").put("type",if(i%2==0)"decor" else "finish")
    .put("name","Shelf item $i").put("sha256","a".repeat(64)))
  }
  rows.put(rows.get(0))
  rows.put(JSONObject().put("id","../outside"))
  val catalog=extras(rows.toString())
  assertEquals(650,catalog.size)
  assertEquals("new-649",catalog.last().id)
  assertEquals(325,catalog.count{it.type=="finish"})
  assertTrue(extras("[]").isEmpty())
 }
}
