package app.q04ti.shelf.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.LinearGradient
import android.graphics.Shader
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Front trim is fixed. The two jambs, ceiling and sill share their inner
// vertices with the recessed back, including at extreme viewing angles.
internal class CabinetPlanes(private val texture:Bitmap,private val w:Float,private val h:Float,preset:Int,saturation:Int,
 private val photo:Bitmap?=null){
 private val paint=Paint(Paint.FILTER_BITMAP_FLAG).apply{
  if(saturation!=100)colorFilter=ColorMatrixColorFilter(ColorMatrix().apply{setSaturation(saturation/100f)})
 }
 private val columns=48
 private val rows=32
 private val bottom=28
 private val top=if(preset==2)4 else 3
 private val vertices=FloatArray((columns+1)*(rows+1)*2)
 private val colors=IntArray(vertices.size/2)
 private val depth=FloatArray(colors.size)
 private val spread=min(w*.128f,h*.211f).coerceAtLeast(w*.073f)
 private val jamb=spread-w*3f/columns
 private val wall=photo?:texture
 private val panel=if(photo!=null)Rect(0,0,wall.width,wall.height) else if(preset==2)
  Rect(wall.width*3/columns,wall.height*top/rows,wall.width*(columns-3)/columns,wall.height*bottom/rows) else
  Rect(wall.width*4/columns,wall.height*(top+1)/rows,wall.width*(columns-4)/columns,wall.height*(bottom-1)/rows)
 private val destination=RectF()
 private val shade=Paint().apply{
  shader=LinearGradient(0f,0f,0f,1f,intArrayOf(0x80170701.toInt(),0x47150600,0,0,0x35180902,0x77130701),
   floatArrayOf(0f,.055f,.22f,.945f,.985f,1f),Shader.TileMode.CLAMP)
 }
 private val sideShade=Paint().apply{
  shader=LinearGradient(0f,0f,1f,0f,intArrayOf(0x76170902,0x30170701,0,0,0x30170701,0x76170902),
   floatArrayOf(0f,.035f,.14f,.86f,.965f,1f),Shader.TileMode.CLAMP)
 }
 private var lastX=Float.NaN
 private var lastY=Float.NaN
 init{
  for(y in 0..rows)for(x in 0..columns){
   val i=y*(columns+1)+x
   val side=((min(x,columns-x)-1)*.5f).coerceIn(0f,1f)
   val vertical=min((y-1f)/(top-1),(30f-y)/(30-bottom)).coerceIn(0f,1f)
   val z=min(side,vertical)
   depth[i]=z
   val shade=when{
    z==0f->1f
    y<top->.88f
    y==top && x in 3..columns-3->.83f
    y>bottom->.96f
    x<3->.77f
    x>columns-3->.84f
    else->1f-.18f*(1f-min(min(x-3,columns-3-x)/3f,min(y-top,bottom-y)/2f).coerceIn(0f,1f))
   }
   // Bake ambient occlusion into the wood mesh. The lower rail bounces
   // warm light onto the back panel while the inside corners receive less.
   val edge=min(x,columns-x)
   val corner=when(edge){3->.19f;2,4->.09f;5->.03f;else->0f}
   val seam=when(y){top->.14f;top+1->.055f;bottom->.18f;bottom-1->.07f;else->0f}
   val bounce=((y-bottom+5)/5f).coerceIn(0f,1f)*.07f*z
   val light=shade*(1f-corner*z)*(1f-seam*z)
   fun channel(warmth:Float)=((light+bounce*warmth)*255).roundToInt().coerceIn(0,255)
   colors[i]=0xff000000.toInt() or (channel(1f) shl 16) or (channel(.64f) shl 8) or channel(.32f)
  }
 }
 fun render(canvas:Canvas,tilt:Float,level:Float){
  val shift=tilt.coerceIn(-1f,1f)*min(spread*.4f,h*.053f)
  val sight=level.coerceIn(-1f,1f)
  if(shift!=lastX||sight!=lastY){
   lastX=shift;lastY=sight
   // Above eye level we see more of the underside. The front edge stays
   // level while the rear joint follows the viewpoint inside the cabinet.
   val rearTop=h*(.111f-.034f*sight)
   val rearBase=h*(.818f-.067f*sight)
   for(y in 0..rows){
    val v=(y-top).toFloat().div(bottom-top).coerceIn(0f,1f)
    val frontY=h*y/rows
    val dy=rearTop+(rearBase-rearTop)*v-h*(top+v*(bottom-top))/rows
    for(x in 0..columns){
     val i=y*(columns+1)+x
     val z=depth[i]
     val u=((x-3f)/(columns-6)).coerceIn(0f,1f)
     vertices[i*2]=w*x/columns+z*(jamb*(1f-2f*u)+shift)
     vertices[i*2+1]=frontY+z*dy
    }
   }
  }
  val left=spread+shift
  val right=w-spread+shift
  val ceiling=h*(.111f-.034f*sight)
  val floor=h*(.818f-.067f*sight)
  canvas.save()
  canvas.clipOutRect(left+1f,ceiling+1f,right-1f,floor-1f)
  canvas.drawBitmapMesh(texture,columns,rows,vertices,0,colors,0,paint)
  canvas.restore()
  // Crop around the wall centre. Keep the image scale constant as the
  // camera moves so the image cannot stretch with the floor or ceiling.
  val scale=max((right-left)/panel.width(),h*.741f/panel.height())
  val dx=panel.width()*scale*.5f
  val dy=panel.height()*scale*.5f
  val cx=(left+right)*.5f
  val cy=(ceiling+floor)*.5f
  destination.set(cx-dx,cy-dy,cx+dx,cy+dy)
  canvas.save()
  canvas.clipRect(left,ceiling,right,floor)
  if(wall.hasAlpha())canvas.drawColor(0xff543820.toInt())
  canvas.drawBitmap(wall,panel,destination,paint)
  canvas.translate(left,ceiling)
  canvas.scale(right-left,floor-ceiling)
  canvas.drawRect(0f,0f,1f,1f,shade)
  canvas.drawRect(0f,0f,1f,1f,sideShade)
  canvas.restore()
 }
}
