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

import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.ui.text.input.PasswordVisualTransformation

private val prefs=listOf("storedStarters","plants","goal","goals","daily","homeDecor","homeStops","homePositions","homeBookOrder","homeOffsets","chosen","theme","wood","shelfFinishes","collections","decor","face")
private val groups=listOf("books","notes","logs")
private fun records(db:JSONObject):Map<String,Any>{
 val map=linkedMapOf<String,Any>()
 for(group in groups)for(item in db.getJSONArray(group).objects()){
 val id=if(group=="books")item.id() else item.str("uuid")
 if(id.isNotBlank())map["$group/$id"]=item
 }
 db.optJSONObject("layouts")?.let{layouts->layouts.keys().forEach{map["layouts/"+it]=layouts.get(it)}}
 for(k in prefs)if(db.has(k))map["prefs/$k"]=db.get(k)
 return map
}
fun versioned(previous:JSONObject,next:JSONObject):JSONObject{
 for(group in listOf("notes","logs"))for(item in next.getJSONArray(group).objects())if(item.str("uuid").isBlank())item.put("uuid",uid())
 val old=records(previous);val fresh=records(next)
 val times=next.optJSONObject("versions")?.with()?:JSONObject()
 for(key in fresh.keys+old.keys){
 val prior=times.optJSONObject(key)
 if(prior==null||old[key]!==fresh[key]&&old[key]!=fresh[key]){
 val now=maxOf(System.currentTimeMillis(),(prior?.optLong("time")?:0)+1)
 times.put(key,JSONObject().with("time" to now,"hash" to if(key in fresh)"native" else JSONObject.NULL))
 }
 }
 return next.with("versions" to times)
}
class Cloud(val url:String,private val key:String){
 private var token=""
 private fun request(path:String,body:JSONObject?=null):String{
 require(Regex("https://[a-z0-9-]+[.]supabase[.]co").matches(url))
 val c=URL(url+path).openConnection() as HttpURLConnection
 try{
 c.connectTimeout=12000;c.readTimeout=25000;c.instanceFollowRedirects=false
 c.setRequestProperty("apikey",key);c.setRequestProperty("Content-Type","application/json")
 if(token.isNotEmpty())c.setRequestProperty("Authorization","Bearer $token")
 if(body!=null){c.requestMethod="POST";c.doOutput=true;c.outputStream.bufferedWriter().use{it.write(body.toString())}}
 check(c.responseCode in 200..299){"Service returned "+c.responseCode}
 return c.inputStream.bufferedReader().use{it.readText()}
 }finally{c.disconnect()}
 }
 fun login(email:String,password:String,signup:Boolean){
 val result=request("/auth/v1/"+if(signup)"signup" else "token?grant_type=password",JSONObject().with("email" to email,"password" to password))
 token=JSONObject(result).str("access_token")
 check(token.isNotEmpty()){"Confirm your email, then sign in."}
 }
 fun sync(source:JSONObject,beforeReplace:(JSONObject)->Unit={}):JSONObject{
 val root=source.with("versions" to (source.optJSONObject("versions")?.with()?:JSONObject()))
 for(group in groups)root.put(group,JSONArray(source.getJSONArray(group).objects().map{it.with()}))
 val db=versioned(root,root)
 val map=records(db).toMutableMap();val times=db.getJSONObject("versions")
 var protected=false
 val remote=mutableMapOf<String,Long>()
 var offset=0
 while(true){
 val batch=JSONArray(request("/rest/v1/shelf_records?select=key,modified,payload&order=key&limit=100&offset="+offset)).objects()
 for(row in batch){
 val name=row.getString("key");val t=row.getLong("modified")
 remote[name]=t
 if(t<=(times.optJSONObject(name)?.optLong("time")?:0L))continue
 val group=name.substringBefore("/");val id=name.substringAfter("/")
 if(group !in groups&&group!="layouts"&&!(group=="prefs"&&id in prefs))continue
 if(!protected&&name in map&&map[name].toString()!=row.opt("payload").toString()){beforeReplace(source);protected=true}
 if(row.isNull("payload"))map.remove(name) else{
 val payload=row.get("payload")
 if(group in groups)require(payload is JSONObject&&payload.id().isNotBlank()&&(if(group=="books")payload.id() else payload.str("uuid"))==id)
 map[name]=payload
 }
 times.put(name,JSONObject().with("time" to t,"hash" to if(name in map)"native" else JSONObject.NULL))
 }
 if(batch.size<100)break
 offset+=batch.size
 }
 for(group in groups)db.put(group,JSONArray(map.filterKeys{it.startsWith("$group/")}.values))
 val layouts=JSONObject();map.filterKeys{it.startsWith("layouts/")}.forEach{(key,v)->layouts.put(key.substringAfter("/"),v)}
 db.put("layouts",layouts)
 for(k in prefs)if(map.containsKey("prefs/$k"))db.put(k,map["prefs/$k"])else db.remove(k)
 val pending=times.keys().asSequence().mapNotNull{k->
 val t=times.getJSONObject(k).optLong("time")
 if(t<=(remote[k]?:0))null else JSONObject().with("key" to k,"modified" to t,"payload" to (map[k]?:JSONObject.NULL))
 }.toList()
 for(batch in pending.chunked(20))request("/rest/v1/rpc/save_shelf",JSONObject().with("items" to JSONArray(batch)))
 return db
 }
}
@Composable fun SyncPanel(lib:Library){
 val scope=rememberCoroutineScope()
 var url by remember{mutableStateOf("")};var key by remember{mutableStateOf("")}
 var email by remember{mutableStateOf("")};var password by remember{mutableStateOf("")}
 var message by remember{mutableStateOf("")}
 RecoverSync(lib)
 if(lib.account==null){
 Hint("Use your own Supabase project with the shelf_records schema. Connecting syncs the library, including pictures, notes and reading text.")
 Field("Project URL",url){url=it};Field("Publishable key",key){key=it};Field("Email",email){email=it}
 OutlinedTextField(password,{password=it},label={Text("Password")},visualTransformation=PasswordVisualTransformation())
 Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
 for(create in listOf(false,true))Action(if(create)"Sign up" else "Connect"){
 val service=Cloud(url.trim().trimEnd('/'),key.trim())
 scope.launch{message="Connecting…"
 runCatching{withContext(Dispatchers.IO){service.login(email.trim(),password,create)}}.onSuccess{password="";message="";lib.account=service;lib.sync()}.onFailure{message=it.message?:"Connection failed"}
 }
 }
 }
 Hint(message)
 }else{
 Hint(lib.syncMessage)
 Action("Sync now"){lib.sync()}
 Action("Disconnect"){lib.account=null}
 }
}

