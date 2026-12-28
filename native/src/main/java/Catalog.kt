package app.q04ti.shelf.compose

import android.content.res.AssetManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.util.zip.GZIPInputStream

internal val sources=listOf("My library","Internet Archive","Gutenberg","Open Library","Wikisource","ويكي مصدر")
private fun wiki(provider:Int)="https://"+(if(provider==5)"ar" else "en")+".wikisource.org"
private fun rows(count:Int,docs:List<JSONObject>)=JSONObject().with("numFound" to count,"docs" to JSONArray(docs))
private suspend fun remote(url:String,limit:Int=3_000_000):JSONObject{
 val data=JSONObject(String(fetchBook(url,limit),Charsets.UTF_8))
 if(data.has("error"))throw ArchiveProblem(data.getJSONObject("error").str("info").take(180))
 return data
}

// Keep just one contiguous string, never a JSON object for every catalog entry.
private var catalog=java.lang.ref.SoftReference<String>(null)
@Synchronized private fun titles(assets:AssetManager):String=catalog.get()?:
 GZIPInputStream(assets.open("gutenberg.tsv.gz")).bufferedReader().use{it.readText()}.also{catalog=java.lang.ref.SoftReference(it)}

internal suspend fun gutenberg(text:String,q:String,page:Int):JSONObject {
 val terms=q.trim().split(Regex("\\s+"))
 val matches=List(3){mutableListOf<String>()}
 var total=0
 val context=currentCoroutineContext()
 text.lineSequence().forEachIndexed{i,row->
 if(i%512==0)context.ensureActive()
 if(terms.all{row.contains(it,true)}){
 val title=row.substringAfter('\t').substringBefore('\t')
 val rank=when{title.equals(q,true)->0;title.startsWith(q,true)->1;else->2}
 total++
 if(matches[rank].size<page*batch)matches[rank].add(row)
 }
 }
 val docs=matches.asSequence().flatten().drop((page-1)*batch).take(batch).map{
 val (id,title,author,language)=it.split('\t')
 JSONObject().with("provider" to 2,"identifier" to "pg-$id","number" to id,"title" to title,
 "creator" to author,"language" to language,"cover" to "https://www.gutenberg.org/cache/epub/$id/pg$id.cover.medium.jpg")
 }.toList()
 return rows(total,docs)
}

internal suspend fun catalogResults(assets:AssetManager,p:Int,q:String,page:Int):JSONObject {
 val term=encode(q)
 if(p==2)return gutenberg(titles(assets),q,page)
 if(p==3){
 val data=remote("https://openlibrary.org/search.json?q=$term&fields=key,title,author_name,first_publish_year,cover_i,ia,isbn&limit=$batch&page=$page")
 return rows(data.getInt("numFound"),data.getJSONArray("docs").objects().map{d->
 val cover=d.optLong("cover_i")
 JSONObject().with("provider" to p,"identifier" to "ol-"+d.str("key").substringAfterLast('/'),
 "title" to d.str("title"),"creator" to d.optJSONArray("author_name")?.strings().orEmpty().take(4).joinToString(),
 "year" to d.str("first_publish_year"),"isbn" to d.optJSONArray("isbn")?.optString(0).orEmpty(),
 "editions" to JSONArray(d.optJSONArray("ia")?.strings().orEmpty().filter{it.matches(Regex("[A-Za-z0-9_][A-Za-z0-9_.-]{0,149}"))}.distinct()),
 "cover" to if(cover>0)"https://covers.openlibrary.org/b/id/$cover-L.jpg?default=false" else "")
 })
 }
 val offset=(page-1)*batch
 val base=wiki(p)+"/w/api.php?action=query&format=json"
 val search=try{remote("$base&list=search&srsearch=$term&srlimit=$batch&sroffset=$offset&srprop=").getJSONObject("query")}
 catch(e:ArchiveProblem){null}
 val entries=search?.getJSONArray("search")?.objects()?:remote("$base&list=allpages&apprefix=$term&aplimit=500")
 .getJSONObject("query").getJSONArray("allpages").objects()
 val count=search?.getJSONObject("searchinfo")?.getInt("totalhits")?:entries.size
 val visible=if(search==null)entries.drop(offset).take(batch) else entries
 return rows(count,visible.map{d->
 val id=d.getLong("pageid")
 JSONObject().with("provider" to p,"identifier" to "wiki-$p-$id","number" to id,"title" to d.str("title"),
 "language" to if(p==5)"ar" else "en","creator" to sources[p])
 }).put("prefix",search==null&&count>0)
}

