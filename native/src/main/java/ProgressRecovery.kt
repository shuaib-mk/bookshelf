package app.q04ti.shelf.compose

import org.json.JSONObject
import org.json.JSONArray

private val locationKeys=listOf("paperOffset","paperIndex","turns","progressText","resumeId","page","status")
internal fun progressPoint(book:JSONObject,old:JSONObject):JSONObject{
 val point=JSONObject().with("id" to book.id(),"before" to old.str("resumeId"),
 "source" to old.str("paperText").length,"archive" to old.optInt("archiveId"),
 "format" to old.str("documentType"),"created" to System.currentTimeMillis())
 for(key in locationKeys)if(book.has(key))point.put(key,book.get(key))
 return point
}
internal fun recoverProgress(data:JSONObject,raw:String?):JSONObject{
 if(raw==null)return data
 return runCatching{
 val point=JSONObject(raw)
 val books=data.getJSONArray("books").objects().toMutableList()
 val i=books.indexOfFirst{it.id()==point.id()}
 if(i<0)return data
 val book=books[i]
 if(book.str("resumeId")!=point.getString("before")||
 book.str("paperText").length!=point.getInt("source")||
 book.optInt("archiveId")!=point.getInt("archive")||
 book.str("documentType")!=point.getString("format")||
 (data.optJSONObject("versions")?.optJSONObject("books/"+book.id())?.optLong("time")?:0)>point.getLong("created"))return data
 val restored=book.with()
 for(key in locationKeys)if(point.has(key))restored.put(key,point.get(key))
 books[i]=restored
 versioned(data,data.with("books" to JSONArray(books)))
 }.getOrDefault(data)
}
