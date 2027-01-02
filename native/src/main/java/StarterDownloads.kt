package app.q04ti.shelf.compose

import android.content.Context
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.*
import java.io.*
import java.net.*
import java.security.MessageDigest
import java.util.zip.*

internal fun starterCatalog(ctx:Context)=starterLibrary(mergeClassics(demo(),
 JSONArray(ctx.assets.open("archive.json").bufferedReader().use{it.readText()}).objects()
)).getJSONArray("books").objects()

// Never infer ownership from an ISBN, a title, or an archive number alone.
internal fun JSONObject.isStarter(catalog:Map<String,JSONObject>):Boolean{
 val original=catalog[id()]?:return false
 return !linked() && str("paperText").isBlank() &&
  optInt("archiveId")==original.optInt("archiveId") &&
  str("title")==original.str("title") && str("author")==original.str("author")
}

internal fun changeStarters(db:JSONObject,catalog:List<JSONObject>,restore:Boolean):JSONObject{
 val originals=catalog.associateBy{it.id()}
 val books=db.getJSONArray("books").objects()
 val saved=db.optJSONObject("storedStarters")?.with()?:JSONObject()
 val next=if(restore){
  val existing=books.map{it.id()}.toSet()
  val missing=catalog.filter{it.id() !in existing}.map{saved.optJSONObject(it.id())?:it}
  books+missing
 }else books.filterNot{
  val remove=it.isStarter(originals)
  if(remove)saved.put(it.id(),it)
  remove
 }
 return db.with("books" to JSONArray(next),"storedStarters" to if(restore)JSONObject() else saved)
}

internal object StarterFiles{
 private val lock=Mutex()
 private const val mirror="https://raw.githubusercontent.com/shuaib-mk/bookshelf/0cb2dbb20696603a42abb63a4d3a8c5051d85979/native/src/main/assets/books/"
 private fun path(ctx:Context,id:Int)=File(ctx.noBackupFilesDir,"classics/$id.gz")
 fun size(ctx:Context,id:Int)=path(ctx,id).length()
 fun read(ctx:Context,id:Int):String{
  val file=path(ctx,id)
  if(!file.isFile)return ""
  return runCatching{GZIPInputStream(file.inputStream()).bufferedReader().use{it.readText()}}.getOrDefault("")
 }
 suspend fun remove(ctx:Context,ids:List<Int>)=withContext(Dispatchers.IO){
  lock.withLock{ids.forEach{val f=path(ctx,it);if(f.exists()&&!f.delete())throw IOException()}}
 }
 suspend fun download(ctx:Context,id:Int)=withContext(Dispatchers.IO){
  lock.withLock{
   if(read(ctx,id).isNotBlank())return@withLock
   val entry=JSONObject(ctx.assets.open("starter.json").bufferedReader().use{it.readText()}).getJSONArray(id.toString())
   val file=path(ctx,id)
   val dir=requireNotNull(file.parentFile)
   dir.mkdirs()
   val tmp=File(dir,"$id.part")
   try{
    for(host in listOf(mirror,"https://readvyn.vercel.app/classics/")){
     ensureActive()
     val conn=URL("$host$id.txt").openConnection() as HttpURLConnection
     try{
      conn.connectTimeout=6500
      conn.readTimeout=12000
      conn.useCaches=false
      if(conn.responseCode!=200)continue
      conn.inputStream.buffered().use{input->
       GZIPOutputStream(tmp.outputStream().buffered()).use{out->
        copyEdition(input,out,entry.getInt(0),entry.getString(1)){ensureActive()}
       }
      }
      ensureActive()
      if(!tmp.renameTo(file))throw IOException()
      return@withLock
     }catch(e:IOException){ensureActive()}finally{conn.disconnect()}
    }
    throw IOException("Cannot download edition")
   }finally{tmp.delete()}
  }
 }
}

internal fun copyEdition(input:InputStream,out:OutputStream,length:Int,hash:String,checkActive:()->Unit){
 val digest=MessageDigest.getInstance("SHA-256")
 val buffer=ByteArray(32768)
 var count=0
 while(true){
  checkActive()
  val n=input.read(buffer)
  if(n<0)break
  count+=n
  if(count>length)throw IOException()
  digest.update(buffer,0,n)
  out.write(buffer,0,n)
 }
 if(count!=length||digest.digest().joinToString(""){"%02x".format(it)}!=hash)throw IOException()
}

internal class StarterTransfer {
 var visible by mutableStateOf(false)
 var ready by mutableStateOf(false)
  private set
 var failed by mutableStateOf(false)
  private set
 var attempt by mutableIntStateOf(0)
  private set
 fun retry(){failed=false;attempt++}
 suspend fun fetch(download:suspend ()->Unit){
  try{
   download()
   currentCoroutineContext().ensureActive()
   ready=true
  }catch(e:CancellationException){throw e}
  catch(e:Exception){currentCoroutineContext().ensureActive();failed=true;visible=true}
 }
}

