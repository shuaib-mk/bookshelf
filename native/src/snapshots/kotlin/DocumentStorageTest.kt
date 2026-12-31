package app.q04ti.shelf.compose
import android.net.Uri
import java.io.File
import java.util.zip.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class DocumentStorageTest{
 @Test fun widgetBeforeFirstLaunch(){
  android.database.sqlite.SQLiteDatabase.create(null).use{db->
   loadState(db,includeText=false)
   var fresh=false
   val data=loadState(db){fresh=true}
   check(fresh)
   writeState(db,data)
   loadState(db){error("Saved library mistaken for a new install")}
  }
 }

 @Test fun linkedPublication(){
 val ctx=RuntimeEnvironment.getApplication()
 val file=File(ctx.cacheDir,"reader.epub")
 ZipOutputStream(file.outputStream()).use{out->
 fun entry(name:String,s:String){out.putNextEntry(ZipEntry(name));out.write(s.toByteArray());out.closeEntry()}
 entry("META-INF/container.xml","""<container><rootfiles><rootfile full-path="OPS/content.opf"/></rootfiles></container>""")
 entry("OPS/content.opf","""<package xmlns:dc="urn:dc"><metadata><dc:title>حكاية</dc:title></metadata><manifest><item id="a" href="A.xhtml" media-type="application/xhtml+xml"/><item id="b" href="B%202.xhtml" media-type="application/xhtml+xml"/></manifest><spine page-progression-direction="rtl"><itemref idref="b"/><itemref idref="a"/></spine></package>""")
 entry("OPS/A.xhtml","<p>One</p>")
 entry("OPS/B 2.xhtml","<p>Two</p>")
 }
 Publication(ctx,Uri.fromFile(file),false).use{
 check(it.rtl&&it.title=="حكاية"&&it.count==2)
 check(it.chapters.first()=="OPS/B 2.xhtml")
 check(it.response(Uri.parse("https://readvyn.invalid/OPS/A.xhtml")).data.bufferedReader().readText()=="<p>One</p>")
 check(it.response(Uri.parse("https://other.invalid/OPS/A.xhtml")).data.read()==-1)
 }
 }
 @Test fun persisted(){
 val ctx=RuntimeEnvironment.getApplication()
 val db=ctx.openOrCreateDatabase("test-state",0,null)
 val library=demo()
 val text="Some text موسوعة ".repeat(19000)
 library.getJSONArray("books").getJSONObject(0).put("paperText",text)
 loadCatalog(db)
 val writer=StateWriter()
 writer.write(db,library)
 val next=StateWriter()
 val restored=loadState(db,writer=next)
 check(restored.getJSONArray("books").getJSONObject(0).str("paperText")==text)
 next.write(db,restored.with("daily" to 23))
 check(loadState(db).getJSONArray("books").getJSONObject(0).str("paperText")==text)
 db.close()
 }

 @Test fun migratesOldLibraryAndKeepsRollback(){
 val ctx=RuntimeEnvironment.getApplication()
 val db=ctx.openOrCreateDatabase("old-state",0,null)
 val original=demo()
 val text="مرحبا 🌱 漢字 ".repeat(44000)
 val book=original.getJSONArray("books").getJSONObject(0)
 book.put("paperText",text)
 val old=CatalogSave(original)
 loadCatalog(db)
 writeState(db,old.catalog)
 db.execSQL("CREATE TABLE manuscripts(book TEXT,part INTEGER,body BLOB,PRIMARY KEY(book,part))")
 val raw=text.toByteArray()
 for(i in raw.indices step 262144)db.execSQL("INSERT INTO manuscripts VALUES(?,?,?)",arrayOf(book.id(),i/262144,raw.copyOfRange(i,minOf(raw.size,i+262144))))
 val writer=StateWriter()
 val loaded=loadState(db,writer=writer)
 saveRollback(ctx,loaded)
 val recovery=File(ctx.filesDir,"before-sync.gz")
 check(readBackup(recovery.inputStream())==loaded.toString())
 writer.write(db,loaded)
 check(loadState(db).getJSONArray("books").getJSONObject(0).getString("paperText")==text)
 db.rawQuery("SELECT sum(length(body)) FROM manuscripts",null).use{it.moveToFirst();check(it.getInt(0)<raw.size/3)}
 db.close()
 }
}
