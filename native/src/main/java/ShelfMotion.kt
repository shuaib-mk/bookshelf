package app.q04ti.shelf.compose

import kotlin.math.*
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

internal class CompletionSeal {
 private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
 private val mark=Path().apply{
  addCircle(0f,0f,47f,Path.Direction.CW)
  addCircle(0f,0f,41f,Path.Direction.CW)
  for(i in 0..47){
   val a=i*PI.toFloat()/24
   moveTo(48*cos(a),48*sin(a));lineTo(51*cos(a),51*sin(a))
  }
 }
 operator fun invoke(c:Canvas,w:Float,h:Float,t:Float){
  val s=w*.00183f*(1f+.18f*(1-t)-.04f*sin(t*PI.toFloat()))
  c.save();c.translate(w*.5f,h*.77f);c.scale(s,s*h/(1.5f*w));c.rotate(-7f)
  for(i in 0..1){
   ink.color=if(i==0)0xfffff3ca.toInt() else 0xff92652c.toInt()
   ink.alpha=(210*t).toInt()
   ink.style=Paint.Style.STROKE;ink.strokeWidth=1.6f
   c.drawPath(mark,ink)
   ink.strokeWidth=4f
   c.drawLine(-14f,-10f,-4f,0f,ink);c.drawLine(-4f,0f,15f,-19f,ink)
   ink.style=Paint.Style.FILL;ink.textAlign=Paint.Align.CENTER;ink.textSize=11f
   c.drawText("FINISHED",0f,19f,ink)
   c.translate(-.8f,-1.4f)
  }
  c.restore()
 }
}

// Slide the full-thickness board down the existing frame. Reveal the back
// at native scale and keep both front and top faces attached to one edge.
internal fun deckDepth(t:Float):Float {
 val u=(t.toDouble()/.63).coerceIn(0.0,1.0)
 return (u*u*u*(10+u*(-15+6*u))).toFloat()
}

internal fun Modifier.unfoldShelf(clock:()->Float)=drawWithCache{
 val w=size.width
 val h=size.height
 val top=h*.855f
 val depth=h-top
 val shadow=Brush.verticalGradient(listOf(Color.Transparent,Color(0x83000000)),0f,h*.24f)
 val shade=Brush.verticalGradient(listOf(Color(0x99000000),Color.Transparent),0f,h*.18f)
 onDrawWithContent{
  val t=clock()
  val travel=deckDepth(t)
  if(t>=.63f){drawContent();return@onDrawWithContent}
  val bottom=h*travel
  val seam=bottom-depth
  if(seam>0f){
   clipRect(0f,0f,w,seam+.75f){
    this@onDrawWithContent.drawContent()
    translate(0f,seam-h*.24f){
     drawRect(shadow,size=Size(w,h*.24f),alpha=1f-travel)
    }
   }
  }
  if(bottom>0f)clipRect(0f,max(0f,seam),w,bottom){
   translate(0f,bottom-h){this@onDrawWithContent.drawContent()}
   drawRect(shade,alpha=1f-travel)
  }
 }
}

internal fun shouldUnfold(before:Int,after:Int,previousCount:Int,count:Int,enabled:Boolean)=
 enabled&&after>before&&previousCount>0&&count>previousCount
