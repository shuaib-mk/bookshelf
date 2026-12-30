package app.q04ti.shelf.compose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.*
import androidx.compose.ui.draw.clipToBounds
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.*
import java.util.zip.ZipFile
import kotlinx.coroutines.*
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser

private const val origin="https://readvyn.invalid/"
internal fun publicationPath(base:String,href:String):String{
 val uri=java.net.URI(origin+Uri.encode(base,"/")).resolve(href.replace(" ","%20")).normalize()
 require(uri.host=="readvyn.invalid"&&uri.scheme=="https")
 return uri.path.removePrefix("/")
}
private fun ZipFile.xml(name:String,visit:(XmlPullParser)->Unit){
 val e=checkNotNull(getEntry(name))
 require(e.size in 1..4194304)
 getInputStream(e).use{
 val p=android.util.Xml.newPullParser()
 p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false)
 p.setInput(it,null)
 while(p.next()!=XmlPullParser.END_DOCUMENT)if(p.eventType==XmlPullParser.START_TAG)visit(p)
 }
}
// Keep the two dimensions coupled when a tall scan hits the texture limit.
internal fun pagePixels(width:Int,height:Int,target:Int):Pair<Int,Int>{
 require(width>0&&height>0)
 val ratio=height.toDouble()/width
 val w=minOf(target.coerceIn(320,2400),kotlin.math.sqrt(3600000/ratio).toInt(),
 (5000/ratio).toInt()).coerceAtLeast(1)
 return w to (w*ratio+.5).toInt().coerceIn(1,5000)
}

internal fun publicationMime(name:String,declared:String):String{
 val type=declared.substringBefore(';').trim().lowercase()
 return when(name.substringAfterLast('.',"").lowercase()){
 "css"->"text/css"
 "woff","woff2","ttf","otf"->"font/"+name.substringAfterLast('.').lowercase()
 "svg"->"image/svg+xml"
 "xhtml"->"application/xhtml+xml"
 "html","htm"->"text/html"
 else->type
 }
}

internal class Publication(val ctx:Context,val uri:Uri,val pdf:Boolean):Closeable{
 private val fd=checkNotNull(ctx.contentResolver.openFileDescriptor(uri,"r"))
 private var renderer:PdfRenderer?=null
 private var zip:ZipFile?=null
 val chapters=mutableListOf<String>()
 val types=mutableMapOf<String,String>()
 var rtl=false
 var title=""
 var author=""
 private var coverId=""
 private var cover=""
 var language=""
 val count get()=renderer?.pageCount?:chapters.size
 init{
 try{
 if(pdf)renderer=PdfRenderer(fd)
 else{
 val book=if(uri.scheme=="file")ZipFile(checkNotNull(uri.path)) else runCatching{ZipFile("/proc/self/fd/"+fd.fd)}.getOrElse{
 // Some document providers expose a pipe instead of a seekable descriptor.
 val tmp=File.createTempFile("chapter-",".epub",ctx.cacheDir)
 try{
 checkNotNull(ctx.contentResolver.openInputStream(uri)).use{input->tmp.outputStream().use{out->
 val buffer=ByteArray(65536)
 var size=0L
 while(true){
 val length=input.read(buffer)
 if(length<0)break
 size+=length
 require(size<=256L*1024*1024)
 out.write(buffer,0,length)
 }
 }}
 ZipFile(tmp)
 }finally{tmp.delete()}
 }
 zip=book
 var opf=""
 book.xml("META-INF/container.xml"){if(it.name=="rootfile"&&opf.isEmpty())opf=it.getAttributeValue(null,"full-path").orEmpty()}
 val files=mutableMapOf<String,String>()
 book.xml(opf){p->
 fun attr(k:String)=p.getAttributeValue(null,k).orEmpty()
 when(p.name){
 "title"->if(title.isEmpty())title=p.nextText()
 "creator"->if(author.isEmpty())author=p.nextText()
 "language"->language=p.nextText()
 "meta"->if(attr("name")=="cover")coverId=attr("content")
 "item"->{
 val file=runCatching{publicationPath(opf,attr("href"))}.getOrNull()
 if(file!=null){if("cover-image" in attr("properties").split(" "))cover=file
 files[attr("id")]=file;types[file]=publicationMime(file,attr("media-type"))}
 }
 "spine"->rtl=attr("page-progression-direction")=="rtl"
 "itemref"->files[attr("idref")]?.let{if(book.getEntry(it)!=null)chapters.add(it)}
 }
 }
 if(cover.isEmpty())cover=files[coverId].orEmpty()
 }
 require(count>0)
 }catch(e:Exception){close();throw e}
 }
 fun thumbnail():String{
 if(pdf)return photoData(render(0,480))
 val book=zip?:return ""
 val entry=book.getEntry(cover)?:return ""
 if(entry.size !in 1..8388608)return ""
 val options=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true}
 book.getInputStream(entry).use{android.graphics.BitmapFactory.decodeStream(it,null,options)}
 options.inJustDecodeBounds=false
 while(maxOf(options.outWidth,options.outHeight)/options.inSampleSize>960)options.inSampleSize*=2
 return book.getInputStream(entry).use{android.graphics.BitmapFactory.decodeStream(it,null,options)}?.let{photoData(it)}?:""
 }
 @Synchronized fun render(n:Int,w:Int):Bitmap=renderer!!.openPage(n).use{page->
 val (width,height)=pagePixels(page.width,page.height,w)
 Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).apply{
 eraseColor(android.graphics.Color.WHITE)
 page.render(this,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);prepareToDraw()
 }
 }
 @Synchronized fun response(url:Uri):WebResourceResponse{
 val empty=WebResourceResponse("text/plain","utf-8",ByteArrayInputStream(byteArrayOf()))
 if(!url.toString().startsWith(origin))return empty
 val name=url.path?.removePrefix("/")?:return empty
 return runCatching{
 val book=zip?:return empty
 val entry=book.getEntry(name)?:return empty
 val type=types[name]?:return empty
 if(entry.size !in 0..16777216)return empty
 WebResourceResponse(type,null,200,"OK",mapOf("Content-Security-Policy" to "default-src 'none'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; font-src 'self' data:; base-uri 'none'; form-action 'none'"),book.getInputStream(entry))
 }.getOrDefault(empty)
 }
 @Synchronized override fun close(){renderer?.close();zip?.close();fd.close()}
}