@Composable internal fun starterTransfer(book:JSONObject):StarterTransfer?{
 val id=book.optInt("archiveId")
 if(id<=0||book.linked()||book.str("paperText").isNotBlank())return null
 val ctx=LocalContext.current.applicationContext
 val transfer=remember(book.id(),id){StarterTransfer()}
 // Cached editions should open without flashing a download indicator.
 LaunchedEffect(transfer,transfer.ready){
  if(!transfer.ready){delay(160);transfer.visible=true}
 }
 LaunchedEffect(transfer,transfer.attempt){
  transfer.fetch{StarterFiles.download(ctx,id)}
 }
 return transfer.takeUnless{it.ready}
}

internal fun starterTextIds(books:List<JSONObject>)=books.map{it.optInt("archiveId")}.filter{it>0}.distinct()

@Composable internal fun StarterStorage(lib:Library,book:JSONObject?=null){
 val ctx=LocalContext.current.applicationContext
 val id=book?.optInt("archiveId")?:0
 if(book!=null&&(id<=0||book.linked()||book.str("paperText").isNotBlank()))return
 val catalog by produceState(emptyList<JSONObject>()){value=withContext(Dispatchers.IO){starterCatalog(ctx)}}
 if(catalog.isEmpty())return
 val originals=remember(catalog){catalog.associateBy{it.id()}}
 val current=lib.books.filter{it.isStarter(originals)}
 val missing=catalog.count{original->lib.books.none{it.id()==original.id()}}
 val ids=remember(catalog,id){if(book==null)catalog.map{it.optInt("archiveId")}.filter{it>0}.distinct() else listOf(id)}
 val scope=rememberCoroutineScope()
 var revision by remember{mutableIntStateOf(0)}
 val sizes by produceState<Map<Int,Long>?>(null,revision,ids){
  value=withContext(Dispatchers.IO){ids.associateWith{StarterFiles.size(ctx,it)}}
 }
 val files=sizes?:return
 val bytes=files.values.sum()
 val targets=if(book==null)starterTextIds(current) else ids
 val pending=targets.filter{(files[it]?:0L)==0L}
 var job by remember{mutableStateOf<Job?>(null)}
 var message by remember{mutableStateOf("")}
 var confirm by remember{mutableStateOf("")}
 fun runTask(work:suspend ()->Unit){
  if(job!=null)return
  val next=scope.launch(start=CoroutineStart.LAZY){
   try{work()}catch(e:CancellationException){message="Stopped. Completed downloads are kept.";throw e}
   catch(e:Exception){message="Couldn’t finish. Check your storage and connection."}
   finally{revision++;job=null}
  }
  job=next
  next.start()
 }
 if(book==null)Hint("${current.size} starter books · ${targets.size-pending.size} of ${targets.size} text files offline · ${"%.1f".format(bytes/1e6)} MB on this device")
 if(message.isNotBlank())Hint(message)
 if(job!=null){
  TextButton({job?.cancel()}){Text("Stop")}
  return
 }
 if(book==null && current.isNotEmpty() && pending.isNotEmpty())Hint("Keep this section open during download. You can stop and resume later.")
 if(pending.isNotEmpty() && (book!=null||current.isNotEmpty()))TextButton({runTask{
  var failed=0
  for((index,n) in pending.withIndex()){
   currentCoroutineContext().ensureActive()
   message="Downloading ${index+1} of ${pending.size}…"
   try{StarterFiles.download(ctx,n)}catch(e:IOException){failed++;if(failed>=3)break}
  }
  message=if(failed==0)"Ready offline." else "Some downloads failed. Retry to resume."
 }}){Text(if(book==null)"Download all for offline reading" else "Download for offline reading")}
 if(bytes>0)TextButton({confirm="files"}){Text(if(book==null)"Remove offline downloads" else "Remove offline copy")}
 if(book==null){
  if(current.isNotEmpty())TextButton({
   if(lib.data.optLong("timerStart")>0 || lib.data.optLong("elapsed")>0)
    message="Log your reading session before clearing the shelf."
   else confirm="clear"
  }){Text("Clear starter shelf")}
  if(missing>0)TextButton({lib.save(changeStarters(lib.data,catalog,true));message="Starter entries restored."}){Text("Restore starter books ($missing)")}
 }
 if(confirm.isNotEmpty()){
  val clear=confirm=="clear"
  ShelfDialog(onDismissRequest={confirm=""},title={Text(if(clear)"Clear starter shelf?" else "Remove offline copies?")},
   text={Text(if(clear)"Remove ${current.size} starter entries and their offline downloads. Your imports, notes and progress stay saved. Restore the entries here anytime."
    else "Only downloaded starter text will be removed. Read again with an internet connection.")},
   dismissButton={DialogAction({confirm=""}){Text("Cancel")}},
   confirmButton={DialogAction({
    confirm=""
    val removing=if(clear)current.map{it.optInt("archiveId")}.filter{it>0} else ids
    runTask{
     message="Removing downloads…"
     StarterFiles.remove(ctx,removing)
     if(clear){
      lib.save(changeStarters(lib.data,catalog,false))
      if(current.any{it.id()==lib.selected})lib.selected=""
     }
     message=if(clear)"Starter shelf cleared." else "Offline copies removed."
    }
   }){Text("Remove")}})
 }
}
