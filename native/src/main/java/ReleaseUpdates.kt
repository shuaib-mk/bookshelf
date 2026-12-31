package app.q04ti.shelf.compose

import android.app.*
import android.app.job.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

private const val siteHost="readvyn.vercel.app"
private const val repository="shuaib-mk/bookshelf"
private const val updateChannel="readify-releases"
private val liteFeed=BuildConfig.APPLICATION_ID.endsWith(".lite")
private val apkPrefix=if(liteFeed)"Readvyn-Lite-" else "Readvyn-"
private val feed=if(liteFeed)"lite" else "standard"
private const val jobId=45609
private const val interval=12*60*60*1000L
private val versionPattern=Regex("""[0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6}""")
// Keep the original tag and a second APK filename for the first rebrand update.
private fun releaseTag(version:String)=if(version=="0.4.28")"readify-v$version" else "readvyn-v$version"
internal data class ReleaseApk(val version:String,val bytes:Long,val digest:String,val website:Boolean=false){
 val url get()=if(website)"https://$siteHost/releases/${apkPrefix}$version.apk" else "https://github.com/$repository/releases/download/${releaseTag(version)}/${apkPrefix}$version.apk"
}
internal fun newerVersion(a:String,b:String):Boolean{
 if(!versionPattern.matches(a)||!versionPattern.matches(b))return false
 val x=a.split('.');val y=b.split('.')
 for(i in 0..2)if(x[i].toInt()!=y[i].toInt())return x[i].toInt()>y[i].toInt()
 return false
}
internal fun releaseFor(list:JSONArray,current:String):ReleaseApk?{
 var best:ReleaseApk?=null
 for(i in 0 until list.length()){
  val r=list.optJSONObject(i)?:continue
  val tag=r.optString("tag_name")
  if((!tag.startsWith("readvyn-v")&&tag!="readify-v0.4.28")||r.optBoolean("draft",true)||r.optBoolean("prerelease",true))continue
  val v=tag.substringAfter("-v")
  if(!newerVersion(v,best?.version?:current))continue
  val files=r.optJSONArray("assets")?:continue
  for(j in 0 until files.length()){
   val f=files.optJSONObject(j)?:continue
   if(f.optString("name")!="${apkPrefix}$v.apk"||f.optString("state")!="uploaded")continue
   val size=f.optLong("size")
   val hash=f.optString("digest")
   if(size !in 1L..300_000_000L||!hash.matches(Regex("sha256:[a-f0-9]{64}")))continue
   val candidate=ReleaseApk(v,size,hash.substring(7))
   if(f.optString("browser_download_url")==candidate.url)best=candidate
  }
 }
 return best
}
internal fun siteRelease(raw:String):ReleaseApk{
 val manifest=org.json.JSONObject(raw)
 val version=manifest.getString("version")
 val hash=manifest.getString("sha256")
 val size=manifest.getLong("bytes")
 require(manifest.getString("package")==(if(liteFeed)"app.q04ti.shelf.compose.lite" else "app.q04ti.shelf.compose") && versionPattern.matches(version))
 require(!liteFeed || hash!="6f20d287fa529c67e130cd74fcdb1b95cef8c6c45ff24860dc9c5ff36f9f6f80") // Retired Lite build, version code 1
 require(size in 1L..300_000_000L && hash.matches(Regex("[a-f0-9]{64}")))
 return ReleaseApk(version,size,hash,true)
}

private fun readSite():ReleaseApk{
 val c=connection("https://$siteHost/releases/$feed.json")
 return try{siteRelease(c.inputStream.use{it.readBytesBounded()}.toString(Charsets.UTF_8))}
 finally{c.disconnect()}
}

internal fun bestRelease(current:String,site:()->ReleaseApk,github:()->ReleaseApk?):ReleaseApk?{
 val published=try{site()}catch(e:CancellationException){throw e}catch(_:Exception){null}
 if(published!=null&&newerVersion(published.version,current))return published
 return try{github()}catch(e:CancellationException){throw e}catch(e:Exception){
  if(published==null)throw e
  null
 }
}

internal class PrivateFeed:IOException()
private fun connection(url:String,head:Boolean=false):HttpsURLConnection{
 var target=URL(url)
 repeat(5){
  val host=target.host
  require(target.protocol=="https" && target.userInfo==null && (target.port==-1||target.port==443) &&
    (host==siteHost||host=="api.github.com"||host=="github.com"||host.endsWith(".githubusercontent.com")))
  val c=target.openConnection() as HttpsURLConnection
  try{
   if(head)c.requestMethod="HEAD"
   c.setRequestProperty("Accept-Encoding","identity")
   c.connectTimeout=if(host==siteHost)4500 else 10000;c.readTimeout=if(host==siteHost&&target.path.endsWith(".json"))4500 else 20000;c.useCaches=false;c.instanceFollowRedirects=false
   c.setRequestProperty("User-Agent","Readvyn-Android")
   when(val code=c.responseCode){
    200->return c
    301,302,303,307,308->target=URL(target,c.getHeaderField("Location")?:throw IOException())
    404->throw PrivateFeed()
    else->throw IOException("HTTP $code")
   }
  }catch(e:Exception){c.disconnect();throw e}
  c.disconnect()
 }
 throw IOException()
}
internal fun releaseChecksum(line:String):Pair<String,String>{
 val label=if(liteFeed)"Readvyn-Lite" else "(?:Readvyn|Readify)"
 val match=Regex("""([a-f0-9]{64})[ \t]+$label-([0-9.]+)\.apk""").matchEntire(line.trim())
  ?:throw IOException("Invalid release checksum")
 val version=match.groupValues[2]
 if(!versionPattern.matches(version))throw IOException("Invalid release version")
 return version to match.groupValues[1]
}

