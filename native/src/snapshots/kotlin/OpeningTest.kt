package app.q04ti.shelf.compose
import android.graphics.*
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OpeningTest{
 @Test fun motion(){
 val renderer=OpeningBook(Typeface.createFromFile(File("src/main/res/font/serif.ttf")),org.robolectric.RuntimeEnvironment.getApplication().resources)
 val image=Bitmap.createBitmap(1200,610,Bitmap.Config.ARGB_8888)
 val canvas=Canvas(image)
 val ctx=org.robolectric.RuntimeEnvironment.getApplication()
 val catalog=org.json.JSONArray(File("src/main/assets/archive.json").readText()).objects()
 val db=starterLibrary(mergeClassics(demo(),catalog))
 // Robolectric has a stub region decoder. Crop the fixture in memory.
 val grid=BitmapFactory.decodeResource(ctx.resources,R.drawable.shelf_collection)
 val wood=Bitmap.createBitmap(grid,1,1,grid.width/2-2,grid.height/2-2)
 db.getJSONObject("shelfFinishes").put("",ShelfFinish("oak",100,50,image=photoData(wood)).json())
 val shelf=widgetImage(ctx,db)
 val paper=Paint().apply{color=0xff805733.toInt()}
 for((i,t) in listOf(.08f,.375f,.54f,.712f).withIndex()){
 canvas.save();canvas.translate(300f*i,0f);canvas.clipRect(0,0,300,610)
 renderer.draw(canvas,300f,610f,t){
 for(j in 0..1)canvas.drawBitmap(shelf,Rect(0,0,330,344),RectF(0f,j*305f,300f,j*305f+305),paper)
 }
 canvas.restore()
 }
 val file=File("build/spreads/intro.png");file.parentFile?.mkdirs()
 file.outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)}
 // Check the frame before Compose removes the cinematic layer. A centre
 // crop of the shelf must not jump to a smaller size at handoff.
 for((w,h) in listOf(360 to 780,800 to 540)){
 val frame=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
 val target=Canvas(frame)
 renderer.draw(target,w.toFloat(),h.toFloat(),.999f){
 target.drawColor(Color.WHITE)
 target.drawRect(0f,0f,12f,12f,Paint().apply{color=Color.RED})
 target.drawRect(w-12f,h-12f,w.toFloat(),h.toFloat(),Paint().apply{color=Color.BLUE})
 }
 check(frame.getPixel(6,6)==Color.RED && frame.getPixel(w-6,h-6)==Color.BLUE)
 }
 var hits=0
 renderer.draw(canvas,1200f,610f,1f){hits++;canvas.drawRect(0f,0f,1200f,610f,paper)}
 check(hits==1&&image.getPixel(900,411)==paper.color)
 }
}
