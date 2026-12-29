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
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.net.HttpURLConnection
import java.net.URL

fun parseCsv(source:String):List<List<String>>{
 val rows=mutableListOf<List<String>>();var row=mutableListOf<String>()
 val field=StringBuilder();var quoted=false;var i=0
 val delimiter=if(source.lineSequence().first().count{it=='\t'}>source.lineSequence().first().count{it==','})'\t' else ','
 while(i<source.length){
 val c=source[i++]
 when{
 c=='"'&&quoted&&source.getOrNull(i)=='"'->{field.append('"');i++}
 c=='"'&&(quoted||field.isEmpty())->quoted=!quoted
 !quoted&&(c==delimiter||c=='\n')->{
 row.add(field.toString().trim());field.clear()
 if(c=='\n'){if(row.any{it.isNotBlank()})rows.add(row);row=mutableListOf()}
 }
 else->field.append(c)
 }
 }
 require(!quoted)
 if(field.isNotEmpty()||row.isNotEmpty()){row.add(field.toString().trim());rows.add(row)}
 return rows
}
fun importBooks(t:String,db:JSONObject):Pair<JSONObject,String>{
 val text=t.removePrefix("\uFEFF")
 val goodreads=text.lineSequence().first().contains("Exclusive Shelf",true)
 val rows=if(!goodreads&&text.contains("=========="))text.split("==========").mapNotNull{block->
 val ls=block.trim().lines()
 if(ls.size<3)null else mapOf("title" to ls[0].substringBeforeLast(" ("),"author" to ls[0].substringAfterLast(" (","").trimEnd(')'),"highlight" to ls.drop(2).joinToString("\n").trim(),"page" to Regex("page\\s+(\\d+)").find(ls[1])?.groupValues?.get(1).orEmpty(),"kind" to if(ls[1].contains("note",true))"Note" else "Quote")
 }else{
 val parsed=parseCsv(text);require(parsed.size>=2)
 val headers=parsed.first().map{it.trim().lowercase()}
 parsed.drop(1).map{headers.zip(it).toMap()}
 }
 val books=db.getJSONArray("books").objects().toMutableList()
 val notes=db.getJSONArray("notes").objects().toMutableList()
 val logs=db.getJSONArray("logs").objects().toMutableList()
 val start=books.size;val before=notes.size;var skip=0
 fun key(title:String,author:String)=title.trim().lowercase() to author.trim().lowercase()
 fun canonical(value:String)=if(value.length==10)"978"+value.take(9) else if(value.length==13)value.take(12) else value
 val codes=books.filter{it.str("isbn").isNotBlank()}.associateBy{canonical(it.str("isbn").filter{c->c.isDigit()||c=='X'})}.toMutableMap()
 val titles=books.associateBy{key(it.str("title"),it.str("author"))}.toMutableMap()
 val ids=books.filter{it.str("goodreadsId").isNotBlank()}.associateBy{it.str("goodreadsId")}.toMutableMap()
 for(row in rows){
 fun col(vararg names:String)=names.firstNotNullOfOrNull{row[it]?.takeIf(String::isNotBlank)}.orEmpty()
 val title=col("title","book title","book","name","bookname","书名","图书名称")
 if(title.isBlank()){skip++;continue}
 val author=col("author","authors","author name","作者")
 val isbn=listOf("isbn13","isbn-13","isbn").map{col(it).uppercase().filter{c->c.isDigit()||c=='X'}}.firstOrNull{it.isNotBlank()}.orEmpty()
 val gid=if(goodreads)col("book id") else ""
 val note=col("highlight","highlighted text","quote","note","划线内容","摘录","笔记内容")
 var book=ids[gid]?:codes[canonical(isbn)]?:titles[key(title,author)]?:if(author.isBlank()&&!goodreads)books.find{it.str("title").equals(title,true)} else null
 val existed=book!=null
 if(book==null){
 val status=when(col("exclusive shelf","status","read status","reading status","阅读状态").lowercase()){
 "read","finished","已读","读过"->states[2]
 "currently-reading","currently reading","reading","在读"->states[1]
 "on hold","paused"->states[3]
 "dnf","abandoned"->states[4]
 else->states[0]}
 val total=col("number of pages","pages","total","page count").toIntOrNull()?:0
 val date=col("date read","finished","finish date").replace('/','-')
 val finished=runCatching{LocalDate.parse(date,java.time.format.DateTimeFormatter.ofPattern("uuuu-M-d")).toString()}.getOrDefault(date)
 val shelves=if(goodreads)col("bookshelves").split(',').map{it.trim()}.filter{it.isNotEmpty()&&it!=col("exclusive shelf")}.distinct() else listOf(col("shelf","bookshelves"))
 book=JSONObject().with("id" to uid(),"title" to title,"author" to author,"isbn" to isbn,"status" to status,"total" to total,"color" to palette[books.size%8],"page" to if(status==states[2])total else 0,"finished" to finished,"rating" to col("my rating","rating"),"review" to col("my review","review"),"publisher" to col("publisher"),"year" to col("year published","year"),"shelf" to shelves.firstOrNull().orEmpty(),"shelves" to JSONArray(shelves.drop(1)),"genre" to col("genre"),"goodreadsId" to gid,"image" to col("image","cover"))
 if(goodreads){
 book.put("dateAdded",col("date added")).put("format",col("binding")).put("readCount",col("read count").toIntOrNull()?:0)
 if(gid.isNotBlank())ids[gid]=book
 }
 if(isbn.isNotBlank())codes[canonical(isbn)]=book
 titles[key(title,author)]=book
 books.add(book)
 if(status==states[2]&&date.isNotBlank())logs.add(JSONObject().with("id" to book.id(),"date" to finished,"done" to true,"pages" to if(goodreads)0 else total,"minutes" to 0))
 }
 if(note.isNotEmpty()&&notes.none{it.id()==book.id()&&it.str("text")==note}){
 notes.add(JSONObject().with("id" to book.id(),"kind" to col("kind").ifEmpty{"Quote"},"text" to note,"page" to col("page","page number","location"),"date" to LocalDate.now().toString()))
 }else if(existed)skip++
 }
 return db.with("books" to JSONArray(books),"notes" to JSONArray(notes),"logs" to JSONArray(logs)) to "${books.size-start} new books, ${notes.size-before} notes, $skip skipped"
}
fun exportList(lib:Library):String{
 val keys=listOf("title","author","isbn","total","status","page","rating","review","shelf","finished")
 return keys.joinToString(",")+"\n"+lib.books.joinToString("\n"){b->keys.joinToString(","){k->"\""+b.str(k).replace("\"","\"\"")+"\""}}
}
@Composable fun Transfers(lib:Library){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope()
 var message by remember{mutableStateOf("")}
 var candidate by remember{mutableStateOf<JSONObject?>(null)}
 var original by remember{mutableStateOf<JSONObject?>(null)}
 var markdown by remember{mutableStateOf(false)}
 val exporter=rememberLauncherForActivityResult(CreateDocument("text/plain")){uri->if(uri!=null)scope.launch(Dispatchers.IO){
 runCatching{val content=if(markdown)lib.notes.joinToString("\n\n"){n->"## "+lib.books.find{it.id()==n.id()}?.str("title")+" · "+n.str("date")+"\n\n"+n.str("text")} else exportList(lib)
 ctx.contentResolver.openOutputStream(uri)!!.bufferedWriter().use{it.write(content)}}.onFailure{lib.error="Could not export the file."}
 }}
 val importer=rememberLauncherForActivityResult(OpenDocument()){uri->if(uri!=null)scope.launch{
 original=lib.data
 runCatching{withContext(Dispatchers.IO){importBooks(ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use{it.readText()},original!!)}}.onSuccess{candidate=it.first;message=it.second}.onFailure{lib.error="Check the column names and the file format."}
 }}
 Hint("Export your library from Goodreads, then select the CSV. Review the totals before importing. Existing books stay unchanged.")
 Action("Import Goodreads, CSV or Kindle clippings"){importer.launch(arrayOf("*/*"))}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Action("Book list CSV"){markdown=false;exporter.launch("books.csv")}
 Action("Notes Markdown"){markdown=true;exporter.launch("notes.md")}
 }
 if(candidate!=null)ShelfDialog(onDismissRequest={candidate=null},text={Text(message)},dismissButton={DialogAction({candidate=null}){Text("Cancel")}},confirmButton={DialogAction({if(lib.data===original)lib.save(candidate!!) else lib.error="The library changed. Reopen the file.";candidate=null}){Text("Import")}})
}

