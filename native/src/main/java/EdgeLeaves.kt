package app.q04ti.shelf.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.LruCache
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.math.*

// Precision near the starting point, full remaining range at the end of the rail.
internal fun edgePage(current:Int,last:Int,start:Float,y:Float,side:Int):Float{
 val distance=(start-y)*side
 val count=if(distance>0)last-current else current
 val available=if(y<start)start else 1-start
 val fraction=(abs(distance)/max(.025f,available)).coerceIn(0f,1f)
 val near=min(14,count)*fraction
 return (current+sign(distance)*(near+(count-min(14,count))*fraction.pow(3.4f))).coerceIn(0f,last.toFloat())
}

internal class EdgeBrowse(val page:Int,val side:Int,val start:Float,val flow:Int=1){
 var cursor by mutableFloatStateOf(page.toFloat())
 var released by mutableStateOf(false)
 var cancelled by mutableStateOf(false)
 var moved=false
 var previous=page
 var lastSound=0L
 fun move(y:Float,last:Int,handling:Handling,time:Long){
 if(abs(start-y)>.009f)moved=true
 cursor=edgePage(page,last,start,y,side*flow)
 val next=cursor.roundToInt()
 if(next!=previous&&time-lastSound>=82){
 val skip=abs(next-previous)
 handling.play(R.raw.riffle,.13f+min(10,skip)*.01f,.94f+min(12,skip)*.022f)
 if(skip<4||next==last||next==0)handling.tick()
 previous=next;lastSound=time
 }
 }
}

// Keep fast scrubbing separate from the full-resolution page cache.
private fun Pages.miniature(n:Int):Bitmap=synchronized(this){
 val scale=if(BuildConfig.LITE)min(224f/w,378f/h).coerceAtMost(1f) else min(320f/w,540f/h).coerceAtMost(1f)
 val bitmap=Bitmap.createBitmap(max(1,(w*scale).roundToInt()),max(1,(h*scale).roundToInt()),Bitmap.Config.ARGB_8888)
 val canvas=Canvas(bitmap)
 canvas.scale(scale,scale)
 canvas.drawColor(paper)
 canvas.drawRect(0f,0f,w.toFloat(),h.toFloat(),grain(n))
 val map=ink(n)
 val y=block.getLineTop(lines[n])
 val end=block.getLineTop(lines.getOrElse(n+1){block.lineCount})
 canvas.save()
 canvas.translate(pad.toFloat(),map.top.toFloat())
 canvas.clipRect(0,y,w,end)
 block.draw(canvas)
 canvas.restore()
 map.draw(canvas,marks?.objects().orEmpty(),night)
 bitmap
}

@Composable internal fun EdgeLeaves(layout:Pages,fan:EdgeBrowse,duration:Int,select:(Int)->Unit,finish:()->Unit){
 val cache=remember(fan){LruCache<Int,Bitmap>(if(BuildConfig.LITE)7 else 11)}
 val mesh=remember{SheetMesh()}
 val paint=remember{Paint(3)}
 val text=remember(layout){Paint(3).apply{color=-1;textSize=16*layout.density;textAlign=Paint.Align.CENTER;typeface=layout.font}}
 val open=remember(fan){Animatable(0f)}
 var revision by remember(fan){mutableIntStateOf(0)}
 var closest by remember(fan){mutableStateOf(layout.cache.get(fan.page))}
 LaunchedEffect(fan){
 snapshotFlow{fan.cursor.roundToInt()}.conflate().collect{index->
 for(delta in intArrayOf(0,-1,1,-2,2,-3,3)){
 val n=index+delta
 if(n !in layout.lines.indices)continue
 if(index!=fan.cursor.roundToInt()||fan.released)break
 val image=cache.get(n)?:withContext(Dispatchers.Default){layout.miniature(n).also{cache.put(n,it)}}
 if(delta==0)closest=image
 revision++
 }
 }
 }
 LaunchedEffect(fan.released){
 if(!fan.released)open.animateTo(1f,tween(min(230,duration)))
 else{
 val n=if(fan.cancelled)fan.page else fan.cursor.roundToInt()
 val page=withContext(Dispatchers.Default){layout.at(n).also{it.prepareToDraw()}}
 closest=page
 if(n!=fan.page)select(n)
 open.animateTo(0f,tween(min(300,duration)))
 finish()
 }
 }
 Canvas(Modifier.fillMaxSize()){
 revision
 val c=drawContext.canvas.nativeCanvas
 val a=open.value
 if(a<=0f)return@Canvas
 val w=size.width;val h=size.height
 val cursor=fan.cursor
 val index=cursor.roundToInt()
 c.drawColor(android.graphics.Color.argb((a*210).toInt(),12,12,12))
 val scale=1f-.36f*a
 c.save()
 c.translate(w*(1-scale)*.5f,h*(1-scale)*.46f)
 c.scale(scale,scale)
 for(layer in 3 downTo 0){
 for(sign in -1..1 step 2){
 if(layer==0&&sign>0)continue
 val n=index+layer*sign
 if(n !in layout.lines.indices)continue
 val delta=(n-cursor)*a
 val bitmap=if(layer==0)closest else cache.get(n)
 c.save()
 c.translate(delta*w*.071f,abs(delta)*h*.016f)
 c.rotate(4f*delta,w*.5f,h*.95f)
 paint.color=android.graphics.Color.BLACK
 paint.alpha=(a*95).toInt()
 c.drawRect(-w*.01f,h*.008f,w*1.014f,h*1.012f,paint)
 paint.color=layout.paper
 paint.alpha=255
 if(bitmap==null)c.drawRect(0f,0f,w,h,paint) else{
 val roll=(.055f*abs(delta)+.11f*abs(cursor-index)*a).coerceAtMost(.24f)
 mesh.update(w,h,roll,layout.paper,fan.side.toFloat())
 c.drawBitmapMesh(bitmap,mesh.columns,mesh.rows,mesh.vertices,0,mesh.light,0,paint)
 }
 if(layer>0){
 paint.color=android.graphics.Color.BLACK
 paint.alpha=(a*layer*24).toInt()
 c.drawRect(0f,0f,w,h,paint)
 }
 c.restore()
 }
 }
 c.restore()
 text.alpha=(255*a).toInt()
 c.drawText(if(layout.partial)"Page "+(index+1) else (index+1).toString()+" / "+layout.lines.size,w*.5f,h*.9f,text)
 }
}
