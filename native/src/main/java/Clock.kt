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

import android.media.*
import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal fun clockSeconds(limit:Long,elapsed:Long,custom:String=""):Long {
 val target=custom.toLongOrNull()?.takeIf{it in 1L..1440L}?.times(60000L)?:limit
 return if(target>0)(target-elapsed).coerceAtLeast(0L).let{(it+999L)/1000L} else elapsed/1000L
}

internal fun Library.elapsed(now:Long):Long{
 val start=data.optLong("timerStart")
 return data.optLong("elapsed")+if(start>0)max(0L,now-start)else 0
}
internal fun Library.toggle(){
 val now=System.currentTimeMillis()
 val running=data.optLong("timerStart")>0
 val id=data.str("timerId").ifBlank{book?.id()?:""}
 if(!running&&data.optLong("limit")>0&&elapsed(now)>=data.optLong("limit")){error="Log or discard the finished session first.";return}
 save(data.with("elapsed" to elapsed(now),"timerStart" to if(running)0L else now,"timerId" to id))
}
@Composable fun TimerEvents(lib:Library,panel:(String)->Unit){
 val start=lib.data.optLong("timerStart");val limit=lib.data.optLong("limit")
 LaunchedEffect(lib.command){
 val cmd=lib.command
 if(cmd.isNotBlank()){
 lib.command=""
 lib.selected=lib.data.str("timerId")
 if(cmd=="toggle")lib.toggle()
 if(cmd=="stop"){if(start>0)lib.toggle();panel("Log pages")}
 }
 }
 LaunchedEffect(start,limit){
 if(start>0&&limit>0){
 delay(max(0L,limit-lib.elapsed(System.currentTimeMillis())))
 if(lib.data.optLong("timerStart")==start){
 lib.save(lib.data.with("elapsed" to limit,"timerStart" to 0L))
 lib.selected=lib.data.str("timerId");lib.tab=2;panel("Log pages")
 }
 }
 }
}
@Composable fun SessionClock(lib:Library,b:JSONObject,panel:(String)->Unit){
 val ctx=LocalContext.current
 val permission=rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()){schedule(ctx,lib.data)}
 val start=lib.data.optLong("timerStart")
 val limit=lib.data.optLong("limit")
 var now by remember(start){mutableLongStateOf(System.currentTimeMillis())}
 val showing by remember(lib){derivedStateOf{lib.tab==2}}
 LaunchedEffect(start,showing){if(showing&&start>0)while(isActive){now=System.currentTimeMillis();delay(1000)}}
 val elapsed=lib.elapsed(now)

 var discard by remember{mutableStateOf(false)}
 var custom by remember{mutableStateOf(if(limit>0&&limit/60000 !in listOf(10L,20L,30L,60L))(limit/60000).toString() else "")}
 val sec=clockSeconds(limit,elapsed,if(start==0L&&elapsed==0L)custom else "")
 Row(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Start){
 GlassSlot(Modifier.guide("timer").weight(.38f).aspectRatio(2f/3f))
 Column(Modifier.weight(.62f),horizontalAlignment=Alignment.CenterHorizontally){
 Text("%02d:%02d:%02d".format(sec/3600,sec/60%60,sec%60),fontFamily=serif,fontSize=29.sp,maxLines=1,style=androidx.compose.ui.text.TextStyle(fontFeatureSettings="tnum"))
 Hint(when{limit>0&&elapsed>=limit->"Complete";start==0L&&elapsed>0->"Paused";limit==0L&&custom.isBlank()->"Elapsed · 1h glass";else->"Remaining"})
 }
 }
 var customMode by remember{mutableStateOf(custom.isNotBlank())}
 if(start==0L&&elapsed==0L){
 val presets=listOf(0,10,20,30,60)
 val labels=presets.map{if(it==0)"Open timer" else "$it minutes"}+"Custom duration"
 var menu by remember{mutableStateOf(false)}
 Box{
 PickerButton(if(customMode)labels.last() else labels[presets.indexOf((limit/60000).toInt()).coerceAtLeast(0)]){menu=true}
 DropdownMenu(menu,{menu=false}){
 labels.forEachIndexed{i,label->DropdownMenuItem(text={Text(label)},onClick={
 menu=false;customMode=i==presets.size
 if(!customMode){custom="";lib.save(lib.data.with("limit" to presets[i]*60000L))}
 })}
 }
 }
 if(customMode)
 OutlinedTextField(custom,{s->if(s.length<=4&&s.all{it.isDigit()})custom=s},Modifier.fillMaxWidth(),placeholder={Text("Custom minutes")},singleLine=true,shape=RoundedCornerShape(12.dp),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number))
 }
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 val complete=limit>0&&elapsed>=limit
 if(!complete)Button({
 if(start==0L&&elapsed==0L&&customMode){
 val n=custom.toIntOrNull()?:0
 if(n !in 1..1440){lib.error="Choose 1 to 1440 minutes.";return@Button}
 lib.save(lib.data.with("limit" to n*60000L))
 }
 lib.selected=b.id()
 if(start==0L&&elapsed==0L&&android.os.Build.VERSION.SDK_INT>=33&&ctx.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)permission.launch("android.permission.POST_NOTIFICATIONS")
 lib.toggle()
 },shape=RoundedCornerShape(12.dp)){Text(if(start!=0L)"Pause" else if(elapsed>0)"Resume" else "Start reading")}
 fun logSession(){
 if(start>0)lib.toggle()
 lib.selected=lib.data.str("timerId").ifBlank{b.id()};panel("Log pages")
 }
 if(complete)Button({logSession()}){Text("Finish session")}
 else if(elapsed>0||start>0)TextButton({logSession()}){Text("Stop")}
 TextButton({lib.selected=b.id();panel("Read")}){Text("Read")}
 if(!complete||elapsed>0||start>0){
 var options by remember{mutableStateOf(false)}
 Box{
 TextButton({options=true}){Text("More")}
 DropdownMenu(options,{options=false}){
 if(elapsed>0||start>0)DropdownMenuItem(text={Text("Discard session")},onClick={options=false;discard=true})
 else DropdownMenuItem(text={Text("Log manually")},onClick={options=false;logSession()})
 }
 }
 }
 }
 if(discard)ShelfDialog(onDismissRequest={discard=false},text={Text("Discard this session?")},confirmButton={DialogAction({lib.save(lib.data.with("timerId" to "","elapsed" to 0L,"timerStart" to 0L));discard=false}){Text("Discard")}},dismissButton={DialogAction({discard=false}){Text("Cancel")}})
 AtmosphereControls(showing)
}
private fun track(scene:Int):AudioTrack{
 val rate=22050;val data=ShortArray(rate*8);val rng=java.util.Random(84)
 var low=0.0;var pop=0.0
 for(i in data.indices){
 val t=i.toDouble()/rate;val noise=rng.nextDouble()*2-1
 low=low*.96+noise*.04;pop=if(rng.nextDouble()<.0006)1.0 else pop*.98
 val sample=when(scene){0->.2*noise+low*1.5;1->low*1.2+noise*pop*.7;2->low*(1.2+.5*sin(3*t))+.04*sin(720*t+sin(2*t));else->low*.5+noise*pop*.18}
 data[i]=(sample.coerceIn(-1.0,1.0)*26000).toInt().toShort()
 }
 return AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()).setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).setBufferSizeInBytes(data.size*2).setTransferMode(AudioTrack.MODE_STATIC).build().apply{write(data,0,data.size);setLoopPoints(0,data.size,-1)}
}
@Composable fun AtmosphereControls(showing:Boolean){
 var expanded by remember{mutableStateOf(false)}
 var scene by remember{mutableIntStateOf(0)}
 var playing by remember{mutableStateOf(false)}
 var volume by remember{mutableFloatStateOf(.24f)}
 var player by remember{mutableStateOf<AudioTrack?>(null)}
 LaunchedEffect(showing){if(!showing)playing=false}
 LaunchedEffect(scene,playing){
 if(playing){
 var active:AudioTrack?=null
 try{
 withContext(Dispatchers.Default){active=track(scene)}
 player=active;active?.setVolume(volume);active?.play();awaitCancellation()
 }finally{player=null;active?.release()}
 }
 }
 TextButton({expanded=!expanded}){Text((if(expanded)"⌄  " else "›  ")+"Sound & clock"+if(playing)"  •" else "")}
 AnimatedVisibility(expanded){Column{
 val time=LocalTime.now()
 Hint(time.format(DateTimeFormatter.ofPattern("HH:mm"))+" · "+when(time.hour){0->"Once upon a midnight dreary…";13->"The clocks were striking thirteen.";else->"A little time to read."})
 Row(Modifier.horizontalScroll(rememberScrollState())){listOf("Rain","Fireplace","Café","Library").forEachIndexed{i,s->TextButton({scene=i}){Text(s,color=if(scene==i)Color.White else muted)}}}
 Row(verticalAlignment=Alignment.CenterVertically){Action(if(playing)"Stop ambience" else "Play ambience"){playing=!playing};Slider(volume,{volume=it;player?.setVolume(it)},Modifier.weight(1f))}
}
}}
