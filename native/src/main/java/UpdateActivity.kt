package app.q04ti.shelf.compose

import android.app.NotificationManager
import android.content.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import java.io.File

@Composable internal fun UpdateNotice(ready:Boolean){
 val ctx=LocalContext.current
 val prefs=remember{ctx.updatePrefs()}
 val lifecycle=(LocalActivity.current as ComponentActivity).lifecycle
 val installed=remember{ctx.currentRelease()}
 var version by remember{mutableStateOf("")}
 DisposableEffect(prefs,lifecycle){
  fun refresh(){
   version=if(lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)&&ctx.updatesAllowed())
    prefs.getString("available","").orEmpty() else ""
  }
  val listener=SharedPreferences.OnSharedPreferenceChangeListener{_,_->refresh()}
  val observer=androidx.lifecycle.LifecycleEventObserver{_,_->refresh()}
  lifecycle.addObserver(observer)
  prefs.registerOnSharedPreferenceChangeListener(listener)
  refresh()
  onDispose{prefs.unregisterOnSharedPreferenceChangeListener(listener);lifecycle.removeObserver(observer)}
 }
 if(!ready||version.isEmpty())return
 val target=version
 val until=prefs.getLong("until",0)
 var now by remember(target,until){mutableLongStateOf(System.currentTimeMillis())}
 LaunchedEffect(target,until){
  if(until>now){delay(until-System.currentTimeMillis());now=System.currentTimeMillis()}
 }
 if(!promptDue(target,installed,prefs.getString("ignored","").orEmpty(),
  prefs.getString("deferred","").orEmpty(),until,now))return
 fun dismiss(ignore:Boolean=false){
  version=""
  ReadifyUpdates.respond(ctx,target,ignore)
 }
 androidx.compose.ui.window.Dialog(onDismissRequest={dismiss()}){
  Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(24.dp),color=card){
   Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp)){
    Title("Update available",24)
    Spacer(Modifier.height(10.dp))
    Text("Readify $target is ready to download.")
    Spacer(Modifier.height(20.dp))
    Button({
     dismiss()
     ctx.startActivity(Intent(ctx,UpdateActivity::class.java).putExtra("downloadVersion",target))
    },Modifier.fillMaxWidth()){Text("Download now")}
    TextButton({dismiss()},Modifier.fillMaxWidth()){Text("Remind me later")}
    TextButton({dismiss(true)},Modifier.fillMaxWidth()){Text("Never show again",color=muted)}
    Hint("Reminders pause for 24 hours. Never show again skips only this version.")
   }
  }
 }
}

class UpdateActivity:ComponentActivity(){
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  setContent{MaterialTheme(colorScheme=readifyColors){Surface(Modifier.fillMaxSize(),color=bg){Updates()}}}
 }
 @Composable private fun Updates(){
  val prefs=remember{updatePrefs()}
  val scope=rememberCoroutineScope()
  val installed=remember{currentRelease()}
  val play=remember{packageManager.getInstallerPackageName(packageName)=="com.android.vending"}
  var enabled by remember{mutableStateOf(prefs.getBoolean("enabled",true))}
  var attempts by remember{mutableIntStateOf(0)}
  var checking by remember{mutableStateOf(true)}
  var release by remember{mutableStateOf<ReleaseApk?>(null)}
  var file by remember{mutableStateOf<File?>(null)}
  var message by remember{mutableStateOf("")}
  var progress by remember{mutableIntStateOf(-1)}
  var download by remember{mutableStateOf<Job?>(null)}
  val manager=remember{getSystemService(NotificationManager::class.java)}
  var alerts by remember{mutableStateOf(manager.areNotificationsEnabled())}
  val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){alerts=it}
  val notifications=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){alerts=manager.areNotificationsEnabled()}
  fun install(){
   val target=file?:return
   if(!target.exists()){file=null;message="Installer expired. Download again.";return}
   if(!packageManager.canRequestPackageInstalls()){message="Allow Readify to install apps to continue.";return}
   try{
    val uri=FileProvider.getUriForFile(this,"$packageName.files",target)
    startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
     .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    message="Confirm the update in Android. If you cancelled, you can try again."
   }catch(_:Exception){message="Android could not open the installer. Check device restrictions."}
  }
  val sources=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){install()}
  fun requestInstall(){
   if(packageManager.canRequestPackageInstalls())install()
   else try{sources.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:$packageName")))}
   catch(_:Exception){message="Installation is restricted on this device."}
  }
  fun startDownload(apk:ReleaseApk){
   if(download?.isActive!=true)download=scope.launch{
    progress=0
    try{
     file=fetchUpdate(applicationContext,apk){progress=it}
     message="Verified Readify ${apk.version}. Android will ask you to approve installation."
     requestInstall()
    }catch(e:CancellationException){throw e}
    catch(_:SecurityException){message="Verification failed. The update was blocked."}
    catch(_:Exception){message="Download failed. Check your connection and available storage."}
    finally{progress=-1}
   }
  }
  LaunchedEffect(attempts){
   val requested=intent.getStringExtra("downloadVersion")
   intent.removeExtra("downloadVersion")
   if(play)return@LaunchedEffect
   checking=true;release=null;file=null;message="Checking GitHub…"
   try{
    val apk=ReadifyUpdates.checkFeed(applicationContext,true)
    release=apk
    message=if(apk==null)"No newer Standard release found." else "Readify ${apk.version} is available · ${(apk.bytes+999999)/1000000} MB"
    if(apk!=null&&requested==apk.version)startDownload(apk)
   }catch(e:CancellationException){throw e}
   catch(_:PrivateFeed){message="No public release feed yet. Checks will work when the repository is public."}
   catch(_:Exception){message="Could not reach GitHub. Check your connection or try again later."}
   finally{checking=false}
  }
  Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Title("App updates",26,Modifier.weight(1f))
    TextButton({finish()}){Text("Close")}
   }
   Hint("Readify Standard · $installed")
   if(play){Text("Manage your updates through Google Play.");return@Column}
   Text(message)
   if(checking)LinearProgressIndicator(Modifier.fillMaxWidth(),trackColor=card)
   else if(progress>=0){
    Text(if(progress==100)"Verifying signature…" else "Downloading $progress%")
    LinearProgressIndicator(progress/100f,Modifier.fillMaxWidth(),trackColor=card)
    TextButton({download?.cancel();message="Download cancelled."}){Text("Cancel")}
   }else{
    release?.let{apk->
     Action(if(file==null)"Download update" else "Install update"){
      if(file!=null)requestInstall()
      else startDownload(apk)
     }
    }
    TextButton({attempts++}){Text("Check again")}
   }
   HorizontalDivider(color=androidx.compose.ui.graphics.Color(0xff383838))
   Row(verticalAlignment=Alignment.CenterVertically){
    Text("Automatic checks",Modifier.weight(1f))
    Switch(enabled,{enabled=it;prefs.edit().putBoolean("enabled",it).apply();ReadifyUpdates.schedule(applicationContext)})
   }
   Hint("Checks GitHub about twice daily. No library data is sent. Downloads only start when you choose. Keep this screen open while downloading.")
   if(enabled)TextButton({
    if(!alerts&&Build.VERSION.SDK_INT>=33&&!prefs.getBoolean("asked",false)){
     prefs.edit().putBoolean("asked",true).apply()
     permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }else notifications.launch(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))
   }){Text(if(alerts)"Manage notifications" else "Enable notifications")}
  }
 }
}