// The release asset endpoint remains available when the API quota is exhausted.
private fun latestAsset(current:String):ReleaseApk?{
 val checksum=if(liteFeed)"SHA256SUMS-Lite.txt" else "SHA256SUMS.txt"
 val c=connection("https://github.com/$repository/releases/latest/download/$checksum")
 val pair=try{
  val bytes=c.inputStream.use{it.readBytesBounded()}
  releaseChecksum(bytes.toString(Charsets.UTF_8))
 }finally{c.disconnect()}
 val (version,hash)=pair
 if(!newerVersion(version,current))return null
 val candidate=ReleaseApk(version,0,hash)
 val head=connection(candidate.url,true)
 val size=try{head.contentLengthLong}finally{head.disconnect()}
 if(size !in 1L..300_000_000L)throw IOException("Invalid APK size")
 return candidate.copy(bytes=size)
}

private fun java.io.InputStream.readBytesBounded():ByteArray{
 val out=java.io.ByteArrayOutputStream()
 var next=read()
 while(next>=0){
  if(out.size()>=1024)throw IOException("Checksum file too long")
  out.write(next);next=read()
 }
 return out.toByteArray()
}

internal fun Exception.updateMessage()=when(this){
 is java.net.UnknownHostException->"Couldn’t reach the update servers. Check your network or private DNS."
 is java.net.SocketTimeoutException->"The update server took too long to respond. Try again."
 is javax.net.ssl.SSLException->"Secure connection failed. Check your device clock and network."
 is PrivateFeed->"The public release feed is unavailable. Try again later."
 is org.json.JSONException->"GitHub returned an unreadable release list."
 else->when(message){
  "HTTP 403","HTTP 429"->"GitHub limited update checks. Try again later."
  else->"Update check failed ("+(message?.takeIf{it.matches(Regex("HTTP [0-9]+"))}?:javaClass.simpleName)+"). Try again."
 }
}

internal fun Context.updatePrefs()=getSharedPreferences("release_checks",Context.MODE_PRIVATE)
internal fun Context.currentRelease()=packageManager.getPackageInfo(packageName,0).versionName.orEmpty()
internal fun Context.updatesAllowed()=!BuildConfig.PLAY_STORE && updatePrefs().getBoolean("enabled",true) &&
 packageManager.getInstallerPackageName(packageName)!="com.android.vending"
internal fun promptDue(version:String,installed:String,ignored:String,deferred:String,until:Long,now:Long)=
 newerVersion(version,installed)&&version!=ignored&&(version!=deferred||now>=until)

private fun SharedPreferences.mutedRelease(version:String,now:Long)=
 getString("ignored","")==version||(getString("deferred","")==version&&now<getLong("until",0))

