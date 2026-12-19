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

 val turning=turn>0f&&i+dir in lines.indices
 val target=(i+2*dir).coerceIn(0,lines.lastIndex)
 if(turning){
 // Both stationary pages stay exposed beneath the same two-sided sheet.
 val left=if(dir>0)i-1 else target-1
 val right=if(dir>0)target else i
 c.drawBitmap(at(right),0f,0f,pen)
 if(left>=0)c.drawBitmap(at(left),-w.toFloat(),0f,pen)
 else {pen.color=paper;c.drawRect(-w.toFloat(),0f,0f,h.toFloat(),pen)}
 }else{
 if(i>0)c.drawBitmap(at(i-1),-w.toFloat(),0f,pen) else {pen.color=paper;c.drawRect(-w.toFloat(),0f,0f,h.toFloat(),pen)}
 c.drawBitmap(at(i),0f,0f,pen)
 }
 // The binding belongs to the stationary spread, beneath the moving leaf.
 pen.shader=android.graphics.LinearGradient(-w*.17f,0f,w*.17f,0f,intArrayOf(0,0x24000000,0x99000000.toInt(),0x30000000,0),floatArrayOf(0f,.38f,.5f,.62f,1f),android.graphics.Shader.TileMode.CLAMP)
 pen.alpha=(255*t).toInt()
 c.drawRect(-w*.17f,0f,w*.17f,h.toFloat(),pen)
 if(turning){
 pen.shader=null
 pen.alpha=255
 val front=at(if(dir>0)i else i-1)
 val back=at(if(dir>0)target-1 else target)
 spreadMesh.update(w.toFloat(),h.toFloat(),dir,turn,angle,anchor/h)
 spreadMesh.draw(c,front,back,pen)
 }
 c.restore()
}
