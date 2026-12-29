package app.q04ti.shelf.compose

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.*
import java.time.LocalDate
import java.util.UUID

val states=listOf("Want to read","Currently reading","Finished","On hold","Abandoned")
val palette=listOf("#9a422b","#365673","#476455","#ab792f","#572f39","#2d6769","#70432b","#454052")
fun JSONArray.objects()=List(length()){getJSONObject(it)}
fun uid()=UUID.randomUUID().toString()
fun JSONObject.str(k:String)=optString(k,"")
fun JSONObject.id()=str("id")
fun JSONObject.with(vararg fields:Pair<String,Any>):JSONObject{
 val out=JSONObject()
 keys().forEach{out.put(it,get(it))}
 fields.forEach{out.put(it.first,it.second)}
 return out
}
fun demo():JSONObject{
 val books=JSONArray()
 listOf("The Secret Garden|Frances Hodgson Burnett|331","Pride and Prejudice|Jane Austen|432","Little Women|Louisa May Alcott|528","Emma|Jane Austen|474","Jane Eyre|Charlotte Brontë|532","Dracula|Bram Stoker|418","The Odyssey|Homer|541","Persuasion|Jane Austen|249").forEachIndexed{i,row->
 val (title,author,total)=row.split("|")
 books.put(JSONObject().with("id" to "sample$i","title" to title,"author" to author,"total" to total.toInt(),"page" to if(i==0)94 else 0,"status" to states[if(i==0)1 else 0],"color" to palette[i],"demo" to true,"shelf" to "Classics","format" to "Physical"))
 }
 return JSONObject().with("books" to books,"logs" to JSONArray(),"notes" to JSONArray(),"daily" to 30,"goal" to 20)
}
class Library(app:Application):AndroidViewModel(app){
 // Check before opening SQLite so upgrades leave existing readers alone.
 var supportEligible by mutableStateOf(false)
 var showGuide by mutableStateOf(!app.getDatabasePath("shelf.db").exists())
 var introduction by mutableStateOf(showGuide)
 private val startup=app.getSharedPreferences("readify_startup",0)
 var everyOpening by mutableStateOf(startup.getBoolean("everyOpening",false))
  private set
 fun chooseOpening(enabled:Boolean){
  everyOpening=enabled
  startup.edit().putBoolean("everyOpening",enabled).apply()
 }
 var afterOpening:Int?=null
 private val store=app.openOrCreateDatabase("shelf.db",0,null).apply{execSQL("CREATE TABLE IF NOT EXISTS state(id INTEGER PRIMARY KEY,data TEXT)")}
 private val writer=Mutex()
 private val timelineFile=android.util.AtomicFile(java.io.File(app.filesDir,"shelf-history.json"))
 private var frames:JSONArray?=null
 suspend fun history():List<JSONObject> = writer.withLock{withContext(Dispatchers.IO){
 loadFrames().objects()
 }}
 private fun loadFrames():JSONArray=frames?:runCatching{JSONArray(timelineFile.readFully().toString(Charsets.UTF_8))}.getOrDefault(JSONArray()).also{frames=it}
 suspend fun clearHistory()=writer.withLock{withContext(Dispatchers.IO){
 timelineFile.delete()
 frames=JSONArray()
 }}
 private fun capture(last:JSONObject,value:JSONObject){
 if(!value.optBoolean("keepTimeline",true))return
 val old=loadFrames()
 val new=recordFrame(last.with("timeline" to old),value,System.currentTimeMillis()).optJSONArray("timeline")?:return
 if(new===old)return
 val out=timelineFile.startWrite()
 try{out.write(new.toString().toByteArray());timelineFile.finishWrite(out);frames=new}
 catch(e:Exception){timelineFile.failWrite(out);throw e}
 }
 private val stateWriter=StateWriter()
 private val checkpoint=app.getSharedPreferences("last-page",0)
 private var loaded:JSONObject?=loadState(store,writer=stateWriter)
 var data by mutableStateOf(recoverProgress(loaded!!,checkpoint.getString("progress",null)))
 private set
 // Library writes replace arrays. Reuse their projections across settings and timer changes.
 private fun rows(key:String):State<List<JSONObject>>{
 val array=derivedStateOf(referentialEqualityPolicy()){data.getJSONArray(key)}
 return derivedStateOf{array.value.objects()}
 }
 val books by rows("books")
 val notes by rows("notes")
 val logs by rows("logs")
 var selected by mutableStateOf(data.str("timerId"))
 var command by mutableStateOf("")
 private var widgetJob:Job?=null
 private var bindingJob:Job?=null
 private fun refreshAnthology(previous:JSONObject,current:JSONObject){
 if(previous.optJSONArray("notes")===current.optJSONArray("notes") && previous.optJSONArray("books")===current.optJSONArray("books"))return
 val old=books.find{it.id()==anthologyId}?:return
 fun sources(db:JSONObject)=db.getJSONArray("books").objects().filter{it.id()!=anthologyId}.map{listOf(it.id(),it.str("title"),it.str("color"),it.optJSONArray("marks"),it.str("lastLetter"))}
 if(previous.optJSONArray("notes")===current.optJSONArray("notes") && sources(previous)==sources(current))return
 bindingJob?.cancel()
 bindingJob=viewModelScope.launch{
 delay(350)
 val list=withContext(Dispatchers.IO){passages(getApplication(),current)}
 val active=books.firstOrNull{it.id()==anthologyId}?:return@launch
 val fresh=anthology(data,list)
 if(active.str("paperText")!=fresh.str("paperText")||old.str("bands")!=fresh.str("bands"))update(fresh)
 }
 }
 var error by mutableStateOf("")
 var tab by mutableIntStateOf(1)
 val book by derivedStateOf{val id=selected;books.find{it.id()==id}?:books.find{it.str("status")==states[1]}?:books.firstOrNull()}
 var account by mutableStateOf<Cloud?>(null)
 var syncMessage by mutableStateOf("")
 private var cloudJob:Job?=null
 private var pendingSync:Job?=null
 private var retry=0
 private var backupJob:Job?=null
 var backupStatus by mutableStateOf("")
 fun scheduleBackup(snapshot:JSONObject){
 val ctx=getApplication<Application>()
 if(backupPrefs(ctx).getString("folder",null)==null)return
 backupPrefs(ctx).edit().putBoolean("pending",true).apply()
 backupJob?.cancel()
 backupJob=viewModelScope.launch{
 // Batch rapid changes, and avoid recompressing a whole library on each page.
 val since=System.currentTimeMillis()-backupPrefs(ctx).getLong("last",0L)
 delay(if(since in 0..60000)maxOf(4000L,60000L-since) else 4000L)
 runCatching{withContext(Dispatchers.IO){writeBackup(ctx,snapshot)}}.onSuccess{backupPrefs(ctx).edit().putBoolean("pending",false).apply();backupStatus="Backup saved"}.onFailure{if(it !is CancellationException)backupStatus="Backup failed. Check folder access and free space."}
 }
 }
 fun sync(){
 val connection=account?:return
 if(cloudJob?.isActive==true)return
 val previous=data
 cloudJob=viewModelScope.launch{
 syncMessage="Syncing…"
 runCatching{withContext(Dispatchers.IO){connection.sync(previous){snapshot->saveRollback(getApplication(),snapshot)}}}.onSuccess{
 if(account===connection&&data===previous){retry=0;save(it,true);syncMessage="Synced"}
 else if(account===connection)queueSync()
 }.onFailure{syncMessage=it.message?:"Sync failed";if(account===connection&&it is java.io.IOException&&retry<3){retry++;pendingSync?.cancel();pendingSync=viewModelScope.launch{delay(5000L*retry);sync()}}}
 }
 }
 init{
 if(data!==loaded)save(data,true) else if(backupPrefs(app).contains("folder")&&backupPrefs(app).getBoolean("pending",false))scheduleBackup(data)
 loaded=null
 if(!data.optBoolean("archive50Added")){
 val catalogue=JSONArray(app.assets.open("archive.json").bufferedReader().use{it.readText()}).objects()
 if(catalogue.size==50){
 val merged=mergeClassics(data,catalogue)
 save(if(showGuide)starterLibrary(merged) else merged,true)
 }
 }
 }
 fun queueSync(){if(account!=null){pendingSync?.cancel();pendingSync=viewModelScope.launch{delay(1800);sync()}}}
 fun save(incoming:JSONObject,importing:Boolean=false){
 val value=if(importing)incoming else versioned(data,incoming)
 if(!importing)queueSync()
 val last=data;data=value
 refreshAnthology(last,value)
 if(last.optLong("timerStart")!=value.optLong("timerStart")||last.optLong("elapsed")!=value.optLong("elapsed"))runCatching{schedule(getApplication(),value)}
 widgetJob?.cancel();widgetJob=viewModelScope.launch(Dispatchers.IO){delay(650);runCatching{refreshWidgets(getApplication(),value)}}
 viewModelScope.launch{
 writer.withLock{withContext(Dispatchers.IO){
 runCatching{stateWriter.write(store,value);scheduleBackup(value);runCatching{capture(last,value)};Unit}.onFailure{error="Storage unavailable. Export a backup."}
 }}
 }
 }
 fun update(b:JSONObject){
 val list=books.toMutableList()
 val i=list.indexOfFirst{it.id()==b.id()}
 if(i>=0){
 val old=list[i]
 preserveWear(old,b)
 if(old.optInt("paperOffset",-1)!=b.optInt("paperOffset",-1)||b.linked()&&old.optInt("page")!=b.optInt("page")){
 val id=uid()
 b.put("resumeId",id)
 checkpoint.edit().putString("progress",progressPoint(b,old).toString()).apply()
 }
 }
 if(i<0)list.add(0,b) else list[i]=b
 save(data.with("books" to JSONArray(list)))
 }
 fun log(b:JSONObject,p:Int,minutes:Int,stopTimer:Boolean=true,day:LocalDate=LocalDate.now(),seconds:Int=minutes*60){
 val finished=p>0&&p==b.optInt("total")
 val entry=JSONObject().with("done" to finished,"id" to b.id(),"date" to day.toString(),"round" to b.optInt("round",1),"seconds" to seconds,"minutes" to seconds/60,"pages" to maxOf(0,p-b.optInt("page")),"page" to p)
 val next=b.with("finished" to if(finished)day.toString() else "","page" to p,"status" to if(p>0&&p==b.optInt("total"))states[2] else states[1])
 preserveWear(b,next)
 val changed=data.with("books" to JSONArray(books.map{if(it.id()==b.id())next else it}),"logs" to JSONArray(listOf(entry)+logs))
 save(if(stopTimer&&(data.str("timerId").isBlank()||data.str("timerId")==b.id()))changed.with("timerStart" to 0L,"elapsed" to 0L,"timerId" to "") else changed)
 }
 fun remove(b:JSONObject){
 if(b.linked()){
 val ctx=getApplication<Application>()
 linkFile(ctx,b.id(),null)
 ctx.getSharedPreferences("epub-location",0).edit().remove(b.id()+"/index").remove(b.id()+"/y").apply()
 }
 fun other(items:List<JSONObject>)=JSONArray(items.filter{it.id()!=b.id()})
 val remaining=data.with("books" to other(books),"logs" to other(logs),"notes" to other(notes))
 save(if(data.str("timerId")==b.id())remaining.with("timerId" to "","timerStart" to 0L,"elapsed" to 0L) else remaining)
 selected=""
 }
 fun restore(root:JSONObject){
 for(k in listOf("books","notes","logs"))root.getJSONArray(k).objects()
 val list=root.getJSONArray("books").objects()
 require(list.all{it.id().isNotBlank()&&it.str("title").isNotBlank()}&&list.distinctBy{it.id()}.size==list.size)
 checkpoint.edit().clear().apply()
 save(root,true);selected=""
 }
}
fun photoData(bitmap:Bitmap):String {
 val scale=minOf(1f,1400f/maxOf(bitmap.width,bitmap.height))
 val small=Bitmap.createScaledBitmap(bitmap,maxOf(1,(bitmap.width*scale).toInt()),maxOf(1,(bitmap.height*scale).toInt()),true)
 val stream=java.io.ByteArrayOutputStream()
 small.compress(Bitmap.CompressFormat.JPEG,90,stream)
 return "data:image/jpeg;base64,"+Base64.encodeToString(stream.toByteArray(),Base64.NO_WRAP)
}
fun photo(s:String):Bitmap?=runCatching{
 if(!s.startsWith("data:"))return null
 val bytes=Base64.decode(s.substringAfter(","),Base64.DEFAULT)
 BitmapFactory.decodeByteArray(bytes,0,bytes.size)
}.getOrNull()


