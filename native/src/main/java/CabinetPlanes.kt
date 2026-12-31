package app.q04ti.shelf.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import kotlin.math.min
import kotlin.math.roundToInt

// Front trim is fixed. The two jambs, ceiling and sill share their inner
// vertices with the recessed back, including at extreme viewing angles.
internal class CabinetPlanes(private val texture:Bitmap,private val w:Float,private val h:Float,preset:Int,saturation:Int){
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
 private val spread=min(w*.117f,h*.195f).coerceAtLeast(w*.069f)
 private val jamb=spread-w*3f/columns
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
    y<top->.98f
    y==top && x in 3..columns-3->.83f
    y>bottom->.93f
    x<3->.77f
    x>columns-3->.84f
    else->1f-.18f*(1f-min(min(x-3,columns-3-x)/3f,min(y-top,bottom-y)/2f).coerceIn(0f,1f))
   }
   colors[i]=0xff000000.toInt() or ((shade*255).roundToInt()*0x010101)
  }
 }
 fun render(canvas:Canvas,tilt:Float,level:Float){
  val shift=tilt.coerceIn(-1f,1f)*min(spread*.4f,h*.053f)
  val sight=level.coerceIn(-1f,1f)
  if(shift!=lastX||sight!=lastY){
   lastX=shift;lastY=sight
   // Keep the underside nearly edge-on. The trim ends at row 1 of 32.
   val rearTop=h*(.061f-.004f*sight)
   val rearBase=h*(.818f-.051f*sight)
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
  canvas.drawBitmapMesh(texture,columns,rows,vertices,0,colors,0,paint)
 }
}
