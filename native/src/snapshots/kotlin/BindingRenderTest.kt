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
}
