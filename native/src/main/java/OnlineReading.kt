package app.q04ti.shelf.compose

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.unit.*

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import java.io.Reader
import java.net.HttpURLConnection
import java.net.URL

internal suspend fun readBlocks(reader:Reader,emit:suspend (String)->Unit){
 val buffer=CharArray(4096)
 val pending=StringBuilder()
 var sent=false
 while(true){
  currentCoroutineContext().ensureActive()
  val n=reader.read(buffer,0,4096-pending.length)
  if(n<0)break
  pending.append(buffer,0,n)
  if(pending.length<4096)continue
  val paragraph=pending.lastIndexOf("\n\n")
  val cut=if(paragraph>=2048)paragraph+2 else pending.indexOfLast{it.isWhitespace()}.takeIf{it>=2048}?.plus(1)
    ?:if(pending.last().isHighSurrogate())pending.length-1 else pending.length
  val part=pending.substring(0,cut)
  pending.delete(0,cut)
  if(part.isNotBlank()){emit(part);sent=true}
 }
 if(pending.isNotBlank())emit(pending.toString())
 else if(!sent)throw ArchiveProblem("No readable text in this edition.")
}

private fun onlineBlocks(url:String?,page:suspend ()->String)=flow<String>{
 if(url==null){page().reader().use{readBlocks(it){block->emit(block)}};return@flow}
 val c=URL(url).openConnection() as HttpURLConnection
 c.connectTimeout=9000;c.readTimeout=15000;c.useCaches=false
 c.setRequestProperty("User-Agent","Readify/1.0 (Android book reader)")
 try{
  if(c.responseCode!=200||c.contentType.orEmpty().startsWith("text/html",true))
   throw ArchiveProblem("Public text unavailable. Try another edition.")
  c.inputStream.bufferedReader(Charsets.UTF_8).use{reader->
   readBlocks(reader){block->emit(block)}
  }
 }finally{c.disconnect()}
}.map{decodeArchive(it).body}.buffer(0).flowOn(Dispatchers.IO)

// A session owns only transient reader state. It never inserts a library row.
internal class OnlineSession(val url:String?,val page:suspend ()->String,initial:JSONObject){
 var cover:android.graphics.Bitmap?=null
 var book by mutableStateOf(initial)
 var complete by mutableStateOf(false)
 var requested by mutableIntStateOf(0)
 var error by mutableStateOf("")
 var retry by mutableIntStateOf(0)
 private var blocks=0

 fun update(next:JSONObject){
  // A gesture can finish after the next batch has arrived.
  book=next.with("paperText" to book.str("paperText"))
 }

 suspend fun stream(source:Flow<String> = onlineBlocks(url,page)){
  error=""
  val pending=StringBuilder()
  suspend fun publish(){
   if(pending.isEmpty())return
   val old=book.str("paperText")
   val text=withContext(Dispatchers.Default){if(old.isEmpty())pending.toString() else old+"\n\n"+pending}
   book=book.with("paperText" to text)
   pending.clear()
  }
  val resume=blocks
  var accepted=blocks
  try{
   source.drop(resume).collect{block->
    if(pending.isNotEmpty())pending.append("\n\n")
    pending.append(block)
    accepted++
    val length=book.str("paperText").length
    if(length==0||pending.length>=length.coerceIn(12000,96000)){
     publish()
     blocks=accepted
     val end=book.str("paperText").length
     snapshotFlow{requested}.first{it>=end}
    }
   }
   publish()
   blocks=accepted
   complete=true
  }catch(e:Exception){
   currentCoroutineContext().ensureActive()
   publish()
   blocks=accepted
   error=e.messageForReader()
  }
 }
}

internal val onlineLaunch=staticCompositionLocalOf<(OnlineSession)->Unit>{error("Missing reader host")}

@Composable internal fun OnlineReading(title:String,author:String,language:String,cover:android.graphics.Bitmap?,url:String?,page:suspend ()->String={""}){
 val launch=onlineLaunch.current
 Button({
  val book=JSONObject().with("id" to uid(),"title" to title,"author" to author,"language" to language,
   "color" to palette[(title.hashCode() and Int.MAX_VALUE)%palette.size],"format" to "Ebook")
  launch(OnlineSession(url,page,book).also{it.cover=cover})
 }){Text("Read online")}
}

@Composable internal fun OnlineHost(lib:Library,content:@Composable ()->Unit){
 var session by remember{mutableStateOf<OnlineSession?>(null)}
 val launch=remember{{next:OnlineSession->lib.supportEligible=false;session=next}}
 Box(Modifier.fillMaxSize()){
  CompositionLocalProvider(onlineLaunch provides launch){content()}
  session?.let{live->key(live){
   val motion=remember{ReadingMotion()}
   var prepared by remember{mutableStateOf(false)}
   LaunchedEffect(live){
    val image=withContext(Dispatchers.Default){live.cover?.let{runCatching{photoData(it)}.getOrNull()}}
    if(image!=null)live.book=live.book.with("image" to image)
    live.cover=null
    prepared=true
   }
   LaunchedEffect(live.retry){live.stream()}
   val close:()->Unit={session=null}
   androidx.activity.compose.BackHandler{close()}
   Box(Modifier.fillMaxSize().background(bg).pointerInput(Unit){awaitPointerEventScope{while(true)awaitPointerEvent()}}){
    if(!prepared||live.book.str("paperText").isEmpty()){
     Column(Modifier.align(Alignment.Center),horizontalAlignment=Alignment.CenterHorizontally){
      if(live.error.isEmpty())CircularProgressIndicator()
      TextButton(close){Text("Close")}
     }
    }else CompositionLocalProvider(readingMotion provides motion){
     Reader(lib,live.book,live,close)
    }
    if(live.error.isNotEmpty())Surface(Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(12.dp),color=card){
     Column(Modifier.padding(12.dp)){
      Text(live.error)
      Row{
       TextButton({live.error="";live.retry++}){Text("Retry")}
       TextButton(close){Text("Close")}
      }
     }
    }
   }
  }}
 }
}