internal object ReadvynUpdates{
 fun respond(ctx:Context,version:String,ignore:Boolean){
  val edit=ctx.updatePrefs().edit()
  if(ignore)edit.putString("ignored",version)
  else edit.putString("deferred",version).putLong("until",System.currentTimeMillis()+86400000L)
  edit.apply()
  ctx.getSystemService(NotificationManager::class.java).cancel(jobId)
 }
 private val lock=Mutex()
 private val work=CoroutineScope(SupervisorJob()+Dispatchers.IO)
 fun schedule(context:Context){
  val ctx=context.applicationContext
  work.launch{
   val installed=ctx.currentRelease()
   File(ctx.cacheDir,"updates").listFiles()?.forEach{ f ->
    if(System.currentTimeMillis()-f.lastModified()>86400000L ||
      (f.extension=="apk"&&!newerVersion(f.nameWithoutExtension.removePrefix("Readvyn-"),installed)))f.delete()
   }
   val jobs=ctx.getSystemService(JobScheduler::class.java)
   if(!ctx.updatesAllowed()){
    jobs.cancel(jobId)
    ctx.getSystemService(NotificationManager::class.java).cancel(jobId)
    return@launch
   }
   if(jobs.getPendingJob(jobId)==null)runCatching{
    jobs.schedule(JobInfo.Builder(jobId,ComponentName(ctx,ReleaseJob::class.java))
     .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(interval).build())
   }
   delay(6000)
   runCatching{checkFeed(ctx,false)}
  }
 }
 suspend fun checkFeed(ctx:Context,manual:Boolean):ReleaseApk?=withContext(Dispatchers.IO){
  lock.withLock{
   val prefs=ctx.updatePrefs()
   val now=System.currentTimeMillis()
   if(!manual && (!ctx.updatesAllowed()||now-prefs.getLong("checked",0L) in 0L until 6*3600000L))return@withLock null
   val installed=ctx.currentRelease()
   val apk=bestRelease(installed,::readSite){
   try{
    val c=connection("https://api.github.com/repos/$repository/releases?per_page=30")
    try{releaseFor(JSONArray(c.inputStream.bufferedReader().use{it.readText()}),installed)}finally{c.disconnect()}
   }catch(e:CancellationException){throw e}
   catch(primary:Exception){
    ensureActive()
    try{latestAsset(installed)}catch(second:Exception){
     primary.addSuppressed(second)
     throw primary
    }
   }
   }
   ensureActive()
   prefs.edit().putLong("checked",now).putString("available",apk?.version).apply()
   if(apk==null||prefs.mutedRelease(apk.version,now))ctx.getSystemService(NotificationManager::class.java).cancel(jobId)
   else if(!manual&&ctx.updatesAllowed()&&prefs.getString("notified","")!=apk.version&&notify(ctx,apk))
    prefs.edit().putString("notified",apk.version).apply()
   apk
  }
 }
 private fun notify(ctx:Context,apk:ReleaseApk):Boolean{
  val manager=ctx.getSystemService(NotificationManager::class.java)
  manager.createNotificationChannel(NotificationChannel(updateChannel,"App updates",NotificationManager.IMPORTANCE_DEFAULT))
  if(!manager.areNotificationsEnabled()||manager.getNotificationChannel(updateChannel).importance==NotificationManager.IMPORTANCE_NONE)return false
  if(Build.VERSION.SDK_INT>=33&&ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false
  val pending=PendingIntent.getActivity(ctx,jobId,Intent(ctx,UpdateActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  manager.notify(jobId,Notification.Builder(ctx,updateChannel).setSmallIcon(android.R.drawable.stat_sys_download_done)
   .setContentTitle("Readvyn ${apk.version} is available").setContentText("Tap to review and download the signed update.")
   .setContentIntent(pending).setAutoCancel(true).build())
  return true
 }
}
class ReleaseJob:JobService(){
 private var task:Job?=null
 override fun onStartJob(params:JobParameters):Boolean{
  task=CoroutineScope(Dispatchers.Main).launch{
   try{ReadvynUpdates.checkFeed(applicationContext,false)}catch(e:CancellationException){throw e}catch(_:Exception){}
   jobFinished(params,false)
  }
  return true
 }
 override fun onStopJob(params:JobParameters):Boolean{task?.cancel();return false}
}

internal fun verifyArchive(ctx:Context,file:File,release:ReleaseApk){
 val pm=ctx.packageManager
 val flags=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
 val installed=pm.getPackageInfo(ctx.packageName,flags)
 val apk=pm.getPackageArchiveInfo(file.absolutePath,flags)?:throw SecurityException()
 fun android.content.pm.PackageInfo.signers()=if(Build.VERSION.SDK_INT>=28)signingInfo?.apkContentsSigners?.toSet().orEmpty() else signatures?.toSet().orEmpty()
 fun android.content.pm.PackageInfo.code()=if(Build.VERSION.SDK_INT>=28)longVersionCode else versionCode.toLong()
 val expected=installed.signers()
 if(file.length()!=release.bytes||apk.packageName!=ctx.packageName||apk.versionName!=release.version||
  apk.code()<=installed.code()||expected.isEmpty()||expected!=apk.signers())throw SecurityException()
}
internal suspend fun fetchUpdate(ctx:Context,apk:ReleaseApk,progress:(Int)->Unit):File=withContext(Dispatchers.IO){
 val folder=File(ctx.cacheDir,"updates").apply{mkdirs()}
 val file=File(folder,"Readvyn-${apk.version}.apk")
 val temp=File.createTempFile("release",".part",folder)
 try{
  val hash=MessageDigest.getInstance("SHA-256")
  val c=try{connection(apk.url)}catch(e:IOException){
   if(!apk.website)throw e
   connection(apk.copy(website=false).url)
  }
  var count=0L
  var percent=-1
  try{
   c.inputStream.use{input->temp.outputStream().buffered().use{out->
    val buf=ByteArray(65536)
    while(true){
     ensureActive()
     val n=input.read(buf)
     if(n<0)break
     count+=n
     if(count>apk.bytes)throw SecurityException()
     hash.update(buf,0,n);out.write(buf,0,n)
     val next=(100*count/apk.bytes).toInt()
     if(next!=percent){percent=next;progress(next)}
    }
   }}
  }finally{c.disconnect()}
  if(count!=apk.bytes||hash.digest().joinToString(""){"%02x".format(it)}!=apk.digest)throw SecurityException()
  if(!temp.renameTo(file))throw IOException()
  try{verifyArchive(ctx,file,apk)}catch(e:Exception){file.delete();throw e}
  file
 }finally{temp.delete()}
}
