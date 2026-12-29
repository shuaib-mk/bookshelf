package app.q04ti.shelf.compose

import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import org.json.JSONArray
import org.json.JSONObject

// An isolated overflow fixture for the QA package.
class InteractionChecks:Instrumentation(){
 override fun onCreate(args:Bundle?){super.onCreate(args);start()}
 override fun onStart(){
  val ctx=targetContext
  check(ctx.packageName=="app.q04ti.shelf.compose.uitest")
  val activity=startActivitySync(Intent(ctx,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("tab",1)) as MainActivity
  lateinit var prior:JSONObject
  runOnMainSync{
   val lib=ViewModelProvider(activity)[Library::class.java]
   prior=lib.data
   val subset=lib.books.filterNot{it.id().startsWith("qa-")}.take(3)
   val base=lib.slots("",subset).filter{it.ids.isNotEmpty()||it.decor=="studio:pothos"}
   val layouts=JSONObject().put("All books",JSONObject().put("items",JSONArray(base.map{it.json()})))
   lib.save(lib.data.with("books" to JSONArray(subset),"layouts" to layouts,"motionMs" to 550),true)
  }
  SystemClock.sleep(3300)
  runOnMainSync{
   val lib=ViewModelProvider(activity)[Library::class.java]
   val id="qa-"+System.currentTimeMillis()
   val extra=lib.books.first().with("id" to id,"title" to "Field notes","archiveId" to 0,"paperText" to "The last page.")
   val list=lib.slots("",lib.books)+Slot(id,listOf(id),rowStart=true)
   val layouts=lib.data.getJSONObject("layouts").with("All books" to JSONObject().put("items",JSONArray(list.map{it.json()})))
   lib.save(lib.data.with("books" to JSONArray(lib.books+extra),"layouts" to layouts))
  }
  SystemClock.sleep(3600)
  runOnMainSync{ViewModelProvider(activity)[Library::class.java].save(prior,true)}
  SystemClock.sleep(900)
  finish(0,Bundle())
 }
}
