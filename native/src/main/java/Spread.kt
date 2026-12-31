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

internal fun Pages.spread(c:android.graphics.Canvas,i:Int,t:Float,dir:Int,turn:Float,angle:Float,anchor:Float,book:JSONObject,lamp:Lamp,inertia:Float=0f,viewport:Int=w){
 val scale=1f-(1f-spreadFit(viewport,w))*t
 val step=dir*flow
 val target=(i+2*step).coerceIn(0,lines.lastIndex)
 val turning=turn>0f&&target!=i
 val last=if(partial)max(lines.lastIndex,book.optInt("total")-1) else lines.lastIndex
 val fraction=stackShare(i,target,last,turn,flow)
 val light=(lamp.tilt+.5f*(lamp.brightness-.5f)).coerceIn(-1f,1f)
 val previous=if(turning&&step<0)target-1 else i-1
 val current=if(turning&&step>0)target else i
 c.drawColor(android.graphics.Color.argb((255*t).toInt(),21,21,21))
 c.save()
 c.translate(viewport*.5f*t+(if(flow<0)w*(1-t) else 0f),(1-scale)*h*.5f)
 c.scale(scale,scale)
 binding.frame(c,book,paper,t,fraction,night,lamp)
 binding.leaf(c,if(previous>=0)at(previous) else null,-flow,t,light,paper,if(previous<0)grain(0) else null)
 binding.leaf(c,at(current),flow,t,light,paper)
 if(turning){
 val front=at(if(step>0)i else i-1)
 val back=at(if(step>0)target-1 else target)
 spreadMesh.update(w.toFloat(),h.toFloat(),dir,turn,angle,anchor/h,t,light,inertia,binding.profile)
 spreadMesh.draw(c,front,back,binding.pen)
 }
 c.restore()
}
