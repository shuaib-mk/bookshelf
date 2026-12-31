package app.q04ti.shelf.compose
import android.graphics.*
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BindingRenderTest {
 @Test fun paperCacheKeepsMarksAndMaterialsCurrent(){
  val art=BookArt(RuntimeEnvironment.getApplication())
  val b=org.json.JSONObject().with("id" to "check","title" to "Test","total" to 240,"page" to 0,"binding" to "Hardcover")
  val first=Volume(art,b)
  val again=Volume(art,b)
  check(first.page===again.page && first.fore===again.fore)
  check(first.matrix!==again.matrix)
  val read=Volume(art,b.with("page" to 100))
  check(!first.fore.sameAs(read.fore))
  val aged=Volume(art,b.with("edgeTone" to "Honey"))
  check(!first.page.sameAs(aged.page))
 }
 @Test fun closedBookAngles(){
  val art=BookArt(RuntimeEnvironment.getApplication())
  val catalog=org.json.JSONArray(File("src/main/assets/archive.json").readText()).objects()
  val output=Bitmap.createBitmap(1200,900,Bitmap.Config.ARGB_8888)
  val canvas=Canvas(output)
  canvas.drawColor(Color.rgb(38,35,32))
  for((i,binding) in listOf("Hardcover","Leather","Paperback").withIndex()){
   val book=catalog[i].with("id" to "render$i","binding" to binding,"language" to if(i==1)"ar" else "en")
   val model=Volume(art,book)
   for(surface in listOf(model.page,model.fore)){
    for(y in 0 until surface.height step 3)for(x in 0 until surface.width step 3)
     check(Color.alpha(surface.getPixel(x,y))==255)
   }
   for((j,angle) in listOf(38f,-52f,115f,180f).withIndex()){
    canvas.save()
    canvas.translate(j*300f,i*300f)
    model.draw(canvas,300f,300f,angle,if(j%2==0)-28f else 28f,1f,1f)
    canvas.restore()
    check(output.getPixel(j*300+150,i*300+150)!=Color.rgb(38,35,32))
   }
  }
  File("build/binding-check.png").outputStream().use{output.compress(Bitmap.CompressFormat.PNG,100,it)}
 }

 @Test fun shelfPickupFrames(){
  val art=BookArt(RuntimeEnvironment.getApplication())
  val catalog=org.json.JSONArray(File("src/main/assets/archive.json").readText()).objects()
  val output=Bitmap.createBitmap(1200,1360,Bitmap.Config.ARGB_8888)
  val frame=Bitmap.createBitmap(240,340,Bitmap.Config.ARGB_8888)
  val sheet=Canvas(output)
  sheet.drawColor(Color.rgb(44,40,37))
  val c=Canvas(frame)
  for(row in 0..3){
   val side=row!=2
   val book=catalog.first{it.optInt("archiveId")==158}.with("id" to "test$row","binding" to "Hardcover","language" to if(row==1)"ar" else "en")
   val vol=Volume(art,book)
   val edge=androidx.compose.ui.geometry.Offset(if(row==0)19f else if(side)-25f else 5f,if(side)-19f else -7f)
   val origin=androidx.compose.ui.geometry.Rect(0f,0f,if(side)50f else 139f,215f)
   val lean=if(row==1||row==3)24f else 0f
   val start=if(side)90f else 0f
   val samples=listOf(0f,.055f,.21f,.48f,1f)
   val pixels=IntArray(240*340)
   for(t in (samples+(0..40).map{it/40f}).distinct()){
    val j=samples.indexOf(t)
    frame.eraseColor(Color.TRANSPARENT)
    val pickup=kotlin.math.sin(Math.PI*t.coerceAtMost(.4f)/.4f).toFloat().let{it*it}
    val travel=t*(1f-.38f*pickup)
    c.save()
    c.rotate(lean*(1-t),120f,170f)
    val base=minOf(240f/680f,340f/930f)
    val sx=origin.width/(base*(if(side)vol.depth else 480f))
    val sy=origin.height/(base*720f)
    c.scale((sx+(1-sx)*travel)*(1+.06f*pickup),(sy+(1-sy)*travel)*(1+.06f*pickup),120f,170f)
    vol.drawPickup(c,240f,340f,start+(42f-start)*travel,-16f*t,1f,t,travel,edge,origin,side)
    c.restore()
    check(Color.alpha(frame.getPixel(120,170))>240)
    // This edition has a red jacket. Check for a continuous light paper edge
    // above its title even when rotating through a nearly edge-on pose.
    frame.getPixels(pixels,0,240,0,0,240,340)
    var paper=0
    for(i in 0 until 240*110){
     val pixel=pixels[i]
     if(Color.alpha(pixel)>220 && Color.green(pixel)>135 && Color.blue(pixel)>105 &&
        kotlin.math.abs(Color.red(pixel)-Color.green(pixel))<45)paper++
    }
    check(paper>30){"Missing page block at progress $t, row $row ($paper pixels)"}
    if(j>=0)sheet.drawBitmap(frame,j*240f,row*340f,null)
   }
  }
  File("build/pickup-check.png").outputStream().use{output.compress(Bitmap.CompressFormat.PNG,100,it)}
 }
}
