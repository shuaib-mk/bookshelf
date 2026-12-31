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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.semantics.*
import org.json.*
import kotlinx.coroutines.*
import kotlin.math.*

import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

val motionDuration=compositionLocalOf{310}
fun isSheet(name:String)=name in listOf("Settings","Log pages","Note","Choose book")

private val closeDialog=compositionLocalOf<(() -> Unit) -> Unit>{{action->action()}}
@Composable fun DialogAction(click:()->Unit,enabled:Boolean=true,content:@Composable RowScope.()->Unit){
    val finish=closeDialog.current
    TextButton(onClick={finish(click)},enabled=enabled,content=content)
}

@Composable fun ShelfDialog(
    onDismissRequest:()->Unit,
    confirmButton:@Composable ()->Unit,
    dismissButton:(@Composable ()->Unit)?=null,
    title:(@Composable ()->Unit)?=null,
    dismissible:Boolean=true,
    scrollContent:Boolean=true,
    text:@Composable ()->Unit
){
    val ms=motionDuration.current
    val progress=remember{Animatable(0f)}
    val scope=rememberCoroutineScope()
    var closing by remember{mutableStateOf(false)}
    var dismissed by remember{mutableStateOf(false)}
    fun finish(action:()->Unit){
        if(closing||!dismissible)return
        closing=true
        scope.launch{
            progress.animateTo(0f,tween(ms*4/5,easing=FastOutLinearInEasing))
            // A parent AnimatedContent can retain this composition during
            // its exit. Never restart a dialog after its dismissal has fired.
            dismissed=true
            action()
        }
    }
    if(dismissed)return
    LaunchedEffect(Unit){if(!closing)progress.animateTo(1f,tween(ms,easing=LinearOutSlowInEasing))}
    Dialog(onDismissRequest={finish(onDismissRequest)},properties=DialogProperties(usePlatformDefaultWidth=false)){
        val view=LocalView.current
        DisposableEffect(view){
            val window=(view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            window?.setDimAmount(0f)
            window?.setWindowAnimations(0)
            onDispose{}
        }
        Box(Modifier.fillMaxSize().drawBehind{drawRect(Color.Black,alpha=.60f*progress.value)}
            .clickable(interactionSource=null,indication=null){finish(onDismissRequest)},
            contentAlignment=Alignment.Center){
            Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(18.dp),contentAlignment=Alignment.Center){
            Surface(Modifier.widthIn(max=430.dp).fillMaxWidth().graphicsLayer{
                val t=progress.value
                alpha=t;scaleX=.93f+.07f*t;scaleY=scaleX;translationY=16.dp.toPx()*(1-t)
            }.clickable(interactionSource=null,indication=null){},
            shape=RoundedCornerShape(24.dp),color=panelColor,border=BorderStroke(1.dp,lineColor)){
                Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.weight(1f)){title?.invoke()}
                        CloseButton{finish(onDismissRequest)}
                    }
                    val body=Modifier.weight(1f,fill=false)
                    Box(if(scrollContent)body.verticalScroll(rememberScrollState()) else body){text()}
                    CompositionLocalProvider(closeDialog provides ::finish){
                        FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                            dismissButton?.invoke()
                            confirmButton()
                        }
                    }
                }
            }
        }
    }
}
}


@Composable internal fun CloseButton(onClose:()->Unit){
 IconButton(onClick=onClose,modifier=Modifier.semantics{contentDescription="Close"}){
 Canvas(Modifier.size(15.dp)){
 drawLine(Color.White,Offset.Zero,Offset(size.width,size.height),1.6.dp.toPx())
 drawLine(Color.White,Offset(0f,size.height),Offset(size.width,0f),1.6.dp.toPx())
 }
 }
}

// Unconsumed downward scroll belongs to the sheet only at the top of its content.
@Composable internal fun Modifier.pullDown(enabled:Boolean=true,onClose:()->Unit):Modifier{
 if(!enabled)return this
 val close by rememberUpdatedState(onClose)
 val density=LocalDensity.current.density
 val threshold=74*density
 var y by remember{mutableFloatStateOf(0f)}
 var settling by remember{mutableStateOf(false)}
 val scope=rememberCoroutineScope()
 fun move(dy:Float):Float{
 if(settling)return 0f
 val old=y
 y=(y+dy).coerceIn(0f,threshold*3f)
 return y-old
 }
 fun release(speed:Float){
 if(settling||y==0f)return
 if(dismissPull(y/density,speed/density)){settling=true;close();return}
 settling=true
 scope.launch{animate(y,0f,animationSpec=tween(170)){v,_->y=v};settling=false}
 }
 val connection=remember(density){object:NestedScrollConnection{
 override fun onPreScroll(available:Offset,source:NestedScrollSource)=
 if(y>0f&&available.y<0f)Offset(0f,move(available.y)) else Offset.Zero
 override fun onPostScroll(consumed:Offset,available:Offset,source:NestedScrollSource)=
 if(source==NestedScrollSource.UserInput&&available.y>0f)Offset(0f,move(available.y)) else Offset.Zero
 override suspend fun onPreFling(available:Velocity):Velocity{
 if(y==0f)return Velocity.Zero
 release(available.y)
 return Velocity(0f,available.y)
 }
 }}
 return graphicsLayer{translationY=y}.nestedScroll(connection)
}
@Composable internal fun Modifier.sheetHandle(onClose:()->Unit):Modifier{
 val close by rememberUpdatedState(onClose)
 return pointerInput(Unit){
 var distance=0f
 detectVerticalDragGestures(onDragStart={distance=0f},onDragEnd={if(distance>36.dp.toPx())close()}){e,dy->
 e.consume();distance=max(0f,distance+dy)
 }
 }
}


internal fun dismissPull(distance:Float,speed:Float):Boolean =
    distance>=74f || (distance>12f && speed>850f)
