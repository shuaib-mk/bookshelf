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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import org.json.*
import kotlinx.coroutines.*
import kotlin.math.*

import androidx.activity.result.contract.ActivityResultContracts.*
import android.graphics.ImageDecoder
import android.net.Uri
import java.time.LocalDate
import java.io.File
import androidx.core.content.FileProvider

@Composable private fun SupportDeveloper(lib:Library){
 val browser=LocalUriHandler.current
 Surface(
  onClick={openCoffee(browser,lib)},
  modifier=Modifier.fillMaxWidth(),
  shape=RoundedCornerShape(18.dp),
  color=Color(0xff10281d),
  border=BorderStroke(1.dp,Color(0x40ffffff))
 ){
  Box{
   Image(painterResource(R.drawable.support_forest),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
   Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
    0f to Color(0xf5091e16),.54f to Color(0xce092116),1f to Color(0x10092116))))
   Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
    Text("Support the dev",fontFamily=serif,fontSize=23.sp,color=Color.White)
    Row(Modifier.background(Color(0xffffdd52),RoundedCornerShape(50)).padding(horizontal=14.dp,vertical=9.dp),
     verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
     Icon(Icons.Outlined.LocalCafe,null,Modifier.size(19.dp),tint=bg)
     Text("Buy me a coffee",Modifier.weight(1f,fill=false),color=bg,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
     Icon(Icons.Outlined.NorthEast,"Opens in browser",Modifier.size(16.dp),tint=bg)
    }
   }
  }
 }
}

