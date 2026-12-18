package app.q04ti.shelf.compose
import androidx.activity.compose.*
import androidx.compose.ui.semantics.*
import androidx.activity.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import org.json.*
import kotlinx.coroutines.*
import kotlin.math.*

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*

internal fun JSONObject.readAtmosphere(dark:Boolean,hour:Int=java.time.LocalTime.now().hour,lux:Float=-1f):JSONObject{
 val base=when{hour>=20||hour<6->1.0;dark->.65;else->.0}
 val night=if(lux<0f)base else .65*base+.35*(1.0-ln(1.0+lux)/ln(501.0)).coerceIn(0.0,1.0)
 val n=optInt("lightCount").coerceIn(0,9)
 return with("moon" to ((optDouble("moon",0.0)*n+night)/(n+1)),"lightCount" to (n+1),"lightSample" to System.currentTimeMillis())
}

internal fun Pages.spread(c:android.graphics.Canvas,i:Int,t:Float,dir:Int,turn:Float,angle:Float,anchor:Float){
 val s=1f-.56f*t
 val x=w*.5f*t
 val y=(1-s)*h*.5f
 val fraction=((i+dir*2*turn)/max(1,lines.lastIndex)).coerceIn(0f,1f)
 val pen=android.graphics.Paint(3)
 c.drawColor(android.graphics.Color.argb((255*t).toInt(),21,21,21))
 c.save();c.translate(x,y);c.scale(s,s)
 for(side in listOf(-1,1)){
 c.save();c.scale(side.toFloat(),1f)
 val depth=w*.075f*t*(if(side<0)fraction else 1-fraction)
 pen.color=0xff52372b.toInt()
 c.drawRoundRect(0f,-9f,w+depth+14f,h+depth+14f,10f,10f,pen)
 for(k in 16 downTo 1){
 val z=k*depth/16
 pen.color=if(k%2==0)0xffb7aa95.toInt() else 0xffdfd6c4.toInt()
 c.drawRect(0f,z,w+z,h+z,pen)
 }
 c.restore()
 }

 if(turn>0f&&i+dir in lines.indices){
 // Project the leaf around the gutter, exposing the stack underneath.
 val a=if(dir>0)turn else 1f-turn
 val base=if(dir>0)i else max(0,i-2)
 val end=if(dir<0)i else min(lines.lastIndex,base+2)
 c.drawBitmap(at(end),0f,0f,pen)
 if(base>0)c.drawBitmap(at(base-1),-w.toFloat(),0f,pen)
 else {pen.color=paper;c.drawRect(-w.toFloat(),0f,0f,h.toFloat(),pen)}
 val angleRad=a*PI
 val reach=cos(angleRad).toFloat()
 val lift=sin(angleRad).toFloat()

 val span=w*lift*.28f
 pen.shader=android.graphics.LinearGradient(0f,0f,max(1f,span)*(if(reach>0)1 else -1),0f,0x66000000,0,android.graphics.Shader.TileMode.CLAMP)
 c.drawRect(-span*(if(reach<0)1 else 0),0f,span*(if(reach>=0)1 else 0),h.toFloat(),pen)
 pen.shader=null
 val leaf=at(if(reach<0)end-1 else base)
 val verts=spreadVertices
 for(j in 0..8)for(k in 0..24){
 val u=if(reach<0)1f-k/24f else k/24f;val v=j/8f
 val f=(j*25+k)*2
 val bend=sin(u*PI).toFloat()*lift
 val curl=angle*lift*u*u*(v-(anchor/h).coerceIn(0f,1f))
 verts[f]=w*(u*reach+.17f*bend+curl*.12f)
 verts[f+1]=h*(v+(v-.5f)*(.13f*u*lift+.05f*bend)+curl*.035f)
 }
 c.drawBitmapMesh(leaf,24,8,verts,0,null,0,pen)
 }else{
 if(i>0)c.drawBitmap(at(i-1),-w.toFloat(),0f,pen) else {pen.color=paper;c.drawRect(-w.toFloat(),0f,0f,h.toFloat(),pen)}
 c.drawBitmap(at(i),0f,0f,pen)
 }
 pen.shader=android.graphics.LinearGradient(-w*.17f,0f,w*.17f,0f,intArrayOf(0,0x24000000,0x99000000.toInt(),0x30000000,0),floatArrayOf(0f,.38f,.5f,.62f,1f),android.graphics.Shader.TileMode.CLAMP)
 pen.alpha=(255*t).toInt()
 c.drawRect(-w*.17f,0f,w*.17f,h.toFloat(),pen)
 c.restore()
}
