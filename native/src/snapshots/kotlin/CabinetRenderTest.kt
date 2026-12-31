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
