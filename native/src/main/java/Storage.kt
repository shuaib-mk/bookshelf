package app.q04ti.shelf.compose

import android.database.sqlite.SQLiteDatabase
import java.io.ByteArrayOutputStream
import org.json.JSONObject

private const val CHUNK=262144
// Read old single-row saves and current numbered UTF-8 chunks without loading
// a multi-megabyte TEXT value into a single Android CursorWindow.
internal fun loadCatalog(store:SQLiteDatabase,onEmpty:()->Unit={}):JSONObject{
 store.execSQL("CREATE TABLE IF NOT EXISTS state(id INTEGER PRIMARY KEY,data TEXT)")
 val chunks=store.rawQuery("SELECT count(*) FROM state WHERE id>=100",null).use{it.moveToFirst();it.getInt(0)}
 val bytes=ByteArrayOutputStream()
 if(chunks>0){
 store.rawQuery("SELECT data FROM state WHERE id>=100 ORDER BY id",null).use{rows->while(rows.moveToNext())bytes.write(rows.getBlob(0))}
 }else{
 while(true){
 val next=store.rawQuery("SELECT substr(CAST(data AS BLOB),?,?) FROM state WHERE id=1",arrayOf((bytes.size()+1).toString(),CHUNK.toString())).use{if(it.moveToFirst())it.getBlob(0)else null}?:break
 bytes.write(next)
 if(next.size<CHUNK)break
 }
 }
 return if(bytes.size()==0){onEmpty();demo()}else JSONObject(bytes.toString("UTF-8"))
}
fun writeState(store:SQLiteDatabase,data:JSONObject){
 val bytes=data.toString().toByteArray()
 store.beginTransaction()
 try{
 store.delete("state","id>=100 OR id=1",null)
 for(offset in bytes.indices step CHUNK)store.execSQL("INSERT INTO state(id,data) VALUES(?,?)",arrayOf(100+offset/CHUNK,bytes.copyOfRange(offset,minOf(bytes.size,offset+CHUNK))))
 store.setTransactionSuccessful()
 }finally{store.endTransaction()}
}

