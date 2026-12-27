package app.q04ti.shelf.compose

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract as Docs
import android.util.AtomicFile
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import java.io.*
import java.util.zip.*
import org.json.JSONObject

internal fun backupPrefs(ctx:Context)=ctx.getSharedPreferences("recovery",0)
private fun rollback(ctx:Context)=AtomicFile(File(ctx.filesDir,"before-sync.gz"))
@Synchronized internal fun saveRollback(ctx:Context,db:JSONObject){
 val file=rollback(ctx)
 val out=file.startWrite()
 try{
 val zip=GZIPOutputStream(object:FilterOutputStream(out){override fun write(bytes:ByteArray,off:Int,len:Int){out.write(bytes,off,len)};override fun close(){flush()}})
 zip.bufferedWriter().use{it.write(db.toString())}
 file.finishWrite(out)
 }catch(e:Exception){file.failWrite(out);throw e}
}
internal fun readBackup(stream:InputStream):String=stream.buffered().use{input->
 input.mark(2)
 val zipped=input.read()==31&&input.read()==139
 input.reset()
 (if(zipped)GZIPInputStream(input) else input).bufferedReader().use{reader->
 val result=StringBuilder()
 val buf=CharArray(16384)
 while(true){
 val count=reader.read(buf)
 if(count<0)break
 require(result.length+count<=Runtime.getRuntime().maxMemory()/8)
 result.append(buf,0,count)
 }
 result.toString()
 }
}
@Synchronized internal fun writeBackup(ctx:Context,db:JSONObject){
 val prefs=backupPrefs(ctx)
 val folder=prefs.getString("folder",null)?:return
 val uri=Uri.parse(folder)
 val resolver=ctx.contentResolver
 val parent=Docs.buildDocumentUriUsingTree(uri,Docs.getTreeDocumentId(uri))
 val slot=1-prefs.getInt("slot",0)
 val old=prefs.getString("copy$slot",null)
 val dst=checkNotNull(Docs.createDocument(resolver,parent,"application/gzip","Readify-${System.currentTimeMillis()}.json.gz"))
 try{
 GZIPOutputStream(checkNotNull(resolver.openOutputStream(dst))).bufferedWriter().use{it.write(db.toString())}
 check(folder==prefs.getString("folder",null))
 check(prefs.edit().putInt("slot",slot).putString("copy$slot",dst.toString()).putLong("last",System.currentTimeMillis()).commit())
 }catch(e:Exception){runCatching{Docs.deleteDocument(resolver,dst)};throw e}
 if(old!=null&&old!=dst.toString())runCatching{Docs.deleteDocument(resolver,Uri.parse(old))}
}

@Composable internal fun RecoveryPanel(lib:Library){
 val ctx=LocalContext.current
 val prefs=remember{backupPrefs(ctx)}
 var active by remember{mutableStateOf(prefs.contains("folder"))}
 val folder=rememberLauncherForActivityResult(OpenDocumentTree()){uri->
 if(uri!=null)runCatching{
 ctx.contentResolver.takePersistableUriPermission(uri,3)
 prefs.edit().remove("copy0").remove("copy1").remove("last").putString("folder",uri.toString()).apply()
 active=true;lib.backupStatus="Preparing backup…";lib.scheduleBackup(lib.data)
 }.onFailure{lib.backupStatus="Choose a writable folder."}
 }
 Hint("While Readify runs, changes are backed up after a short delay. Automatic backups keep two compressed copies in your chosen folder. Anyone with access can read them. Linked files stay separate. After reinstalling, use Import library and reconnect those files.")
 if(active){
 val last=prefs.getLong("last",0L)
 if(last>0)Hint("Last saved "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(last)))
 Action("Stop automatic backups"){
 val old=prefs.getString("folder",null)
 prefs.edit().remove("folder").apply()
 if(old!=null)runCatching{ctx.contentResolver.releasePersistableUriPermission(Uri.parse(old),3)}
 active=false;lib.backupStatus="Existing backups remain in the folder."
 }
 }else Action("Choose automatic backup folder"){folder.launch(null)}
 if(lib.backupStatus.isNotEmpty())Hint(lib.backupStatus)
}

@Composable internal fun PrivacyPanel(lib:Library){
 val ctx=LocalContext.current
 val scope=rememberCoroutineScope()
 Disclosure("Privacy & storage"){
 Hint("Readify keeps your library, photos, notes and reading history on this device. Scanning uses your camera. Reminders use notifications. Tilt and light sensors adjust the artwork.")
 Hint("Searches can send titles, ISBNs and queries to Google Books, Open Library, Internet Archive or Wikisource. Downloads and covers also contact Project Gutenberg and image hosts. These services can see your IP address. Optional sync sends library records to your Supabase project. Disconnecting stops future sync and leaves remote records in place.")
 Hint("A local recovery copy may retain earlier records after sync. Automatic folder backups and exports remain until you delete them. To erase all private app data, clear storage in Android settings.")
 Hint("Export your library under Backups & imports. Remove books from their details. Deleting a linked book leaves its original file in place.")
 var info by remember{mutableStateOf("")}
 Action("Clear cached shelf artwork"){
 scope.launch{withContext(Dispatchers.IO){File(ctx.cacheDir,"shelf-faces-v1").listFiles()?.filter{it.isFile}?.forEach{it.delete()}}
 info="Shelf images will regenerate as needed."}
 }
 var ask by remember{mutableStateOf(false)}
 Action("Clear local shelf history"){ask=true}
 if(ask)ShelfDialog(onDismissRequest={ask=false},text={Text("Delete shelf history? Books and reading progress stay on this device.")},dismissButton={DialogAction({ask=false}){Text("Cancel")}},confirmButton={DialogAction({ask=false;scope.launch{lib.clearHistory();info="History cleared."}}){Text("Delete")}})
 Hint(info)
 }
}
@Composable internal fun RecoverSync(lib:Library){
 val ctx=LocalContext.current
 val scope=rememberCoroutineScope()
 var ask by remember{mutableStateOf(false)}
 val state=lib.syncMessage
 if(remember(state){rollback(ctx).baseFile.exists()}){
 Action("Recover library from before sync"){ask=true}
 if(ask)ShelfDialog(onDismissRequest={ask=false},title={Text("Restore previous library?")},text={Text("This replaces local changes and disconnects sync. Your cloud copy stays unchanged.")},confirmButton={TextButton({
 ask=false
 val initial=lib.data
 scope.launch{runCatching{
 val saved=withContext(Dispatchers.IO){JSONObject(readBackup(rollback(ctx).openRead()))}
 check(lib.data===initial)
 lib.account=null;lib.restore(saved)
 }.onFailure{lib.error="Could not restore. Check the backup or retry after changes finish."}}
 }){Text("Restore")}},dismissButton={TextButton({ask=false}){Text("Cancel")}})
 }
}
