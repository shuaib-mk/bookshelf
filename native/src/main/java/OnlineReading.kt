package app.q04ti.shelf.compose

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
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

@Composable internal fun OnlineReading(settings:JSONObject,title:String,url:String?,page:suspend ()->String={""}){
 var open by remember(title,url){mutableStateOf(false)}
 Button({open=true}){Text("Read online")}
 if(!open)return
 Dialog({open=false},properties=DialogProperties(usePlatformDefaultWidth=false)){
  val dark=settings.optBoolean("nightPaper")
  val ink=if(dark)Color.White else Color(0xff222222)
  val blocks=remember{mutableStateListOf<String>()}
  val scroll=rememberLazyListState()
  var error by remember{mutableStateOf("")}
  var retry by remember{mutableIntStateOf(0)}
  var done by remember{mutableStateOf(false)}
  var point by remember{mutableIntStateOf(settings.optInt("fontSize",17).coerceIn(14,32))}
  LaunchedEffect(retry){
   error=""
   try{
    onlineBlocks(url,page).drop(blocks.size).collect{block->
     blocks.add(block)
     val index=blocks.lastIndex
     snapshotFlow{scroll.layoutInfo.visibleItemsInfo.lastOrNull()?.index?:0}.first{it>=index-1}
    }
    done=true
   }catch(e:Exception){ensureActive();error=e.messageForReader()}
  }
  Surface(Modifier.fillMaxSize(),color=if(dark)bg else Color(0xffebe4d4),contentColor=ink){
   Column(Modifier.safeDrawingPadding()){
    Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
     Text(title,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
     TextButton({point=(point-1).coerceAtLeast(14)}){Text("A−",color=ink)}
     TextButton({point=(point+1).coerceAtMost(32)}){Text("A+",color=ink)}
     TextButton({open=false}){Text("Close",color=ink)}
    }
    LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=scroll,contentPadding=PaddingValues(20.dp)){
     items(blocks.size){i->Text(blocks[i],fontFamily=serif,fontSize=point.sp,lineHeight=(point*1.48f).sp,modifier=Modifier.padding(bottom=8.dp))}
     item{
      if(error.isNotEmpty()){Text(error);Button({retry++}){Text("Retry")}}
      else if(!done)LinearProgressIndicator(Modifier.fillMaxWidth(),color=muted)
      else Text("End of text")
     }
    }
    Text("Online · Reading progress isn’t saved",Modifier.align(Alignment.CenterHorizontally).padding(10.dp),fontSize=12.sp)
   }
  }
 }
}
