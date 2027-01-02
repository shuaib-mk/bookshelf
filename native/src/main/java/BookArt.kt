package app.q04ti.shelf.compose

import android.content.Context
import android.graphics.*
import android.text.*
import org.json.JSONObject
import kotlin.math.*

internal val spineMaterials=listOf("Auto","Cloth","Leather","Paper","Linen")
private val bindingFlows=java.util.WeakHashMap<JSONObject,Int>()
internal fun JSONObject.bindingFlow():Int=synchronized(bindingFlows){
 bindingFlows.getOrPut(this){readingFlow(str("paperText").ifBlank{str("title")},str("language"))}
}

internal fun JSONObject.material():String = when(val selected=str("spineMaterial")){
 "Paper","Leather","Cloth","Linen"->selected
 else->when(str("binding")){"Paperback"->"Paper";"Leather"->"Leather";else->"Cloth"}
}
internal fun JSONObject.textureLevel()=optInt("spineTexture",if(str("spine").isBlank())68 else 25).coerceIn(0,100)

internal fun faceSample(w:Int,h:Int,targetW:Int,targetH:Int):Int{
 require(targetW>0&&targetH>0)
 var sample=1
 while(w/sample/2>=targetW&&h/sample/2>=targetH)sample*=2
 return sample
}

private fun facePhoto(data:String,width:Int,height:Int):Bitmap?{
 if(!data.startsWith("data:"))return null
 return runCatching{
 val bytes=android.util.Base64.decode(data.substringAfter(','),android.util.Base64.DEFAULT)
 val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
 BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
 opts.inSampleSize=faceSample(opts.outWidth,opts.outHeight,width,height)
 opts.inJustDecodeBounds=false
 BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
 }.getOrNull()
}

