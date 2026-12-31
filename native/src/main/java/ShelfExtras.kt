package app.q04ti.shelf.compose

import android.graphics.BitmapFactory
import androidx.compose.foundation.*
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
internal fun extras(text:String):List<ShelfExtra>{
 val list=JSONArray(text)
 return (0 until minOf(100,list.length())).mapNotNull{i->
  val row=list.optJSONObject(i)?:return@mapNotNull null
  ShelfExtra(row.str("id"),row.str("name").take(42),row.str("type"),row.str("sha256")).takeIf{
   it.id.matches(Regex("[a-z0-9-]{1,48}")) && it.name.isNotBlank() &&
    it.type in listOf("decor","finish") && it.hash.matches(Regex("[0-9a-f]{64}"))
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
 var busy by remember{mutableStateOf(false)}
 var message by remember{mutableStateOf("")}
 var entries by remember{mutableStateOf<List<ShelfExtra>?>(null)}
 LaunchedEffect(type){
  val cache=File(dir,"catalog.json")
  entries=withContext(Dispatchers.IO){runCatching{extras(cache.readText())}.getOrNull()}
  try{
   entries=withContext(Dispatchers.IO){
    dir.mkdirs()
    val data=fetchExtra("catalog.json",65536){extras(it.decodeToString()).isNotEmpty()}
    cache.writeBytes(data)
    extras(data.decodeToString())
   }
  }catch(e:Exception){ensureActive();message="Offline. Only saved downloads are available."}
 }
 ShelfDialog(onDismissRequest={show=false},title={Title(if(manage)"Shelf extras" else if(type=="decor")"Decor" else "Shelf finishes",22)},confirmButton={
  TextButton({show=false}){Text("Close")}
 },text={
  Column(Modifier.verticalScroll(rememberScrollState())){
   if(message.isNotEmpty())Hint(message)
   if(busy || entries==null && message.isEmpty())LinearProgressIndicator()
   entries?.filter{manage || it.type==type}?.forEach{entry->key(entry){
    val file=File(dir,entry.hash+".webp")
    var saved by remember{mutableStateOf(file.exists())}
    val preview by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,entry,saved){
     value=withContext(Dispatchers.IO){
      runCatching{
       val data=if(saved)file.readBytes() else fetchExtra(entry.id+"-preview.webp",65536){it.picture(320)}
       BitmapFactory.decodeByteArray(data,0,data.size,BitmapFactory.Options().apply{inSampleSize=if(saved)8 else 1}).asImageBitmap()
      }.getOrNull()
     }
    }
    Row(verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.size(72.dp)){preview?.let{Image(it,null,Modifier.fillMaxSize())}}
     Column(Modifier.weight(1f).padding(start=10.dp)){
      Text(entry.name)
      if(manage)Hint(if(entry.type=="decor")"Studio · More decor" else "Shelf appearance · More shelves")
      if(!manage || !saved)
      TextButton({
       busy=true
       message=""
       scope.launch{
        try{
         val data=withContext(Dispatchers.IO){
          fun valid(bytes:ByteArray)=bytes.picture(2048) && java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}==entry.hash
          val bytes=if(file.exists())file.readBytes() else fetchExtra(entry.id+".webp",2000000,::valid)
          require(valid(bytes))
          val result=if(manage)null else {
          val image=requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
          if(type=="decor")encodeDecoration(image) else photoData(image)
          }
          if(!file.exists()){
           val tmp=File.createTempFile("item-", ".part",dir)
           try{tmp.writeBytes(bytes);check(tmp.renameTo(file)||file.exists())}finally{tmp.delete()}
          }
          result
         }
         saved=true
         if(data!=null){show=false;apply?.invoke(data)}
        }catch(e:Exception){ensureActive();message="Could not load this item. Try again."}
        finally{busy=false}
       }
      },enabled=!busy){Text(if(manage)"Download" else if(saved)"Use" else "Download & use")}
      if(saved && manage)Hint("Downloaded")
      if(saved)TextButton({if(file.delete())saved=false},enabled=!busy){Text("Remove download")}
     }
    }
   }}
  }
 })
}
