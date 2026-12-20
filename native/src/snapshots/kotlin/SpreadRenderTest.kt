package app.q04ti.shelf.compose

import android.graphics.*
import java.io.File
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SpreadRenderTest {
 @Test fun hourglassAndQueue(){
  check(Bulb.height(0f)==0f && Bulb.height(1f)==1f)
  for(i in 1..1000)check(Bulb.height(i/1000f)>Bulb.height((i-1)/1000f))
  check(Bulb.height(.5f)>.5f)
  val books=(0..9).map{JSONObject().with("id" to it.toString(),"status" to states[when(it){8->1;9->2;else->0}])}
  check(homeBooks(books,"").map{it.id()}==listOf("8","0","1","2","3"))
  check(homeBooks(books,"All books")==books)
  check(homeBooks(books,"Finished")==listOf(books.last()))
 }
 @Test fun bindingProof(){
  val art=BookArt(org.robolectric.RuntimeEnvironment.getApplication())
  val b=JSONObject().with("id" to "rtl","title" to "Arabic 123","language" to "ara","color" to "#235749","total" to 320)
  val volume=Volume(art,b)
  check(volume.rtl && !Volume(art,b.with("language" to "en")).rtl)
  val dir=File("build/spreads").apply{mkdirs()}
  for(yaw in listOf(42f,0f,90f)){
   val bitmap=Bitmap.createBitmap(460,620,Bitmap.Config.ARGB_8888)
   val canvas=Canvas(bitmap)
   volume.draw(canvas,460f,620f,yaw,0f,1f,1f)
   check(canvas.saveCount==1)
   check(Color.alpha(bitmap.getPixel(230,310))>0)
   File(dir,"binding${yaw.toInt()}.png").outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
  }
 }
 @Test fun proof(){
  val font=Typeface.createFromFile(File("src/main/res/font/serif.ttf"))
  val body=File("src/main/assets/books/120.txt").readText().take(120000)
  val b=JSONObject().with("binding" to "Hardcover","id" to "sample","title" to "Treasure Island","total" to 1234,"color" to "#55392a")
  val page=Pages(1080,2340,body,font,2.75f,17,1.15f,20,false,insetTop=95,insetBottom=66)
  page.refresh(b,"Recycled",70)
  page.cache.resize(4)
  val dir=File("build/spreads").apply{mkdirs()}
  fun render(i:Int,t:Float,side:Int,name:String,grip:Float=1940f,pull:Float=.22f,lag:Float=0f){
   val bitmap=Bitmap.createBitmap(1080,2340,Bitmap.Config.ARGB_8888)
   page.spread(Canvas(bitmap),i,1f,side,t,pull,grip,b,Lamp(),lag)
   File(dir,name+".png").outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
  }
  render(32,0f,1,"rest")
  render(32,.5f,1,"turn")
  render(32,.998f,1,"landing")
  render(34,0f,-1,"next")
  render(0,0f,1,"first")
  render(34,.34f,-1,"reverse")
  b.put("binding","Paperback")
  b.put("color","#345171")
  render(14,0f,1,"paperback")
  render(14,.42f,1,"center",1170f,0f,-.07f)
  render(14,.42f,1,"corner",50f,-.14f,-.07f)
  val arabic=Pages(1080,2340,"في صباح يوم جميل، فتحت الكتاب وبدأت أقرأ. ".repeat(1600),font,2.75f,17,1.15f,20,false)
  check(arabic.flow == -1)
  check(arabic.block.getParagraphDirection(0)==-1)
  val out=Bitmap.createBitmap(1080,2340,Bitmap.Config.ARGB_8888)
  arabic.spread(Canvas(out),2,1f,-1,0f,0f,1200f,b,Lamp())
  for((name,t) in listOf("start" to .12f,"peel" to .29f,"crossing" to .5f,"settle" to .88f)){
   val bmp=Bitmap.createBitmap(1080,2340,Bitmap.Config.ARGB_8888)
   arabic.spread(Canvas(bmp),12,1f,1,t,.07f,1570f,b,Lamp())
   File(dir,name+".png").outputStream().use{bmp.compress(Bitmap.CompressFormat.PNG,100,it)}
  }
  File(dir,"arabic.png").outputStream().use{out.compress(Bitmap.CompressFormat.PNG,100,it)}
 }
}
