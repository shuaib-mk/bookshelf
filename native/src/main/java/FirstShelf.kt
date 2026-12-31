package app.q04ti.shelf.compose

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

private val workers=Dispatchers.Default.limitedParallelism(2)
// Lossless compression can run during the first gestures. Keep it off foreground cores.
private val writes=java.util.concurrent.ThreadPoolExecutor(0,1,10L,
 java.util.concurrent.TimeUnit.SECONDS,java.util.concurrent.LinkedBlockingQueue<Runnable>(),
 java.util.concurrent.ThreadFactory{job->Thread({
 android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
 job.run()
 },"ShelfCache")}).asCoroutineDispatcher()
internal val shelfLaunch=staticCompositionLocalOf<FirstShelf?>{null}

// Show the app immediately. Reveal the shelves together once visible faces are ready.
// No delay on a cache hit. A stalled decoder must never trap the activity at startup.
internal class FirstShelf(private val root:View,private val scope:CoroutineScope,private val art:BookArt,private val idle:()->Boolean){
 var ready by mutableStateOf(true)
 private set
 private val waiting=mutableSetOf<Any>()
 private val warm=mutableMapOf<Pair<JSONObject,String>,Deferred<Bitmap>>()
 private val folder=File(art.context.cacheDir,"shelf-faces-v1")
 @Volatile private var first=true
 private var deadline=0L
 private var pendingWrites=0
 private val shown=CompletableDeferred<Unit>()
 private var initialBook:Deferred<OpeningBook>?=null
 fun takeOpening():Deferred<OpeningBook>?=initialBook.also{initialBook=null}

 // Main-thread registry only. Decoding and GPU upload happen outside composition.
 private val surfaces=mutableMapOf<Int,Deferred<ImageBitmap>>()
 private val readyImages=mutableMapOf<Int,ImageBitmap>()
 private fun request(id:Int)=surfaces.getOrPut(id){
  scope.async(workers){
   val options=BitmapFactory.Options().apply{
    if(id==R.drawable.note_clip)inSampleSize=4
   }
   BitmapFactory.decodeResource(art.context.resources,id,options).also{it.prepareToDraw()}.asImageBitmap()
  }
 }
 suspend fun getImage(id:Int):ImageBitmap=readyImages[id]?:request(id).await().also{readyImages[id]=it}
 fun available(id:Int)=readyImages[id]

