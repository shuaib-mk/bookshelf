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
 @Test fun bookendProof(){
  val art=BookArt(org.robolectric.RuntimeEnvironment.getApplication())
  val shot=Bitmap.createBitmap(960,790,Bitmap.Config.ARGB_8888)
  val c=Canvas(shot)
  c.drawColor(0xff36271d.toInt())
  val paint=Paint(3)
  for((i,stop) in bookends.withIndex()){
   val image=art.decor.image(stop.code)
   check(image.width>120 && image.height>240)
   check(Color.alpha(image.getPixel(image.width/2,image.height-8))>160)
   check(Color.alpha(image.getPixel(image.width-10,10))<20)
   val books=listOf("Northanger Abbey","Dorian Gray","A Christmas Carol","David Copperfield")
   var x=0f
   val group=books.mapIndexed{j,title->
    val w=listOf(25f,23f,14f,36f)[j]
    val p=Place(x,0f,w,listOf(155f,141f,150f,160f)[j])
    x+=w
    title to p
   }
   val rail=BookendRail(Slot("end",decor=stop.code),group,Place(x+34,0f,56f,102f))
   rail.amount=if(i%2==0).86f else 0f
   c.save()
   c.translate(20f+480*(i%2),370f+390*(i/2))
   c.scale(2.2f,2.2f)
   paint.color=0xffaf8456.toInt()
   c.drawRect(0f,0f,195f,4f,paint)
   for((name,p) in group){
    val pose=rail.contacts.value.getValue(name)
    val face=art.face(JSONObject().with("title" to name,"id" to name,"color" to "#334c42"),"spine")
    c.save()
    c.translate(pose.left+p.width/2,-p.width/2*kotlin.math.sin(pose.degrees*.017453293f))
    c.rotate(pose.degrees)
    c.drawBitmap(face,null,RectF(-p.width/2,-p.height,p.width/2,0f),paint)
    c.restore()
   }
   val post=rail.position("end")
   c.drawBitmap(image,null,RectF(post,-102f,post+56f,0f),paint)
   c.restore()
  }
  File("build/spreads").mkdirs()
  File("build/spreads/bookends.png").outputStream().use{shot.compress(Bitmap.CompressFormat.PNG,100,it)}
 }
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
 @Test fun landscapeSpread(){
  val font=Typeface.createFromFile(File("src/main/res/font/serif.ttf"))
  val body=File("src/main/assets/books/120.txt").readText().take(48000)
  val b=JSONObject().with("binding" to "Hardcover","id" to "sample","color" to "#55392a")
  val dir=File("build/spreads").apply{mkdirs()}
  val page=Pages(spreadWidth(1280,800),800,body,font,1.5f,17,1.15f,20,false)
  page.refresh(b,"Recycled",70)
  page.cache.resize(4)
  val bitmap=Bitmap.createBitmap(1280,800,Bitmap.Config.ARGB_8888)
  for((name,turn) in listOf("tablet" to 0f,"tablet-turn" to .5f)){
   page.spread(Canvas(bitmap),20,1f,1,turn,0f,600f,b,Lamp(),viewport=1280)
   check(Color.red(bitmap.getPixel(320,180))>80)
   check(Color.red(bitmap.getPixel(920,650))>80)
   File(dir,"$name.png").outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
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
  val bitmap=Bitmap.createBitmap(1080,2340,Bitmap.Config.ARGB_8888)
  fun render(i:Int,t:Float,side:Int,name:String,grip:Float=1940f,pull:Float=.22f,lag:Float=0f){
   bitmap.eraseColor(Color.TRANSPARENT)
   page.spread(Canvas(bitmap),i,1f,side,t,pull,grip,b,Lamp(),lag)
   File(dir,name+".png").outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
  }
  render(32,0f,1,"rest")
  render(32,.5f,1,"turn")
  render(32,.998f,1,"landing")
  render(34,0f,-1,"next")
  render(0,0f,1,"first")
  render(page.lines.lastIndex/2,0f,1,"middle")
  render(page.lines.lastIndex,0f,-1,"last")
  render(34,.34f,-1,"reverse")
  b.put("binding","Paperback")
  b.put("color","#345171")
  render(14,0f,1,"paperback")
  render(14,.42f,1,"center",1170f,0f,-.07f)
  render(14,.42f,1,"corner",50f,-.14f,-.07f)
  page.cache.evictAll()
  val arabic=Pages(1080,2340,"في صباح يوم جميل، فتحت الكتاب وبدأت أقرأ. ".repeat(1600),font,2.75f,17,1.15f,20,false)
  check(arabic.flow == -1)
  check(arabic.block.getParagraphDirection(0)==-1)
  val out=Bitmap.createBitmap(1080,2340,Bitmap.Config.ARGB_8888)
  arabic.spread(Canvas(out),2,1f,-1,0f,0f,1200f,b,Lamp())
  for((name,t) in listOf("start" to .12f,"peel" to .29f,"crossing" to .5f,"settle" to .88f)){
   val bmp=bitmap.apply{eraseColor(Color.TRANSPARENT)}
   arabic.spread(Canvas(bmp),12,1f,1,t,.07f,1570f,b,Lamp())
   File(dir,name+".png").outputStream().use{bmp.compress(Bitmap.CompressFormat.PNG,100,it)}
  }
  File(dir,"arabic.png").outputStream().use{out.compress(Bitmap.CompressFormat.PNG,100,it)}
 }
}
