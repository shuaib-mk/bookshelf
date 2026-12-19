package app.q04ti.shelf.compose

import android.graphics.*
import kotlin.math.*

internal fun spreadGrip(screenY:Float,height:Float)=
 ((screenY-height*.28f)/.44f).coerceIn(0f,height)

// Match the flat gutter gradient in paper coordinates. The free edge
// stays bright even when it crosses the screen centre.
internal fun bindingLight(u:Float,side:Int):Float {
 if(u>=.17f)return 1f
 val shoulder=if(side>0)48f else 36f
 val opacity=if(u<.0408f)153f+(shoulder-153f)*(u/.0408f)
 else shoulder*(.17f-u)/.1292f
 return 1f-opacity/255f
}

// Integrate each horizontal strip over a half cylinder. The straight parts
// preserve the printed scale. Both faces share the tangent at the crest.
internal class SpreadMesh {
 companion object { const val X=32;const val Y=24 }
 val front=FloatArray(2*(X+1)*(Y+1))
 val back=FloatArray(front.size)
 private val shade=IntArray(front.size/2)
 private val verso=IntArray(shade.size)
 private val shadow=FloatArray(4*(Y+1))
 private val shadowColors=IntArray(2*(Y+1))
 private val black by lazy{Bitmap.createBitmap(2,2,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.BLACK)}}

 fun update(w:Float,h:Float,dir:Int,progress:Float,pull:Float,grip:Float){
 val lift=4*progress*(1-progress)
 for(j in 0..Y){
 val v=j.toFloat()/Y
 val d=v-grip
 // The gripped edge leads. A vertical pull tilts the moving crease.
 val lead=.105f/(1+13*d*d)-.18f*d*d+.48f*pull*d
 val travel=(progress+lift*lead).coerceIn(0f,1f)
 val center=1-travel
 val half=min(min(center,travel),.34f*lift)
 val radius=half*(2f/PI.toFloat())
 val start=center-half
 val crest=start+radius
 val tip=2*center-1
 val rise=2*radius
 val dy=h*rise*(.68f*pull+.10f*(v-.5f))
 val edge=j*4
 shadow[edge]=dir*w*tip
 shadow[edge+1]=h*v+dy
 shadow[edge+2]=dir*w*min(1f,tip+rise*.62f)
 shadow[edge+3]=h*v+dy*.82f
 shadowColors[2*j]=((rise*205).toInt() shl 24)
 shadowColors[2*j+1]=0
 for(k in 0..X){
 val u=k.toFloat()/X
 val rad=if(radius>0f)((u-start)/radius).coerceIn(0f,PI.toFloat()) else 0f
 val x=when{
 u<=start->u
 u>=center+half->2*center-u
 else->start+radius*sin(rad)
 }
 val z=if(radius==0f)0f else .5f*(1-cos(rad))
 val f=j*(X+1)+if(dir>0)k else X-k
 val b=j*(X+1)+if(dir>0)X-k else k
 front[f*2]=dir*w*(if(u<=center)x else crest)
 front[f*2+1]=h*v+dy*min(.5f,z)
 back[b*2]=dir*w*(if(u>=center)x else crest)
 back[b*2+1]=h*v+dy*max(.5f,z)
 val light=(255-64*sin(rad)*lift).toInt().coerceIn(0,255)
 shade[f]=(light*bindingLight(u,dir)).roundToInt()*0x010101 or -0x1000000
 val reverse=((light-20*lift)*bindingLight(u,-dir)).roundToInt()
 verso[b]=reverse*0x010101 or -0x1000000
 }
 }
 }
 fun draw(canvas:Canvas,face:Bitmap,reverse:Bitmap,pen:Paint){
 canvas.drawBitmapMesh(face,X,Y,front,0,shade,0,pen)
 canvas.drawBitmapMesh(black,1,Y,shadow,0,shadowColors,0,pen)
 canvas.drawBitmapMesh(reverse,X,Y,back,0,verso,0,pen)
 }
}