@Composable fun Field(name:String,value:String,change:(String)->Unit){
 OutlinedTextField(value,change,colors=OutlinedTextFieldDefaults.colors(unfocusedContainerColor=card,focusedContainerColor=card,unfocusedBorderColor=lineColor),maxLines=6,label={Text(name)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp))
}
@Composable fun Journal(lib:Library,tab:Int,panel:(String)->Unit){
 val b=lib.books.find{it.id()==lib.data.str("timerId")}?:lib.book
 LazyColumn(Modifier.fillMaxSize().padding(horizontal=18.dp),contentPadding=PaddingValues(bottom=tabClearance.current),verticalArrangement=Arrangement.spacedBy(14.dp)){
 if(tab==2)item{
 Title("Reading",32,Modifier.padding(top=14.dp))
 }
 when(tab){
 2->{
 if(b!=null)item{
 PanelCard{
 PickerButton(b.str("title")){panel("Choose book")}
 SessionClock(lib,b,panel)
 }
 }else item{Action("+ Add book"){panel("Add book")}}
 item{Title("Recent sessions",21)}
 if(lib.logs.isEmpty())item{Hint("Start a session to build your streak.")}
 items(lib.logs.take(25)){entry->
 Hint((lib.books.find{it.id()==entry.id()}?.str("title")?:"")+" · "+entry.str("date")+" · "+listOf(entry).durationLabel())
 }
 }
 3->{
 item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Title("Notes");if(b!=null)Action("+ Note"){panel("Note")}}}
 if(lib.notes.isEmpty())item{Hint("Save a quote or thought as you read.")}
 items(lib.notes){n->
 Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(16.dp)).padding(18.dp)){
 Hint((lib.books.find{it.id()==n.id()}?.str("title")?:"")+" · "+n.str("date"))
 Title(n.str("text"),18)
 TextButton({lib.save(lib.data.with("notes" to JSONArray(lib.notes.filter{it!==n})))}){Text("Remove")}
 }
 }
 }
 else->{
 // Keep the calendar composed while day details push it across the viewport edge.
 item("weekly-and-calendar"){
  Column(verticalArrangement=Arrangement.spacedBy(14.dp)){
   WeeklyShelf(lib)
   Column(Modifier.graphicsLayer(),verticalArrangement=Arrangement.spacedBy(10.dp)){Insights(lib)}
  }
 }

 val entries=lib.logs
 val days=entries.map{it.str("date")}.distinct()
 val values=mapOf("Books in library" to lib.books.size,"Finished" to lib.books.count{it.str("status")==states[2]},"Reading days" to days.size,"Pages logged" to entries.sumOf{it.optInt("pages")},"Minutes read" to entries.readingMinutes(),"Notes" to lib.notes.size)
 items(values.keys.toList()){label->Row(Modifier.fillMaxWidth().padding(vertical=6.dp),horizontalArrangement=Arrangement.SpaceBetween){Text(label);Title(values[label].toString(),23)}}
 item{Title("Last seven days",22)}
 items((6 downTo 0).toList()){i->
 val day=LocalDate.now().minusDays(i.toLong()).toString()
 val mins=entries.filter{it.str("date")==day}.readingMinutes()
 Hint("$day    $mins min")
 LinearProgressIndicator(progress={(mins.toFloat()/max(1,lib.data.optInt("daily",30))).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
 }
 }
 }
 }
}
@Composable fun Panels(lib:Library,choose:(JSONObject,androidx.compose.ui.geometry.Rect)->Unit,name:String,amount:State<Float>,panelScroll:ScrollState,route:(String)->Unit,query:(String)->Unit,filter:(String)->Unit,exit:()->Unit){
 val b=lib.book?:JSONObject()
 val ctx=LocalContext.current
 val scope=rememberCoroutineScope()
 var confirm by remember(name){mutableStateOf("")}
 var pending by remember{mutableStateOf<JSONObject?>(null)}
 var busy by remember{mutableStateOf(false)}
 var manuscript by remember{mutableStateOf<String?>(null)}
 fun replacePaper(text:String,approved:Boolean=false){
 if(text==b.str("paperText")){route("Read");return}
 if(!approved&&b.readable()){manuscript=text;return}
 lib.update(b.with("paperText" to text,"proseStart" to 0,"paperOffset" to 0,"paperIndex" to 0,"marks" to JSONArray(),"folds" to JSONArray(),"progressText" to 0.0,"demo" to false))
 route("Read")
 }
 manuscript?.let{paper->ShelfDialog(onDismissRequest={manuscript=null},text={Text("Replace the text and clear its annotations and folded corners?")},confirmButton={DialogAction({manuscript=null;replacePaper(paper,true)}){Text("Replace")}},dismissButton={DialogAction({manuscript=null}){Text("Cancel")}})}
 val file=rememberLauncherForActivityResult(OpenDocument()){uri->
 if(uri!=null)scope.launch{
 busy=true
 runCatching{
 if(name=="Settings"){
 pending=withContext(Dispatchers.IO){JSONObject(readBackup(ctx.contentResolver.openInputStream(uri)!!))}
 confirm="Replace your library with ${pending!!.getJSONArray("books").length()} books from this backup? Sync will disconnect."
 }else{
 val text=withContext(Dispatchers.IO){readBackup(ctx.contentResolver.openInputStream(uri)!!)}
 require(text.isNotBlank()&&text.length<=maxText);replacePaper(text)
 }
 }.onFailure{lib.error="Could not read this file."}
 busy=false
 }
 }
 val export=rememberLauncherForActivityResult(CreateDocument("application/json")){uri->if(uri!=null)scope.launch(Dispatchers.IO){
 runCatching{ctx.contentResolver.openOutputStream(uri)!!.bufferedWriter().use{it.write(lib.data.toString())}}.onFailure{lib.error="Backup failed."}
 }}
 if(name=="Read"&&b.linked()){
 key(b.id()){DocumentReader(lib,b){route("")}};return
 }
 if(name=="Read"&&b.readable()){
 Reader(lib,b){route("")};return
 }
 val sheet=isSheet(name)
 var pull by remember{mutableFloatStateOf(0f)}
 var sheetHeight by remember{mutableIntStateOf(1)}

 Box(Modifier.fillMaxSize().clickable(interactionSource=null,indication=null){route("")},contentAlignment=Alignment.BottomCenter){
 Box(Modifier.fillMaxSize(),contentAlignment=Alignment.BottomCenter){
 Surface(Modifier.then(if(sheet)Modifier.widthIn(max=640.dp) else Modifier).fillMaxWidth().pullDown(sheet){route("")}.then(if(sheet)Modifier.statusBarsPadding().onSizeChanged{sheetHeight=it.height}.graphicsLayer{
 translationY=(1-amount.value)*size.height+pull*amount.value
 } else Modifier.fillMaxHeight()).clickable(interactionSource=null,indication=null){},color=if(sheet)panelColor else bg,border=if(sheet)BorderStroke(1.dp,lineColor) else null,shape=RoundedCornerShape(topStart=if(sheet)20.dp else 0.dp,topEnd=if(sheet)20.dp else 0.dp)){
 Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal=20.dp)){
 if(sheet)Box(Modifier.fillMaxWidth().height(36.dp).pointerInput(name){
 detectVerticalDragGestures(onDragEnd={if(pull>min(sheetHeight*.19f,56.dp.toPx()))route("") else pull=0f},onDragCancel={pull=0f}){c,dy->c.consume();pull=(pull+dy).coerceIn(0f,sheetHeight.toFloat())}
 },contentAlignment=Alignment.Center){Box(Modifier.size(38.dp,4.dp).background(Color.DarkGray,RoundedCornerShape(4.dp)))}
 Row(Modifier.fillMaxWidth().then(if(sheet)Modifier.sheetHandle{route("")} else Modifier),verticalAlignment=Alignment.CenterVertically){
 Title(name,23,Modifier.weight(1f));TextButton({route("")}){Text("Close")}
 }
 if(name=="Archive edition"){ArchiveEdition(lib,JSONObject().put("identifier",b.str("archiveKey")),{route("")},route)}else if(name=="Search"){SearchBooks(lib,choose,query,route)}else if(name=="Choose book"){
 var filterText by remember{mutableStateOf("")}
 val results=remember(lib.data,filterText){lib.books.filter{searchKey(it.str("title")+" "+it.str("author")).contains(searchKey(filterText))}}
 Field("Title or author",filterText){filterText=it}
 if(results.isEmpty())Hint("No matching books")
 val pickerScroll=rememberLazyListState()
 LaunchedEffect(filterText){pickerScroll.scrollToItem(0)}
 LazyColumn(Modifier.fillMaxWidth().weight(1f),state=pickerScroll,contentPadding=PaddingValues(vertical=10.dp)){
 items(results,key={it.id()}){item->
 Row(Modifier.fillMaxWidth().clickable{
 if(lib.data.optLong("timerStart")>0||lib.data.optLong("elapsed")>0)lib.error="Log your current reading session first."
 else{lib.selected=item.id();route("")}
 }.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
 Column(Modifier.weight(1f)){Title(item.str("title"),17);Hint(item.str("author"))}
 if(b.id()==item.id())Text("✓")
 }
 HorizontalDivider(color=lineColor)
 }
 }
 }else Column(Modifier.verticalScroll(panelScroll).padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(if(name=="Settings")4.dp else 14.dp)){
 if(busy)LinearProgressIndicator()
 when(name){
 "Settings"->{
 if(!BuildConfig.PLAY_STORE)SupportDeveloper(lib)
 Disclosure("Updates, extras & website"){
  val edition=if(BuildConfig.APPLICATION_ID.endsWith(".lite"))"Readvyn Lite" else "Readvyn Standard"
  Hint("$edition · ${BuildConfig.VERSION_NAME}")
  if(!BuildConfig.PLAY_STORE)TextButton({
   ctx.startActivity(android.content.Intent(ctx,UpdateActivity::class.java))
  }){Text("App updates")}
  ExtrasButton("all")
  TextButton({
   runCatching{ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://readvyn.vercel.app/#downloads")))}
    .onFailure{lib.error="Could not open the Readvyn website."}
  }){Text("Readvyn website ↗")}
 }
 Disclosure("Opening & walkthrough"){
 Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
  Column(Modifier.weight(1f).padding(end=12.dp)){
   Text("Play opening on every cold start")
   Hint("When you fully close and reopen Readvyn. Resuming skips it.")
  }
  Switch(lib.everyOpening,lib::chooseOpening,Modifier.semantics{contentDescription="Play opening on every cold start"})
 }
  TextButton({lib.tab=1;lib.introduction=true;route("")}){Text("Replay opening")}
  TextButton({lib.showGuide=true}){Text("Replay walkthrough")}
 }
 var goal by remember{mutableStateOf(lib.data.optInt("daily",30).toString())}
 val thisYear=LocalDate.now().year.toString()
 var yearly by remember{mutableStateOf((lib.data.optJSONObject("goals")?.optInt(thisYear,lib.data.optInt("goal",20))?:lib.data.optInt("goal",20)).toString())}
 Disclosure("Reading goals"){
 Field("Yearly book goal",yearly){yearly=it}
 Field("Daily minutes",goal){goal=it}
 Action("Save goal"){goal.toIntOrNull()?.let{lib.save(lib.data.with("daily" to it.coerceIn(1,1440),"goals" to (lib.data.optJSONObject("goals")?:JSONObject()).with(thisYear to (yearly.toIntOrNull()?:20).coerceIn(1,9999)),"goal" to (yearly.toIntOrNull()?:20).coerceIn(1,9999)));route("")}}
 }
 Disclosure("Room & cloud sync"){
 Action("Cloud sync"){route("Cloud sync")}
 Action("Reading room"){route("Reading room")}
 }
 ReadingTools()
 Box(Modifier.guide("imports")){Disclosure("Backups & imports"){
 RecoveryPanel(lib)
 Transfers(lib)
 Action("Export library"){export.launch("Readvyn.json")}
 Action("Import library"){file.launch(arrayOf("application/json","text/*","application/gzip","application/x-gzip","application/octet-stream"))}
 TextButton({confirm="Remove unchanged sample books?"}){Text("Remove samples")}
 Hint("Choose a Readvyn JSON or compressed backup. Restoring replaces this library.")
 }}
 Disclosure("Privacy, storage & licenses"){
 PrivacyPanel(lib)
 Disclosure("Licenses & credits"){
  val notices by produceState<List<String>>(emptyList(),ctx){
   value=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
    ctx.assets.open("credits.txt").bufferedReader().use{it.readText()}.replace("\r\n","\n").split("\n====\n")
   }
  }
  for(notice in notices)Disclosure(notice.substringBefore('\n')){
   androidx.compose.foundation.text.selection.SelectionContainer{
    Text(notice.substringAfter('\n'),fontSize=14.sp,lineHeight=21.sp)
   }
  }
 }
 }
 if(lib.showGuide)Spacer(Modifier.height(84.dp))
 }
 "Cloud sync"->SyncPanel(lib)
 "Shelf appearance"->ShelfStudio(lib)
 "Reading room"->RoomSettings(lib)
 "Collections"->{
 DropdownMenuItem(text={Text("All books")},onClick={filter("");route("")})
 (lib.collections()+states+lib.books.flatMap{listOf(it.str("shelf"),it.str("format"))+(it.optJSONArray("shelves")?.strings()?:emptyList())}+lib.books.mapNotNull{it.str("finished").take(4).takeIf{year->year.length==4}?.plus(" Finished")}).filter{it.isNotBlank()}.distinct().forEach{s->DropdownMenuItem(text={Text(s)},onClick={filter(s);route("")})}
 CollectionTools(lib)
 }
 "Read","Replace text"->{
 var text by remember{mutableStateOf("")}
 Action("Open a text file"){file.launch(arrayOf("text/plain"))}
 Field("Or paste text",text){text=it}
 if(text.length>maxText)Hint("Text is too long. Import one volume at a time.")
 Button({replacePaper(text)},enabled=text.isNotBlank()&&text.length<=maxText){Text("Start reading")}
 }
 "Log pages"->{
 var day by remember{mutableStateOf(LocalDate.now())}
 val sameBook=lib.data.str("timerId")==b.id()
 val start=lib.data.optLong("timerStart")
 var page by remember{mutableStateOf(b.optInt("page").toString())}
 val timed=remember{if(sameBook)((lib.data.optLong("elapsed")+if(start>0)System.currentTimeMillis()-start else 0L)+500)/1000 else 0L}
 var minutes by remember{mutableStateOf((timed/60).toString())}
 var seconds by remember{mutableStateOf((timed%60).toString())}
 Title(b.str("title"),21);Field("Current page",page){page=it}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Box(Modifier.weight(1f)){Field("Minutes",minutes){minutes=it}}
 Box(Modifier.weight(1f)){Field("Seconds",seconds){seconds=it}}
 }
 Row(verticalAlignment=Alignment.CenterVertically){
 TextButton({day=day.minusDays(1)}){Text("Earlier")}
 Text(if(day==LocalDate.now())"Today" else day.toString(),Modifier.weight(1f))
 TextButton({day=day.plusDays(1)},enabled=day<LocalDate.now()){Text("Later")}
 }
 Action("Save session"){
 val p=page.toIntOrNull()?:-1;val m=minutes.toIntOrNull()?:-1
 val sec=seconds.toIntOrNull()?:-1
 if(sec !in 0..59||p<0||(b.optInt("total")>0&&p>b.optInt("total"))||m !in 0..1440)lib.error="Check the page and time."
 else if(p<=b.optInt("page")&&m==0&&sec==0)lib.error="Enter reading time or advance the page."
 else{lib.log(b,p,m,day=day,seconds=m*60+sec);route("")}
 }
 }
 "Note"->NoteComposer(lib,route)
 "Details"->{
 Row(horizontalArrangement=Arrangement.spacedBy(18.dp)){
 Pic(b,false,Modifier.size(108.dp,162.dp)){}
 Column{Title(b.str("title"),23);Hint(b.str("author"))}
 }
 Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Button({route("Read")}){Text("Read")}
 TextButton({route("Log pages")}){Text("Log pages")}
 TextButton({route("Note")}){Text("Note")}
 }
 TextButton({confirm="Delete this book, notes and logs?"}){Text("Delete book",color=Color(0xffffaaa0))}
 Progress(lib,b,exit)
 if(b.str("description").isNotBlank())Disclosure("About this book"){Text(b.str("description"))}
 Disclosure("Edit book & photos"){
 TextButton({route("Edit")}){Text("Edit details")}
 TextButton({route("Photos")}){Text("Cover, spine & back")}
 if(b.str("paperText").isNotBlank()){
 var editingText by remember(b.id()){mutableStateOf(false)}
 Action("Edit reading text"){editingText=true}
 if(editingText)BookTextEditor(lib,b){editingText=false}
 }
 if(b.readable()&&!b.linked())Action("Replace reading text"){route("Replace text")}

 }
 ArtworkExport(b)
 if(b.str("archiveKey").isNotBlank()||b.optInt("archiveId")>0)Disclosure("Edition & source"){
 if(b.str("archiveKey").matches(Regex("[A-Za-z0-9_][A-Za-z0-9_.-]{0,149}")))Action("Internet Archive edition"){route("Archive edition")}
 if(b.optInt("archiveId")>0){
 val ctx=LocalContext.current
 val number=b.optInt("archiveId")
 val key=b.str("archiveKey")
 Hint("Offline edition · Project Gutenberg №$number")
 if(key.matches(Regex("[A-Za-z0-9_-]+")))TextButton({
 ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://archive.org/details/$key")))
 }){Text("View on Internet Archive ↗")}
 }
 }
 Disclosure("Shelf appearance"){
 Action(if(b.optBoolean("face"))"Show spine" else "Show front on shelf"){lib.flip(b);exit()}
 Row(verticalAlignment=Alignment.CenterVertically){
 Column(Modifier.weight(1f)){Text("Age as I read");Hint("Worn edges and warmer pages")}
 Switch(b.optBoolean("aging"),{lib.update(b.with("aging" to it,"demo" to false))})
 }
 AnimatedVisibility(b.optBoolean("aging")){
 Column{
 Hint("Wear intensity")
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 for((level,label) in listOf(.55 to "Subtle",1.0 to "Natural",1.65 to "Vintage")){
 TextButton({lib.update(b.with("wearRate" to level))}){Text(label,color=if(level==b.optDouble("wearRate",1.0))Color.White else muted)}
 }
 }
 }
 }

 }
 Disclosure("History, reviews & sharing"){MoreDetails(lib,b)}
 }
 "Photos"->Photos(lib,b)
 else->EditBook(lib,if(name=="Edit")b else JSONObject(),route,name=="Scan spine")
 }
 }
 }
 }
 }
 }
 if(confirm.isNotBlank())ShelfDialog(onDismissRequest={confirm=""},text={Text(confirm)},dismissButton={DialogAction({confirm=""}){Text("Cancel")}},confirmButton={DialogAction({
 if(confirm=="Remove unchanged sample books?"){val samples=lib.books.filter{it.optBoolean("demo")&&it.str("paperText").isEmpty()&&lib.notes.none{n->n.id()==it.id()}&&lib.logs.none{n->n.id()==it.id()}};lib.save(lib.data.with("books" to JSONArray(lib.books-samples.toSet())))}else if(name=="Settings")runCatching{lib.restore(checkNotNull(pending));lib.account=null}.onFailure{lib.error="Invalid backup."} else lib.remove(b)
 confirm="";exit()
 }){Text("Continue")}})
}
@Composable fun EditBook(lib:Library,b:JSONObject,route:(String)->Unit,scan:Boolean=false){
 if(b.id().isBlank())DocumentPicker(lib,null){route("")}
 var duplicate by remember{mutableStateOf<JSONObject?>(null)}
 val fields=remember{mutableStateMapOf<String,String>()}
 var status by remember{mutableStateOf(b.str("status").ifEmpty{states[0]})}
 var color by remember{mutableStateOf(b.str("color").ifBlank{palette[0]})}
 fun value(k:String)=fields[k]?:if(k=="shelves")b.optJSONArray(k)?.strings()?.joinToString(", ").orEmpty() else b.str(k)
 var search by remember{mutableStateOf(b.str("isbn").ifBlank{b.str("title")})}
 Box(Modifier.guide("lookup")){Field("Search title, author or ISBN",search){search=it}}
 Editions(search){edition->for(k in listOf("title","author","publisher","total","image","isbn","description","language","year"))if(edition.str(k).isNotBlank())fields[k]=edition.str(k)}
 Barcode(lib){fields["isbn"]=it;search=it}
 Disclosure("Book photos",scan){
 val draft=b.with(*fields.entries.map{it.key to it.value}.toTypedArray());draft.put("id",b.id().ifBlank{"draft"})
 Photos(lib,draft,scan){field,img->fields[field]=img}
 }
 Field("Title",value("title")){fields["title"]=it}
 Field("Author",value("author")){fields["author"]=it}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Box(Modifier.weight(1f)){Field("Total pages",value("total")){fields["total"]=it}}
 Box(Modifier.weight(1f)){Field("Current page",value("page")){fields["page"]=it}}
 }
 Choice("Reading status",status,states){status=it}
 Choice("Format",value("format").ifBlank{"Physical"},listOf("Physical","Ebook","Audiobook")){fields["format"]=it}
 for((title,keys) in listOf("Collection & book details" to listOf("shelf","shelves","series","seriesIndex","publisher","year","isbn","language","genre","tags","description","height"),"Dates, rating & review" to listOf("started","finished","rating","review"),"Lending" to listOf("borrower","due"))){
 Disclosure(title){
 for(k in keys)Field(when(k){"shelf"->"Collection";"shelves"->"Additional collections, comma separated";"seriesIndex"->"Number in series";"started","finished","due"->k.replaceFirstChar{it.uppercase()}+" (YYYY-MM-DD)";"rating"->"Rating out of 5";else->k.replaceFirstChar{it.uppercase()}},value(k)){fields[k]=it}
 }
 }
 Choice("Binding",value("binding").ifBlank{"Hardcover"},listOf("Hardcover","Paperback","Leather")){fields["binding"]=it}
 Disclosure("Spine material & 3D preview"){
 val draft=b.with(*fields.entries.map{it.key to it.value}.toTypedArray()).put("color",color)
 SpineStudio(draft,lib.data.optBoolean("dynamicLight",false)){key,v->fields[key]=v}
 }
 Hint("Spine colour")
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){palette.forEach{ink->Box(Modifier.size(32.dp).background(Color(android.graphics.Color.parseColor(ink)),RoundedCornerShape(14.dp)).clickable{color=ink},contentAlignment=Alignment.Center){if(color==ink)Text("✓")}}}
 Button({
 val total=value("total").ifEmpty{"0"}.toIntOrNull()?:-1
 val page=value("page").ifEmpty{"0"}.toIntOrNull()?:-1
 if(listOf("started","finished","due").any{key->value(key).isNotBlank()&&runCatching{LocalDate.parse(value(key))}.isFailure})lib.error="Enter dates as YYYY-MM-DD."
 else if(value("finished").isNotBlank()&&fields.containsKey("finished")&&status!=states[2])lib.error="Choose Finished to save a finish date."
 else if(value("rating").isNotBlank()&&(value("rating").toDoubleOrNull()?:-1.0) !in 0.0..5.0)lib.error="Choose a rating between 0 and 5."
 else if(total<0||page<0||total>0&&page>total)lib.error="Check the page numbers."
 else{
 val item=b.with("id" to b.id().ifBlank{uid()})
 fields.forEach{item.put(it.key,it.value)}
 item.put("format",value("format").ifBlank{"Physical"})
 item.put("total",total).put("page",page).applyReadingStatus(status).put("color",color).put("demo",false)
 if(item.str("borrower")!=b.str("borrower"))item.put("returned","");if(fields.containsKey("shelves"))item.put("shelves",JSONArray(value("shelves").split(",").map{it.trim()}.filter{it.isNotBlank()}));if(b.id().isEmpty()&&lib.books.any{it.str("isbn").isNotBlank()&&it.str("isbn")==item.str("isbn")||it.str("title").equals(item.str("title"),true)&&it.str("author").equals(item.str("author"),true)})duplicate=item else{lib.update(item);lib.selected=item.id();route("Details")}
 }
 },enabled=value("title").isNotBlank()){Text("Save book")}
 duplicate?.let{item->ShelfDialog(onDismissRequest={duplicate=null},text={Text("This book is already in your library.")},dismissButton={DialogAction({duplicate=null}){Text("Cancel")}},confirmButton={DialogAction({lib.update(item);lib.selected=item.id();route("Details")}){Text("Add another copy")}})}
}
@Composable fun Photos(lib:Library,b:JSONObject,scan:Boolean=false,onSave:((String,String)->Unit)?=null){
 var crop by remember{mutableStateOf<android.graphics.Bitmap?>(null)}
 fun commit(field:String,img:String){if(onSave!=null)onSave(field,img) else lib.books.find{it.id()==b.id()}?.let{lib.update(it.with(field to img,"demo" to false))}}
 val ctx=LocalContext.current
 val scope=rememberCoroutineScope()
 var key by remember{mutableStateOf(if(scan)"spine" else "image")}
 var cameraOpen by remember{mutableStateOf(scan)}
 fun apply(uri:Uri){
 scope.launch{
 runCatching{withContext(Dispatchers.IO){decodePhoto(ctx,uri)}}.onSuccess{crop=it}.onFailure{lib.error="Unable to open photo."}
 }
 }
 val gallery=rememberLauncherForActivityResult(GetContent()){it?.let{uri->apply(uri)}}
 if(cameraOpen)Camera(key,{cameraOpen=false}){cameraOpen=false;crop=it}
 if(onSave==null)Editions(b.str("isbn").ifBlank{b.str("title")+" "+b.str("author")}){if(it.str("image").isNotBlank())commit("image",it.str("image"))}
 crop?.let{Cropper(it,key,{crop=null},{crop=null;cameraOpen=true}){img->commit(key,img);crop=null}}
 listOf("image" to "Front","spine" to "Spine","back" to "Back").forEach{(field,label)->
 Title(label,20)
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
 Image(artLocal.current.face(b,field).asImageBitmap(),label,Modifier.size(60.dp,90.dp))
 Action("Camera"){key=field;cameraOpen=true}
 Action("Gallery"){key=field;gallery.launch("image/*")}
 }
 if(b.str(field).isNotBlank())TextButton({commit(field,"")}){Text("Remove image")}
 }
}

