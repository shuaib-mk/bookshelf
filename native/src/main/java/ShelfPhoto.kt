package app.q04ti.shelf.compose

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.GetContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlin.math.*

private val shelves=android.util.LruCache<String,ImageBitmap>(5)
private val decodeLock=Any()
internal fun loadShelfImage(ctx:android.content.Context,data:String):ImageBitmap?=shelves.get(data)?:synchronized(decodeLock){
 shelves.get(data)?:shelfTexture(ctx,data)?.also{it.prepareToDraw()}?.asImageBitmap()?.also{shelves.put(data,it)}
}
internal fun shelfTexture(context:android.content.Context,data:String):Bitmap?{
 if(!data.startsWith("preset:"))return photo(data)
 val i=(data.substringAfter(":").toIntOrNull()?:0)-1
 if(i !in 0..3)return null
 return context.resources.openRawResource(R.drawable.shelf_collection).use{stream->
  val decoder=android.graphics.BitmapRegionDecoder.newInstance(stream,false)?:return null
  try{
   val x=decoder.width/2;val y=decoder.height/2
   if(x<=2 || y<=2)return null
   val left=(i%2)*x;val top=(i/2)*y
   decoder.decodeRegion(android.graphics.Rect(left+1,top+1,left+x-1,top+y-1),android.graphics.BitmapFactory.Options())
  }finally{decoder.recycle()}
 }
}
@Composable internal fun rememberShelfImage(data:String):ImageBitmap?{
 if(data.isEmpty())return null
 val ctx=LocalContext.current
 val launch=shelfLaunch.current
 val pending=remember(data){Any()}
 return key(data){produceState(shelves.get(data),data){
 if(value==null)launch?.visible(pending,true)
 try{
 if(value==null)value=withContext(Dispatchers.Default){loadShelfImage(ctx,data)}
    ?:launch?.getImage(R.drawable.walnut)
 }finally{launch?.visible(pending,false)}
 }.value}
}

internal data class ShelfCrop(val zoom:Float=1f,val x:Float=0f,val y:Float=0f){
 fun bounded(imageRatio:Float,frameRatio:Float):ShelfCrop{
 val scale=zoom.coerceIn(1f,6f)
 val dx=(max(1f,imageRatio/frameRatio)*scale-1)/2
 val dy=(max(1f,frameRatio/imageRatio)*scale-1)/2
 return ShelfCrop(scale,x.coerceIn(-dx,dx),y.coerceIn(-dy,dy))
 }
 fun draw(canvas:android.graphics.Canvas,source:Bitmap,w:Float,h:Float){
 val scale=max(w/source.width,h/source.height)*zoom
 val dx=source.width*scale/2
 val dy=source.height*scale/2
 val cx=w*(.5f+x)
 val cy=h*(.5f+y)
 canvas.drawBitmap(source,null,android.graphics.RectF(cx-dx,cy-dy,cx+dx,cy+dy),Paint(Paint.FILTER_BITMAP_FLAG))
 }
}
@Composable internal fun ShelfPhotoPicker(lib:Library,ratio:Float,finish:ShelfFinish,save:(ShelfFinish)->Unit){
 val ctx=LocalContext.current
 val scope=rememberCoroutineScope()
 var source by remember{mutableStateOf<Bitmap?>(null)}
 var busy by remember{mutableStateOf(false)}
 val picker=rememberLauncherForActivityResult(GetContent()){uri->
 if(uri!=null)scope.launch{
 busy=true
 try{source=withContext(Dispatchers.IO){decodePhoto(ctx,uri)}}
 catch(e:Exception){ensureActive();lib.error="Couldn’t open this photo. Try another image."}
 finally{busy=false}
 }
 }
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
 else Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Action(if(finish.image.isBlank())"Choose shelf photo" else "Change photo"){picker.launch("image/*")}
 if(finish.image.isNotBlank()&&finish.preset==0)Action("Remove photo"){save(finish.copy(image="",wood="",color=0))}
 }
 Hint("Choose a single shelf row. The cropped image repeats behind each row of books.")
 val original=source?:return
 val aspect=original.width.toFloat()/original.height
 var crop by remember(original,ratio){mutableStateOf(ShelfCrop())}
 ShelfDialog(dismissible=!busy,onDismissRequest={if(!busy)source=null},title={Title("Fit shelf photo",22)},text={
 Column{
 Canvas(Modifier.fillMaxWidth().aspectRatio(ratio).clipToBounds().pointerInput(original,ratio){
 detectTransformGestures{center,pan,zoom,_->
 val z=(crop.zoom*zoom).coerceIn(1f,6f)
 val k=z/crop.zoom
 crop=ShelfCrop(z,crop.x*k+pan.x/size.width+(center.x/size.width-.5f)*(1-k),
 crop.y*k+pan.y/size.height+(center.y/size.height-.5f)*(1-k)).bounded(aspect,ratio)
 }
 }){
 crop.draw(drawContext.canvas.nativeCanvas,original,size.width,size.height)
 val line=size.height*194/213
 drawLine(Color.Black,Offset(0f,line),Offset(size.width,line),3.dp.toPx())
 drawLine(Color.White,Offset(0f,line),Offset(size.width,line),1.dp.toPx())
 }
 Hint("Drag and pinch to fit. Align the shelf ledge with the white line where books stand.")
 Slider(crop.zoom,{crop=crop.copy(zoom=it).bounded(aspect,ratio)},valueRange=1f..6f)
 TextButton({crop=ShelfCrop()}){Text("Reset crop")}
 }
 },dismissButton={DialogAction({source=null},!busy){Text("Cancel")}},confirmButton={
 androidx.compose.material3.TextButton({
 busy=true
 val frame=crop
 scope.launch{
 try{
 val data=withContext(Dispatchers.Default){
 val out=Bitmap.createBitmap(1200,(1200/ratio).roundToInt(),Bitmap.Config.ARGB_8888)
 frame.draw(android.graphics.Canvas(out),original,out.width.toFloat(),out.height.toFloat())
 photoData(out)
 }
 save(finish.copy(image=data,wood="",color=100,preset=0))
 source=null
 }catch(e:Exception){ensureActive();lib.error="Couldn’t save the crop."}finally{busy=false}
 }
 },enabled=!busy){Text("Use photo")}
 })
}