class BookArt(val context: Context) {
 val leafTexture=lazy{context.assets.open("decor/vine_leaf.png").use{checkNotNull(BitmapFactory.decodeStream(it))}.also{it.prepareToDraw()}}
 val decor by lazy{Decor(this)}
 val font=context.resources.getFont(R.font.serif)
 val classics by lazy{BitmapFactory.decodeResource(context.resources,R.drawable.classics)}
 internal val constrained=BuildConfig.QA_LOW_RAM||BuildConfig.APPLICATION_ID.endsWith(".lite")||context.getSystemService(android.app.ActivityManager::class.java).let{it.isLowRamDevice||it.memoryClass<=192}
 private val cache=object:android.util.LruCache<String,Bitmap>(if(constrained)12000 else 24000){
   override fun sizeOf(k:String,v:Bitmap)=v.byteCount/1024
 }
 private val thumbs=android.util.LruCache<String,Bitmap>(if(constrained)40 else 96)
 // Average adjacent columns before projecting fine cover print into a narrow strip.
 internal fun grazingCover(source:Bitmap):Bitmap{
  val key="grazing:"+source.generationId
  cache.get(key)?.let{return it}
  var sample=source
  repeat(3){
   val next=Bitmap.createScaledBitmap(sample,max(1,sample.width/2),min(360,sample.height),true)
   if(sample!==source && sample!==next)sample.recycle()
   sample=next
  }
  sample.prepareToDraw()
  cache.put(key,sample)
  return sample
 }
 // Cache paper faces only. Lighting and transforms belong to each preview.
 internal fun paperEdges(key:String,make:()->Pair<Bitmap,Bitmap>):Pair<Bitmap,Bitmap>{
 val top=cache.get("top:"+key)
 val fore=cache.get("fore:"+key)
 if(top!=null && fore!=null)return top to fore
 val pair=make()
 cache.put("top:"+key,pair.first)
 cache.put("fore:"+key,pair.second)
 return pair
 }
 internal fun trimIdle(){
 // Compose may still hold these bitmaps after eviction.
 cache.trimToSize(cache.maxSize()/3)
 thumbs.trimToSize(thumbs.maxSize()/3)
 }
 internal fun thumbKey(b:JSONObject)=b.id()+":"+b.str("image").hashCode()+":"+b.str("title")+":"+b.str("color")+":"+b.str("bands")+":"+b.optInt("archiveId")
 internal fun peekThumb(key:String)=thumbs.get(key)
 fun thumbnail(b:JSONObject):Bitmap{
 val id=thumbKey(b)
 thumbs.get(id)?.let{return it}
 val small=facePhoto(b.str("image"),120,180)?:if(b.optInt("archiveId")>0 && b.str("image").isBlank())runCatching{
 val asset="books/"+b.optInt("archiveId")+".jpg"
 val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
 context.assets.open(asset).use{BitmapFactory.decodeStream(it,null,opts)}
 opts.inJustDecodeBounds=false;opts.inSampleSize=1
 while(opts.outHeight/(opts.inSampleSize*2)>=180)opts.inSampleSize*=2
 context.assets.open(asset).use{BitmapFactory.decodeStream(it,null,opts)}
 }.getOrNull() else null
 val result=Bitmap.createScaledBitmap(small?:face(b,"image"),120,180,true)
 result.prepareToDraw()
 thumbs.put(id,result)
 return result
 }
 private val initials by lazy{context.resources.getFont(R.font.binding_caps)}
 private val ornament by lazy{context.resources.getFont(R.font.fleurons)}
 private fun stamp(c:Canvas,b:JSONObject,w:Float,ink:Int){
    val seed=b.str("title").hashCode() and Int.MAX_VALUE
    val style=seed%4
    val pale=Color.red(ink)*.299+Color.green(ink)*.587+Color.blue(ink)*.114>150
    val gilt=if(pale)intArrayOf(0xff392718.toInt(),0xff573d20.toInt(),0xff211b12.toInt()) else
        if(style==2)intArrayOf(0xffaea999.toInt(),0xfffff9e6.toInt(),0xffdbd2be.toInt())
        else intArrayOf(0xffbf8d42.toInt(),0xffffe6a1.toInt(),0xffdcb06a.toInt())
    val sheen=b.optInt("polish").coerceIn(0,100)/100f
    if(sheen>0f)gilt[1]=androidx.core.graphics.ColorUtils.blendARGB(gilt[1],Color.WHITE,sheen*.94f)
    val foil=LinearGradient(0f,0f,w,0f,gilt,floatArrayOf(0f,.42f,1f),Shader.TileMode.CLAMP)
    val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;shader=foil}
    val plain=b.material()=="Paper"
    fun rule(y:Float,width:Float){
        p.strokeWidth=width
        c.drawLine(w*.11f,y,w*.89f,y,p)
    }
    fun emblem(y:Float,r:Float){
        p.typeface=ornament
        val mark=listOf("❦","✥","✾","❧","❖","✺","✤","⚜")[(seed/7)%8]
        p.textSize=r
        val rect=Rect()
        p.getTextBounds(mark,0,mark.length,rect)
        c.drawText(mark,w/2,y-rect.exactCenterY(),p)
    }
    if(!plain){
        for(y in floatArrayOf(18f,697f)){
            rule(y,2.6f);rule(y+5,1f)
        }
        if(style==1||style==3){
            p.style=Paint.Style.STROKE;p.strokeWidth=1.3f
            c.drawRoundRect(w*.1f,30f,w*.9f,690f,8f,8f,p)
            p.style=Paint.Style.FILL
        }
        emblem(66f,min(57f,w*.64f))
        rule(105f,1.7f);rule(513f,1.7f)
        if(style!=2){rule(109f,1f);rule(517f,1f)}
    }
    fun label(text:String,center:Float,limit:Float,maxSize:Float,face:Typeface){
        if(text.isBlank())return
        p.typeface=face;p.textSize=maxSize
        p.textSize*=min(1f,limit/max(1f,p.measureText(text)))
        c.save();c.rotate(-90f,w/2,center)
        p.shader=LinearGradient(0f,center-w/2,0f,center+w/2,gilt,null,Shader.TileMode.CLAMP)
        val base=center-(p.ascent()+p.descent())/2
        val gold=p.shader
        p.shader=null
        p.color=0x9bfff1bf.toInt()
        c.drawText(text,w/2,base+1.3f,p)
        p.color=Color.WHITE
        p.shader=gold
        p.setShadowLayer(1.4f,-.7f,-1.25f,0xbb000000.toInt())
        c.drawText(text,w/2,base,p)
        p.clearShadowLayer();p.shader=foil;c.restore()
    }
    val title=b.str("title")
    val author=b.str("author").substringBefore(",").trim().substringAfterLast(" ")
    label(title,if(plain)267f else 310f,if(plain)476f else 379f,min(58f,w*.59f),if(style==3)initials else font)
    label(author,574f,93f,min(32f,w*.41f),initials)
    emblem(656f,min(42f,w*.52f))
 }
 internal fun faceKey(b:JSONObject,side:String)=listOf("binding-v5",b.optInt("jacketStyle",-1),if(side=="spine")0 else b.bindingFlow(),b.optInt("polish"),b.optInt("corners"),b.str("bands"),b.str("image").hashCode(),b.optInt("estimatedPages"),b.optInt("height"),b.material()+b.textureLevel(),b.id(),b.optInt("archiveId"),b.str("title"),b.str("color"),b.str("author"),b.str("description"),b.str("isbn"),b.str("publisher"),b.str("year"),b.str("binding"),(wearOf(b)*25).toInt(),side,b.str(side).hashCode(),b.optInt("total")).joinToString("|")
 internal fun rememberFace(b:JSONObject,side:String,bitmap:Bitmap){
  if(side=="spine"&&b.str("spine").isBlank()&&b.material()!="Paper")
   Foil.impress(bitmap,b.bindingBody().wear,restored=true)
  cache.put(faceKey(b,side),bitmap)
 }
 fun cachedFace(b:JSONObject,side:String)=cache.get(faceKey(b,side))
 fun face(b:JSONObject,side:String):Bitmap{
 val key=faceKey(b,side)
 cache.get(key)?.let{return it}
 val spine=side=="spine"
 val body=b.bindingBody()
 val w=if(spine)body.width else 480
 val out=Bitmap.createBitmap(w,720,Bitmap.Config.ARGB_8888)
 val canvas=Canvas(out)
 val p=TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{typeface=font;color=Color.WHITE}
 val ink=runCatching{Color.parseColor(b.str("color"))}.getOrDefault(Color.DKGRAY)
 canvas.drawColor(ink)
 val custom=facePhoto(b.str(side),w,720)?:if(side=="image"&&b.optInt("archiveId")>0)runCatching{
 val file="books/"+b.optInt("archiveId")+".jpg"
 val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
 context.assets.open(file).use{BitmapFactory.decodeStream(it,null,options)}
 options.inJustDecodeBounds=false
 while(options.outHeight/(options.inSampleSize.coerceAtLeast(1)*2)>=720)options.inSampleSize=options.inSampleSize.coerceAtLeast(1)*2
 context.assets.open(file).use{BitmapFactory.decodeStream(it,null,options)}
 }.getOrNull() else null
 val number=b.id().removePrefix("sample").toIntOrNull()
 if(custom!=null)canvas.drawBitmap(custom,null,Rect(0,0,w,720),p)
 else if(side=="image"&&b.id().startsWith("sample")&&number!=null&&number in 0..7){
 val x=classics.width/4;val y=classics.height/2
 val i=number%4*x;val j=number/4*y
 canvas.drawBitmap(classics,Rect(i,j,i+x,j+y),Rect(0,0,w,720),p)
 }else if(spine){
 val jacket=if(b.optInt("archiveId")>0||b.str("image").isNotBlank()||b.id().startsWith("sample"))thumbnail(b) else null
 if(!paintJacket(canvas,b,w.toFloat(),ink,jacket,font))stamp(canvas,b,w.toFloat(),ink)
 }else{
 fun text(s:String,y:Float,sz:Float,n:Int,align:Layout.Alignment=Layout.Alignment.ALIGN_CENTER){
 p.textSize=sz
 val block=StaticLayout.Builder.obtain(s,0,s.length,p,w-80).setAlignment(align).setMaxLines(n).setEllipsize(TextUtils.TruncateAt.END).build()
 canvas.save();canvas.translate(40f,y);block.draw(canvas);canvas.restore()
 }
 if(side=="image"){
 text(b.str("author"),73f,26f,2);text(b.str("title"),227f,49f,5);text("✦",602f,34f,1)
 }else{
 if(b.str("description").isBlank()){
 p.alpha=110
 canvas.drawLine(162f,214f,318f,214f,p)
 canvas.drawLine(162f,494f,318f,494f,p)
 p.alpha=255
 text(b.str("title"),256f,40f,2)
 text(b.str("author"),384f,27f,2)
 text("✦",450f,21f,1)
 }else{
 text(b.str("title"),60f,32f,2)
 text(b.str("description"),180f,26f,11,Layout.Alignment.ALIGN_NORMAL)
 }
 text(listOf(b.str("publisher"),b.str("year"),b.str("isbn")).filter{it.isNotBlank()}.joinToString(" · "),600f,21f,2)
 }
 }
 if(side=="back"&&custom==null&&b.str("isbn").isNotBlank())runCatching{val code=b.str("isbn").filter{it.isDigit()};val bars=com.google.zxing.oned.EAN13Writer().encode(code,com.google.zxing.BarcodeFormat.EAN_13,262,54);p.color=Color.WHITE;canvas.drawRect(104f,646f,376f,710f,p);p.color=Color.BLACK;for(x in 0 until bars.width)if(bars[x,0])canvas.drawLine(109f+x,650f,109f+x,704f,p);p.color=Color.WHITE}
 if(spine){
 val binding=b.material()
 val kind=when(binding){"Paper"->"Fine";"Leather"->"Hide";"Linen"->"Linen";else->"Canvas"}
 val material=PaperStock.brush(b.id().hashCode(),3.6f,false,kind,b.textureLevel())
 canvas.drawRect(0f,0f,w.toFloat(),720f,material)
 val crown=Paint().apply{
 shader=LinearGradient(0f,0f,w.toFloat(),0f,
 intArrayOf(0x950e0803.toInt(),0x390b0702,0x07211108,0x16ffe7be,0x03ffeaca,0x200f0704,0x55100804,0x94090301.toInt()),
 floatArrayOf(0f,.046f,.13f,.25f,.51f,.77f,.95f,1f),Shader.TileMode.CLAMP)
 alpha=when(binding){"Paper"->150;"Leather"->255;else->220}
 }
 canvas.drawRect(0f,0f,w.toFloat(),720f,crown)
 crown.shader=LinearGradient(0f,0f,0f,720f,
 intArrayOf(0x44000000,0x17ffeed8,0,0,0x30000000,0x66000000),
 floatArrayOf(0f,.005f,.017f,.975f,.993f,1f),Shader.TileMode.CLAMP)
 canvas.drawRect(0f,0f,w.toFloat(),720f,crown)
 val lip=if(binding=="Paper")3f else 6f
 for(y in floatArrayOf(0f,720f-lip)){
 crown.shader=LinearGradient(0f,y,0f,y+lip,
 intArrayOf(0x670e0601,0x52fff0cf,0x09000000,0x570a0401),floatArrayOf(0f,.23f,.61f,1f),Shader.TileMode.CLAMP)
 canvas.drawRect(0f,y,w.toFloat(),y+lip,crown)
 }
 if(binding=="Leather"&&custom==null){
 for(y in floatArrayOf(39f,681f)){
 crown.shader=LinearGradient(0f,y-6,0f,y+6,
 intArrayOf(0,0x540e0602,0x57ffe4ad,0x22140801,0x660b0501,0),
 floatArrayOf(0f,.13f,.32f,.68f,.83f,1f),Shader.TileMode.CLAMP)
 canvas.drawRect(0f,y-6,w.toFloat(),y+6,crown)
 }
 }
 }else{
 val hard=b.str("binding")!="Paperback"
 canvas.save()
 if((side=="back") != (b.bindingFlow()<0)){canvas.translate(w.toFloat(),0f);canvas.scale(-1f,1f)}
 if(hard){
 val stock=when(b.material()){"Leather"->"Hide";"Linen"->"Linen";else->"Canvas"}
 canvas.drawRect(0f,0f,w.toFloat(),720f,PaperStock.brush(b.id().hashCode(),2.6f,false,stock,b.textureLevel()/3))
 }
 p.shader=LinearGradient(0f,0f,w.toFloat(),0f,
 intArrayOf(0x76000000,0x34ffffff,0x06ffffff,0x22000000,if(hard)0x75000000 else 0x36000000,0x2effffff,0,0,0x28ffffff,0x73000000),
 floatArrayOf(0f,.007f,.025f,.037f,.046f,.055f,.081f,.982f,.993f,1f),Shader.TileMode.CLAMP)
 canvas.drawRect(0f,0f,w.toFloat(),720f,p)
 p.shader=LinearGradient(0f,0f,0f,720f,intArrayOf(0x5affffff,0,0,0x38000000,0x6a000000),floatArrayOf(0f,.009f,.978f,.995f,1f),Shader.TileMode.CLAMP)
 canvas.drawRect(0f,0f,w.toFloat(),720f,p)
 p.shader=null
 canvas.restore()
 }
 val age=body.wear
 if(age>0f){
 val soft=b.str("binding")=="Paperback"
 val leather=b.str("binding")=="Leather"
 val strength=age*(if(soft)1.15f else if(leather).65f else .9f)
 canvas.drawColor(Color.argb((strength*40).toInt(),if(leather)119 else 209,if(leather)73 else 180,124))
 val grain=java.util.Random(b.id().hashCode().toLong()+side.hashCode())
 val sand=Color.rgb(232,211,169)
 repeat((strength*600).toInt()){
 val x=grain.nextFloat()*w;val y=if(grain.nextBoolean())0f else 720f
 val corner=abs(2*x/w-1).pow(4)*(1-b.optInt("corners")/100f)
 p.color=sand;p.alpha=((.22f+grain.nextFloat()*.65f)*164*strength).toInt()
 p.strokeWidth=grain.nextFloat()*1.7f+.5f
 canvas.drawLine(x,y,x+grain.nextFloat()*3,y+(if(y==0f)1 else -1)*grain.nextFloat()*(3+corner*22),p)
 }
 for(x in listOf(0f,w.toFloat()))for(y in listOf(0f,720f)){
 p.alpha=255
 p.shader=RadialGradient(x,y,10f+strength*42*(1-b.optInt("corners")/100f),Color.argb((strength*170*(1-b.optInt("corners")/100f)).toInt(),233,206,155),Color.TRANSPARENT,Shader.TileMode.CLAMP)
 canvas.drawCircle(x,y,10+strength*42,p)
 }
 p.shader=null
 if(spine||soft){
 val lines=if(soft)4 else 2
 for(i in 1..lines){
 val x=if(spine)w*i/(lines+1f) else i*5f
 p.shader=LinearGradient(x-2,0f,x+3,0f,intArrayOf(0,Color.argb((strength*100).toInt(),29,16,9),Color.argb((strength*80).toInt(),248,224,176),0),null,Shader.TileMode.CLAMP)
 canvas.drawRect(x-2,5f,x+3,715f,p)
 }
 p.shader=null
 }
 }
 BindingFinish.apply(canvas,body,spine,custom!=null)
 if(spine&&custom==null&&body.material!="Paper")Foil.impress(out,age)
 if(b.id()==anthologyId && custom==null){
 val bands=b.optJSONArray("bands")?.strings().orEmpty()
 bands.forEachIndexed{i,tone->
 p.color=runCatching{Color.parseColor(tone)}.getOrDefault(Color.GRAY)
 val step=96f/bands.size
 canvas.drawRect(0f,492+i*step,w.toFloat(),492+(i+1)*step,p)
 }
 }
 cache.put(key,out);return out
 }
}

