package app.q04ti.shelf.compose
import androidx.activity.compose.*
import androidx.activity.*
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
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import org.json.*
import kotlinx.coroutines.*
import kotlin.math.*

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.core.content.FileProvider
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import java.io.File

fun decodePhoto(ctx:android.content.Context,uri:Uri):Bitmap{
 if(android.os.Build.VERSION.SDK_INT<28){
  fun stream()=requireNotNull(ctx.contentResolver.openInputStream(uri))
  val bounds=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true}
  stream().use{android.graphics.BitmapFactory.decodeStream(it,null,bounds)}
  bounds.inJustDecodeBounds=false
  bounds.inSampleSize=maxOf(1,maxOf(bounds.outWidth,bounds.outHeight)/1450)
  val original=stream().use{requireNotNull(android.graphics.BitmapFactory.decodeStream(it,null,bounds))}
  val orientation=runCatching{stream().use{androidx.exifinterface.media.ExifInterface(it)}}.getOrNull()?:return original
  val matrix=android.graphics.Matrix()
  if(orientation.isFlipped)matrix.postScale(-1f,1f)
  matrix.postRotate(orientation.rotationDegrees.toFloat())
  return Bitmap.createBitmap(original,0,0,original.width,original.height,matrix,true)
 }
 return ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver,uri)){d,info,_->
 d.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
 d.setTargetSampleSize(maxOf(1,maxOf(info.size.width,info.size.height)/1450))
}
}
internal fun detectIsbn(source:LuminanceSource):String?{
 val hints=mapOf(DecodeHintType.TRY_HARDER to true,DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.EAN_13))
 val reader=MultiFormatReader().apply{setHints(hints)}
 val w=source.width;val h=source.height
 val scans=mutableListOf(source)
 if(source.isCropSupported&&w>120&&h>120)scans.add(source.crop(w/10,h/4,w*8/10,h/2))
 for(scan in scans){
 for(rotated in 0..1){
 val input=if(rotated==0)scan else if(scan.isRotateSupported)scan.rotateCounterClockwise() else {
 val a=scan.matrix
 val sw=scan.width;val sh=scan.height
 val rotatedBytes=ByteArray(sw*sh){a[(it%sh)*sw+sw-1-it/sh]}
 com.google.zxing.PlanarYUVLuminanceSource(rotatedBytes,sh,sw,0,0,sh,sw,false)
 }
 for(pass in 0..2){
 try{
 val binary=when(pass){
 0->HybridBinarizer(input)
 1->com.google.zxing.common.GlobalHistogramBinarizer(input)
 else->HybridBinarizer(input.invert())
 }
 val code=reader.decodeWithState(BinaryBitmap(binary)).text
 if(code.startsWith("978")||code.startsWith("979"))return code
 }catch(_:ReaderException){}finally{reader.reset()}
 }
 }
 }
 return null
}

