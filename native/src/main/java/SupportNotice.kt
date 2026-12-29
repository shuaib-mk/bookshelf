package app.q04ti.shelf.compose

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import org.json.*
import kotlinx.coroutines.*

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.font.FontStyle
import androidx.lifecycle.Lifecycle
import java.util.concurrent.TimeUnit

private const val coffeeUrl="https://buymeacoffee.com/q04ti"
private fun Context.supportPrefs()=getSharedPreferences("developer_support",Context.MODE_PRIVATE)
internal fun supportDue(visits:Int,seconds:Long,guide:Boolean,closed:Boolean,after:Long,now:Long)=
 !guide&&!closed&&visits>=5&&seconds>=1800L&&now>=after

internal fun beginSupportVisit(ctx:Context,logs:List<JSONObject>,guide:Boolean):Boolean{
 val prefs=ctx.supportPrefs()
 if(prefs.getBoolean("closed",false))return false
 val visits=(prefs.getInt("opens",0)+1).coerceAtMost(5)
 if(prefs.getInt("opens",0)!=visits)prefs.edit().putInt("opens",visits).apply()
 return supportDue(visits,logs.sumOf{it.readSeconds()},guide,false,
  prefs.getLong("after",0),System.currentTimeMillis())
}

private fun Context.stopAsking(){
 supportPrefs().edit().putBoolean("closed",true).remove("after").apply()
}

internal fun openCoffee(ctx:Context,browser:UriHandler,lib:Library){
 try{
 browser.openUri(coffeeUrl)
 ctx.stopAsking()
 lib.supportEligible=false
 }catch(_:IllegalArgumentException){lib.error="Open $coffeeUrl in your browser."}
 catch(_:SecurityException){lib.error="Open $coffeeUrl in your browser."}
 catch(_:android.content.ActivityNotFoundException){lib.error="Open $coffeeUrl in your browser."}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun SupportNotice(lib:Library,ready:Boolean){
 if(!lib.supportEligible)return
 val activity=LocalActivity.current as? MainActivity?:return
 var showing by remember{mutableStateOf(false)}
 if(!ready){
 if(showing)SideEffect{lib.supportEligible=false}
 return
 }
 LaunchedEffect(activity){
 if(showing)return@LaunchedEffect
 delay(2400)
 // Abandon this visit if the reader is interacting, in a menu or away.
 if(!activity.hasWindowFocus()||!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)||
 android.os.SystemClock.uptimeMillis()-activity.lastTouch<2200||
 activity.supportPrefs().getBoolean("closed",false)){
 lib.supportEligible=false
 return@LaunchedEffect
 }
 // Default to a single appearance even if Android kills the process.
 activity.stopAsking()
 showing=true
 }
 if(!showing)return
 val sheet=rememberModalBottomSheetState(skipPartiallyExpanded=true)
 val browser=LocalUriHandler.current
 val scope=rememberCoroutineScope()
 var closing by remember{mutableStateOf(false)}
 fun finish(later:Boolean=false,coffee:Boolean=false){
 if(closing)return
 closing=true
 if(later)activity.supportPrefs().edit().putBoolean("closed",false)
 .putLong("after",System.currentTimeMillis()+TimeUnit.DAYS.toMillis(30)).apply()
 scope.launch{
 sheet.hide()
 lib.supportEligible=false
 if(coffee)openCoffee(activity,browser,lib)
 }
 }
 ModalBottomSheet(onDismissRequest={lib.supportEligible=false},sheetState=sheet,
 containerColor=card,contentColor=androidx.compose.ui.graphics.Color.White,
 scrimColor=androidx.compose.ui.graphics.Color.Black.copy(alpha=.18f),tonalElevation=0.dp){
 Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=24.dp).padding(bottom=12.dp)){
 Title("Enjoying Readify?",26)
 Spacer(Modifier.height(10.dp))
 Text("I build Readify independently. If you enjoy your library, buying me a coffee helps me keep improving it.",color=muted,lineHeight=22.sp)
 Text("— q04ti",Modifier.padding(vertical=12.dp),fontFamily=serif,fontStyle=FontStyle.Italic,fontSize=17.sp)
 Button({finish(coffee=true)},Modifier.fillMaxWidth(),enabled=!closing){Text("Buy me a coffee")}
 TextButton({finish(later=true)},Modifier.fillMaxWidth(),enabled=!closing){Text("Maybe later")}
 TextButton({finish()},Modifier.fillMaxWidth(),enabled=!closing){Text("Don’t show again",color=muted)}
 }
 }
}
