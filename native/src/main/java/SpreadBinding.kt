package app.q04ti.shelf.compose

import android.graphics.*
import org.json.JSONObject
import kotlin.math.*

/** Reuse the vertices, edge paths and material paints for this pagination. */
internal class SpreadBinding(width:Int,height:Int) {
 private val w=width.toFloat()
 private val h=height.toFloat()
 private val n=SpreadMesh.X
 val profile=StackProfile()
 private val points=FloatArray(4*(n+1))
 private val colors=IntArray(2*(n+1))
 private val stack=FloatArray(4*(n+2))
 private val tones=IntArray(2*(n+2))
 // Reuse one edge texture instead of stroking each page every frame.
 private var bound:JSONObject?=null
 private lateinit var binding:BindingBody
 private lateinit var edges:Bitmap
 private fun edgeStock(body:BindingBody):Bitmap {
  val pixels=IntArray(256*24)
  val rng=java.util.Random(body.seed.toLong())
  for(y in 0 until 24){
   val line=Color.red(body.leaves[y*body.width/24])-230
   for(x in 0 until 256){
    val v=(234+line+rng.nextInt(12)-6).coerceIn(0,255)
    pixels[y*256+x]=Color.rgb(v,v,v)
   }
  }
  return Bitmap.createBitmap(pixels,256,24,Bitmap.Config.ARGB_8888)
 }
 val pen=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 private val outline=Path()
 private val brush=Paint(Paint.ANTI_ALIAS_FLAG)
 private val falloff=Paint().apply{
  shader=RadialGradient(0f,0f,1f,0xe0000000.toInt(),0,Shader.TileMode.CLAMP)
 }
 private val rim=Paint().apply{
  shader=LinearGradient(0f,0f,0f,w*.012f,intArrayOf(0x42ffffff,0x00ffffff,0x64000000.toInt()),null,Shader.TileMode.CLAMP)
 }
 private val plain by lazy{Bitmap.createBitmap(256,512,Bitmap.Config.ARGB_8888)}
 private var lastPaper=0
 private var lastGrain:Paint?=null
 private var lastCover=""
 private var cover=0
 private var stock=""
 private var weave:Paint?=null

 fun leaf(c:Canvas,bitmap:Bitmap?,side:Int,t:Float,tilt:Float,paper:Int,grain:Paint?=null){
  if(bitmap==null&&(lastPaper!=paper||lastGrain!==grain)){
   plain.eraseColor(paper)
   if(grain!=null)Canvas(plain).apply{
    scale(plain.width/w,plain.height/h)
    drawRect(0f,0f,w,h,grain)
   }
   lastPaper=paper;lastGrain=grain
  }
  for(k in 0..n){
   val u=k.toFloat()/n
   val j=if(side>0)k else n-k
   val y=-w*t*profile.height(u,side)
   val bottom=j+n+1
   points[2*j]=side*w*u
   points[2*j+1]=y
   points[2*bottom]=points[2*j]
   points[2*bottom+1]=h+y
   val light=(255*pageLight(u,side,tilt,t)).roundToInt().coerceIn(0,255)
   colors[j]=light*0x010101 or Color.BLACK
   colors[bottom]=colors[j]
  }
  c.drawBitmapMesh(bitmap?:plain,n,1,points,0,colors,0,pen)
 }

 private fun block(c:Canvas,depth:Float,t:Float,light:Float,base:Int,side:Int){
  val stride=n+2
  val rise=w*t*profile.height(1f,side)
  val z=.59f*depth
  for(k in 0..n+1){
   val u=min(k,n).toFloat()/n
   val y=if(k>n)-rise else h-w*t*profile.height(u,side)
   val last=k+stride
   stack[2*k]=u*w-.5f
   stack[2*k+1]=y-.7f
   stack[2*last]=u*(w+z)
   stack[2*last+1]=if(k>n)y+z*.2f else h+w*t*(.006f*(1-u)*(1-u)-.045f*arch(u))
   val tone=(.73f+light*.06f+.23f*u-.23f*(1-u).pow(6)).coerceIn(.55f,1f)
   tones[k]=base
   tones[last]=Color.rgb((Color.red(base)*tone).toInt(),(Color.green(base)*tone*.93f).toInt(),(Color.blue(base)*tone*.83f).toInt())
  }
  c.drawBitmapMesh(edges,n+1,1,stack,0,tones,0,pen)
 }

