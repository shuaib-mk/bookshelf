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

import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.camera.core.CameraSelector
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.graphics.Bitmap
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable fun Camera(guide:String,close:()->Unit,onImage:(Bitmap)->Unit){
 val ctx=LocalContext.current as ComponentActivity
 val camera=remember{LifecycleCameraController(ctx)}
 var ready by remember{mutableStateOf(ctx.checkSelfPermission("android.permission.CAMERA")==android.content.pm.PackageManager.PERMISSION_GRANTED)}
 val permission=rememberLauncherForActivityResult(RequestPermission()){ready=it;if(!it)close()}
 var failed by remember{mutableStateOf(false)}
 val preview=remember{PreviewView(ctx).apply{implementationMode=PreviewView.ImplementationMode.COMPATIBLE}}
 LaunchedEffect(Unit){if(!ready)permission.launch("android.permission.CAMERA")}
 if(ready)DisposableEffect(Unit){
 runCatching{camera.cameraSelector=CameraSelector.DEFAULT_BACK_CAMERA;preview.controller=camera;camera.bindToLifecycle(ctx)}.onFailure{failed=true}
 onDispose{preview.controller=null;camera.unbind()}
 }
 Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
 Box(Modifier.fillMaxSize().background(Color.Black)){
 if(ready)AndroidView(factory={preview},modifier=Modifier.fillMaxSize())
 Canvas(Modifier.fillMaxSize()){
 val height=if(guide=="ISBN")size.height*.24f else size.height*.63f
 val width=when(guide){"spine"->size.width*.31f;"ISBN"->size.width*.88f;else->min(size.width*.86f,height*.68f)}
 val x=(size.width-width)/2;val y=(size.height-height)/2
 drawRect(Color.White,androidx.compose.ui.geometry.Offset(x,y),androidx.compose.ui.geometry.Size(width,height),style=Stroke(2.dp.toPx()))
 }
 Text(if(failed)"Camera unavailable. Try a gallery photo." else "Center the "+when(guide){"spine"->"spine";"ISBN"->"ISBN barcode";"back"->"back cover";else->"front cover"}+" inside the guide",Modifier.align(Alignment.TopCenter).padding(top=38.dp).background(bg,RoundedCornerShape(18.dp)).padding(12.dp))
 Row(Modifier.align(Alignment.BottomCenter).padding(bottom=28.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)){
 Action("Cancel",close)
 Action("Capture"){val bitmap=preview.bitmap;if(bitmap==null)failed=true else onImage(bitmap)}
 Action("Light"){runCatching{camera.enableTorch(camera.torchState.value!=1)}}
 }
 }
 }
}
fun adjusted(b:Bitmap,contrast:Float,brightness:Float):Bitmap{
 val p=android.graphics.Paint()
 val shift=128*(1-contrast)+brightness*255
 val matrix=floatArrayOf(contrast,0f,0f,0f,shift,0f,contrast,0f,0f,shift,0f,0f,contrast,0f,shift,0f,0f,0f,1f,0f)
 p.colorFilter=android.graphics.ColorMatrixColorFilter(matrix)
 val result=Bitmap.createBitmap(b.width,b.height,Bitmap.Config.ARGB_8888)
 android.graphics.Canvas(result).drawBitmap(b,0f,0f,p)
 return result
}

