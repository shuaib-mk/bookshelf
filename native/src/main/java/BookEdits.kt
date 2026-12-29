package app.q04ti.shelf.compose

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.*
import org.json.*

internal fun editedBook(book:JSONObject,from:Int,to:Int,replacement:String):JSONObject {
 val body=book.str("paperText")
 require(from in 0..to&&to<=body.length)
 val delta=replacement.length-(to-from)
 require(body.length.toLong()+delta in 1L..maxText.toLong())
 val text=body.replaceRange(from,to,replacement)
 require(text.isNotBlank())
 var first=from
 while(first<to&&first-from<replacement.length&&body[first]==replacement[first-from])first++
 var last=to
 while(last>first&&last+delta>first&&body[last-1]==text[last+delta-1])last--
 fun shift(n:Int)=when{
 n<first->n
 n>=last->n+delta
 else->minOf(n,last+delta)
 }.coerceIn(0,text.lastIndex)
 val next=book.with("paperText" to text,"demo" to false,"edited" to true)
 for(field in listOf("paperOffset","proseStart"))if(book.has(field)){
 val old=book.optInt(field)
 next.put(field,if(old==0)0 else shift(old))
 }
 for(field in listOf("folds","visitedOffsets"))book.optJSONArray(field)?.let{a->
 next.put(field,JSONArray(List(a.length()){shift(a.getInt(it))}))
 }
 book.optJSONArray("marks")?.let{marks->
 next.put("marks",JSONArray(marks.objects().map{mark->
 val copy=mark.with("at" to shift(mark.optInt("at")))
 mark.optJSONArray("points")?.let{pts->
 copy.put("points",JSONArray(List(pts.length()){i->
 val point=pts.getJSONArray(i)
 JSONArray(List(point.length()){j->if(j==0)shift(point.getInt(0)) else point.get(j)})
 }))
 }
 copy
 }))
 }
 return next
}

internal fun sectionEdges(body:String):IntArray {
 val edges=mutableListOf(0)
 var pos=0
 while(pos<body.length){
 var end=minOf(pos+2800,body.length)
 if(end<body.length){
 val newline=body.lastIndexOf('\n',end-1)
 if(newline>pos+1400)end=newline+1
 if(body[end-1].isHighSurrogate())end--
 }
 edges.add(end)
 pos=end
 }
 return edges.toIntArray()
}

@Composable internal fun BookTextEditor(lib:Library,b:JSONObject,close:()->Unit){
 val body=b.str("paperText")
 val bounds by produceState<IntArray?>(null,body){value=withContext(Dispatchers.Default){sectionEdges(body)}}
 val edges=bounds?:return
 var part by remember{mutableIntStateOf(edges.indexOfLast{it<=b.optInt("paperOffset")}.coerceIn(0,edges.size-2))}
 val start=edges[part]
 val end=edges[part+1]
 val original=remember(body,part){body.substring(start,end)}
 var draft by remember(part){mutableStateOf(original)}
 var term by remember{mutableStateOf("")}
 var hit by remember{mutableIntStateOf(-1)}
 var busy by remember{mutableStateOf(false)}
 var message by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 val dirty=original!=draft
 var confirm by remember{mutableStateOf(false)}
 fun cancel(){if(!busy){if(dirty)confirm=true else close()}}
 Dialog(onDismissRequest={cancel()}){
 Surface(color=panelColor,shape=MaterialTheme.shapes.large){
 Column(Modifier.padding(14.dp).imePadding(),verticalArrangement=Arrangement.spacedBy(6.dp)){
 Title("Edit local text",20)
 Row(verticalAlignment=Alignment.CenterVertically){
 OutlinedTextField(term,{term=it;hit=-1},Modifier.weight(1f),singleLine=true,label={Text("Find passage")},enabled=!busy&&!dirty)
 TextButton(enabled=!busy&&!dirty&&term.isNotBlank(),onClick={
 busy=true
 scope.launch{
 val match=withContext(Dispatchers.Default){body.indexOf(term,hit+1,true).takeIf{it>=0}?:body.indexOf(term,0,true)}
 hit=match
 if(match>=0)part=edges.indexOfLast{it<=match}
 message=if(match<0)"No match" else "Match at character "+(match-edges[part]+1)
 busy=false
 }
 }){Text("Find")}
 }
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
 TextButton({part--;message=""},enabled=!busy&&!dirty&&part>0){Text("‹ Prev")}
 Text("${part+1} / ${edges.size-1}")
 TextButton({part++;message=""},enabled=!busy&&!dirty&&part<edges.size-2){Text("Next ›")}
 }
 key(part,hit){
 var field by remember{mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(draft,
 if(hit in start until end)androidx.compose.ui.text.TextRange(hit-start,minOf(hit-start+term.length,draft.length)) else androidx.compose.ui.text.TextRange.Zero))}
 OutlinedTextField(field,{field=it;draft=it.text},Modifier.weight(1f,fill=false).fillMaxWidth(),enabled=!busy,maxLines=14)
 }
 if(message.isNotBlank())Hint(message)
 Row{
 TextButton({cancel()},enabled=!busy){Text("Cancel")}
 Button(enabled=!busy&&dirty,onClick={
 busy=true
 scope.launch{
 try{
 val next=withContext(Dispatchers.Default){editedBook(b,start,end,draft)}
 if(lib.books.find{it.id()==b.id()}!==b)message="Book changed. Reopen the editor."
 else{lib.update(next);close()}
 }catch(e:Exception){ensureActive();message="Could not save. Check the text and length."}
 finally{busy=false}
 }
 }){Text("Save changes")}
 }
 }
 }
 }
 if(confirm)ShelfDialog(onDismissRequest={confirm=false},text={Text("Discard unsaved changes?")},confirmButton={DialogAction(close){Text("Discard")}},dismissButton={DialogAction({confirm=false}){Text("Keep editing")}})
}

@Composable internal fun ArtworkExport(b:JSONObject){
 val ctx=LocalContext.current
 val art=artLocal.current
 val scope=rememberCoroutineScope()
 var side by remember{mutableStateOf("image")}
 var result by remember{mutableStateOf("")}
 val export=rememberLauncherForActivityResult(CreateDocument("image/png")){uri->
 if(uri!=null)scope.launch{
 val field=side
 result=try{
 withContext(Dispatchers.IO){
 val bitmap=photo(b.str(field))?:art.face(b,field)
 ctx.contentResolver.openOutputStream(uri)!!.use{check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
 }
 "Saved artwork"
 }catch(e:Exception){ensureActive();"Couldn’t save artwork"}
 }
 }
 Disclosure("Download book artwork"){
 Hint("Saves the available image or a Readvyn rendering where the source has no scan.")
 for((field,label) in listOf("image" to "Front","spine" to "Spine","back" to "Back")){
 TextButton({
 side=field
 export.launch(b.str("title").take(64).replace('/','-')+"-"+label+".png")
 }){Text(label+if(b.str(field).isBlank())" · Readvyn rendering" else " · Saved image")}
 }
 if(result.isNotBlank())Hint(result)
 }
}