fun finishedIn(books:List<JSONObject>,year:Int):List<JSONObject> = books.flatMap{book->
 val dates=listOf(book.str("finished"))+book.optJSONArray("reads")?.objects().orEmpty().map{it.str("finished")}
 dates.filter{it.startsWith("$year-")}.map{book.with("finished" to it)}
}

fun JSONObject.readSeconds():Long = optLong("seconds",optLong("minutes")*60L).coerceAtLeast(0)
fun List<JSONObject>.readingMinutes()=(sumOf{it.readSeconds()}/60L).toInt()
fun List<JSONObject>.durationLabel():String {
 val seconds=sumOf{it.readSeconds()}
 val hours=seconds/3600
 val minutes=seconds/60%60
 return listOfNotNull(if(hours>0)"${hours}h" else null,if(minutes>0)"${minutes}m" else null,if(seconds%60>0||seconds==0L)"${seconds%60}s" else null).joinToString(" ")
}

fun preserveWear(old:JSONObject,next:JSONObject){
 fun peak(b:JSONObject)=maxOf(b.optDouble("furthest",0.0),b.optDouble("progressText",0.0),if(b.optInt("total")>0)b.optInt("page").toDouble()/b.optInt("total") else 0.0)
 next.put("furthest",maxOf(peak(old),peak(next)).coerceIn(0.0,1.0))
}