 fun begin(lib:Library){
 // Start the cover decode and typesetting before the first Compose layout.
 if(lib.introduction)initialBook=scope.async(Dispatchers.Default){
  OpeningBook(art.font,art.context.resources)
 }
 scope.launch{
  snapshotFlow{lib.introduction}.first{!it}
  initialBook=null
  shown.complete(Unit)
 }
 scope.launch{
  if(lib.tab in 0..1){
   val name=if(lib.tab==0&&!lib.introduction)lib.data.str("chosen") else ""
   val background=lib.data.shelfFinish(name).background
   if(background.isEmpty())getImage(R.drawable.walnut)
   else withContext(workers){loadShelfImage(art.context,background)}
  }
  shown.await()
  snapshotFlow{ready}.first{it}
  for(id in listOf(R.drawable.note_paper,R.drawable.note_clip)){
   if(id !in readyImages){yield();getImage(id)}
  }
 }
 if(lib.tab !in 0..1){first=false;shown.complete(Unit);return}
 ready=false
 val cinematic=lib.introduction
 val home=lib.tab==0 && !cinematic
 val name=if(home)lib.data.str("chosen") else ""
 val books=lib.books
 val screen=art.context.resources.configuration
 val rows=((screen.screenHeightDp-100)/213+1).coerceAtLeast(1)
 val width=screen.screenWidthDp.coerceAtMost(shelfWidthLimit)-(if(home)59f else 57f)
 val preview=if(home)homeBooks(books,name,lib.layout(name).optJSONArray("hidden")?.strings()?.toSet().orEmpty()) else books
 val raw=lib.slots(name,preview)
 val byId=books.associateBy{it.id()}
 val slots=when{
  home->lib.data.homeShelf(name,raw,preview,width-22f)
  lib.layout(name).optInt("starterCount",-1)==raw.size->balanceStarter(raw,byId,width)
  else->raw
 }
 fun preload(b:JSONObject,side:String){
 warm.getOrPut(b to side){scope.async(workers){load(b,side)}}
 }
 if(home)(books.firstOrNull{it.str("status")==states[1]}?:lib.book)?.let{preload(it,"image")}
 val previewBooks=ArrayList<JSONObject>(2)
 var x=22f
 var row=0
 for(slot in slots){
 val b=byId[slot.ids.firstOrNull()]
 val w=slot.widthOf(b)
 if((x+w>width||slot.rowStart)&&x>22){row++;x=22f}
 if(row>=rows)break
 if(!art.constrained && previewBooks.size<2 && slot.ids.size==1 && b!=null)previewBooks.add(b)
 x+=w+if(b==null)5f else .8f
 if(slot.decor.isNotBlank())scope.launch(workers){art.decor.image(slot.decor)}
 for(id in slot.ids)byId[id]?.let{preload(it,if(slot.face&&slot.ids.size==1)"image" else "spine")}
 }
 if(previewBooks.isNotEmpty())scope.launch{
  shown.await()
  snapshotFlow{ready}.first{it}
  for(book in previewBooks){
   delay(650)
   while(!idle() && root.isAttachedToWindow && root.hasWindowFocus() && lib.tab==(if(home)0 else 1))delay(300)
   if(lib.tab!=(if(home)0 else 1) || !root.isAttachedToWindow || !root.hasWindowFocus() ||
      !idle())break
   // Populate the existing bounded face and paper caches without retaining a second model.
   try{withContext(workers){
    val model=Volume(art,book)
    // Exercise the projection and shader paths once off the UI thread.
    if(book===previewBooks.first()){
     model.preparePickup()
     val picture=android.graphics.Picture()
     val canvas=picture.beginRecording(240,320)
     try{model.draw(canvas,240f,320f,36f,5f,1f,1f)}finally{picture.endRecording()}
    }
    model.front.prepareToDraw()
    model.back.prepareToDraw()
    model.fore.prepareToDraw()
    model.page.prepareToDraw()
   }}catch(e:Exception){ensureActive();break}
  }
 }
 root.viewTreeObserver.addOnPreDrawListener(object:ViewTreeObserver.OnPreDrawListener{
 override fun onPreDraw():Boolean{
 val now=SystemClock.uptimeMillis()
 if(deadline==0L){
 val budget=if(cinematic)5000L else 2200L
 deadline=now+budget
 if(waiting.isNotEmpty())root.postInvalidateDelayed(budget)
 }
 if(waiting.isNotEmpty()&&now<deadline)return true
 ready=true
 root.viewTreeObserver.removeOnPreDrawListener(this)
 first=false
 waiting.clear()
 warm.clear()
 scope.launch(writes){shown.await();if(pendingWrites==0)trim()}
 return true
 }
 })
 }
 fun visible(token:Any,visible:Boolean){
 if(first){if(visible)waiting.add(token) else waiting.remove(token)}
 }
 suspend fun obtain(b:JSONObject,side:String):Bitmap{
 val task=warm[b to side]
 return if(task!=null)task.await() else withContext(workers){load(b,side)}
 }
 private suspend fun load(b:JSONObject,side:String):Bitmap{
 art.cachedFace(b,side)?.let{return it}
 // A fresh install cannot have any persisted faces yet. Skip hashing and
 // filesystem probes on that path until the first cache write.
 val cold=first&&!hasDiskCache
 val fresh=if(cold)art.face(b,side) else null
 if(fresh!=null){
 fresh.prepareToDraw()
 persist(b,side,fresh)
 return fresh
 }
 val file=cacheFile(b,side)
 val saved=if(file.isFile)BitmapFactory.decodeFile(file.path) else null
 val face=saved?:art.face(b,side)
 if(saved!=null)art.rememberFace(b,side,saved)
 face.prepareToDraw()
 if(saved==null&&first)persist(b,side,face)
 return face
 }
 private val hasDiskCache by lazy{folder.isDirectory}
 private fun cacheFile(b:JSONObject,side:String):File{
 val digest=MessageDigest.getInstance("SHA-256").digest(art.faceKey(b,side).toByteArray())
 return File(folder,android.util.Base64.encodeToString(digest,android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP))
 }
 private fun persist(b:JSONObject,side:String,face:Bitmap)=scope.launch(writes){
 pendingWrites++
 shown.await()
 snapshotFlow{ready}.first{it}
 runCatching{
 val file=cacheFile(b,side)
 folder.mkdirs()
 val tmp=File.createTempFile("new",null,folder)
 try{
 val lossless=if(android.os.Build.VERSION.SDK_INT>=30)Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.PNG
 if(tmp.outputStream().buffered().use{face.compress(lossless,25,it)})tmp.renameTo(file)
 }finally{tmp.delete()}
 }
 pendingWrites--
 if(pendingWrites==0)trim()
 }
 private fun trim(){
 var bytes=0L
 folder.listFiles()?.sortedByDescending{it.lastModified()}?.forEach{
 bytes+=it.length()
 if(bytes>(if(art.constrained)6L else 9L)*1024*1024)it.delete()
 }
 }
}

internal fun Slot.widthOf(book:JSONObject?)=when{
 book==null->ornamentFor(decor)?.width(size)?:size.toFloat()
 ids.size>1->140f
 face->94f
 else->book.shelfWidth()
}

@Composable internal fun Modifier.awaitShelfImage(launch:FirstShelf?):Modifier{
 if(launch==null)return this
 val token=remember{Any()}
 DisposableEffect(launch){onDispose{launch.visible(token,false)}}
 return onGloballyPositioned{launch.visible(token,!it.boundsInWindow().isEmpty)}
}

@Composable internal fun shelfAsset(id:Int):ImageBitmap?{
 val loader=shelfLaunch.current?:return null
 return key(loader,id){produceState(loader.available(id)){
  if(value==null)value=loader.getImage(id)
 }.value}
}