 fun frame(c:Canvas,b:JSONObject,paper:Int,t:Float,progress:Float,night:Boolean,lamp:Lamp){
  if(bound!==b){
   val next=b.bindingBody()
   if(bound==null||next.id!=binding.id||next.width!=binding.width||next.patina!=binding.patina||next.stock!=binding.stock){
    edges=edgeStock(next)
    stock=""
   }
   bound=b
   binding=next
  }
  val body=binding
  val material=body.material
  val key=b.str("color")
  if(lastCover!=key||cover==0){
   cover=runCatching{Color.parseColor(key)}.getOrDefault(0xff593e31.toInt())
   lastCover=key
  }
  if(material!=stock){
   stock=material
   val kind=when(stock){"Leather"->"Hide";"Linen"->"Linen";"Paper"->"Fine";else->"Canvas"}
   weave=PaperStock.brush(b.id().hashCode(),2f,false,kind,body.stock)
  }
  val soft=b.str("binding")=="Paperback"
  val board=w*(body.board/480f).coerceIn(.004f,.012f)
  profile.set(progress,b.shelfWidth(),soft)
  val thickness=w*profile.stock
  // Counter the gutter shift so the cover stays put.
  c.translate(.59f*thickness*t*(progress-.5f),0f)
  val light=lamp.tilt
  val base=if(night)0xff574f47.toInt() else paper
  val edge=h+w*(if(soft).016f else .022f)*t
  c.save()
  c.translate(-light*w*.09f,edge+w*(.008f+lamp.elevation*.025f))
  c.scale(w*1.28f,w*.19f)
  c.drawCircle(0f,0f,1f,falloff)
  c.restore()
  brush.style=Paint.Style.FILL
  brush.color=cover
  val left=-w-(w*.007f+thickness*progress)*.59f*t-board
  val right=w+(w*.007f+thickness*(1-progress))*.59f*t+board
  val top=-w*t*.012f
  val r=w*.008f
  outline.rewind()
  outline.moveTo(left+r,top)
  outline.lineTo(-w*.26f,top)
  outline.cubicTo(-w*.13f,top,-w*.05f,-r*t,0f,-r*t)
  outline.cubicTo(w*.05f,-r*t,w*.13f,top,w*.26f,top)
  outline.lineTo(right-r,top)
  outline.quadTo(right,top,right,top+r)
  outline.lineTo(right,edge-r)
  outline.quadTo(right,edge,right-r,edge)
  outline.lineTo(left+r,edge)
  outline.quadTo(left,edge,left,edge-r)
  outline.lineTo(left,top+r)
  outline.quadTo(left,top,left+r,top)
  outline.close()
  c.drawPath(outline,brush)
  weave?.let{c.drawPath(outline,it)}
  c.save()
  c.translate(0f,edge-.012f*w)
  c.drawRect(left+w*.006f,0f,right-w*.006f,w*.012f,rim)
  c.restore()
  // Cap the visible layers even for very long books.
  for(side in -1..1 step 2){
   val share=if(side<0)progress else 1-progress
   val depth=t*(w*.007f+thickness*share)
   c.save()
   c.scale(side.toFloat(),1f)
   block(c,depth,t,side*light,base,side)
   c.restore()
  }
  if(soft){
   brush.color=0x62000000
   c.drawOval(-w*.054f,h-w*.009f,w*.054f,h+w*.016f*t,brush)
   c.drawOval(-w*.046f,-r*t,w*.046f,r,brush)
  }else{
   for(end in 0..1){
    c.save()
    c.translate(0f,if(end==0)0f else h)
    if(end==0)c.scale(1f,-1f)
    brush.color=0xff251910.toInt()
    c.drawOval(-w*.098f,-w*.035f,w*.098f,w*.031f,brush)
    brush.strokeWidth=w*.005f
    for(i in -12..12){
     val x=i*w*.007f
     val y=w*(.026f-.013f*i*i/144)
     brush.color=if(i%3==0)0xffbc9363.toInt() else 0xff70492d.toInt()
     c.drawLine(x,0f,x*1.06f,y*(if(end==0).65f else 1f),brush)
    }
    c.restore()
   }
  }
 }
}
