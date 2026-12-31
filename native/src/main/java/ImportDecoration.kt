package app.q04ti.shelf.compose

import android.graphics.Bitmap
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.GetContent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream

private const val prefix="data:image/webp;size="

internal fun ornamentFor(code:String):Ornament? {
 if(!code.startsWith(prefix))return studioByCode[code]
 val end=code.indexOf(';',prefix.length)
 if(end !in prefix.length+3..prefix.length+7 || !code.startsWith(";base64,",end))return null
 val dimensions=code.substring(prefix.length,end)
 val w=dimensions.substringBefore('x').toIntOrNull()?:return null
 val h=dimensions.substringAfter('x',"").toIntOrNull()?:return null
 if(w !in 1..512 || h !in 1..512)return null
 return Ornament("custom","Imported decor",w,h,88,code)
}

@Suppress("DEPRECATION")
internal fun encodeDecoration(source:Bitmap):String {
 val ratio=minOf(1f,512f/maxOf(source.width,source.height))
 val scaled=Bitmap.createScaledBitmap(source,maxOf(1,(ratio*source.width).toInt()),maxOf(1,(ratio*source.height).toInt()),true)
 val w=scaled.width
 val h=scaled.height
 val pixels=IntArray(w*h)
 scaled.getPixels(pixels,0,w,0,0,w,h)
 var left=w
 var top=h
 var right=-1
 var bottom=-1
 for(i in pixels.indices)if(pixels[i] ushr 24>16){
  left=minOf(left,i%w)
  right=maxOf(right,i%w)
  top=minOf(top,i/w)
  bottom=maxOf(bottom,i/w)
 }
 require(right>left && bottom>top)
 val image=Bitmap.createBitmap(scaled,left,top,right-left+1,bottom-top+1)
 val output=ByteArrayOutputStream()
 check(image.compress(Bitmap.CompressFormat.WEBP,90,output))
 return prefix+image.width+"x"+image.height+";base64,"+Base64.encodeToString(output.toByteArray(),Base64.NO_WRAP)
}

@Composable internal fun ImportDecoration(lib:Library,add:(String)->Unit){
 val ctx=LocalContext.current
 val scope=rememberCoroutineScope()
 var busy by remember{mutableStateOf(false)}
 val insert by rememberUpdatedState(add)
 val picker=rememberLauncherForActivityResult(GetContent()){uri->
  if(uri!=null)scope.launch{
   busy=true
   try{
    val data=withContext(Dispatchers.IO){
     val image=decodePhoto(ctx,uri)
     encodeDecoration(if(image.config==Bitmap.Config.HARDWARE)image.copy(Bitmap.Config.ARGB_8888,false) else image)
    }
    insert(data)
   }catch(e:Exception){
    ensureActive()
    lib.error="Choose a PNG or WebP with a visible object."
   }finally{busy=false}
  }
 }
 if(busy)LinearProgressIndicator() else TextButton({picker.launch("image/*")}){Text("Import decor image")}
}
