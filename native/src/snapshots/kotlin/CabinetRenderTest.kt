package app.q04ti.shelf.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CabinetRenderTest {
 @Test fun photoStaysOnTheBackWall(){
  val wood=Bitmap.createBitmap(480,320,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.RED)}
  val photo=Bitmap.createBitmap(100,400,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.BLUE)}
  val cabinet=CabinetPlanes(wood,480f,320f,1,100,photo)
  val out=Bitmap.createBitmap(480,320,Bitmap.Config.ARGB_8888)
  for(eye in listOf(-1f,0f,1f)){
   cabinet.render(Canvas(out),eye,eye)
   check(Color.blue(out.getPixel(240,150))>240)
   for((x,y) in listOf(10 to 150,470 to 150,240 to 10,240 to 302))
    check(Color.blue(out.getPixel(x,y))<50)
   check(Color.blue(out.getPixel(240,(320*(.111f-.034f*eye)).toInt()+3))<200)
  }
 }
 @Test fun shelfCeilingStaysUnderTheLip(){
  val out=Bitmap.createBitmap(720,1600,Bitmap.Config.ARGB_8888)
  val canvas=Canvas(out)
  val resources=org.robolectric.RuntimeEnvironment.getApplication().resources
  val atlas=resources.openRawResource(R.drawable.shelf_collection).use{android.graphics.BitmapFactory.decodeStream(it)}!!
  val w=atlas.width/2
  val h=atlas.height/2
  for(preset in 1..4){
   val wood=Bitmap.createBitmap(atlas,(preset-1)%2*w+1,(preset-1)/2*h+1,w-2,h-2)
   val cabinet=CabinetPlanes(wood,720f,400f,preset,100)
   cabinet.render(canvas,0f,0f)
   canvas.translate(0f,400f)
  }
  java.io.File("build/shelf-ceilings.png").outputStream().use{out.compress(Bitmap.CompressFormat.PNG,100,it)}
  val grid=Bitmap.createBitmap(720,400,Bitmap.Config.ARGB_8888)
  for(preset in 1..4){
   grid.eraseColor(Color.BLACK)
   Canvas(grid).drawRect(0f,if(preset==2)50f else 37.5f,720f,400f,android.graphics.Paint().apply{color=Color.WHITE})
   val cabinet=CabinetPlanes(grid,720f,400f,preset,100)
   for(pitch in listOf(-1f,0f,1f)){
    cabinet.render(Canvas(out),0f,pitch)
    for(x in 100..620 step 40){
     val seam=(0..60).first{Color.red(out.getPixel(x,it))>100}
     check(kotlin.math.abs(seam-(44.4f-13.6f*pitch))<2f){"Preset $preset, pitch $pitch, seam $seam"}
    }
   }
  }
 }
 @Test fun backMovesInsideFixedTrimWithoutGaps(){
  val wood=Bitmap.createBitmap(480,320,Bitmap.Config.ARGB_8888)
  for(x in 0 until wood.width)for(y in 0 until wood.height)
   wood.setPixel(x,y,Color.rgb(x/2,y/2,60))
  for(preset in 1..4){
   val cabinet=CabinetPlanes(wood,480f,320f,preset,100)
   fun render(angle:Float):Bitmap{
    val out=Bitmap.createBitmap(480,320,Bitmap.Config.ARGB_8888)
    cabinet.render(Canvas(out),angle,angle*.65f)
    val pixels=IntArray(480*320)
    out.getPixels(pixels,0,480,0,0,480,320)
    check(pixels.all{Color.alpha(it)==255})
    return out
   }
   val left=render(-1f)
   val right=render(1f)
   check(left.getPixel(3,160)==right.getPixel(3,160))
   check(Color.red(left.getPixel(240,160))>Color.red(right.getPixel(240,160)))
   check(left.sameAs(render(-1f)))
  }
 }
}
