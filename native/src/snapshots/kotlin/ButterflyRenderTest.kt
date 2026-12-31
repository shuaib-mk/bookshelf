package app.q04ti.shelf.compose

import android.graphics.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ButterflyRenderTest {
 @Test fun downloadableDecorSurvivesHomeAndLibraryLayout(){
  val image=Bitmap.createBitmap(100,150,Bitmap.Config.ARGB_8888)
  Canvas(image).drawRect(20f,10f,80f,130f,Paint().apply{color=Color.RED})
  val data=encodeDecoration(image)
  val item=checkNotNull(ornamentFor(data))
  check(item.width==60 && item.height==120 && item.code==data)
  check(photo(data)?.width==60)
  check(Slot("owl",decor=data,size=88).widthOf(null)==44f)
  check(ObjectMesh(item).depths.max()>0f)
  val invalid="""[{"id":"../x","type":"decor","name":"x","sha256":"${"0".repeat(64)}"}]"""
  check(extras(invalid).isEmpty())
  check(extras(invalid.replace("../x","owl")).single().name=="x")
 }
 @Test fun touchReleasesRestingButterflyFromSameSpot(){
  val anchor=Place(120f,100f,84f,84f)
  val visitor=Visitor(Habitat(anchor,Place(152f,60f,20f,124f),false,0f,null,324f),7)
  visitor.next(false,0)
  val image=Bitmap.createBitmap(324,240,Bitmap.Config.ARGB_8888)
  val canvas=Canvas(image)
  canvas.translate(120f,100f)
  fun render(time:Float):Int{
   image.eraseColor(Color.TRANSPARENT)
   visitor.draw(canvas,42f,-40f,0f,0f,time,84f,image)
   var pixels=0
   for(y in 39..72)for(x in 144..180)if(image.getPixel(x,y)!=0)pixels++
   return pixels
  }
  check(render(.5f)>10)
  visitor.near(20f,180f)
  check(!visitor.alert)
  visitor.near(162f,60f)
  check(visitor.alert)
  val skip=visitor.startle(visitor.duration/2L)
  check(skip>0)
  val takeoff=.5f+skip.toFloat()/visitor.duration
  check(render(takeoff)>10)
  check(render(takeoff+.16f)==0)
 }
}
