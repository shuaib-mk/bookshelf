package app.q04ti.shelf.compose

import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import org.json.JSONArray
import java.io.ByteArrayOutputStream

// Shallow updates retain immutable strings. Only rewrite texts that changed.
internal class CatalogSave(data:JSONObject){
 val texts=linkedMapOf<String,String>()
 val catalog:JSONObject
 init{
  val books=data.getJSONArray("books").objects()
  val counts=books.groupingBy{it.id()}.eachCount()
  val rows=books.map{b->
   val body=b.str("paperText")
   if(body.length<32768||counts[b.id()]!=1)b else {
    texts[b.id()]=body
    b.with().apply{remove("paperText")}
   }
  }
  catalog=data.with("books" to JSONArray(rows),"_storedTexts" to JSONArray(texts.keys.toList()))
 }
 fun changed(previous:Map<String,String>)=texts.filter{(id,text)->previous[id]!==text}
}

internal fun packText(text:String):ByteArray{
 val bytes=ByteArrayOutputStream()
 java.util.zip.GZIPOutputStream(bytes).bufferedWriter().use{it.write(text)}
 return bytes.toByteArray()
}
internal fun unpackText(bytes:ByteArray):String =
 if(bytes.size>=2&&bytes[0].toInt()==31&&bytes[1].toInt()==-117)
 java.util.zip.GZIPInputStream(bytes.inputStream()).bufferedReader().use{it.readText()}
 else bytes.toString(Charsets.UTF_8)

internal class StateWriter{
 private var previous:Map<String,String>?=null
 fun seed(texts:Map<String,String>){previous=texts}
 fun write(store:SQLiteDatabase,data:JSONObject){
  val save=CatalogSave(data)
  val old=previous
  store.beginTransaction()
  try{
   store.execSQL("CREATE TABLE IF NOT EXISTS manuscripts(book TEXT,part INTEGER,body BLOB,PRIMARY KEY(book,part))")
   if(old==null)store.delete("manuscripts",null,null)
   else for(id in old.keys-save.texts.keys)store.delete("manuscripts","book=?",arrayOf(id))
   for((id,text) in save.changed(old.orEmpty())){
    if(old?.containsKey(id)==true)store.delete("manuscripts","book=?",arrayOf(id))
    val raw=packText(text)
    val step=262144
    for(i in raw.indices step step)store.execSQL("INSERT INTO manuscripts VALUES(?,?,?)",arrayOf(id,i/step,raw.copyOfRange(i,minOf(raw.size,i+step))))
   }
   writeState(store,save.catalog)
   store.setTransactionSuccessful()
  }finally{store.endTransaction()}
  previous=save.texts
 }
}

internal fun loadState(store:SQLiteDatabase,includeText:Boolean=true,writer:StateWriter?=null,onEmpty:()->Unit={}):JSONObject{
 store.beginTransactionNonExclusive()
 try{
  val data=loadCatalog(store,onEmpty)
  val compressed=linkedMapOf<String,String>()
 val ids=data.remove("_storedTexts") as? JSONArray
  if(includeText&&ids!=null){
   val books=data.getJSONArray("books").objects().associateBy{it.id()}
   for(i in 0 until ids.length()){
    val id=ids.getString(i)
    val body=ByteArrayOutputStream()
    store.rawQuery("SELECT body FROM manuscripts WHERE book=? ORDER BY part",arrayOf(id)).use{rows->
     while(rows.moveToNext())body.write(rows.getBlob(0))
    }
    check(body.size()>0){"Missing saved book text"}
    val bytes=body.toByteArray()
    val text=unpackText(bytes)
    books.getValue(id).put("paperText",text)
    if(bytes.first().toInt()==31)compressed[id]=text
   }
  }
  if(ids!=null&&ids.length()==compressed.size)writer?.seed(compressed)
  store.setTransactionSuccessful()
  return data
 }finally{store.endTransaction()}
}
