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

import java.time.LocalDate
import java.net.URL
import java.net.URLEncoder
import androidx.compose.ui.graphics.drawscope.Stroke
import android.graphics.BitmapFactory

@Composable fun Progress(lib:Library,b:JSONObject,exit:()->Unit){
 val total=b.optInt("total")
 var pages by remember(b){mutableFloatStateOf(b.optInt("page").toFloat())}
 var correct by remember{mutableStateOf(false)}
 Hint(listOf("series","format","shelf","year","language").map{b.str(it)}.filter{it.isNotBlank()}.joinToString(" · "))
 var show by remember{mutableStateOf(false)}
 PickerButton(b.str("status")){show=true}
 if(show)ShelfDialog(onDismissRequest={show=false},title={Title("Reading status",21)},text={Column{states.forEach{s->
 TextButton({
 val next=b.with("demo" to false).applyReadingStatus(s)
 lib.update(next);show=false
 }){Text(s)}
 }}},confirmButton={DialogAction({show=false}){Text("Cancel")}})
 val rating=b.optDouble("rating",0.0)
 Row(verticalAlignment=Alignment.CenterVertically){
 for(star in 1..5)IconButton({lib.update(b.with("rating" to if(rating==star.toDouble())"" else star.toString(),"demo" to false))},Modifier.weight(1f)){
 Text(if(star<=rating)"★" else "☆",fontSize=25.sp)
 }
 Hint(if(rating>0)"$rating / 5" else "Rate")
 }
 if(total>0){
 Text("Page ${pages.roundToInt()} of $total  ·  ${(pages*100/total).roundToInt()}%")
 Slider(pages,{pages=it},valueRange=0f..total.toFloat(),onValueChangeFinished={
 val p=pages.roundToInt()
 if(p<b.optInt("page"))correct=true else if(p>b.optInt("page"))lib.log(b,p,0,false)
 })
 }
 fun reset(){correct=false;pages=b.optInt("page").toFloat()}
 if(correct)ShelfDialog(onDismissRequest={reset()},text={Text("Correct progress and keep previous sessions?")},confirmButton={DialogAction({lib.update(b.with("page" to pages.roundToInt(),"status" to states[1],"finished" to ""));correct=false}){Text("Correct")}},dismissButton={DialogAction({reset()}){Text("Cancel")}})
 TextButton({
 if(lib.data.str("timerId").isNotBlank()&&lib.data.str("timerId")!=b.id())lib.error="Finish your other session first."
 else{lib.tab=2;lib.selected=b.id();exit()}
 }){Text("Reading timer")}
}

@Composable fun Breakdown(lib:Library){
 var period by remember{mutableStateOf("All")}
 val today=LocalDate.now()
 val start=when(period){
 "Today"->today
 "Week"->today.minusDays(today.dayOfWeek.value-1L)
 "Month"->today.withDayOfMonth(1)
 "Year"->today.withDayOfYear(1)
 else->null
 }
 fun includes(date:String)=start==null||date in start.toString()..today.toString()
 val logs=lib.logs.filter{includes(it.str("date"))}
 val books=lib.books.filter{b->start==null||logs.any{it.id()==b.id()}||includes(b.str("finished"))}
 Title("Reading activity",22)
 LazyRow{items(listOf("Today","Week","Month","Year","All")){s->TextButton({period=s}){Text(s,color=if(period==s)Color.White else muted)}}}
 Hint("${logs.durationLabel()}  ·  ${logs.sumOf{it.optInt("pages")}} pages  ·  ${logs.size} sessions")
 val formats=books.groupingBy{it.str("format").ifBlank{"Other"}}.eachCount()
 if(books.isNotEmpty()){
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(24.dp)){
 Canvas(Modifier.size(90.dp).padding(7.dp)){
 var a=-90f
 formats.values.forEachIndexed{i,n->
 val sweep=360f*n/books.size
 drawArc(Color.White.copy(alpha=1f-.7f*i/formats.size),a,sweep,false,style=Stroke(12.dp.toPx()))
 a+=sweep
 }
 }
 Column{formats.forEach{(k,v)->Hint("$k  ·  $v")}}
 }
 val tags=books.flatMap{it.str("tags").split(",")}.map{it.trim()}.filter{it.isNotBlank()}.groupingBy{it}.eachCount()
 if(tags.isNotEmpty()){Title("Genres and tags",19);tags.entries.sortedByDescending{it.value}.take(10).forEach{Hint("${it.key}  ·  ${it.value}")}}
 }
}