class Volume(private val art:BookArt,b:JSONObject,preview:Boolean=false,
 val front:Bitmap=art.face(b,"image"),val back:Bitmap=art.face(b,"back")){
 internal val body=b.bindingBody()
 val rtl=b.bindingFlow()<0
 private val full=if(preview)art.face(b.with("spineTexture" to 100),"spine") else null
 internal var lighting=Lamp()
 private val gloss=Paint()
 private val material=b.material()
 private val polish=b.optInt("polish")*.006f
 private val moon=if(b.optBoolean("rememberLight",true))b.optDouble("moon",0.0).toFloat().coerceIn(0f,1f) else 0f
 private val reflectionColors=intArrayOf(Color.TRANSPARENT,Color.rgb(255-(95*moon).toInt(),255-(55*moon).toInt(),255),Color.TRANSPARENT)
 var separation=0f
 private val endpaper by lazy{
 val sheet=Bitmap.createBitmap(160,240,Bitmap.Config.ARGB_8888)
 val color=when(b.str("edgeTone")){"Honey"->0xffdec293;"Ivory"->0xfff5edd8;else->0xfffaf9f4}.toInt()
 val c=Canvas(sheet)
 c.drawColor(color)
 val p=Paint().apply{
 shader=LinearGradient(0f,0f,160f,0f,intArrayOf(0x49000000,0x11000000,0,0x0a000000),floatArrayOf(0f,.045f,.17f,1f),Shader.TileMode.CLAMP)
 }
 c.drawRect(0f,0f,160f,240f,p)
 sheet
 }
 var blend=0f
 val spine=art.face(b,"spine")
 val binding=b.str("binding")
 val depth=body.depth
 private val foil=Foil.mask(spine)
 val readFraction=max(b.optDouble("progressText",0.0),b.optInt("page").toDouble()/max(1,b.optInt("total"))).coerceIn(0.0,1.0)
 val page:Bitmap
 val fore:Bitmap
 private val forePaint=Paint(Paint.FILTER_BITMAP_FLAG)
 val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 val edge=Paint().apply{color=runCatching{Color.parseColor(b.str("color"))}.getOrDefault(Color.DKGRAY)}
 private val shading=Paint()
 internal var clearance:SlotClearance?=null
 internal var decorMask:android.graphics.Path?=null
 internal val neighborMask=android.graphics.Path()
 internal var shelfJacket:Bitmap?=null
 internal var shelfCoating=0f
 private val boardInk=Paint(Paint.FILTER_BITMAP_FLAG)
 private val shelfColor=androidx.core.graphics.ColorUtils.blendARGB(body.color,Color.BLACK,.42f)
 private val sideShade=LinearGradient(0f,0f,0f,720f,intArrayOf(0x64130400,0x18000000,0x300e0600,0x77110500),floatArrayOf(0f,.13f,.68f,1f),Shader.TileMode.CLAMP)
 // Sample only the projected strip instead of clipping twelve full-spine draws.
 private val stripPaint=Paint(Paint.FILTER_BITMAP_FLAG).apply{
 shader=BitmapShader(spine,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP)
 }
 private val cap=Path()
 private val capLip=Paint(Paint.ANTI_ALIAS_FLAG).apply{
 style=Paint.Style.STROKE
 color=0x63ffe6bd
 }
 private val curve=FloatArray(13){(if(binding=="Paperback")3f else min(16f,depth*.12f))*sin(it/12.0*PI).toFloat()}
 private val foreCurve=FloatArray(9){if(binding=="Paperback")0f else -min(7f,depth*.052f)*sin(it/8.0*PI).toFloat()}
 private val cutOutline=Path()
 private val unitQuad=floatArrayOf(0f,0f,1f,0f,1f,1f,0f,1f)
 private val coreInk=Paint().apply{color=0xffc6b99f.toInt()}
 private val corners=FloatArray(16)
 private val bevel=Paint().apply{
 shader=LinearGradient(0f,0f,1f,0f,intArrayOf(0x61000000,0x12ffffff,0x68ffffff,0x24000000),floatArrayOf(0f,.3f,.8f,1f),Shader.TileMode.CLAMP)
 }
 val matrix=Matrix()
 val dest=FloatArray(8);val src=FloatArray(8)
 init{
 val patina=body.patina
 val key="${spine.width}:${edge.color}:$binding:$patina:$readFraction:${b.id()}"
 val edges=art.paperEdges(key){
 val page=Bitmap.createBitmap(480,spine.width,Bitmap.Config.ARGB_8888)
 val fore=Bitmap.createBitmap(spine.width,720,Bitmap.Config.ARGB_8888)
 val topCanvas=Canvas(page);val sideCanvas=Canvas(fore)
 val rng=java.util.Random(b.id().hashCode().toLong())
 paint.isAntiAlias=false
 for(i in 0 until spine.width){
 paint.color=body.leaves[i]
 topCanvas.drawLine(0f,i+.5f,480f,i+.5f,paint)
 sideCanvas.drawLine(i+.5f,0f,i+.5f,720f,paint)
 }
 paint.isAntiAlias=true
 for(surface in listOf(topCanvas,sideCanvas)){
 val top=surface===topCanvas
 val extent=if(top)480f else 720f
 val across=spine.width.toFloat()
 surface.save()
 if(top){surface.translate(extent,0f);surface.rotate(90f)}
 paint.strokeWidth=.8f
 repeat(spine.width*4){
 val x=rng.nextFloat()*across;val y=rng.nextFloat()*extent
 paint.color=if(rng.nextBoolean())0x167e592f else 0x30ffffff
 surface.drawLine(x,y,x,y+4+rng.nextFloat()*43,paint)
 }
 paint.shader=LinearGradient(0f,0f,across,0f,intArrayOf(0x880e0803.toInt(),0x14000000,0,0x16190701,0x10fff8e0,0x780e0803),floatArrayOf(0f,.045f,.18f,.57f,.94f,1f),Shader.TileMode.CLAMP)
 paint.alpha=255
 surface.drawRect(0f,0f,across,extent,paint)
 paint.shader=LinearGradient(0f,0f,0f,extent,intArrayOf(0x52000000,0,0,0x58000000),floatArrayOf(0f,.052f,.945f,1f),Shader.TileMode.CLAMP)
 surface.drawRect(0f,0f,across,extent,paint)
 paint.shader=null
 surface.restore()
 }
 if(binding!="Paperback"){
 for(i in 0 until spine.width step 3){
 paint.color=if(i%2==0)0xffc3a475.toInt() else edge.color

 topCanvas.drawRect(0f,i.toFloat(),16f,i+3f,paint)
 }
 }
 page to fore
 }
 page=edges.first
 fore=edges.second
 forePaint.shader=BitmapShader(fore,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP)
 paint.color=Color.WHITE
 }
 // Each face keeps its own shader. Only the highlight position changes during rotation.
 private inner class Highlight(val face:Bitmap,stock:String){
  private val reach=face.width*when(stock){"Leather"->.19f;"Paper"->.37f;else->.29f}
  private val shift=Matrix()
  private var slope=Float.NaN
  private lateinit var gradient:LinearGradient
  fun at(axis:Float):LinearGradient{
   val next=(lighting.elevation-.4f)*.28f*face.width/face.height
   if(next!=slope){
    slope=next
    val mid=face.height*.5f
    gradient=LinearGradient(-reach,mid-reach*slope,reach,mid+reach*slope,reflectionColors,null,Shader.TileMode.CLAMP)
   }
   shift.setTranslate(face.width*(.42f+.36f*lighting.tilt-.54f*axis),0f)
   gradient.setLocalMatrix(shift)
   return gradient
  }
 }
 private val jacketHighlight=Highlight(front,if(binding=="Paperback")"Paper" else binding)
 private val spineHighlight=Highlight(spine,material)
 private var narrowFront:Bitmap?=null
 private var narrowBack:Bitmap?=null
 private val faceRect=RectF()
 private val foilRect=Rect()
 fun preparePickup(){
  narrowFront=art.grazingCover(front)
  narrowBack=art.grazingCover(back)
  jacketHighlight.at(1f)
  spineHighlight.at(0f)
 }
 fun draw(c:Canvas,width:Float,height:Float,yaw:Float,pitch:Float,zoom:Float,amount:Float,edgeX:Float=0f,edgeY:Float=0f,fromSpine:Boolean=false){
 if(rtl){c.save();c.scale(-1f,1f,width/2,height/2)}
 val a=Math.toRadians(yaw.toDouble());val e=Math.toRadians(pitch.toDouble())
 val ca=cos(a).toFloat();val sa=sin(a).toFloat();val ce=cos(e).toFloat();val se=sin(e).toFloat()
 val d=depth/2;val s=min(width/680f,height/930f)*zoom
 fun project(i:Int,x:Float,y:Float,z:Float){
 val zz=z*ca-x*sa
 val f=s*2200/(2200-(zz*ce+y*se)*amount)
 // Anchor the near surface, projecting only the distance behind it.
 val recess=if(fromSpine)(x+240f)/480f else (d-z)/depth
 dest[i]=width/2+(x*ca+z*sa+edgeX*recess)*f
 dest[i+1]=height/2+(y*ce-zz*se+edgeY*recess)*f
 }
 val coverStock=if(binding=="Paperback")"Paper" else binding
 var jacketLight:LinearGradient?=null
 var spineLight:LinearGradient?=null
 fun panel(im:Bitmap?,x:Float,y:Float,z:Float,u:Float,v:Float,w:Float,h:Float,k:Float,l:Float,shade:Float=0f,left:Float=0f,right:Float=1f){
 project(0,x,y,z);project(2,x+u,y+v,z+w);project(4,x+u+h,y+v+k,z+w+l);project(6,x+h,y+k,z+l)
 if((dest[2]-dest[0])*(dest[7]-dest[1])-(dest[3]-dest[1])*(dest[6]-dest[0])<=0)return
 val iw=im?.width?.toFloat()?:1f;val ih=im?.height?.toFloat()?:1f
 src[0]=iw*left;src[6]=src[0];src[2]=iw*right;src[4]=src[2];src[5]=ih;src[7]=ih
 if(!matrix.setPolyToPoly(src,0,dest,0,4))return
 val strip=im===fore || (im===spine && full==null && !rtl)
 c.save();c.concat(matrix);if(!strip&&(left!=0f||right!=1f))c.clipRect(src[0],0f,src[2],ih)
 val print=rtl && (im===front||im===back||im===spine)
 if(print){c.save();c.scale(-1f,1f,iw/2,0f)}
 if(im==null){
 c.drawRect(0f,0f,1f,1f,edge)
 if(abs(u)<.01f&&abs(w)>0f)c.drawRect(0f,0f,1f,1f,bevel)
 }else if(strip)c.drawRect(src[0],0f,src[2],ih,if(im===fore)forePaint else stripPaint) else {
  val narrow=when{
   im===front->narrowFront
   im===back->narrowBack
   else->null
  }
  val span=abs(dest[2]-dest[0])+abs(dest[4]-dest[6])
  val detail=if(narrow==null)1f else openingStep(span,128f,310f)
  if(narrow!=null && detail<1f){
   faceRect.set(0f,0f,iw,ih)
   c.drawBitmap(narrow,null,faceRect,paint)
  }
  if(detail>0f){
   paint.alpha=(255*detail).roundToInt()
   c.drawBitmap(im,0f,0f,paint)
   paint.alpha=255
  }
 }
 if(im===spine && full!=null && blend>0f){
 paint.alpha=(blend*255).roundToInt()
 c.drawBitmap(full,0f,0f,paint)
 paint.alpha=255
 }
 if(shelfCoating>0f && (im===front || im===back)){
  val thumb=shelfJacket
  // Composite the same recessed board and optional thumbnail as the row.
  val mix=if(thumb==null)0f else 115f/255f
  boardInk.color=shelfColor
  boardInk.alpha=(255f*shelfCoating*(1f-mix)/(1f-mix*shelfCoating)).roundToInt()
  c.drawRect(0f,0f,iw,ih,boardInk)
  if(thumb!=null){
   faceRect.set(0f,0f,iw,ih)
   boardInk.alpha=(115f*shelfCoating).roundToInt()
   c.drawBitmap(thumb,null,faceRect,boardInk)
  }
  boardInk.shader=sideShade
  boardInk.alpha=(255f*shelfCoating).roundToInt()
  c.drawRect(0f,0f,iw,ih,boardInk)
  boardInk.shader=null
 }
 if(print)c.restore()
 val highlight=if(amount<=0f)null else when(im){
 spine->spineLight?:spineHighlight.at(ca).also{spineLight=it}
 front,back->jacketLight?:jacketHighlight.at(sa).also{jacketLight=it}
 else->null
 }
 if(highlight!=null){
 val stock=if(im===spine)material else coverStock
 val intensity=when(stock){"Leather"->100;"Paper"->49;"Linen"->62;else->78}
 gloss.shader=highlight
 gloss.alpha=(intensity*(.13f+(if(lighting.ready).26f+.55f*lighting.brightness else 0f)+polish+.45f*moon)*amount).roundToInt().coerceIn(0,255)
 c.drawRect(src[0],0f,src[2],ih,gloss)
 if(im===spine && foil!=null && blend==0f){
  gloss.alpha=((155f-80f*body.wear)*amount).toInt().coerceIn(0,255)
  if(strip){
   foilRect.set(src[0].roundToInt(),0,src[2].roundToInt(),foil.height)
   faceRect.set(src[0],0f,src[2],ih)
   c.drawBitmap(foil,foilRect,faceRect,gloss)
  }else{
   if(print){c.save();c.scale(-1f,1f,iw*.5f,0f)}
   c.drawBitmap(foil,0f,0f,gloss)
   if(print)c.restore()
  }
 }
 }
 if(shade>0){shading.alpha=(shade*255*(if(im===front||im===back)1f-shelfCoating else 1f)).toInt();c.drawRect(src[0],0f,src[2],ih,shading)}
 c.restore()
 }
 val gap=separation*405f
 val board=body.board
 // A shallow viewing angle hides the board overhang until the book turns.
 val recess=if(fromSpine)openingStep(amount,0f,.38f) else 1f
 val overhang=if(binding=="Paperback")2f else 10f
 val trim=360f-overhang*recess
 val cut=240f-overhang*recess
 val block=depth-2f*board
 // Back the textured strips with one sealed page block. The inset stays
 // inside the concave fore-edge, even in the exploded binding view.
 val innerCut=cut+foreCurve[4]*amount
 for(i in 0..7){
  project(0,if(i and 1==0)-235f else innerCut,if(i and 2==0)-trim else trim,
   if(i and 4==0)board-d else d-board)
  corners[i*2]=dest[0]
  corners[i*2+1]=dest[1]
 }

 val canvas=c
 fun coreFace(a:Int,b:Int,c:Int,d:Int){
  val x=corners[a];val y=corners[a+1]
  if((corners[b]-x)*(corners[d+1]-y)<=(corners[b+1]-y)*(corners[d]-x))return
  // A changing full-size path creates a fresh raster mask on every turn.
  dest[0]=x;dest[1]=y
  dest[2]=corners[b];dest[3]=corners[b+1]
  dest[4]=corners[c];dest[5]=corners[c+1]
  dest[6]=corners[d];dest[7]=corners[d+1]
  if(matrix.setPolyToPoly(unitQuad,0,dest,0,4)){
   canvas.save();canvas.concat(matrix);canvas.drawRect(0f,0f,1f,1f,coreInk);canvas.restore()
  }
 }
 coreFace(8,10,14,12);coreFace(2,0,4,6)
 coreFace(0,8,12,4);coreFace(10,2,6,14)
 coreFace(0,2,10,8);coreFace(12,14,6,4)

 if(gap>0){
 if(ca<0f&&gap>0f)panel(null,240f,-360f,d-board+gap,-480f,0f,0f,0f,720f,0f,.17f)
 panel(null,-240f,-360f,board-d-gap,480f,0f,0f,0f,720f,0f,.19f)
 panel(endpaper,cut,-trim,board-d,-(cut+235f),0f,0f,0f,(trim*2f),0f,.13f)
 panel(fore,-235f,-trim,board-d,0f,0f,block,0f,(trim*2f),0f,.16f)
 panel(endpaper,-235f,-trim,d-board,(cut+235f),0f,0f,0f,(trim*2f),0f,.06f)
 }
 if(gap==0f)panel(null,240f,-360f,d-board+gap,-480f,0f,0f,0f,720f,0f,.17f)
 if(gap==0f)panel(null,-240f,-360f,board-d,480f,0f,0f,0f,720f,0f,.17f)
 if(binding=="Paperback")panel(fore,cut,-trim,d-board,0f,0f,-block,0f,(trim*2f),0f,.1f)
 else if(sa<.4f){
 for(j in 0 until 8){
 val f=j/8f
 val inset=foreCurve[j]*amount
 val slope=foreCurve[j+1]*amount-inset
 panel(fore,cut+inset,-trim,d-board+(-block)*f,slope,0f,(-block)/8f-.28f,0f,(trim*2f),0f,
 (.08f-.024f*inset+.024f*slope*(1f+lighting.tilt)).coerceIn(0f,.35f),f,f+.125f)
 }
 }
 val capTilt=se+edgeY/(if(fromSpine)480f else depth)
 if(abs(capTilt)*2200f>360f*amount){
 val y=if(capTilt<0f)-360f else 360f
 cap.rewind()
 val joint=-240f-gap*.65f
 for(i in 0..12){
 project(0,joint-amount*curve[i],y,depth*i/12f-d)
 if(i==0)cap.moveTo(dest[0],dest[1]) else cap.lineTo(dest[0],dest[1])
 }
 project(0,joint+3f,y,d)
 cap.lineTo(dest[0],dest[1])
 project(0,joint+3f,y,-d)
 cap.lineTo(dest[0],dest[1])
 cap.close()
 c.drawPath(cap,edge)
 capLip.strokeWidth=1.3f*s
 c.drawPath(cap,capLip)
 }
 // A rectangular cap would poke through the curved page block.
 if(abs(capTilt)*2200f>trim*amount){
 val y=if(capTilt<0f)-trim else trim
 // The straight page block already fills the projected quad exactly.
 val curvedCut=amount!=0f && binding!="Paperback"
 if(curvedCut){
 cutOutline.rewind()
 project(0,-240f,y,d-board)
 cutOutline.moveTo(dest[0],dest[1])
 for(i in foreCurve.indices){
 project(0,cut+foreCurve[i]*amount,y,d-board+(-block)*i/8f)
 cutOutline.lineTo(dest[0],dest[1])
 }
 project(0,-240f,y,board-d)
 cutOutline.lineTo(dest[0],dest[1])
 cutOutline.close()
 c.save()
 c.clipPath(cutOutline)
 }
 if(capTilt<0f)panel(page,-240f,y,board-d,(cut+240f),0f,0f,0f,0f,block,.07f)
 else panel(page,-240f,y,d-board,(cut+240f),0f,0f,0f,0f,-block,.28f)
 if(curvedCut)c.restore()
 }
 for(boardIndex in 0..1){
 val z=if(boardIndex==0)d+gap else board-d-gap
 panel(null,240f,-360f,z,0f,0f,-board,0f,720f,0f,.22f)
 panel(null,-240f,-360f,z-board,480f,0f,0f,0f,0f,board)
 panel(null,-240f,360f,z,480f,0f,0f,0f,0f,-board,.3f)
 }
 // During straight extraction all twelve strips share one plane.
 if(amount==0f && gap==0f){
  panel(spine,-240f,-360f,-d,0f,0f,depth,0f,720f,0f)
 }else for(i in 0 until 12){
 val t=i/12f;val next=(i+1)/12f
 val x=-240f-gap*.65f-amount*curve[i]
 panel(spine,x,-360f,depth*t-d,-240f-gap*.65f-amount*curve[i+1]-x,0f,depth/12+.35f,0f,720f,0f,(.035f+.23f*abs(cos((t+.042f)*PI).toFloat()-.25f*sa))*amount,t,next)
 }
 panel(front,-240f,-360f,d+gap,480f,0f,0f,0f,720f,0f,.18f*abs(sa))
 panel(back,240f,-360f,-d-gap,-480f,0f,0f,0f,720f,0f,.18f*abs(sa))
 if(rtl)c.restore()
 }
}