fun isbn(b:Bitmap):String{
 val pixels=IntArray(b.width*b.height)
 b.getPixels(pixels,0,b.width,0,0,b.width,b.height)
 return detectIsbn(RGBLuminanceSource(b.width,b.height,pixels))?: error("No ISBN")
}
@Composable fun Barcode(lib:Library,onCode:(String)->Unit){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope()
 var cameraOpen by remember{mutableStateOf(false)}
 fun read(uri:Uri){
 scope.launch{
 runCatching{withContext(Dispatchers.Default){val bitmap=decodePhoto(ctx,uri)
 isbn(bitmap)
 }}.onSuccess{onCode(it)}.onFailure{lib.error="No ISBN barcode found. Try a closer, sharper photo."}
 }
 }
 if(cameraOpen)Camera("ISBN",{cameraOpen=false},liveCode={cameraOpen=false;onCode(it)}){bmp->cameraOpen=false;scope.launch{runCatching{withContext(Dispatchers.Default){isbn(bmp)}}.onSuccess{onCode(it)}.onFailure{lib.error="No ISBN detected. Try a closer photo."}}}
 val gallery=rememberLauncherForActivityResult(GetContent()){it?.let(::read)}
 Row(Modifier.guide("barcode"),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Action("Scan ISBN"){cameraOpen=true}
 Action("Barcode photo"){gallery.launch("image/*")}
 }
}
private fun corners(image:Bitmap,spine:Boolean):List<Offset>{
 val w=180;val h=240;val small=Bitmap.createScaledBitmap(image,w,h,true)
 val pixels=IntArray(w*h);small.getPixels(pixels,0,w,0,0,w,h)
 fun contrast(a:Int,b:Int)=abs((a shr 16 and 255)-(b shr 16 and 255))+abs((a shr 8 and 255)-(b shr 8 and 255))+abs((a and 255)-(b and 255))
 fun edge(horizontal:Boolean,high:Boolean,lo:Int,hi:Int):Float{
 val n=if(horizontal)w else h
 val range=if(high)n*54/100 until n-2 else 2 until n*46/100
 var best=if(high)n-3 else 3;var score=28
 for(i in range){
 var total=0
 for(j in lo..hi){
 val k=if(horizontal)j*w+i else i*w+j
 val step=if(horizontal)1 else w
 total+=contrast(pixels[k-step],pixels[k+step]).coerceAtMost(220)
 }
 val s=total/(hi-lo+1)
 if(s>score){score=s;best=i}
 }
 return best.toFloat()/n
 }
 val left=edge(true,false,30,210);val right=edge(true,true,30,210)
 val lo=(left*w).toInt();val hi=(right*w).toInt()
 val top=edge(false,false,lo,hi);val bottom=edge(false,true,lo,hi)
 fun point(r:Boolean,bot:Boolean):Offset{
 val side=edge(true,r,if(bot)132 else 24,if(bot)215 else 105)
 val x=if(abs(side-if(r)right else left)<.13f)side else if(r)right else left
 return Offset(if(spine||right-left>.42f)x else if(r).97f else .03f,if(bot)bottom else top)
 }
 return listOf(point(false,false),point(true,false),point(true,true),point(false,true))
}
private fun warp(img:Bitmap,corners:List<Offset>):Bitmap{
 val points=corners.map{Offset(it.x*img.width,it.y*img.height)}
 for(i in points.indices){
 val a=points[(i+1)%4]-points[i];val b=points[(i+2)%4]-points[(i+1)%4]
 require(a.x*b.y-a.y*b.x>12)
 }
 val w=max((points[0]-points[1]).getDistance(),(points[2]-points[3]).getDistance()).coerceIn(12f,1600f)
 val h=max((points[0]-points[3]).getDistance(),(points[1]-points[2]).getDistance()).coerceIn(12f,1600f)
 val m=android.graphics.Matrix()
 require(m.setPolyToPoly(points.flatMap{listOf(it.x,it.y)}.toFloatArray(),0,floatArrayOf(0f,0f,w,0f,w,h,0f,h),0,4))
 val out=Bitmap.createBitmap(w.toInt(),h.toInt(),Bitmap.Config.ARGB_8888)
 android.graphics.Canvas(out).drawBitmap(img,m,android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
 return out
}
@Composable fun Cropper(input:Bitmap,side:String,close:()->Unit,retake:()->Unit,save:(String)->Unit){
 var img by remember(input){mutableStateOf(input)}
 var points by remember(img){mutableStateOf(corners(img,side=="spine"))}
 var preview by remember(img){mutableStateOf<Bitmap?>(null)}
 var light by remember{mutableFloatStateOf(0f)};var contrast by remember{mutableFloatStateOf(1.04f)}
 var error by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 var saving by remember{mutableStateOf(false)}
 Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
 Surface(Modifier.fillMaxSize(),color=bg){
 Column(Modifier.safeDrawingPadding().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)){
 TextButton(retake){Text("Retake")}
 Title(if(preview==null)"Adjust the corners" else "Check the crop",24)
 Hint(error.ifBlank{if(preview==null)"Drag each point to the edge of the book." else "The image will be saved with the book."})
 BoxWithConstraints(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center){
 val p=preview
 if(p!=null)Image(p.asImageBitmap(),"Crop",Modifier.fillMaxSize(),colorFilter=ColorFilter.colorMatrix(ColorMatrix().apply{val boost=128*(1-contrast)+light*255;for(i in 0..2){this[i,i]=contrast;this[i,4]=boost}}))
 else{
 val factor=min(constraints.maxWidth.toFloat()/img.width,constraints.maxHeight.toFloat()/img.height)
 val dw=img.width*factor;val dh=img.height*factor
 val density=LocalDensity.current
 Box(Modifier.size(with(density){dw.toDp()},with(density){dh.toDp()})){
 Image(img.asImageBitmap(),"Photo",Modifier.fillMaxSize())
 Canvas(Modifier.fillMaxSize().pointerInput(img,dw,dh){
 var i=0
 detectDragGestures(onDragStart={p->i=points.indices.minBy{(Offset(points[it].x*dw,points[it].y*dh)-p).getDistance()}}){change,amount->
 change.consume();val next=points.toMutableList()
 val pt=next[i];next[i]=Offset((pt.x+amount.x/dw).coerceIn(0f,1f),(pt.y+amount.y/dh).coerceIn(0f,1f));points=next
 }
 }){
 val path=points.map{Offset(it.x*dw,it.y*dh)}
 path.forEachIndexed{i,a->drawLine(Color.White,a,path[(i+1)%4],2.dp.toPx());drawCircle(Color.Black,9.dp.toPx(),a);drawCircle(Color.White,7.dp.toPx(),a)}
 }
 }
 }
 }
 if(preview!=null){Hint("Brightness");Slider(light,{light=it},valueRange=-.4f.. .4f);Hint("Contrast");Slider(contrast,{contrast=it},valueRange=.6f..1.6f)}
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Action("Cancel",close)
 if(preview==null){
 Action("Rotate"){img=Bitmap.createBitmap(img,0,0,img.width,img.height,android.graphics.Matrix().apply{postRotate(90f)},true)}
 Action("Full"){points=listOf(Offset.Zero,Offset(1f,0f),Offset(1f,1f),Offset(0f,1f))}
 Action("Keep"){runCatching{warp(img,points)}.onSuccess{preview=it;error=""}.onFailure{error="Keep corners in clockwise order."}}
 }else{
 Action("Adjust"){preview=null}
 Action("Use photo"){if(!saving){saving=true;scope.launch{val encoded=withContext(Dispatchers.Default){photoData(adjusted(preview!!,contrast,light))};save(encoded)}}}
 }
 }
 }
 }
 }
}

