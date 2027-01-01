package app.q04ti.shelf.compose

import android.graphics.Bitmap
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.layer.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.*

internal val roomLocal=staticCompositionLocalOf<RoomMaterials?>{null}
internal enum class Part { WOOD, DEPTH, BOOK, OBJECT, LIP, VINE }
internal class SurfacePart(val part:Part,val layer:GraphicsLayer,val angle:()->Float){
 var node:LayoutCoordinates?=null
}
internal data class Piece(val part:Part,val x:Float,val y:Float,val w:Float,val h:Float,
 val angle:Float,val u:Float,val v:Float,val du:Float,val dv:Float)
internal class Cabinet(val atlas:Bitmap,val pieces:List<Piece>,val left:Float,val top:Float,val width:Float)
internal class RoomMaterials{
 val parts=mutableSetOf<SurfacePart>()
 var root:LayoutCoordinates?=null
 // Pack isolated material surfaces, never the screen, into one GPU texture.
 suspend fun build(atlas:GraphicsLayer,density:Density):Cabinet?{
  val frame=root?.takeIf{it.isAttached}?:return null
  val width=frame.size.width.toFloat()
  val height=frame.size.height.toFloat()
  val nodes=parts.mapNotNull{p->
   val node=p.node?.takeIf{it.isAttached && p.layer.size.width>0}?:return@mapNotNull null
   val foot=Offset(node.size.width*.5f,node.size.height.toFloat())
   val pos=frame.localPositionOf(node,foot)-foot
   if(pos.x>=width||pos.x+node.size.width<=0f||pos.y>height||pos.y+node.size.height<0f)return@mapNotNull null
   p to pos
  }.sortedBy{it.first.part.ordinal}
  val wood=nodes.firstOrNull{it.first.part==Part.WOOD}?:return null
  val panel=wood.first.layer.size.width.toFloat()
  val edge=if(width<=800)1536 else 2048
  val area=nodes.filterIndexed{i,(p,_)->i==0||p.part!=Part.WOOD}.sumOf{
   it.first.layer.size.width.toDouble()*it.first.layer.size.height
  }
  val scale=minOf(1f,edge*.395f/panel,(edge*.77/sqrt(area)).toFloat())
  val pieces=mutableListOf<Piece>()
  val tiles=mutableListOf<Triple<SurfacePart,Int,Int>>()
  var x=2;var y=2;var line=0
  for((p,pos) in nodes){
   val size=p.layer.size
   val sw=size.width;val sh=size.height
   val w=ceil(sw*scale).toInt()
   val h=ceil(sh*scale).toInt()
   val repeated=p.part==Part.WOOD&&pieces.isNotEmpty()
   if(!repeated){
    if(x+w+2>edge){x=2;y+=line+4;line=0}
    if(y+h+2>edge||w+4>edge)continue
    tiles+=Triple(p,x,y)
   }
   val u=if(repeated)2 else x;val v=if(repeated)2 else y
   val padding=if(p.part==Part.VINE)p.node!!.size.width else 0
   pieces+=Piece(p.part,(pos.x-padding)/width,pos.y/height,sw/width,sh/height,p.angle(),
    (u+.5f)/edge,(v+.5f)/edge,(sw*scale-1)/edge,(sh*scale-1)/edge)
   if(!repeated){line=max(line,h);x+=w+4}
  }
  // Crop only unused rows. Preserve every packed pixel and the half-texel inset.
  val usedHeight=(y+line+2).coerceIn(1,edge)
  val ratio=edge.toFloat()/usedHeight
  val packed=pieces.map{it.copy(v=it.v*ratio,dv=it.dv*ratio)}
  atlas.record(density,LayoutDirection.Ltr,IntSize(edge,usedHeight)){
   for((p,tx,ty) in tiles)withTransform({
    translate(tx.toFloat(),ty.toFloat());scale(scale,scale,Offset.Zero)
    clipRect(0f,0f,p.layer.size.width.toFloat(),p.layer.size.height.toFloat())
   }){drawLayer(p.layer)}
  }
  val result=atlas.toImageBitmap().asAndroidBitmap()
  val texture=withContext(Dispatchers.Default){if(result.config==Bitmap.Config.ARGB_8888)result else result.copy(Bitmap.Config.ARGB_8888,false)}
  return Cabinet(texture,packed,wood.second.x/width,wood.second.y/height,panel/width)
 }
}
@Composable internal fun Modifier.roomPart(part:Part,angle:()->Float={0f}):Modifier{
 val room=roomLocal.current?:return this
 val layer=rememberGraphicsLayer()
 val current=rememberUpdatedState(angle)
 val p=remember(room,layer,part){SurfacePart(part,layer){current.value()}}
 DisposableEffect(p){room.parts.add(p);onDispose{room.parts.remove(p)}}
 return onGloballyPositioned{p.node=it}.drawWithContent{
  if(part==Part.VINE){
   val pad=size.width
   layer.record(size=IntSize((pad*3).roundToInt(),(size.height*3).roundToInt())){
    withTransform({translate(pad,0f)}){this@drawWithContent.drawContent()}
   }
   withTransform({translate(-pad,0f)}){drawLayer(layer)}
  }else{
   layer.record{this@drawWithContent.drawContent()}
   drawLayer(layer)
  }
 }
}
