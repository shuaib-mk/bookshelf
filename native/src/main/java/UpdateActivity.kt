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

@Composable internal fun UpdateNotice(snack:SnackbarHostState,ready:Boolean){
 val ctx=LocalContext.current
 val prefs=remember{ctx.updatePrefs()}
 var version by remember{mutableStateOf("")}
 DisposableEffect(prefs){
  val listener=SharedPreferences.OnSharedPreferenceChangeListener{_,_->
   version=if(prefs.getBoolean("enabled",true))prefs.getString("available","").orEmpty() else ""
  }
  prefs.registerOnSharedPreferenceChangeListener(listener)
  listener.onSharedPreferenceChanged(prefs,"available")
  onDispose{prefs.unregisterOnSharedPreferenceChangeListener(listener)}
 }
 LaunchedEffect(version,ready){
  if(ready&&version.isNotEmpty()&&newerVersion(version,ctx.currentRelease())&&prefs.getString("banner","")!=version){
   val choice=snack.showSnackbar("Readify $version is available","Update",duration=SnackbarDuration.Long)
   prefs.edit().putString("banner",version).apply()
   if(choice==SnackbarResult.ActionPerformed)ctx.startActivity(Intent(ctx,UpdateActivity::class.java))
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
  LaunchedEffect(attempts){
   if(play)return@LaunchedEffect
   checking=true;release=null;file=null;message="Checking GitHub…"
   try{
    val apk=ReadifyUpdates.checkFeed(applicationContext,true)
    release=apk
    message=if(apk==null)"No newer Standard release found." else "Readify ${apk.version} is available · ${(apk.bytes+999999)/1000000} MB"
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
      else if(download?.isActive!=true)download=scope.launch{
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