private suspend fun manuscript(doc:JSONObject):String{
 val p=doc.getInt("provider")
 val n=doc.getLong("number")
 if(p==2)return decodeArchive(fetchBook("https://www.gutenberg.org/cache/epub/$n/pg$n.txt",maxText)).body
 val html=remote(wiki(p)+"/w/api.php?action=parse&pageid=$n&prop=text&formatversion=2&format=json",maxText)
 .getJSONObject("parse").getString("text")
 val clean=html.replace(Regex("(?is)<(style|script)\\b[^>]*>.*?</\\1>"),"")
 val text=android.text.Html.fromHtml(clean,android.text.Html.FROM_HTML_MODE_COMPACT).toString().trim()
 if(text.isBlank())throw ArchiveProblem("No text available on this page.")
 return text
}

internal fun bindingFiles(item:JSONObject):Map<String,String>{
 val files=item.optJSONArray("files")?.objects().orEmpty().filterNot{it.optBoolean("private")}.map{it.str("name")}
 return mapOf("spine" to "spine","back" to "back(?:[_ -]?cover)?","image" to "front(?:[_ -]?cover)?").mapNotNull{(side,word)->
 val pattern=Regex("(?i)(?:^|[_ .-])$word\\.(?:jpe?g|png|webp)$")
 files.firstOrNull{!it.contains('/')&&pattern.containsMatchIn(it)}?.let{side to it}
 }.toMap()
}

internal suspend fun archiveBinding(id:String,item:JSONObject)=withContext(Dispatchers.IO){
 bindingFiles(item).mapNotNull{(side,name)->
 val image=optionalCover("binding/$id/$name","https://archive.org/download/$id/"+encode(name))
 image?.let{side to photoData(it)}
 }.toMap()
}

@Composable internal fun CatalogEdition(lib:Library,doc:JSONObject,back:()->Unit,route:(String)->Unit){
 val p=doc.getInt("provider")
 val key=doc.str("identifier")
 val url=doc.str("cover")
 var archive by remember(key){mutableStateOf("")}
 if(archive.isNotBlank()){
 BackHandler{archive=""}
 key(archive){ArchiveEdition(lib,doc.with("identifier" to archive),{archive=""},route)}
 return
 }
 val cover by produceState<Bitmap?>(null,key){if(url.isNotBlank())value=optionalCover("catalog/$key",url)}
 val scope=rememberCoroutineScope()
 var busy by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf("")}
 val existing=lib.books.find{it.str("catalogKey")==key}
 fun save(read:Boolean){
 if(busy)return
 busy=true;error=""
 scope.launch{
 try{
 val (body,picture)=withContext(Dispatchers.IO){
 val text=if(read)manuscript(doc) else ""
 val pic=if(url.isBlank())null else cover?:optionalCover("catalog/$key",url)
 text to pic?.let(::photoData).orEmpty()
 }
 ensureActive()
 val book=lib.books.find{it.str("catalogKey")==key}?.with()?:JSONObject().with(
 "id" to uid(),"catalogKey" to key,"title" to doc.str("title"),"author" to doc.str("creator"),
 "language" to doc.str("language"),"year" to doc.str("year"),"isbn" to doc.str("isbn"),
 "format" to "Ebook","status" to states.first(),"shelves" to JSONArray(listOf(sources[p])),
 "color" to palette[(key.hashCode() and Int.MAX_VALUE)%palette.size])
 if(p>=4)book.put("description",sources[p]+" contributors · "+wiki(p)+"/?curid="+doc.str("number")+" · CC BY-SA · https://creativecommons.org/licenses/by-sa/4.0/")
 if(book.str("image").isBlank())book.put("image",picture)
 if(body.isNotBlank()&&!book.readable())book.put("paperText",body)
 lib.update(book);lib.selected=book.id();route("Details")
 }catch(e:Exception){ensureActive();error=e.messageForReader()}finally{busy=false}
 }
 }
 Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
 TextButton(back){Text("‹  Back")}
 cover?.let{Image(it.asImageBitmap(),null,Modifier.height(180.dp).align(Alignment.CenterHorizontally))}
 Title(doc.str("title"),23)
 Hint(doc.str("creator"))
 if(p>=4)Hint("Opens the selected Wikisource page. Chapters may be separate pages.")
 if(p==3)Hint("Save this catalog record or check linked Internet Archive editions to read online or download.")
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth()) else {
 if(existing!=null)Action("Open in library"){lib.selected=existing.id();route("Details")}
 if(p!=3){
 val n=doc.getLong("number")
 OnlineReading(doc.str("title"),doc.str("creator"),doc.str("language"),cover,if(p==2)"https://www.gutenberg.org/cache/epub/$n/pg$n.txt" else null){manuscript(doc)}
 if(existing?.readable()!=true)Action(if(existing==null)"Add to library & download" else "Download for offline reading"){save(true)}
 }
 if(existing==null)Action("Add to library · Details only"){save(false)}
 if(error.isNotBlank())Hint(error)
 val ids=remember(doc){doc.optJSONArray("editions")?.strings().orEmpty()}
 var limit by remember{mutableIntStateOf(6)}
 ids.take(limit).forEach{id->TextButton({archive=id}){Text("Check edition · $id")}}
 if(ids.size>limit)Action("More editions"){limit+=12}
 }
 }
}