// Use horizontal travel only. A steep diagonal should not lower the threshold.
fun commitTurn(fraction:Float,speedDp:Float):Boolean =
    (fraction>=.27f && speedDp> -450f) || (fraction>=.14f && speedDp>=720f)

fun JSONObject.linked()=str("documentType") in listOf("PDF","EPUB")
fun JSONObject.readable()=linked()||str("paperText").isNotBlank()||optInt("archiveId")>0
fun mergeClassics(original:JSONObject,editions:List<JSONObject>):JSONObject{
 if(original.optBoolean("archive50Added"))return original
 val list=original.getJSONArray("books").objects().toMutableList()
 for(edition in editions){
 val existing=list.indexOfFirst{it.id()==edition.id()||it.optInt("archiveId")==edition.optInt("archiveId")||
 (it.id().startsWith("sample")&&it.str("title").equals(edition.str("title"),true)&&it.str("author").equals(edition.str("author"),true)&&it.str("paperText").isBlank())}
 if(existing<0)list.add(edition)
 else{
 val book=list[existing]
 val shelves=(book.optJSONArray("shelves")?.strings().orEmpty()+"Internet Archive").distinct()
 val updated=book.with("shelves" to JSONArray(shelves),"archiveId" to edition.optInt("archiveId"),"archiveKey" to edition.str("archiveKey"),"archiveStart" to edition.optInt("paperOffset"),"demo" to false)
 if(!book.readable())updated.put("paperOffset",edition.optInt("paperOffset"))
 list[existing]=updated
 }
 }
 return original.with("books" to JSONArray(list),"archive50Added" to true)
}