private fun fetchJson(url:String)=URL(url).openConnection().apply{
 connectTimeout=6000;readTimeout=8000
}.getInputStream().bufferedReader().use{JSONObject(it.readText())}

suspend fun catalogue(query:String)=withContext(Dispatchers.IO){
 val q=URLEncoder.encode(query.trim(),"UTF-8")
 val google=async{runCatching{
 fetchJson("https://www.googleapis.com/books/v1/volumes?q=$q").optJSONArray("items")?.objects().orEmpty().map{
 val v=it.getJSONObject("volumeInfo")
 val cover=v.optJSONObject("imageLinks")?.str("thumbnail").orEmpty().replace("http:","https:")
 val ids=v.optJSONArray("industryIdentifiers")?.objects().orEmpty()
 JSONObject().with("title" to v.str("title"),"author" to v.optJSONArray("authors")?.strings().orEmpty().joinToString(", "),"publisher" to v.str("publisher"),"year" to v.str("publishedDate").take(4),"isbn" to ids.maxByOrNull{it.str("identifier").length}?.str("identifier").orEmpty(),"total" to v.str("pageCount"),"description" to v.str("description"),"language" to v.str("language"),"url" to cover)
 }
 }.getOrDefault(emptyList())}
 val open=runCatching{
 fetchJson("https://openlibrary.org/search.json?q=$q&limit=10&fields=title,author_name,first_publish_year,isbn,cover_i,number_of_pages_median,publisher,language").getJSONArray("docs").objects().map{v->
 val cover=v.optInt("cover_i")
 JSONObject().with("title" to v.str("title"),"author" to v.optJSONArray("author_name")?.strings().orEmpty().joinToString(", "),"year" to v.str("first_publish_year"),"isbn" to v.optJSONArray("isbn")?.optString(0).orEmpty(),"total" to v.str("number_of_pages_median"),"publisher" to v.optJSONArray("publisher")?.optString(0).orEmpty(),"language" to v.optJSONArray("language")?.optString(0).orEmpty(),"url" to if(cover>0)"https://covers.openlibrary.org/b/id/$cover-L.jpg" else "")
 }
 }.getOrDefault(emptyList())
 (google.await()+open).distinctBy{it.str("isbn").ifBlank{it.str("title")+it.str("year")}}
}

suspend fun downloadCover(url:String)=withContext(Dispatchers.IO){
 runCatching{
 require(url.startsWith("https://"))
 URL(url).openConnection().apply{connectTimeout=5000;readTimeout=6000}.getInputStream().use{photoData(requireNotNull(BitmapFactory.decodeStream(it)))}
 }.getOrDefault("")
}

@Composable fun Editions(query:String,choose:(JSONObject)->Unit){
 val scope=rememberCoroutineScope()
 var results by remember(query){mutableStateOf(emptyList<JSONObject>())}
 var status by remember(query){mutableStateOf("")}
 Action("Find editions"){
 if(query.isBlank())status="Enter a title or ISBN first."
 else if(status!="Searching…")scope.launch{
 status="Searching…";results=catalogue(query);status=if(results.isEmpty())"No editions found. Check your connection or try a different title." else ""
 }
 }
 if(status.isNotBlank())Hint(status)
 if(results.isNotEmpty())LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)){
 items(results){v->
 val cover by produceState<String?>(null,v){value=downloadCover(v.str("url"))}
 val bitmap=remember(cover){photo(cover.orEmpty())?.asImageBitmap()}
 Column(Modifier.width(132.dp).clickable(enabled=cover!=null){
 choose(v.with("image" to cover.orEmpty()));results=emptyList();status=if(bitmap==null)"Cover unavailable for this edition." else ""
 }){
 if(bitmap!=null)Image(bitmap,v.str("title"),Modifier.size(98.dp,142.dp)) else Hint(if(cover==null)"Loading…" else "No cover")
 Text(v.str("title"),maxLines=2);Hint(v.str("author"));Hint(v.str("year")+" "+v.str("publisher"))
 }
 }
 }
}

