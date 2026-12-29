package app.q04ti.shelf.compose

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import org.json.*
import kotlinx.coroutines.*

internal fun validCollection(s:String)=s.isNotBlank()&&s!="All books"&&s !in states&&!s.endsWith(" Finished")&&s !in listOf("Physical","Ebook","Audiobook")

internal fun JSONObject.relocate(ids:Set<String>,source:String,target:String):JSONObject{
 require(validCollection(target))
 val books=getJSONArray("books").objects().map{b->
 if(b.id() !in ids)b else{
 val old=b.str("shelf")
 val extra=b.optJSONArray("shelves")?.strings().orEmpty().toMutableSet()
 if(source in extra&&old.isNotBlank()&&old!=source)extra.add(old)
 extra.remove(source);extra.remove(target)
 b.with("shelf" to target,"shelves" to JSONArray(extra))
 }
 }
 val layouts=optJSONObject("layouts")?.with()?:JSONObject()
 // Remove obsolete memberships from custom stacks without disturbing other members.
 val moved=books.filter{it.id() in ids}
 for(name in layouts.keys().asSequence().toList()){
 val layout=layouts.optJSONObject(name)?:continue
 val leaving=moved.filterNot{it.belongs(name)}.map{it.id()}.toSet()
 val hidden=layout.optJSONArray("hidden")?.strings().orEmpty()
 val visible=if(name==target)hidden-ids else hidden-leaving
 val next=layout.with("hidden" to JSONArray(visible))
 layout.optJSONArray("items")?.let{array->
 val items=array.objects().mapNotNull{slot->
 val members=slot.optJSONArray("ids")?.strings().orEmpty()
 if(members.none{it in leaving})slot else (members-leaving).takeIf{it.isNotEmpty()}?.let{slot.with("ids" to JSONArray(it))}
 }
 next.put("items",JSONArray(items))
 }
 layouts.put(name,next)
 }
 return with("books" to JSONArray(books),"layouts" to layouts)
}

@Composable internal fun MoveShelf(lib:Library,source:String,close:()->Unit,move:(String)->Unit){
 var name by remember{mutableStateOf("")}
 val targets=lib.collections().filter{validCollection(it)&&it!=source}
 ShelfDialog(onDismissRequest=close,title={Title("Move to shelf",22)},text={
 Column{
 Hint("Changes the primary collection. Reading status and All books stay the same.")
 Field("Shelf name",name){name=it}
 Column(Modifier.heightIn(max=224.dp).verticalScroll(rememberScrollState())){
 targets.filter{it.contains(name,true)}.forEach{label->
 Text(label,Modifier.fillMaxWidth().clickable{name=label}.padding(vertical=12.dp))
 }
 }
 }
 },confirmButton={TextButton({move(name.trim())},enabled=validCollection(name.trim())&&name.trim()!=source){Text(if(name.trim() in targets)"Move" else "Create & move")}},
 dismissButton={TextButton(close){Text("Cancel")}})
}
