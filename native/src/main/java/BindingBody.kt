package app.q04ti.shelf.compose

import android.graphics.*
import org.json.JSONObject
import kotlin.math.*

// Shared, immutable dimensions in a 480 x 720 binding. No cover bitmaps kept here.
internal class BindingBody(book:JSONObject){
 val id=book.id()
 val seed=id.hashCode()
 val material=book.material()
 val binding=book.str("binding")
 val soft=binding=="Paperback"
 val stock=book.textureLevel()
 val wear=(wearOf(book)*25).toInt()/25f
 val color=runCatching{Color.parseColor(book.str("color"))}.getOrDefault(Color.DKGRAY)
 val board=if(soft)1.6f else 6f
 val radius=if(soft)2f else 5f+wear*2f
 val width=if(id==anthologyId)(38+sqrt(max(0,book.optInt("total")).toFloat())*10).toInt().coerceIn(42,150)
  else (book.shelfWidth()*720/book.shelfHeight()).roundToInt().coerceIn(50,182)
 val depth=width*when(binding){"Paperback"->.79f;"Leather"->1.12f;else->1f}
 val patina=wear+when(book.str("edgeTone")){"Ivory"->.6f;"Honey"->1.4f;else->0f}
 val fraction=max(book.optDouble("progressText",0.0),book.optInt("page").toDouble()/max(1,book.optInt("total"))).coerceIn(0.0,1.0)
 val leaves by lazy {
  val rng=java.util.Random(seed.toLong())
  var next=0
  IntArray(width){i->
   val seam=i==next
   if(seam)next+=7+rng.nextInt(8)
   val tone=if(seam)188+rng.nextInt(19) else 219+rng.nextInt(28)
   if(abs(i-width*(1-fraction))<1.5&&fraction>0)Color.rgb(116,100,80)
   else Color.rgb(tone,tone-6-(11*patina).toInt(),tone-18-(30*patina).toInt())
  }
 }
}

private val bodies=java.util.WeakHashMap<JSONObject,BindingBody>()
internal fun JSONObject.bindingBody():BindingBody=synchronized(bodies){bodies.getOrPut(this){BindingBody(this)}}

