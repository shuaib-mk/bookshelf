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
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector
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

import androidx.compose.ui.graphics.nativeCanvas
import androidx.activity.result.contract.ActivityResultContracts.*
import java.time.LocalDate
fun Library.collections()=((data.optJSONArray("collections")?.strings()?:emptyList())+books.flatMap{listOf(it.str("shelf"))+(it.optJSONArray("shelves")?.strings()?:emptyList())}).filter{it.isNotBlank()}.distinct()
@Composable fun RoomSettings(lib:Library){
 val ctx=LocalContext.current
 val art=artLocal.current
 var reader by remember{mutableStateOf(lib.data.str("readerName"))}
 Field("Your name",reader){reader=it.take(32)}
 if(reader!=lib.data.str("readerName"))Action("Save greeting"){lib.save(lib.data.with("readerName" to reader.trim()));reader=reader.trim()}
 Title("Open on",20)
 Row(Modifier.horizontalScroll(rememberScrollState())){
 listOf("Home","Library","Reading","Notes","Stats").forEachIndexed{i,v->TextButton({lib.save(lib.data.with("launchTab" to i))}){Text(v,color=if(lib.data.optInt("launchTab",1)==i)Color.White else muted)}}
 }
 Title("Home sections",20)
 for((key,label) in listOf("showDaily" to "Daily reading","showShelf" to "Bookshelf","showJournal" to "From your journal")){
 Row(verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f));Switch(lib.data.optBoolean(key,true),{lib.save(lib.data.with(key to it))})}
 }
 Row(verticalAlignment=Alignment.CenterVertically){
 Column(Modifier.weight(1f)){
 Text("Book sounds")
 Hint("Paper, bindings and shelf movement")
 }
 Switch(lib.data.optBoolean("bookSounds",false),{lib.save(lib.data.with("bookSounds" to it))})
 }
 Hint("Hold a spine and drag to pull it out. Hold the open book cover and drag to return it.")
 Title("Animation speed",20)
 Row(Modifier.horizontalScroll(rememberScrollState())){
 for((v,label) in listOf(0 to "Off",210 to "Quick",310 to "Standard",440 to "Slow"))TextButton({lib.save(lib.data.with("motionMs" to v))}){Text(label,color=if(lib.data.optInt("motionMs",310)==v)Color.White else muted)}
 }
 Hint("Off reduces motion in tabs, dialogs, sheets, books and page settling. Drag gestures still follow your fingers.")
 Row(verticalAlignment=Alignment.CenterVertically){
 Text("Tilt & ambient light",Modifier.weight(1f))
 Switch(lib.data.optBoolean("dynamicLight",false),{lib.save(lib.data.with("dynamicLight" to it))})
 }
 if(lib.data.optBoolean("dynamicLight",false))LightStatus()
 Row(verticalAlignment=Alignment.CenterVertically){
 Text("Shelf parallax",Modifier.weight(1f))
 Switch(lib.data.optBoolean("shelfParallax",false),{lib.save(lib.data.with("shelfParallax" to it))},enabled=lib.data.optInt("motionMs",310)>0)
 }
 Title("Background",20)
 Row(Modifier.horizontalScroll(rememberScrollState())){
 listOf("graphite","ink","slate","automatic").forEach{theme->TextButton({lib.save(lib.data.with("theme" to theme))}){Text(theme,color=if(lib.data.str("theme")==theme)Color.White else muted)}}
 }
 Disclosure("Shelf appearance"){ShelfStudio(lib)}
 Action("Share shelf image"){shareCard(ctx,art,"My bookshelf",lib.books.size.toString()+" books",lib.books)}
 Title("Home shelf",20)
 (listOf("","All books")+lib.collections()+states).forEach{s->Action((if(lib.data.str("chosen")==s)"✓  " else "")+s.ifBlank{"Reading & up next"}){lib.save(lib.data.with("chosen" to s))}}
}
@Composable fun CollectionTools(lib:Library){
 var name by remember{mutableStateOf("")};var previous by remember{mutableStateOf("")}
 val collections=lib.collections()
 Title("Manage collections",20)
 Field("Collection name",name){name=it}
 fun apply(value:String){
 if(value.isNotEmpty()&&value!=previous&&value in collections){lib.error="Choose a unique name.";return}
 val list=collections.toMutableList()
 val layouts=lib.data.optJSONObject("layouts")?.with()?:JSONObject()
 val finishes=lib.data.optJSONObject("shelfFinishes")?.with()?:JSONObject()
 if(previous.isNotBlank()){
 val i=list.indexOf(previous);if(i>=0){list.removeAt(i);if(value.isNotBlank())list.add(i,value)}
 val style=finishes.remove(previous);if(value.isNotBlank()&&style!=null)finishes.put(value,style)
 val saved=layouts.remove(previous);if(value.isNotBlank()&&saved!=null)layouts.put(value,saved)
 }else if(value.isNotBlank())list.add(value)
 val changed=lib.books.map{b->
 if(previous.isBlank()||!b.belongs(previous))b else{
 val memberships=b.optJSONArray("shelves")?.strings().orEmpty().map{if(it==previous)value else it}.filter{it.isNotBlank()}
 b.with("shelves" to JSONArray(memberships),"shelf" to if(b.str("shelf")==previous)value else b.str("shelf"))
 }}
 var updated=lib.data
 if(previous.isNotBlank()&&previous!=value)for(field in listOf("homePositions","homeBookOrder","homeOffsets")){
 val map=updated.optJSONObject(field)?.with()?:continue
 val prior=map.remove(previous)
 if(value.isNotBlank()&&prior!=null)map.put(value,prior)
 updated=updated.with(field to map)
 }
 lib.save(updated.with("collections" to JSONArray(list),"shelfFinishes" to finishes,"layouts" to layouts,"books" to JSONArray(changed),"chosen" to if(previous.isNotBlank()&&lib.data.str("chosen")==previous)value else lib.data.str("chosen")))
 previous="";name=""
 }
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Action(if(previous=="")"Create" else "Rename"){if(name.isNotBlank())apply(name.trim())}
 if(previous!="")Action("Remove shelf"){apply("")}
 }
 collections.forEachIndexed{i,s->
 Row(verticalAlignment=Alignment.CenterVertically){
 Text(s,Modifier.weight(1f))
 if(i>0)TextButton({val l=collections.toMutableList();java.util.Collections.swap(l,i,i-1);lib.save(lib.data.with("collections" to JSONArray(l)))}){Text("↑")}
 TextButton({name=s;previous=s}){Text("Edit")}
 }
 }
 if(previous.isNotBlank()){
 Title("Books on "+previous,19)
 lib.books.forEach{b->
 Row(verticalAlignment=Alignment.CenterVertically){
 Checkbox(b.belongs(previous),{checked->
 val shelves=b.optJSONArray("shelves")?.strings().orEmpty()-previous
 lib.update(b.with("shelves" to JSONArray(if(checked)shelves+previous else shelves),"shelf" to if(!checked&&b.str("shelf")==previous)"" else b.str("shelf")))
 })
 Text(b.str("title"))
 }
 }
 }
}
@Composable fun NoteComposer(lib:Library,route:(String)->Unit){
 var text by remember{mutableStateOf("")}
 var quote by remember{mutableStateOf(false)}
 var selected by remember{mutableStateOf(lib.book?.id().orEmpty())}
 val b=lib.books.find{it.id()==selected}?:return
 var page by remember(selected){mutableStateOf(b.optInt("page").toString())}
 var image by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope();val ctx=LocalContext.current
 val gallery=rememberLauncherForActivityResult(GetContent()){uri->if(uri!=null)scope.launch{runCatching{withContext(Dispatchers.IO){photoData(decodePhoto(ctx,uri))}}.onSuccess{image=it}.onFailure{lib.error="Cannot load image."}}}
 Title(b.str("title"),20)
 LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){items(lib.books){book->Action(book.str("title").take(22)){selected=book.id()}}}
 Field("Page",page){page=it}
 Field("Your note",text){text=it}
 Row(verticalAlignment=Alignment.CenterVertically){Checkbox(quote,{quote=it});Text("Quote")}
 if(image.isNotBlank())photo(image)?.let{Image(it.asImageBitmap(),"Photo",Modifier.height(148.dp))}
 var capture by remember{mutableStateOf(false)}
 if(capture)Camera("image",{capture=false}){image=photoData(it);capture=false}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Action("Camera"){capture=true}
 Action("Gallery"){gallery.launch("image/*")}
 if(image.isNotEmpty())Action("Remove"){image=""}
 }
 Button({
 val n=JSONObject().with("id" to b.id(),"text" to text,"image" to image,"kind" to if(quote)"Quote" else "Note","page" to (page.toIntOrNull()?:0),"date" to LocalDate.now().toString())
 lib.save(lib.data.with("notes" to JSONArray(listOf(n)+lib.notes)));route("")
 },enabled=text.isNotBlank()||image.isNotEmpty()){Text("Save note")}
}
fun Library.flip(b:JSONObject){
 val next=!b.optBoolean("face")
 val layouts=data.optJSONObject("layouts")?.with()?:JSONObject()
 for(name in layouts.keys().asSequence().toList()){
 val l=layouts.getJSONObject(name)
 val items=l.optJSONArray("items")?.objects()?.map{item->if(item.optJSONArray("ids")?.strings()==listOf(b.id()))item.with("face" to next) else item}.orEmpty()
 layouts.put(name,l.with("items" to JSONArray(items)))
 }
 save(data.with("books" to JSONArray(books.map{if(it.id()==b.id())b.with("face" to next) else it}),"layouts" to layouts))
}
@Composable private fun OptionRow(icon:ImageVector,label:String,click:()->Unit){
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(onClick=click).padding(horizontal=5.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
 Icon(icon,null,Modifier.size(21.dp),tint=muted)
 Text(label,fontSize=16.sp)
 }
}
@Composable fun LibraryOptions(lib:Library,shelf:String,books:List<JSONObject>,list:Boolean,sort:String,toggleView:()->Unit,sortBy:(String)->Unit,route:(String)->Unit,arrange:(Boolean)->Unit){
 val ctx=LocalContext.current
 val scope=rememberCoroutineScope()
 ShelfDialog(onDismissRequest={route("")},title={Title("Library options",23)},text={Column{
 Choice("Sort by",sort,listOf("Custom","Title","Author","Rating"),sortBy)
 OptionRow(if(list)Icons.Outlined.GridView else Icons.Outlined.ViewList,if(list)"Show shelves" else "Show list",toggleView)
 OptionRow(Icons.Outlined.SwapHoriz,if(lib.data.optBoolean("face"))"Show spines" else "Show covers"){
 val next=!lib.data.optBoolean("face")
 val layout=lib.layout(shelf).with("items" to JSONArray(lib.slots(shelf,lib.books.filter{it.belongs(shelf)}).map{it.copy(face=next).json()}))
 val layouts=(lib.data.optJSONObject("layouts")?:JSONObject()).with(shelf.ifBlank{"All books"} to layout)
 lib.save(lib.data.with("layouts" to layouts,"face" to next));route("")
 }
 HorizontalDivider(color=lineColor)
 OptionRow(Icons.Outlined.LibraryBooks,"Explore library"){route("Explore")}
 OptionRow(Icons.Outlined.LocalFlorist,"Decor & bookends"){arrange(true)}
 OptionRow(Icons.Outlined.Edit,"Arrange books"){arrange(false)}
 OptionRow(Icons.Outlined.LibraryBooks,"Manage collections"){route("Collections")}
 OptionRow(Icons.Outlined.Palette,"Shelf appearance"){route("Shelf appearance")}
 OptionRow(Icons.Outlined.Tune,"Home, lighting & motion"){route("Reading room")}
 HorizontalDivider(color=lineColor)
 OptionRow(Icons.Outlined.Share,"Share shelf image"){
 val data=lib.data.with("chosen" to shelf,"books" to JSONArray(books))
 scope.launch{
 val file=withContext(Dispatchers.IO){java.io.File(ctx.cacheDir,"bookshelf.png").also{file->file.outputStream().use{widgetImage(ctx,data).compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
 val uri=androidx.core.content.FileProvider.getUriForFile(ctx,ctx.packageName+".files",file)
 val send=android.content.Intent(android.content.Intent.ACTION_SEND).setType("image/png").putExtra(android.content.Intent.EXTRA_STREAM,uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
 ctx.startActivity(android.content.Intent.createChooser(send,"Share shelf"))
 }
 }
 if((lib.layout(shelf).optJSONArray("hidden")?.length()?:0)>0)OptionRow(Icons.Outlined.Visibility,"Restore hidden items"){lib.commitShelf(shelf,lib.slots(shelf,lib.books.filter{it.belongs(shelf)}),emptyList());route("")}
 }},confirmButton={DialogAction({route("")}){Text("Close")}})
}


@Composable internal fun SpineStudio(draft:JSONObject,dynamicLight:Boolean,change:(String,String)->Unit){
 val art=artLocal.current
 val lamp=rememberLamp(dynamicLight)
 val base=draft.with("spineTexture" to 0)
 val key=base.keys().asSequence().filter{it!="paperText"}.associateWith{base.opt(it)}
 val preview by produceState<Volume?>(null,key){
     value=withContext(Dispatchers.Default){Volume(art,base,preview=true)}
 }
 var yaw by remember{mutableFloatStateOf(70f)}
 var level by remember(draft.id()){mutableFloatStateOf(draft.textureLevel().toFloat())}
 Box(Modifier.fillMaxWidth().height(224.dp).background(Brush.radialGradient(listOf(Color(0xff404040),bg)),RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){
     if(preview==null)CircularProgressIndicator(Modifier.size(24.dp))
     Canvas(Modifier.fillMaxSize().pointerInput(Unit){
         detectHorizontalDragGestures{event,dx->event.consume();yaw+=dx*180f/size.width}
     }){
         preview?.let{volume->
             volume.lighting=lamp.value
             volume.blend=level/100f
             volume.draw(drawContext.canvas.nativeCanvas,size.width,size.height,yaw,-4f,1.14f,1f)
         }
     }
 }
 Hint("Drag to rotate")
 Choice("Material",draft.str("spineMaterial").ifBlank{"Auto"},spineMaterials){change("spineMaterial",it)}
 Hint("Texture · "+level.roundToInt()+"%")
 Slider(level,{level=it},valueRange=0f..100f,onValueChangeFinished={change("spineTexture",level.roundToInt().toString())})
}


@Composable internal fun ShelfStudio(lib:Library){
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
 Column(Modifier.weight(1f)){
 Text("Lean books")
 Hint("Turn off to keep all shelves upright")
 }
 Switch(lib.data.optBoolean("leanBooks",true),{lib.save(lib.data.with("leanBooks" to it))})
 }
 var target by remember{mutableStateOf("")}
 val options=(states+lib.collections()).distinct()
 val label="Default · all shelves"
 Choice("Apply to",target.ifBlank{label},listOf(label)+options){target=if(it==label)"" else it}
 val saved=lib.data.shelfFinish(target)
 var finish by remember(target,saved){mutableStateOf(saved)}
 fun save(value:ShelfFinish?){
     val styles=lib.data.optJSONObject("shelfFinishes")?.with()?:JSONObject()
     if(value==null)styles.remove(target) else styles.put(target,value.json())
     lib.save(lib.data.with("shelfFinishes" to styles))
 }
 val ratio=(LocalConfiguration.current.screenWidthDp.coerceAtMost(shelfWidthLimit)-36f).coerceAtLeast(180f)/213f
 ShelfPanel(finish,Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(12.dp)))
 Hint("Shelf collection")
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(9.dp)){
  val names=listOf("Fluted oak","Heritage","Travertine","Midnight")+if(finish.image.isNotEmpty())listOf("My photo") else emptyList()
  names.forEachIndexed{index,name->
   val i=index+1
   val choice=ShelfFinish("",100,finish.light,if(i==5)finish.image else "",if(i in 1..4)i else 0)
   val picked=finish.background==choice.background
   Column(Modifier.width(108.dp).clip(RoundedCornerShape(10.dp)).clickable{
    finish=choice.copy(image=finish.image)
    save(finish)
   }){
    ShelfPanel(choice,Modifier.fillMaxWidth().height(54.dp))
    Text((if(picked)"✓ " else "")+name,fontSize=12.sp,modifier=Modifier.padding(5.dp))
   }
  }
 }
 key(target){ExtrasButton("finish"){image->finish=finish.copy(image=image,wood="",color=100,preset=0);save(finish)}}
 key(target){ShelfPhotoPicker(lib,ratio,finish){value->finish=value;save(value)}}
 Hint("Finish")
 val finishes=linkedMapOf("Natural" to "","Ash" to "#888888","Walnut" to "#73482c","Charcoal" to "#252525","Oak" to "#b6a996","Slate" to "#38474c","Cherry" to "#5c393b")
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
     finishes.forEach{(name,wood)->FilterChip(selected=finish.wood==wood,onClick={
         finish=finish.copy(wood=wood)
         save(finish)
     },label={Text(name)})}
 }
 Hint("Wood colour · "+finish.color+"%")
 Slider(finish.color.toFloat(),{finish=finish.copy(color=it.roundToInt())},valueRange=0f..100f,onValueChangeFinished={save(finish)})
 Hint("Lighting · "+finish.light+"%")
 Slider(finish.light.toFloat(),{finish=finish.copy(light=it.roundToInt())},valueRange=0f..100f,onValueChangeFinished={save(finish)})
 Action(if(target.isBlank())"Reset appearance" else "Use default appearance"){
     finish=if(target.isBlank())defaultShelfFinish else lib.data.shelfFinish("")
     save(if(target.isBlank())finish else null)
 }
}
