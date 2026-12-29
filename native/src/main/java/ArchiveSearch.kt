package app.q04ti.shelf.compose

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.*
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.net.*
import java.io.ByteArrayOutputStream
import org.json.*

internal const val batch=12
internal const val maxText=16*1024*1024
private val archiveWorkers=Dispatchers.IO.limitedParallelism(4)
internal fun encode(s:String)=URLEncoder.encode(s,"UTF-8").replace("+","%20")
internal class ArchiveProblem(val reason:String):Exception()
private suspend fun fetchArchive(path:String,limit:Int)=fetchBook("https://archive.org/$path",limit)
internal suspend fun fetchBook(url:String,limit:Int):ByteArray=withContext(archiveWorkers){
 val connection=URL(url).openConnection() as HttpURLConnection
 connection.connectTimeout=9000
 connection.readTimeout=15000
 connection.setRequestProperty("User-Agent","Readvyn/1.0 (Android book reader)")
 try{
 if(connection.url.host!="archive.org"&&connection.responseCode !in 200..299)
 throw ArchiveProblem("This source returned ${connection.responseCode}. Try again or choose another edition.")
 when(connection.responseCode){
 401,403->throw ArchiveProblem("This file requires access from Internet Archive.")
 404->throw ArchiveProblem("This edition or file is no longer available.")
 429,503->throw ArchiveProblem("Internet Archive is busy. Try again shortly.")
 !in 200..299->throw ArchiveProblem("Internet Archive returned ${connection.responseCode}.")
 }
 if(connection.contentLengthLong>limit)throw ArchiveProblem("File too large for the in-app reader.")
 connection.inputStream.use{stream->
 val out=ByteArrayOutputStream()
 val chunk=ByteArray(16384)
 while(true){
 ensureActive()
 val n=stream.read(chunk)
 if(n<0)break
 if(out.size()+n>limit)throw ArchiveProblem("File exceeds the download limit.")
 out.write(chunk,0,n)
 }
 out.toByteArray()
 }
 }finally{connection.disconnect()}
}
internal fun archiveQuery(input:String,openOnly:Boolean):String {
 val terms=Regex("""[\p{L}\p{M}\p{N}]+""").findAll(input).map{"\"${it.value}\""}.take(24).joinToString(" AND ")
 require(terms.isNotBlank())
 val isbn=searchKey(input).filterNot{it.isWhitespace()||it=='-'}
 val match=if(isbn.matches(Regex("[0-9]{9}[0-9Xx]|[0-9]{13}")))"isbn:$isbn" else "($terms)"
 return "mediatype:texts AND $match"+if(openOnly)" AND format:\"DjVuTXT\" AND NOT access-restricted-item:true" else ""
}
private fun JSONObject.label(key:String)=optJSONArray(key)?.strings()?.joinToString(", ")?:str(key)
private val validId=Regex("[A-Za-z0-9_][A-Za-z0-9_.-]{0,149}")
internal fun archiveFile(item:JSONObject)=archiveFiles(item).firstOrNull()
internal fun archiveFiles(item:JSONObject):List<String>{
 val meta=item.optJSONObject("metadata")?:return emptyList()
 if(meta.optBoolean("access-restricted-item")||item.optBoolean("is_dark"))return emptyList()
 return item.optJSONArray("files")?.objects()?.filter{
 val name=it.str("name")
 !it.optBoolean("private")&&name.endsWith(".txt",true)&&'/' !in name&&'\\' !in name&&
 (it.str("format") in listOf("DjVuTXT","Text","Plain Text","UTF-8 Text")||name.endsWith("_djvu.txt"))&&
 !name.startsWith("__")&&it.optLong("size",1) in 1..maxText.toLong()
 }?.sortedByDescending{it.optLong("size",1)}?.map{it.str("name")}?.distinct().orEmpty()
}
internal fun decodeArchive(bytes:ByteArray)=decodeArchive(String(bytes,Charsets.UTF_8))
internal fun decodeArchive(raw:String):ArchiveProse{
 val text=raw.trim()
 if(text.isBlank()||text.startsWith("<!doctype",true)||text.startsWith("<html",true)||'\u0000' in text)throw ArchiveProblem("This file did not contain readable text.")
 return archiveProse(text).also{if(it.body.isBlank())throw ArchiveProblem("No readable text found in this file.")}
}
private val images=object:android.util.LruCache<String,Bitmap>(8*1024*1024){
 override fun sizeOf(key:String,value:Bitmap)=value.byteCount
}
private suspend fun archiveCover(id:String,url:String=""):Bitmap?{
 images.get(id)?.let{return it}
 return withContext(archiveWorkers){
 val bytes=if(url.isBlank())fetchArchive("services/img/$id",2_000_000) else fetchBook(url,4_000_000)
 val opt=BitmapFactory.Options().apply{inJustDecodeBounds=true}
 BitmapFactory.decodeByteArray(bytes,0,bytes.size,opt)
 if(opt.outWidth<=0||opt.outHeight<=0)return@withContext null
 opt.inJustDecodeBounds=false;opt.inSampleSize=1
 while(maxOf(opt.outWidth,opt.outHeight)/opt.inSampleSize>900)opt.inSampleSize*=2
 BitmapFactory.decodeByteArray(bytes,0,bytes.size,opt)?.also{images.put(id,it)}
 }
}
internal suspend fun optionalCover(id:String,url:String="")=try{archiveCover(id,url)}catch(e:Exception){currentCoroutineContext().ensureActive();null}
internal fun Exception.messageForReader()=when(this){
 is ArchiveProblem->reason
 is IllegalArgumentException->"Enter a title, author, subject or ISBN."
 else->"Couldn’t reach the book source. Check your connection and try again."
}
private data class Lookup(val query:String,val openOnly:Boolean,val page:Int,val attempt:Int=0)
@Composable internal fun ColumnScope.SearchBooks(lib:Library,choose:(JSONObject,Rect)->Unit,local:(String)->Unit,route:(String)->Unit){
 var source by remember{mutableIntStateOf(0)}
 val online=source!=0
 val assets=androidx.compose.ui.platform.LocalContext.current.assets
 var q by remember{mutableStateOf("")}
 var openOnly by remember{mutableStateOf(false)}
 var request by remember{mutableStateOf<Lookup?>(null)}
 var result by remember{mutableStateOf<JSONObject?>(null)}
 var selected by remember{mutableStateOf<JSONObject?>(null)}
 var failure by remember{mutableStateOf("")}
 val index=remember(lib.books){BookIndex(lib.books)}
 val recent=remember{android.util.LruCache<String,JSONObject>(16)}
 val focus=LocalFocusManager.current
 val scroll=rememberLazyListState()
 fun submit(){
 focus.clearFocus()
 if(!online){local(q.trim());route("");return}
 request=Lookup(q.trim(),openOnly,1,(request?.attempt?:0)+1)
 }
 LaunchedEffect(q.trim(),source,openOnly){
 result=null;failure=""
 request=if(online&&q.count{it.isLetterOrDigit()}>=2)Lookup(q.trim(),openOnly,1) else null
 }
 LaunchedEffect(request,source){
 val provider=source
 val r=request?:return@LaunchedEffect
 result=null;failure=""
 try{
 val key="$provider:${r.page}:${r.openOnly}:${r.query}"
 val cached=recent.get(key)
 if(cached!=null){result=cached;scroll.scrollToItem(0);return@LaunchedEffect}
 if(r.page==1&&r.attempt==0)delay(if(provider==2)90 else 340)
 val data=withContext(Dispatchers.IO){
 if(provider>1)return@withContext catalogResults(assets,provider,r.query,r.page)
 val query=encode(archiveQuery(r.query,r.openOnly))
 val bytes=fetchArchive("advancedsearch.php?q=$query&fl%5B%5D=identifier,title,creator,year,access-restricted-item&rows=$batch&page=${r.page}&output=json",2_000_000)
 JSONObject(String(bytes,Charsets.UTF_8)).getJSONObject("response")
 }
 ensureActive();recent.put(key,data);result=data
 scroll.scrollToItem(0)
 }catch(e:Exception){ensureActive();failure=e.messageForReader()}
 }
 val doc=selected
 if(doc!=null){
 BackHandler{selected=null}
 if(doc.has("provider"))CatalogEdition(lib,doc,{selected=null},route) else ArchiveEdition(lib,doc,{selected=null},route)
 return
 }
 var choosing by remember{mutableStateOf(false)}
 Box{
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp).guide("source").clickable{choosing=true},verticalAlignment=Alignment.CenterVertically){
 Text("Search in",color=muted,modifier=Modifier.weight(1f))
 Text(sources[source]+"  ⌄")
 }
 DropdownMenu(choosing,{choosing=false}){
 sources.forEachIndexed{i,label->
 DropdownMenuItem(text={Text(label)},onClick={choosing=false;if(source!=i){source=i;request=null;result=null;failure=""}})
 }
 }
 }
 OutlinedTextField(q,{q=it.take(200)},singleLine=true,label={Text(if(source==2)"Gutenberg title or author" else if(source>=4)"Page or phrase" else if(online)"Title, author, subject or ISBN" else "Title, author or ISBN")},
 modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),
 colors=OutlinedTextFieldDefaults.colors(unfocusedContainerColor=card,focusedContainerColor=card,unfocusedBorderColor=lineColor),
 keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={submit()}))
 if(!online){
 val hits=remember(index,q){if(q.isBlank())emptyList() else index.find(q)}
 if(q.isNotBlank()){
 Hint(if(hits.size==1)"1 match" else "${hits.size} matches")
 LazyColumn(Modifier.weight(1f)){
 items(hits,key={it.id()}){book->
 var origin by remember{mutableStateOf(Rect.Zero)}
 Column(Modifier.fillMaxWidth().onGloballyPositioned{origin=it.boundsInWindow()}.clickable{focus.clearFocus();route("");choose(book,origin)}.padding(vertical=12.dp)){
 Text(book.str("title"),fontFamily=serif,fontSize=18.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
 Text(book.str("author"),fontSize=13.sp,color=muted,maxLines=1)
 }
 HorizontalDivider(color=lineColor)
 }
 }
 }
 return
 }
 if(source==1)Row(verticalAlignment=Alignment.CenterVertically){
 Checkbox(openOnly,{openOnly=it})
 Text("Scanned text",Modifier.weight(1f),fontSize=13.sp)

 }
 val r=request
 val response=result
 when{
 r==null->Hint("Type two letters to search. Open a result to see available files.")
 failure.isNotBlank()->{Hint(failure);Action("Retry"){submit()}}
 response==null->LinearProgressIndicator(Modifier.fillMaxWidth())
 else->{
 val count=response.optInt("numFound")
 val docs=remember(response,r.query){
 val term=searchKey(r.query)
 response.optJSONArray("docs")?.objects().orEmpty().filter{validId.matches(it.str("identifier"))}.distinctBy{it.str("identifier")}.sortedBy{
 val title=searchKey(it.str("title"))
 val author=searchKey(it.label("creator"))
 when{title==term||author==term->0;title.startsWith(term)||author.startsWith(term)->1;term in author->2;term in title->3;else->4}
 }
 }
 Hint(if(response.optBoolean("prefix"))"Title matches · Page ${r.page}" else if(count==0)"No results. Try fewer words." else "%,d results  ·  Page %d".format(count,r.page))
 LazyColumn(Modifier.weight(1f),state=scroll){
 items(docs,key={it.str("identifier")}){book->
 val id=book.str("identifier")
 val artId=if(book.has("provider"))"catalog/$id" else id
 val image by produceState<Bitmap?>(images.get(artId),artId){if(!book.has("provider")||book.str("cover").isNotBlank())value=optionalCover(artId,book.str("cover"))}
 Row(Modifier.fillMaxWidth().clickable{focus.clearFocus();selected=book}.padding(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)){
 Box(Modifier.size(58.dp,84.dp).clip(RoundedCornerShape(4.dp)).background(card),contentAlignment=Alignment.Center){
 image?.let{Image(it.asImageBitmap(),null)}?:Text(if(source==1)"IA" else sources[source].take(2),color=muted)
 }
 Column{Text(book.str("title").ifBlank{id},fontFamily=serif,fontSize=18.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
 Text(listOf(book.label("creator"),book.str("year")).filter{it.isNotBlank()}.joinToString(" · "),color=muted,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
 if(book.optBoolean("access-restricted-item"))Hint("Restricted")
 }
 }
 HorizontalDivider(color=lineColor)
 }
 }
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
 TextButton({request=r.copy(page=r.page-1)},enabled=r.page>1){Text("Previous")}
 TextButton({request=r.copy(page=r.page+1)},enabled=r.page*batch<count){Text("Next")}
 }
 }
 }
}

@Composable internal fun ArchiveEdition(lib:Library,doc:JSONObject,back:()->Unit,route:(String)->Unit){
 val id=doc.str("identifier")
 var attempt by remember{mutableIntStateOf(0)}
 var item by remember(id){mutableStateOf<JSONObject?>(null)}
 var error by remember{mutableStateOf("")}
 var saving by remember{mutableStateOf(false)}
 val scope=rememberCoroutineScope()
 val cover by produceState<Bitmap?>(images.get(id),id){value=optionalCover(id)}
 LaunchedEffect(id,attempt){
 error=""
 try{item=withContext(Dispatchers.IO){JSONObject(String(fetchArchive("metadata/$id",6_000_000),Charsets.UTF_8))}}
 catch(e:Exception){ensureActive();error=e.messageForReader()}
 }
 val info=item?.optJSONObject("metadata")?:doc
 val title=info.str("title").ifBlank{doc.str("title").ifBlank{id}}
 val author=info.label("creator")
 val files=remember(item){item?.let(::archiveFiles).orEmpty()}
 var choice by remember(id){mutableStateOf<String?>(null)}
 val file=choice?.takeIf{it in files}?:files.firstOrNull()
 fun matchingBook()=lib.books.find{it.str("archiveKey")==id && (it.str("archiveFile")==file || it.str("archiveFile").isBlank()&&file==files.firstOrNull())}
 val existing=matchingBook()
 val restricted=info.optBoolean("access-restricted-item")||item?.optBoolean("is_dark")==true
 fun save(download:Boolean){
 if(saving)return
 saving=true;error=""
 scope.launch{
 try{
 val content=if(download&&file!=null)withContext(Dispatchers.IO){
 val bytes=fetchArchive("download/$id/"+encode(file),maxText)
 decodeArchive(bytes)
 }else null
 val image=withContext(Dispatchers.IO){(cover?:optionalCover(id))?.let(::photoData).orEmpty()}
 val binding=if(!restricted&&item!=null)archiveBinding(id,item!!) else emptyMap()
 val book=matchingBook()?.with()?:JSONObject().with(
 "id" to uid(),"archiveKey" to id,"title" to title,"author" to author,"color" to palette[(id.hashCode() and Int.MAX_VALUE)%palette.size],
 "format" to "Ebook","status" to states.first(),"shelves" to JSONArray(listOf("Internet Archive")),
 "year" to info.str("date").take(4),"publisher" to info.label("publisher"),"language" to info.label("language"),
 "isbn" to info.label("isbn").substringBefore(","),"description" to info.label("description").take(3500).replace(Regex("<[^>]*>"),""))
 if(file!=null){
 book.put("archiveFile",file)
 if(files.size>1&&existing==null)book.put("title",title+" · "+file.removeSuffix(".txt").removeSuffix("_djvu").substringAfterLast(" ").takeLast(50))
 }
 for((side,picture) in binding)if(book.str(side).isBlank())book.put(side,picture)
 if(book.str("image").isBlank())book.put("image",image)
 if(content!=null&&!book.readable())book.put("paperText",content.body).put("proseStart",content.start).put("paperOffset",content.start)
 lib.update(book);lib.selected=book.id();route("Details")
 }catch(e:Exception){ensureActive();error=e.messageForReader()}finally{saving=false}
 }
 }
 Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom=18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 TextButton(back){Text("‹  Back")}
 cover?.let{Image(it.asImageBitmap(),title,Modifier.align(Alignment.CenterHorizontally).height(175.dp))}
 Title(title,23)
 if(author.isNotBlank())Text(author)
 Hint(listOf(info.label("publisher"),info.str("date"),info.label("language")).filter{it.isNotBlank()}.joinToString(" · "))
 if(error.isNotBlank()){Hint(error);if(item==null)Action("Retry"){attempt++}}
 if(saving||item==null&&error.isBlank())LinearProgressIndicator(Modifier.fillMaxWidth())
 if(item!=null&&!saving){
 if(files.size>1){
 Hint("Choose a volume · Each file is saved separately")
 LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 items(files,key={it}){name->
 FilterChip(selected=file==name,onClick={choice=name},label={Text(name.removeSuffix(".txt").removeSuffix("_djvu").takeLast(50))})
 }
 }
 }
 Hint(when{
 existing?.readable()==true->"Available offline"
 restricted->"Restricted edition. Only the catalog entry can be saved."
 file!=null->"Downloadable text · Scanned text may contain errors."
 else->"No supported public text file. You can save the catalog entry."
 })
 if(!restricted&&file!=null){
 OnlineReading(title,author,info.label("language"),cover,"https://archive.org/download/$id/"+encode(file))
 if(existing?.readable()!=true)Action(if(existing==null)"Add to library & download" else "Download for offline reading"){save(true)}
 }
 if(existing==null)Action("Add to library · Details only"){save(false)}
 else Action("View in library"){lib.selected=existing.id();route("Details")}
 }
 val description=remember(info){android.text.Html.fromHtml(info.label("description").take(3500),0).toString().trim()}
 if(description.isNotEmpty())Text(description,fontSize=15.sp,lineHeight=22.sp)
 Hint("Internet Archive · $id")
 }
}
