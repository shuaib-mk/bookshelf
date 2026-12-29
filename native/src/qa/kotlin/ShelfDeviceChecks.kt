package app.q04ti.shelf.compose

import android.app.Instrumentation
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import org.json.JSONObject
import org.json.JSONArray

// Only compiled into the isolated test package. Never reads the main app's state.
class ShelfDeviceChecks:Instrumentation(){
 override fun onCreate(arguments:Bundle?){super.onCreate(arguments);start()}
 override fun onStart(){
 val report=Bundle()
 try{
 val ctx=targetContext
 check(ctx.packageName=="app.q04ti.shelf.compose.uitest")
 check(ctx.assets.open("gutenberg.tsv").bufferedReader().use{it.readLine()}.startsWith("1\t"))
 val art=BookArt(ctx)
 val decor=Decor(art)
 check(studioByCode.size==21)
 for(item in studio){
 val photo=decor.image(item.code)
 if(item in bookends)check(photo.width>120&&photo.height>240&&photo.hasAlpha()) else check(photo.width==item.width&&photo.height==item.height&&photo.hasAlpha())
 }
 report.putString("decor","21 transparent studio assets verified")
 val world=World(ctx)
 val output=Bitmap.createBitmap(400,400,Bitmap.Config.ARGB_8888)
 world.draw(Canvas(output),200f,200f,190f,0f)
 val previous=output.copy(Bitmap.Config.ARGB_8888,false)
 world.draw(Canvas(output),200f,200f,190f,256f)
 check(!previous.sameAs(output))
 report.putString("atlas","rotating earth mesh")
 val treasure=ctx.assets.open("books/120.txt").bufferedReader().use{bookParagraphs(it.readText())}
 val contents=Pages(1080,2190,treasure,art.font,2.625f,17,1.15f,20,false,14630)
 val first=contents.lines.indexOfLast{contents.block.getLineStart(it)<=treasure.indexOf("CONTENTS",11500)}
 check(first>=0)
 ctx.openFileOutput("contents.png",0).use{contents.at(first).compress(Bitmap.CompressFormat.PNG,100,it)}
 report.putString("contents","rendered")
 val catalog=JSONArray(ctx.assets.open("archive.json").bufferedReader().use{it.readText()}).objects()
 val sheet=Bitmap.createBitmap(1080,2100,Bitmap.Config.ARGB_8888)
 val c=Canvas(sheet)
 val db=demo().with("books" to JSONArray(catalog))
 for(b in catalog){
 val thumb=art.thumbnail(b)
 check(thumb.width==120 && thumb.height==180)
 check(art.face(b,"spine").height==720)
 }
 report.putString("covers","all 50 spines and thumbnails")
 val sample=db.with("books" to JSONArray(catalog.take(2)),"chosen" to "")
 val styled=sample.with("shelfFinishes" to JSONObject().put("",ShelfFinish("#673412",95,80).json()))
 check(!widgetImage(ctx,sample).sameAs(widgetImage(ctx,styled)))
 for(kind in 1..3)for((w,h) in listOf(435 to 233,180 to 100,340 to 120)){
 val options=Bundle()
 for(key in listOf("appWidgetMinWidth","appWidgetMaxWidth"))options.putInt(key,w)
 for(key in listOf("appWidgetMinHeight","appWidgetMaxHeight"))options.putInt(key,h)
 val reading=catalog.first().with("status" to states[1],"page" to 94,"total" to 331)
 val journal=JSONObject().with("id" to reading.id(),"text" to "A winter garden.","pinnedAt" to if(w==435)0 else 1)
 val cards=sample.with("books" to JSONArray().put(reading),"notes" to JSONArray().put(journal))
 val (card,desc)=widgetCard(ctx,cards,kind,options)
 if(kind==1)check(desc.contains("94 / 331"))
 if(kind==2)check(desc.contains("A winter garden."))
 check(desc.isNotBlank()&&card.width<=1000&&card.height<=750)
 ctx.openFileOutput("widget$kind-$w.png",0).use{card.compress(Bitmap.CompressFormat.PNG,100,it)}
 }
 report.putString("widget","shelf style and 9 cards")
 android.database.sqlite.SQLiteDatabase.create(null as android.database.sqlite.SQLiteDatabase.CursorFactory?).use{store->
 store.execSQL("CREATE TABLE state(id INTEGER PRIMARY KEY,data TEXT)")
 val large="字🌱".repeat(320000)
 writeState(store,styled.with("test" to large))
 check(loadState(store).str("test")==large)
 writeState(store,sample)
 check(!loadState(store).has("test"))
 }
 report.putString("storage","large Unicode save and shorter replacement")
 val b=catalog.first()
 val volume=Volume(art,b)
 fun render(lamp:Lamp):Bitmap{
 val out=Bitmap.createBitmap(540,900,Bitmap.Config.ARGB_8888)
 volume.lighting=lamp
 volume.draw(Canvas(out),540f,900f,38f,-4f,1f,1f)
 return out
 }
 val left=render(Lamp(-.8f,.6f,.4f,100f,true))
 check(!left.sameAs(render(Lamp(.8f,.6f,.4f,100f,true))))
 check(!left.sameAs(render(Lamp(-.8f,.1f,.4f,2f,true))))
 volume.separation=1f
 check(!left.sameAs(render(Lamp(-.8f,.6f,.4f,100f,true))))
 volume.separation=0f
 check(left.sameAs(render(Lamp(-.8f,.6f,.4f,100f,true))))
 val nightBook=Volume(art,b.readAtmosphere(true,23))
 nightBook.lighting=volume.lighting
 val blue=Bitmap.createBitmap(540,900,Bitmap.Config.ARGB_8888)
 nightBook.draw(Canvas(blue),540f,900f,38f,-4f,1f,1f)
 check(!left.sameAs(blue))
 report.putString("bench","separation, reassembly, memory light")
 report.putString("lighting","both tilt and brightness change actual pixels")
 val text=ctx.assets.open("books/"+b.optInt("archiveId")+".txt").bufferedReader().use{it.readText()}
 for((width,height) in listOf(1600 to 2400,2400 to 1600,1280 to 720,640 to 1050)){
 val tablet=Pages(width,height,text.take(18000),art.font,2f,17,1.15f,20,false)
 check(tablet.block.width<=1156 && tablet.block.width+2*tablet.pad==width)
 check(tablet.lines.size>1)
 val frame=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
 tablet.paint(Canvas(frame),0,1,.48f,.31f,height.toFloat())
 tablet.paint(Canvas(frame),1,-1,.38f,-.31f,0f)
 check(tablet.at(1).width==width && tablet.at(1).height==height)
 tablet.cache.evictAll()
 frame.recycle()
 }
 report.putString("resize","tablet portrait, landscape, compact landscape and split reader")
 for(dark in listOf(false,true)){
 val pages=Pages(1080,2100,text,art.font,2.75f,22,1.28f,23,dark,b.optInt("archiveStart"))
 check(pages.lines.size>4)
 check(pages.block.paint.textSize==22*2.75f)
 for(stock in PaperStock.types){
 pages.refresh(b,stock,78)
 val index=pages.lines.lastIndex/2
 pages.paint(c,index,1,0f,.3f,2100f)
 check(sheet.sameAs(pages.at(index)))
 for(t in listOf(.08f,.4f,.65f,.94f)){
 pages.paint(c,index,1,t,.34f,2100f)
 pages.paint(c,index,-1,t,-.34f,0f)
 }
 for(dir in listOf(-1,1))for(t in listOf(.05f,.5f,.95f)){
 pages.spread(c,index,1f,dir,t,.27f,2100f,b,Lamp())
 }
 pages.spread(c,0,1f,1,0f,0f,0f,b,Lamp())
 pages.spread(c,pages.lines.lastIndex,1f,-1,0f,0f,0f,b,Lamp())
 check(pages.cache.size()<=3)
 val ink=pages.ink(index)
 val anchor=androidx.compose.ui.geometry.Offset(150f,160f)
 check((ink.decode(ink.encode(anchor))-anchor).getDistance()<1f)
 check(pages.at(pages.lines.lastIndex).width==1080)
 }
 }
 report.putString("reader","light and dark, 4 stocks, forwards/backwards curl and final page")
 val note=JSONObject().with("id" to b.id(),"text" to "A winter garden.")
 val bound=anthology(db,passages(ctx,db.with("notes" to JSONArray().put(note))))
 check(bound.str("paperText").contains("winter garden"))
 check(art.face(bound,"image").width==480)
 report.putString("anthology","bound note and rendered cover")
 finish(-1,report)
 }catch(e:Throwable){report.putString("error",e.stackTraceToString().take(2000));finish(0,report)}
 }
}
