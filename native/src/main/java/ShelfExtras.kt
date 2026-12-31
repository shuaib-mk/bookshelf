package app.q04ti.shelf.compose

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

internal data class ShelfExtra(val id:String,val name:String,val type:String,val hash:String)
private val previews=Dispatchers.IO.limitedParallelism(3)
private val extraId=Regex("[a-z0-9-]{1,48}")
private val extraHash=Regex("[a-f0-9]{64}")
internal fun extras(text:String):List<ShelfExtra>{
 val list=JSONArray(text)
 return (0 until list.length()).mapNotNull{i->
  val row=list.optJSONObject(i)?:return@mapNotNull null
  ShelfExtra(row.str("id"),row.str("name").take(42),row.str("type"),row.str("sha256")).takeIf{
   it.id.matches(extraId) && it.name.isNotBlank() &&
    it.type in listOf("decor","finish") && it.hash.matches(extraHash)
  }
 }.distinctBy{it.id}
}

private fun fetchExtra(file:String,limit:Int,validate:(ByteArray)->Boolean):ByteArray{
 for(base in listOf("https://readvyn.vercel.app/extras/","https://raw.githubusercontent.com/shuaib-mk/bookshelf/main/website/extras/")){
  try{
   val http=URL(base+file).openConnection() as HttpURLConnection
   try{
    http.connectTimeout=4500
    http.readTimeout=8000
    http.instanceFollowRedirects=false
    if(http.responseCode!=200 || http.contentLength>limit)continue
    val bytes=http.inputStream.use{input->
     val output=java.io.ByteArrayOutputStream()
     val buffer=ByteArray(8192)
     while(true){
      val n=input.read(buffer)
      if(n<0)break
      require(output.size()+n<=limit)
      output.write(buffer,0,n)
     }
     output.toByteArray()
    }
    if(validate(bytes))return bytes
   }finally{http.disconnect()}
  }catch(_:Exception){}
 }
 error("Unavailable")
}

private fun ByteArray.picture(max:Int):Boolean{
 val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
 BitmapFactory.decodeByteArray(this,0,size,bounds)
 return bounds.outMimeType=="image/webp" && bounds.outWidth in 1..max && bounds.outHeight in 1..max
}

@Composable internal fun ExtrasButton(type:String,use:((String)->Unit)?=null){
 var show by remember{mutableStateOf(false)}
 val manage=type=="all"
 TextButton({show=true}){Text(if(manage)"Shelf extras" else if(type=="decor")"More decor" else "More shelves")}
 if(!show)return
 val dir=File(LocalContext.current.filesDir,"shelf-extras")
 val scope=rememberCoroutineScope()
 val apply by rememberUpdatedState(use)
 var pending by remember{mutableStateOf<String?>(null)}
 val busy=pending!=null
 val downloads=remember{mutableStateMapOf<String,Boolean>()}
 var message by remember{mutableStateOf("")}
 var entries by remember{mutableStateOf<List<ShelfExtra>?>(null)}
 LaunchedEffect(type){
  val cache=File(dir,"catalog.json")
  entries=withContext(Dispatchers.IO){runCatching{extras(cache.readText())}.getOrNull()}
  try{
   entries=withContext(Dispatchers.IO){
    dir.mkdirs()
    val data=fetchExtra("catalog.json",2_000_000){
     val text=it.decodeToString()
     extras(text).isNotEmpty() || JSONArray(text).length()==0
    }
    val tmp=File.createTempFile("catalog-", ".part",dir)
    try{tmp.writeBytes(data);tmp.renameTo(cache)}finally{tmp.delete()}
    extras(data.decodeToString())
   }
  }catch(e:Exception){ensureActive();message="Offline. Only saved downloads are available."}
 }
 val rows=remember(entries,type){entries?.filter{manage || it.type==type}.orEmpty()}
 ShelfDialog(scrollContent=false,onDismissRequest={show=false},title={Title(if(manage)"Shelf extras" else if(type=="decor")"Decor" else "Shelf finishes",22)},confirmButton={
  DialogAction({show=false}){Text("Close")}
 },text={
  Column(Modifier.fillMaxWidth()){
   if(message.isNotEmpty())Hint(message)
   if(entries==null && message.isEmpty())LinearProgressIndicator()
   if(entries!=null && rows.isEmpty())Hint("No matching extras yet.")
   // The dialog supplies a finite viewport. Only this list scrolls.
   LazyColumn(Modifier.weight(1f,fill=false)){
    items(rows,key={it.id}){entry->
    val file=File(dir,entry.hash+".webp")
    val saved=downloads[entry.hash] ?: remember(entry.hash){file.isFile}
    val preview by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,entry,saved){
     value=withContext(previews){
      runCatching{
       val data=if(saved)file.readBytes() else fetchExtra(entry.id+"-preview.webp",65536){it.picture(320)}
       BitmapFactory.decodeByteArray(data,0,data.size,BitmapFactory.Options().apply{inSampleSize=if(saved)8 else 1}).asImageBitmap()
      }.getOrNull()
     }
    }
    Row(verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.size(72.dp)){
      preview?.let{Image(it,null,Modifier.fillMaxSize())}
      if(pending==entry.hash)LinearProgressIndicator(Modifier.align(Alignment.BottomCenter).fillMaxWidth())
     }
     Column(Modifier.weight(1f).padding(start=10.dp)){
      Text(entry.name)
      if(manage)Hint(if(saved)"Downloaded" else if(entry.type=="decor")"Studio · More decor" else "Shelf appearance · More shelves")
      if(!manage || !saved)
      TextButton({
       if(busy)return@TextButton
       pending=entry.hash
       message=""
       scope.launch{
        try{
         val data=withContext(Dispatchers.IO){
          fun valid(bytes:ByteArray)=bytes.picture(2048) && java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}==entry.hash
          val local=if(file.isFile)file.readBytes().takeIf(::valid) else null
          val bytes=local?:fetchExtra(entry.id+".webp",2000000,::valid)
          val result=if(manage)null else {
          val image=requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
          if(type=="decor")encodeDecoration(image) else photoData(image)
          }
          if(local==null){
           val tmp=File.createTempFile("item-", ".part",dir)
           try{tmp.writeBytes(bytes);check(tmp.renameTo(file))}finally{tmp.delete()}
          }
          result
         }
         downloads[entry.hash]=true
         if(data!=null){show=false;apply?.invoke(data)}
        }catch(e:Exception){ensureActive();message="Could not load this item. Try again."}
        finally{pending=null}
       }
      },enabled=!busy){Text(if(manage)"Download" else if(saved)"Use" else "Download & use")}
      if(saved)TextButton({if(file.delete() || !file.exists())downloads[entry.hash]=false else message="Could not remove download. Try again."},enabled=!busy){Text("Remove download")}
     }
    }
   }}
  }
 })
}