internal fun JSONObject.recordReadingDay(day:LocalDate=LocalDate.now()):JSONObject {
 val dates=optJSONArray("readerDays")?.strings().orEmpty()
 if(day.toString() in dates)return this
 return with("readerDays" to JSONArray(dates+day.toString()))
}

// Combine digital turns and manual sessions in the view only. A page
// already entered manually must not count twice or modify the user's log.
internal fun JSONObject.readingActivity():List<JSONObject>{
 val sessions=getJSONArray("logs").objects().filter{it.readSeconds()>0||it.optInt("pages")>0||it.optBoolean("done")}
 val logged=sessions.groupingBy{it.id() to it.str("date")}.fold(0){sum,l->sum+l.optInt("pages").coerceAtLeast(0)}
 return sessions+getJSONArray("books").objects().flatMap{book->
 val digital=book.optJSONObject("readPages")
 book.optJSONArray("readerDays")?.strings().orEmpty().mapNotNull{date->
 val entered=logged[book.id() to date]
 val remaining=((digital?.optInt(date)?:0)-(entered?:0)).coerceAtLeast(0)
 if(entered!=null&&remaining==0)null else
 JSONObject().with("id" to book.id(),"date" to date,"readerDay" to true,"pages" to remaining)
 }
 }
}

internal fun JSONObject.applyReadingStatus(status:String,today:LocalDate=LocalDate.now()):JSONObject {
 val previous=str("status")
 put("status",status)
 if(previous!=status&&status==states[1]&&str("started").isBlank())put("started",today.toString())
 if(status==states[2]){
 if(str("finished").isBlank())put("finished",today.toString())
 if(optInt("total")>0)put("page",optInt("total"))
 }else if(previous==states[2])put("finished","")
 return this
}
