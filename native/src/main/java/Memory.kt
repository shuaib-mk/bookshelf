package app.q04ti.shelf.compose

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.*
import org.json.*
import java.time.LocalDate
import kotlin.math.*

internal const val anthologyId="personal-anthology"
internal data class Passage(val book:String,val title:String,val text:String,val offset:Int=-1,val date:String="",val surrounding:String="")
internal fun excerpt(text:String,mark:JSONObject):String{
 if(mark.str("kind")=="Sticky")return mark.str("text")
 if(mark.str("kind")!="Highlight"||text.isEmpty())return ""
 val p=mark.optJSONArray("points")?:return ""
 val points=(0 until p.length()).mapNotNull{p.optJSONArray(it)?.optInt(0)}.filter{it in 0..text.length}
 var a=points.minOrNull()?:return ""
 var b=points.maxOrNull()?:return ""
 while(a>0&&text[a-1].isLetterOrDigit())a--
 while(b<text.length&&text[b].isLetterOrDigit())b++
 return text.substring(a,b).trim()
}
internal fun passages(ctx:android.content.Context,db:JSONObject):List<Passage>{
 val notes=db.getJSONArray("notes").objects().groupBy{it.id()}
 return buildList {
 for(b in db.getJSONArray("books").objects()){
 if(b.id()==anthologyId)continue
 fun addText(s:String,at:Int=-1,date:String="",context:String=""){
 if(s.isNotBlank())add(Passage(b.id(),b.str("title"),s,at,date,context))
 }
 for(n in notes[b.id()].orEmpty())addText(n.str("text"),date=n.str("date"))
 val marks=b.optJSONArray("marks")?.objects().orEmpty()
 if(marks.isNotEmpty()){
 val source=b.str("paperText").ifBlank{if(b.optInt("archiveId")>0)runCatching{
 ctx.assets.open("books/"+b.optInt("archiveId")+".txt").bufferedReader().use{it.readText()}
 }.getOrDefault("") else ""}
 for(m in marks){
 val at=m.optInt("at",-1)
 val fragment=if(at in source.indices)source.substring(max(0,at-200),min(source.length,at+500)) else ""
 addText(excerpt(source,m),at,context=fragment)
 }
 }
 addText(b.str("lastLetter"),date=b.str("finished"))
 }
 }.distinctBy{it.book to it.text}
}
internal fun anthology(db:JSONObject,entries:List<Passage>):JSONObject{
 val books=db.getJSONArray("books").objects()
 val old=books.find{it.id()==anthologyId}?:JSONObject()
 val contributors=entries.map{it.book}.toSet()
 val tones=books.filter{it.id() in contributors}.map{it.str("color")}.filter{it.isNotBlank()}.distinct()
 val body=entries.sortedBy{it.date}.joinToString("\n\n\n"){it.title+if(it.date.isBlank())"\n\n"+it.text else "   ·   "+it.date+"\n\n"+it.text}
 return old.with("id" to anthologyId,"title" to "Your Anthology","author" to db.str("readerName").ifBlank{"Personal collection"},
 "paperText" to body.ifBlank{"Save a highlight or a note to begin."},"total" to max(1,(body.length+699)/700),
 "bands" to JSONArray(tones),"color" to (tones.firstOrNull()?:"#365673"),"status" to old.str("status").ifBlank{states[0]},"shelf" to "Personal")
}
private val words=Regex("""[\p{L}]{4,}""")
private val common="this that there their they would should have from with which what were been could more than some about when then your into only will like them said very after such where himself herself".split(" ").toSet()
internal fun terms(s:String)=words.findAll(s.lowercase()).map{it.value}.filterNot{it in common}.toSet()
internal fun connections(s:String,entries:List<Passage>,id:String):List<Passage>{
 val keys=terms(s)
 return entries.filter{it.book!=id}.map{p->p to terms(p.text).intersect(keys).sumOf{it.length.coerceAtMost(10)}}
 .filter{it.second>=7}.sortedByDescending{it.second}.take(6).map{it.first}
}

// Keep small, local shelf states. Never copy book files, notes or photos into the timeline.
internal fun shelfFrame(db:JSONObject,now:Long):JSONObject{
 val rows=db.getJSONArray("books").objects().map{book->
 val row=JSONObject()
 for(k in listOf("id","restored","polish","corners","edgeTone","wearRate","page","total","status","color","face","progressText","turns","binding","spineMaterial","spineTexture","shelf","shelves","finished","furthest","aging","title","author","archiveId","height","format"))
 if(book.has(k))row.put(k,book.get(k))
 row.put("furthest",book.optDouble("furthest",0.0)).put("turns",book.optInt("turns")).put("progressText",book.optDouble("progressText",0.0)).put("aging",book.optBoolean("aging"))
 row
 }
 return JSONObject().with("time" to now,"books" to JSONArray(rows),"layouts" to (db.optJSONObject("layouts")?:JSONObject()),
 "shelfFinishes" to JSONObject().apply{
 db.optJSONObject("shelfFinishes")?.let{styles->styles.keys().forEach{key->
 styles.optJSONObject(key)?.let{style->put(key,style.with("image" to "","photoHash" to style.str("image").hashCode()))}
 }}
 },"deskLamp" to db.optBoolean("deskLamp"),"wood" to db.str("wood"),"face" to db.optBoolean("face"))
}
internal fun recordFrame(previous:JSONObject,next:JSONObject,now:Long):JSONObject{
 val history=previous.optJSONArray("timeline")?.objects().orEmpty()
 if(previous.optJSONArray("books")===next.optJSONArray("books")&&
 previous.optJSONObject("layouts")===next.optJSONObject("layouts")&&
 previous.optJSONObject("shelfFinishes")===next.optJSONObject("shelfFinishes")&&
 previous.str("wood")==next.str("wood")&&previous.optBoolean("face")==next.optBoolean("face")&&
 previous.optBoolean("deskLamp")==next.optBoolean("deskLamp"))return next
 val before=shelfFrame(previous,now)
 val after=shelfFrame(next,now)
 if(before.toString()==after.toString())return next
 val frames=history.toMutableList()
 if(frames.isEmpty())frames.add(before)
 if(frames.size>1 && now-frames.last().optLong("time") in 0L..59999L &&
 previous.optJSONObject("layouts")===next.optJSONObject("layouts") &&
 previous.getJSONArray("books").length()==next.getJSONArray("books").length())frames.removeAt(frames.lastIndex)
 frames.add(after)
 val archive=frames.dropLast(90).asReversed().distinctBy{
 java.time.YearMonth.from(java.time.Instant.ofEpochMilli(it.optLong("time")).atZone(java.time.ZoneOffset.UTC))
 }.take(60).asReversed()
 return next.with("timeline" to JSONArray(archive+frames.takeLast(90)))
}