// Tile the relief once into each cached face. Keep the lighting direction consistent
// between the raised warp threads, the grain valleys and the foil impression.
internal object BindingFinish {
 private val tiles=mutableMapOf<String,Bitmap>()
 private fun tile(stock:String)=synchronized(tiles){tiles.getOrPut(stock){
  val n=96
  val rng=java.util.Random(stock.hashCode().toLong())
  val leather=stock=="Leather"
  val pitch=if(stock=="Linen")6 else 4
  val noise=FloatArray(n*n){rng.nextFloat()-.5f}
  fun at(x:Int,y:Int)=noise[((y+n)%n)*n+(x+n)%n]
  fun height(x:Int,y:Int):Float{
   if(leather)return at(x,y)*.32f+(at(x-1,y)+at(x,y-1)+at(x+1,y)+at(x,y+1))*.17f
   val warp=((x+n)/pitch+(y+n)/pitch)%2==0
   val strand=if(warp)x else y
   return cos(2*PI*strand/pitch).toFloat()*.22f+at(x,y)*.23f
  }
  val pixels=IntArray(n*n){i->
   val x=i%n;val y=i/n
   val light=height(x-1,y-1)-height(x,y)
   ((abs(light)*108).toInt().coerceAtMost(65) shl 24) or (if(light>0)0xfff4dc else 0x140a04)
  }
  Bitmap.createBitmap(pixels,n,n,Bitmap.Config.ARGB_8888)
 }}
 fun sideGrain(body:BindingBody):Paint?{
  if(body.stock<=0 || body.material=="Paper")return null
  val texture=BitmapShader(tile(body.material),Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
  texture.setLocalMatrix(Matrix().apply{
   setScale(.22f,.42f)
   postTranslate((body.seed and 15).toFloat(),(body.seed ushr 8 and 31).toFloat())
  })
  return Paint().apply{shader=texture;alpha=(body.stock*2).coerceIn(0,225)}
 }
 fun apply(canvas:Canvas,body:BindingBody,spine:Boolean,custom:Boolean){
  val width=canvas.width.toFloat()
  val p=Paint(Paint.ANTI_ALIAS_FLAG)
  val rng=java.util.Random(body.seed.toLong())
  if(body.stock>0 && body.material!="Paper"){
   val shader=BitmapShader(tile(body.material),Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
   shader.setLocalMatrix(Matrix().apply{setTranslate(rng.nextInt(96).toFloat(),rng.nextInt(96).toFloat())})
   p.shader=shader
   p.alpha=(body.stock*(if(custom).75f else if(spine)2.2f else 1.5f)).toInt()
   canvas.drawRect(0f,0f,width,720f,p)
   p.shader=null
  }
  if(body.stock>0 && body.material!="Paper"){
   val grain=java.util.Random(body.seed.toLong() xor 0x753aL)
   val leather=body.material=="Leather"
   val strength=body.stock*.01f*(if(custom).38f else 1f)
   val radius=minOf(105f,width*.46f)
   val fleck=Paint(Paint.ANTI_ALIAS_FLAG)
   fleck.shader=RadialGradient(0f,0f,radius,0xffffe4bb.toInt(),0x00ffe4bb,Shader.TileMode.CLAMP)
   fleck.alpha=(strength*14).toInt()
   repeat(12){
    canvas.save()
    canvas.translate(if(grain.nextBoolean())0f else width,grain.nextFloat()*720f)
    canvas.scale(.22f+grain.nextFloat()*.62f,1.4f)
    canvas.drawCircle(0f,0f,radius,fleck)
    canvas.restore()
   }
   fleck.shader=null
   fleck.strokeWidth=if(leather)1.3f else .86f
   // Batch fibres into tonal groups during bitmap creation.
   val runs=Array(8){FloatArray(512)}
   val counts=IntArray(runs.size)
   fun flush(bucket:Int){
    if(counts[bucket]==0)return
    fleck.color=if(bucket<4)0xfff8e5c5.toInt() else 0xff1c1108.toInt()
    fleck.alpha=(strength*(17+10*(bucket%4))).toInt()
    canvas.drawLines(runs[bucket],0,counts[bucket],fleck)
    counts[bucket]=0
   }
   repeat(width.toInt()*2){
    val x=grain.nextFloat()*width
    val y=grain.nextFloat()*720f
    val length=if(leather)1.7f else 2f+grain.nextFloat()*7f
    val bucket=grain.nextInt(runs.size)
    val run=runs[bucket]
    val at=counts[bucket]
    run[at]=x
    run[at+1]=y
    run[at+2]=x+(if(leather)grain.nextFloat()*2-1 else 0f)
    run[at+3]=y+length
    counts[bucket]=at+4
    if(counts[bucket]==run.size)flush(bucket)
   }
   for(bucket in runs.indices)flush(bucket)
  }
  if(body.wear>0f || body.material=="Leather" && body.stock>0){
   val count=(body.wear*13).toInt()+if(body.material=="Leather")body.stock/20 else 0
   val path=Path()
   p.style=Paint.Style.STROKE
   repeat(count){
    val x=if(spine)width*(.08f+.84f*rng.nextFloat()) else 10f+30f*rng.nextFloat()
    val y=rng.nextFloat()*635f
    val l=14f+rng.nextFloat()*68f
    path.rewind();path.moveTo(x,y)
    path.cubicTo(x-2f,y+l*.26f,x+2f,y+l*.72f,x+rng.nextFloat()*3f-1.5f,y+l)
    val strength=(13+body.wear*59).toInt()
    p.strokeWidth=.6f+rng.nextFloat()
    p.color=Color.argb(strength,29,13,5);canvas.drawPath(path,p)
    path.offset(.95f,0f);p.color=Color.argb(strength/2,255,239,191);canvas.drawPath(path,p)
   }
  }
  p.shader=null;p.style=Paint.Style.STROKE;p.strokeWidth=1.5f
  p.color=0x44fff4da
  canvas.drawRoundRect(.8f,.8f,width-.8f,719.2f,body.radius,body.radius,p)
  if(spine && !body.soft){
   // A case binding wraps over both boards. Its rolled ends follow the
   // spine's crown and turn in at the shoulders, even on imported artwork.
   val turn=(width*.065f).coerceIn(3f,8f)
   val crown=(width*.056f).coerceIn(2f,7f)
   val seam=Path()
   val wrap=Paint(Paint.ANTI_ALIAS_FLAG)
   val curvature=LinearGradient(0f,0f,width,0f,
    intArrayOf(0x69070000,0x27140901,0x1affefc9,0,0x30140901,0x60080000),
    floatArrayOf(0f,.062f,.28f,.54f,.93f,1f),Shader.TileMode.CLAMP)
   wrap.shader=curvature
   canvas.drawRect(0f,0f,width,720f,wrap)
   wrap.shader=null
   for(end in 0..1){
    canvas.save()
    if(end==1)canvas.scale(1f,-1f,width*.5f,360f)
    seam.rewind()
    seam.moveTo(0f,crown+turn*.5f)
    seam.quadTo(0f,crown,turn,crown)
    seam.quadTo(width*.5f,-crown*.87f,width-turn,crown)
    seam.quadTo(width,crown,width,crown+turn*.5f)
    wrap.style=Paint.Style.STROKE
    wrap.strokeWidth=turn*1.7f
    wrap.color=0x58090100
    canvas.drawPath(seam,wrap)
    seam.offset(0f,turn*.8f)
    wrap.strokeWidth=1.3f
    wrap.color=if(end==0)0x86ffefcc.toInt() else 0x63ffe2b2
    canvas.drawPath(seam,wrap)
    seam.offset(0f,-turn*.8f)
    seam.lineTo(width,-2f);seam.lineTo(0f,-2f);seam.close()
    wrap.style=Paint.Style.FILL
    wrap.color=androidx.core.graphics.ColorUtils.blendARGB(body.color,Color.BLACK,.54f)
    canvas.drawPath(seam,wrap)
    wrap.color=0x5effdeb1
    canvas.drawRect(0f,0f,turn*.65f,crown,wrap)
    canvas.drawRect(width-turn*.65f,0f,width,crown,wrap)
    canvas.restore()
   }
  }
  if(!spine && !body.soft){
   val corner=Path().apply{
    fillType=Path.FillType.EVEN_ODD
    addRect(0f,0f,width,720f,Path.Direction.CW)
    addRoundRect(0f,0f,width,720f,body.radius,body.radius,Path.Direction.CW)
   }
   p.style=Paint.Style.FILL
   p.xfermode=PorterDuffXfermode(PorterDuff.Mode.CLEAR)
   canvas.drawPath(corner,p)
  }
 }
}

// Restrict the moving glint to raised, warm metallic print on generated spines.
internal object Foil {
 private val masks=java.util.WeakHashMap<Bitmap,Bitmap>()
 fun mask(face:Bitmap)=synchronized(masks){masks[face]}
 fun impress(face:Bitmap,wear:Float,restored:Boolean=false){
  val w=face.width;val h=face.height
  val pixels=IntArray(w*h)
  face.getPixels(pixels,0,w,0,0,w,h)
  val alpha=IntArray(pixels.size)
  var count=0
  for(i in pixels.indices){
   val c=pixels[i]
   val r=Color.red(c);val g=Color.green(c);val b=Color.blue(c)
   if(r>163 && g>111 && r>g && g>b+26 && r-b>54){
    alpha[i]=((r-b)*2).coerceAtMost(255) shl 24
    count++
   }
  }
  if(count<12||count>pixels.size/3)return
  if(!restored){
  for(i in w+1 until pixels.size-w-1){
   if(alpha[i]==0)continue
   val relief=((alpha[i+w+1] ushr 24)-(alpha[i-w-1] ushr 24))*.16f
   val c=pixels[i]
   val amount=relief.toInt()-(wear*31).toInt()
   pixels[i]=Color.rgb((Color.red(c)+amount).coerceIn(0,255),(Color.green(c)+amount).coerceIn(0,255),(Color.blue(c)+amount).coerceIn(0,255))
  }
  face.setPixels(pixels,0,w,0,0,w,h)
  }
  val mask=Bitmap.createBitmap(w,h,Bitmap.Config.ALPHA_8)
  mask.setPixels(alpha,0,w,0,0,w,h)
  mask.prepareToDraw()
  synchronized(masks){masks[face]=mask}
 }
}