private fun links(ctx:Context)=ctx.getSharedPreferences("documentLinks",0)
internal fun linkFile(ctx:Context,id:String,uri:Uri?){
 val prefs=links(ctx)
 val old=prefs.getString(id,null)
 prefs.edit().putString(id,uri?.toString()).apply()
 if(old!=null&&old !in prefs.all.values)runCatching{ctx.contentResolver.releasePersistableUriPermission(Uri.parse(old),1)}
}
@Composable internal fun DocumentPicker(lib:Library,old:JSONObject?,done:()->Unit){
 val ctx=LocalContext.current
 val scope=rememberCoroutineScope()
 var busy by remember{mutableStateOf(false)}
 val picker=rememberLauncherForActivityResult(OpenDocument()){uri->
 if(uri!=null)scope.launch{
 busy=true
 runCatching{
 val item=withContext(Dispatchers.IO){
 val r=ctx.contentResolver
 val name=r.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0)else null}.orEmpty()
 val pdf=r.getType(uri)=="application/pdf"||name.endsWith(".pdf",true)
 val format=if(pdf)"PDF" else "EPUB"
 require(old==null||old.str("documentType")==format)
 Publication(ctx,uri,pdf).use{doc->
 val b=old?:JSONObject().with("id" to uid(),"title" to doc.title.ifBlank{name.substringBeforeLast('.').ifBlank{format}},"image" to runCatching{doc.thumbnail()}.getOrDefault(""),"author" to doc.author,"color" to palette[lib.books.size%palette.size],"status" to states.first(),"language" to doc.language.ifBlank{if(doc.rtl)"ar" else ""})
 r.takePersistableUriPermission(uri,1)
 b.with("documentType" to format,"format" to format,"total" to doc.count)
 }
 }
 linkFile(ctx,item.id(),uri)
 lib.update(item);lib.selected=item.id();done()
 }.onFailure{lib.error="Choose an accessible, unprotected PDF or EPUB stored on this device."}
 busy=false
 }
 }
 if(busy)LinearProgressIndicator() else Action(if(old==null)"Link PDF or EPUB" else "Reconnect file"){picker.launch(arrayOf("application/pdf","application/epub+zip"))}
}
@Composable internal fun DocumentReader(lib:Library,b:JSONObject,close:()->Unit){
 val ctx=LocalContext.current
 var revision by remember{mutableIntStateOf(0)}
 var doc by remember{mutableStateOf<Publication?>(null)}
 var failed by remember{mutableStateOf(false)}
 var n by remember{mutableIntStateOf((b.optInt("page")-1).coerceAtLeast(0))}
 LaunchedEffect(revision){
 failed=false
 val raw=links(ctx).getString(b.id(),null)
 if(raw==null){failed=true;return@LaunchedEffect}
 var opened:Publication?=null
 try{
 withContext(Dispatchers.IO){opened=Publication(ctx,Uri.parse(raw),b.str("documentType")=="PDF")}
 val book=opened!!
 n=n.coerceIn(0,book.count-1)
 doc=book
 awaitCancellation()
 }catch(e:CancellationException){throw e}catch(e:Exception){failed=true}
 finally{withContext(NonCancellable+Dispatchers.IO){opened?.close()}}
 }
 Column(Modifier.fillMaxSize().background(bg).safeDrawingPadding(),horizontalAlignment=Alignment.CenterHorizontally){
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
 Text(b.str("title"),Modifier.weight(1f).padding(12.dp),maxLines=1)
 TextButton(close){Text("Close")}
 }
 val book=doc
 if(failed){
 Hint("Select the original file again to resume reading.")
 DocumentPicker(lib,b){revision++}
 }else if(book==null)CircularProgressIndicator()
 else{
 var fragment by remember(book){mutableStateOf<String?>(null)}
 fun move(i:Int,anchor:String?=null){
 if(i !in 0 until book.count||i==n)return
 fragment=anchor
 n=i
 val current=lib.books.find{it.id()==b.id()}?:return
 lib.update(current.with("page" to n+1,"status" to states[1],"progressText" to (n+1.0)/book.count))
 }
 BoxWithConstraints(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center){
 val width=constraints.maxWidth
 if(book.pdf)key(book,n,width,constraints.maxHeight){
 var bitmap by remember{mutableStateOf<Bitmap?>(null)}
 var error by remember{mutableStateOf(false)}
 LaunchedEffect(book){runCatching{withContext(Dispatchers.IO){book.render(n,width*2)}}.onSuccess{bitmap=it}.onFailure{error=true}}
 var zoom by remember{mutableFloatStateOf(1f)}
 var pos by remember{mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)}
 val height=constraints.maxHeight
 val transform=rememberTransformableState{z,d,_->
 zoom=(zoom*z).coerceIn(1f,5f)
 val page=bitmap?:return@rememberTransformableState
 val fit=minOf(width.toFloat()/page.width,height.toFloat()/page.height)*zoom
 val dx=((page.width*fit-width)*.5f).coerceAtLeast(0f)
 val dy=((page.height*fit-height)*.5f).coerceAtLeast(0f)
 pos=androidx.compose.ui.geometry.Offset((pos.x+d.x).coerceIn(-dx,dx),(pos.y+d.y).coerceIn(-dy,dy))
 }
 val image=bitmap
 if(error)Hint("Could not render page.") else if(image==null)CircularProgressIndicator()
 else Image(image.asImageBitmap(),"Page "+(n+1),Modifier.fillMaxSize().clipToBounds().transformable(transform).graphicsLayer{scaleX=zoom;scaleY=zoom;translationX=pos.x;translationY=pos.y})
 }else key(book,n){
 AndroidView(factory={context->WebView(context).apply{
 settings.apply{cacheMode=WebSettings.LOAD_NO_CACHE;javaScriptEnabled=false;allowContentAccess=false;allowFileAccess=false;blockNetworkLoads=true;builtInZoomControls=true;displayZoomControls=false;useWideViewPort=true;loadWithOverviewMode=true}
 val section=n
 val anchor=fragment
 val pref=ctx.getSharedPreferences("epub-location",0)
 val key=b.id()
 val previous=if(pref.getInt(key+"/index",-1)==section)pref.getInt(key+"/y",0) else 0
 var ready=false
 val listener=Runnable{if(ready)pref.edit().putInt(key+"/index",section).putInt(key+"/y",scrollY).apply()}
 setOnScrollChangeListener{_,_,_,_,_->removeCallbacks(listener);postDelayed(listener,300)}
 webViewClient=object:WebViewClient(){
 override fun onPageFinished(view:WebView,url:String){
 if(!ready){if(anchor==null&&previous>0)view.scrollTo(0,previous);ready=true}
 }
 override fun shouldInterceptRequest(view:WebView,request:WebResourceRequest)=book.response(request.url)
 override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean{
 val u=request.url
 if(!u.toString().startsWith(origin))return true
 val target=book.chapters.indexOf(u.path?.removePrefix("/"))
 if(target==section)return false
 move(target,u.encodedFragment);return true
 }
 }
 loadUrl(origin+Uri.encode(book.chapters[section],"/")+anchor?.let{"#"+it}.orEmpty())
 }},modifier=Modifier.fillMaxSize(),onRelease={it.stopLoading();it.destroy()},update={})
 }
 }
 val reverse=book.rtl||b.bindingFlow()<0
 CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr){
 if(book.count>1){
 var scrub by remember(n){mutableFloatStateOf(n.toFloat())}
 Slider(if(reverse)book.count-1-scrub else scrub,{scrub=if(reverse)book.count-1-it else it},Modifier.fillMaxWidth().padding(horizontal=16.dp),valueRange=0f..(book.count-1).toFloat(),onValueChangeFinished={move((scrub+.5f).toInt())})
 }
 Row(verticalAlignment=Alignment.CenterVertically){
 for(back in listOf(!reverse,reverse)){
 val target=n+if(back)-1 else 1
 TextButton({move(target)},enabled=target in 0 until book.count){Text(if(back)"Previous" else "Next")}
 if(back!=reverse)Text((if(book.pdf)"Page " else "Section ")+(n+1)+" / "+book.count)
 }
 }
 }
 }
 }
}
