package app.q04ti.shelf.compose
import androidx.activity.compose.*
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import kotlin.math.*

import androidx.compose.ui.input.pointer.*
import java.time.LocalDate
import android.graphics.Bitmap
import android.graphics.Paint
import android.text.StaticLayout
import android.text.TextPaint
import androidx.lifecycle.lifecycleScope
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat


internal class Pages(val w:Int,val h:Int,text:String,val font:android.graphics.Typeface,val density:Float,point:Int,gap:Float,margin:Int,val night:Boolean,private val chapter:Int=0,private val stockSeed:Int=0,val partial:Boolean=false,private val insetTop:Int=0,private val insetBottom:Int=0,sideInset:Int=0,val flow:Int=readingFlow(text)){
 val pad=sideInset+((w-2*sideInset-(point*34+40)*density).coerceAtLeast(0f)/2+margin*density).toInt()
 val ink=if(night)0xffe6e6e6.toInt() else 0xff202020.toInt()
 private var stock=PaperStock.defaultKind
 private var strength=PaperStock.defaultStrength
 var paper=bookPaper(night,0f)
 var marks:JSONArray?=null
 var folds:JSONArray?=null
 fun ink(i:Int):InkMap {
 val line=lines[i]
 return InkMap(block,pad,insetTop+(24*density).toInt()-block.getLineTop(line),density,block.getLineStart(line),lines.getOrNull(i+1)?.let{block.getLineStart(it)}?: (block.text.length+1))
 }
 @Synchronized fun refresh(book:JSONObject,kind:String,amount:Int){
 if(stock!=kind||strength!=amount){
 stock=kind;strength=amount
 brushes.evictAll();cache.evictAll()
 }
 val tone=PaperStock.tone(stock,night,wearOf(book))
 if(marks!==book.optJSONArray("marks")||folds!==book.optJSONArray("folds")||paper!=tone){
 marks=book.optJSONArray("marks");folds=book.optJSONArray("folds");paper=tone;cache.evictAll()
 }
 }
 val pen=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{typeface=font;density=this@Pages.density;textSize=point*this@Pages.density;color=ink}
 private val breaks=mutableListOf<Int>()
 val block=StaticLayout.Builder.obtain(printLayout(text,pen,max(1,w-2*pad),breaks),0,text.length,pen,max(1,w-2*pad)).setLineSpacing(0f,gap)
 .setTextDirection(if(flow<0)android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL else android.text.TextDirectionHeuristics.FIRSTSTRONG_LTR)
 .setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY)
 .setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NORMAL)
 .setJustificationMode(android.text.Layout.JUSTIFICATION_MODE_INTER_WORD).setIncludePad(false).build()
 val lines=mutableListOf(0)
 init{
 var start=0
 val chapterLine=block.getLineForOffset(chapter.coerceIn(0,text.length))
 val forced=breaks.map{block.getLineForOffset(it)}.toSet()
 for(i in 1 until block.lineCount)if(i==chapterLine||i in forced||block.getLineBottom(i)-block.getLineTop(start)>h-insetTop-insetBottom-76*density){
 lines.add(i);start=i
 }
 }
 private val brushes=android.util.LruCache<Int,Paint>(5)
 fun grain(index:Int):Paint=brushes.get(index)?:PaperStock.brush(stockSeed+index*0x61c88647,density,night,stock,strength).also{brushes.put(index,it)}
 val spreadMesh by lazy{SpreadMesh()}
 val binding by lazy{SpreadBinding(w,h)}
 val cache=object:android.util.LruCache<Int,Bitmap>(3){}
 fun resumeIndex(b:JSONObject):Int{
 if(chapter>b.optInt("archiveStart") && b.str("paperText").isEmpty() && b.optInt("paperOffset",b.optInt("archiveStart")) in (b.optInt("archiveStart")-1)..minOf(chapter,b.optInt("archiveStart")+160) && (b.has("paperOffset") || b.optInt("paperIndex")==0))
 return lines.indexOfLast{block.getLineStart(it)<=chapter}.coerceAtLeast(0)
 return if(b.isNull("paperOffset"))b.optInt("paperIndex").coerceIn(0,lines.lastIndex) else lines.indexOfLast{block.getLineStart(it)<=b.optInt("paperOffset")}.coerceAtLeast(0)
 }
 fun at(i:Int):Bitmap=cache.get(i)?:renderPage(i)
 @Synchronized private fun renderPage(i:Int):Bitmap{
 cache.get(i)?.let{return it}
 val bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
 val c=android.graphics.Canvas(bmp)
 c.drawColor(paper)
 c.drawRect(0f,0f,w.toFloat(),h.toFloat(),grain(i))
 if(!night&&paper!=PaperStock.tone(stock,false,0f)){
 val depth=(245-android.graphics.Color.blue(paper)).coerceIn(0,40)
 val edge=Paint().apply{shader=android.graphics.LinearGradient(0f,0f,w.toFloat(),0f,
 intArrayOf(android.graphics.Color.argb(depth,105,70,34),0,0,android.graphics.Color.argb(depth/2,125,80,37)),
 floatArrayOf(0f,.062f,.946f,1f),android.graphics.Shader.TileMode.CLAMP)}
 c.drawRect(0f,0f,w.toFloat(),h.toFloat(),edge)
 }
 c.save()
 val y=block.getLineTop(lines[i])
 val end=block.getLineTop(lines.getOrElse(i+1){block.lineCount})
 c.translate(pad.toFloat(),insetTop+24*density-y)
 c.clipRect(0,y,w,end);block.draw(c);c.restore()
 val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=font;textSize=density*13;color=ink;alpha=150;textAlign=Paint.Align.CENTER}
 c.drawText(if(partial)"${i+1}" else "${i+1}   /   ${lines.size}",w/2f,h-insetBottom-density*19,p)
 val map=ink(i)
 map.draw(c,marks?.objects().orEmpty(),night)
 if(folds?.strings()?.any{(it.toIntOrNull()?:-1) in map.start until map.end}==true){
 if(flow<0){c.save();c.scale(-1f,1f,w*.5f,0f)}
 val a=38*density
 p.alpha=255;p.color=if(night)0xff4e493c.toInt() else 0xffd4c7a7.toInt()
 c.drawPath(android.graphics.Path().apply{moveTo(w-a,0f);lineTo(w.toFloat(),a);lineTo(w-a,a);close()},p)
 if(flow<0)c.restore()
 }
 cache.put(i,bmp);return bmp
 }
 private val gpu=if(android.os.Build.VERSION.SDK_INT>=33)runCatching{PageShader()}.onFailure{android.util.Log.w("PageFold","Shader fallback",it)}.getOrNull() else null
 val tint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 fun paint(c:android.graphics.Canvas,i:Int,dir:Int,t:Float,theta:Float,anchor:Float){
 val current=at(i)
 if(t<=0f||i+flow*dir !in lines.indices){c.drawBitmap(current,0f,0f,null);return}
 c.drawBitmap(at(i+flow*dir),0f,0f,null)
 val nx=dir*cos(theta);val ny=sin(theta)
 val dist=w*t
 val x=(if(dir>0)w.toFloat() else 0f)-dist*nx;val y=anchor-dist*ny
 val angle=Math.toDegrees(atan2(ny,nx).toDouble()).toFloat()
 val r=min(26*density,min(dist*.46f,(1-t)*120*density))
 if(android.os.Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated&&gpu!=null){
 gpu.render(c,current,x,y,nx,ny,r,paper,grain(i))
 return
 }
 val arc=PI.toFloat()*r/2
 val limit=(w+h)*1.5f
 c.save();c.translate(x,y);c.rotate(angle)
 fun strip(left:Float,right:Float,u:Float,slope:Float,reverse:Boolean,shade:Float){
 c.save();c.clipRect(left,-limit,right,limit)
 c.translate(left,0f);c.scale(slope,1f);c.translate(-u,0f)
 c.rotate(-angle);c.translate(-x,-y)
 c.drawBitmap(current,0f,0f,tint)
 if(reverse){tint.color=paper;tint.alpha=228;c.drawRect(0f,0f,w.toFloat(),h.toFloat(),tint);c.drawRect(0f,0f,w.toFloat(),h.toFloat(),grain(i))}
 tint.color=android.graphics.Color.BLACK;tint.alpha=(shade*255).toInt().coerceIn(0,255)
 c.drawRect(0f,0f,w.toFloat(),h.toFloat(),tint);tint.alpha=255;c.restore()
 }
 strip(-limit,-arc,-limit,1f,false,0f)
 if(r>.1f){
 val edge=r-arc
 tint.shader=android.graphics.LinearGradient(edge,0f,edge+2*r,0f,0x44000000,0,android.graphics.Shader.TileMode.CLAMP)
 c.drawRect(edge,-limit,edge+2*r,limit,tint);tint.shader=null
 for(j in 0 until 24){
 val a=j*PI.toFloat()/24;val b=(j+1)*PI.toFloat()/24
 val q=r*sin(a)-arc;val z=r*sin(b)-arc
 strip(min(q,z),max(q,z)+1,r*(if(j>=12)b else a)-arc,(z-q)/(r*(b-a)),j>=12,if(j>=12).05f else .24f*sin(a).pow(3))
 }
 }
 strip(-limit,1-arc,limit,-1f,true,.04f)
 c.restore()
 }
}

// Only the footer needs the final page count.
internal fun openingPrefix(text:String,offset:Int):String {
 if(offset !in text.indices)return text
 val end=maxOf(83000L,offset.toLong()+32000)
 if(end+16000>=text.length)return text
 val boundary=text.indexOf('\n',end.toInt())
 return if(boundary<0)text else text.substring(0,boundary+1)
}

internal data class ReaderLoad(val id:String,val source:String,val archive:Int,val config:List<Any>,val work:Deferred<Pair<String,Pages>?>)

@Composable internal fun PrepareReader(b:JSONObject,settings:JSONObject,bridge:ReadingMotion,pickup:androidx.compose.runtime.State<Float>?){
 // Wait before measuring the reader, too. A cancelled shelf pull needs
 // neither a subcomposition nor a pagination job. Direct reads start now.
 if(pickup!=null){
  var ready by remember(b.id(),pickup){mutableStateOf(false)}
  LaunchedEffect(b.id(),pickup){
   snapshotFlow{pickup.value>=.98f}.first{it}
   ready=true
  }
  if(!ready)return
 }
 val art=artLocal.current
 val density=LocalDensity.current
 val bars=WindowInsets.systemBars.union(WindowInsets.displayCutout)
 val sideInset=max(bars.getLeft(density,LayoutDirection.Ltr),bars.getRight(density,LayoutDirection.Ltr))
 val topInset=bars.getTop(density)
 val bottomInset=bars.getBottom(density)
 val scope=rememberCoroutineScope()
 BoxWithConstraints(Modifier.fillMaxSize()){
 val w=constraints.maxWidth
 val h=constraints.maxHeight
 val custom=b.str("paperText")
 val id=b.optInt("archiveId")
 DisposableEffect(bridge,b.id(),custom,id,w,h,density,topInset,bottomInset,sideInset){
 val point=settings.optInt("fontSize",17).coerceIn(14,32)
 val gap=settings.optDouble("lineSpacing",1.15).toFloat().coerceIn(1.05f,1.65f)
 val pad=settings.optInt("margins",20).coerceIn(12,46)
 val night=settings.optBoolean("nightPaper")
 val load=ReaderLoad(b.id(),custom,id,listOf(w,h,point,gap,pad,night,topInset,bottomInset,sideInset),scope.async(Dispatchers.Default){
 try{
 if(pickup!=null)snapshotFlow{pickup.value>=.98f}.first{it}
 val began=android.os.SystemClock.elapsedRealtime()
 val body=custom.ifBlank{StarterFiles.read(art.context,id).let{if(it.isBlank())return@async null else bookParagraphs(it)}}
 ensureActive()
 val start=if(custom.isBlank())editionStart(body,b.optInt("archiveStart"),id) else b.optInt("proseStart")
 val offset=if(b.isNull("paperOffset")&&b.optInt("paperIndex")>0)body.length else maxOf(start,b.optInt("paperOffset"))
 val prefix=openingPrefix(body,offset)
 val loaded=android.os.SystemClock.elapsedRealtime()
 val layout=Pages(w,h,prefix,art.font,density.density,point,gap,pad,night,start,b.id().hashCode(),prefix.length<body.length,topInset,bottomInset,sideInset,readingFlow(body,b.str("language")))
 ensureActive()
 layout.refresh(b,settings.str("paperStock").takeIf{it in PaperStock.types}?:PaperStock.defaultKind,settings.optInt("paperStrength",PaperStock.defaultStrength).coerceIn(0,100))
 val i=layout.resumeIndex(b)
 // Defer texture uploads during pickup to avoid competing with the animation.
 val openingPages=max(0,i-2)..i
 for(n in openingPages){
  ensureActive()
  val bitmap=layout.at(n)
  if(pickup==null)bitmap.prepareToDraw()
 }
 if(pickup!=null){
  snapshotFlow{pickup.value>=.98f}.first{it}
  for(n in openingPages){
   ensureActive()
   layout.at(n).prepareToDraw()
  }
 }
 android.util.Log.d("ShelfTiming","sourceMs="+(loaded-began)+" firstPagesMs="+(android.os.SystemClock.elapsedRealtime()-loaded)+" partial="+layout.partial)
 body to layout
 }catch(e:CancellationException){throw e}catch(e:Exception){null}
 })
 bridge.preload=load
 onDispose{if(bridge.preload===load)bridge.preload=null;load.work.cancel()}
 }
 }
}

@Composable internal fun Reader(lib:Library,b:JSONObject,online:OnlineSession?=null,close:()->Unit){
 val updateBook:(JSONObject)->Unit=remember(lib,online){if(online==null)lib::update else online::update}
 val streaming=online!=null&&!online.complete
 val activity=LocalContext.current as ComponentActivity
 val handling=handlingLocal.current
 val weight=remember(b){b.weightProfile()}
 var edge by remember{mutableStateOf<EdgeBrowse?>(null)}
 val art=artLocal.current
 val density=LocalDensity.current.density
 var tools by remember{mutableStateOf(false)}
 var size by remember{mutableIntStateOf(lib.data.optInt("fontSize",17).coerceIn(14,32))}
 var spacing by remember{mutableFloatStateOf(lib.data.optDouble("lineSpacing",1.15).toFloat().coerceIn(1.05f,1.65f))}
 var margins by remember{mutableIntStateOf(lib.data.optInt("margins",20).coerceIn(12,46))}
 var dark by remember{mutableStateOf(lib.data.optBoolean("nightPaper"))}
 var stock by remember{mutableStateOf(lib.data.str("paperStock").takeIf{it in PaperStock.types}?:PaperStock.defaultKind)}
 var strength by remember{mutableIntStateOf(lib.data.optInt("paperStrength",PaperStock.defaultStrength).coerceIn(0,100))}
 val ctrl=remember(activity){WindowCompat.getInsetsController(activity.window,activity.window.decorView)}
 DisposableEffect(ctrl){
 val oldStatus=ctrl.isAppearanceLightStatusBars
 val oldNav=ctrl.isAppearanceLightNavigationBars
 ctrl.show(WindowInsetsCompat.Type.systemBars())
 onDispose{ctrl.isAppearanceLightStatusBars=oldStatus;ctrl.isAppearanceLightNavigationBars=oldNav}
 }
 val bridge=readingMotion.current
 val barsLight by remember(bridge){derivedStateOf{bridge.open>.83f}}
 val opened by remember(bridge){derivedStateOf{bridge.open>=1f}}

 val dismissSettings by rememberUpdatedState<()->Unit>({
 if(tools){
 lib.save(lib.data.with("fontSize" to size,"lineSpacing" to spacing,"margins" to margins,"nightPaper" to dark,"paperStock" to stock,"paperStrength" to strength))
 tools=false
 }
 })
 val sample=remember(b.id()){mutableFloatStateOf(-1f)}
 val previous=remember(b.id()){b.str("lastOpened")}
 var desk by remember{mutableStateOf("")}
 val sheetVisible=tools||desk.isNotBlank()
 var deskTitle by remember{mutableStateOf("")}
 SideEffect{if(desk.isNotEmpty())deskTitle=desk}

 val entries by produceState(emptyList<Passage>(),b.id(),lib.data.optJSONArray("notes"),b.optJSONArray("marks")){
 val db=lib.data
 value=withContext(Dispatchers.IO){passages(activity,db)}
 }
 var writing by remember{mutableStateOf(false)}
 var leaving by remember{mutableStateOf(false)}
 val ms=lib.data.optInt("motionMs",310).coerceIn(0,600)
 var ready by remember{mutableStateOf(false)}
 LaunchedEffect(Unit){
 bridge.ending=false
 if(weight.leather)handling.play(R.raw.hinge,.13f,.9f)
 }
 LaunchedEffect(bridge){
 var stage=0
 snapshotFlow{bridge.open}.collect{t->
 if(!leaving&&stage==0&&t>.015f){
 handling.play(R.raw.cover_open,if(weight.soft).18f else .25f,.89f*weight.resistance)
 stage++
 }
 if(!leaving&&stage==1&&t>.16f){
 handling.play(R.raw.paper,.49f,(1.07f*weight.resistance).coerceIn(.94f,1.19f))
 stage++
 }
 if(!leaving&&stage==2&&t>.58f){
 handling.play(R.raw.flutter,.18f,.9f)
 stage++
 }
 if(leaving&&stage>0&&t<.055f){
 handling.play(R.raw.cover_close,if(weight.soft).11f else .18f,.87f*weight.resistance)
 stage=0
 }
 }
 }
 LaunchedEffect(ready,leaving){
 if(!ready&&!leaving&&ms>0){
 bridge.phase.animateTo(.28f,tween((ms*weight.time*1.484f).roundToInt(),easing=LinearEasing))
 }
 if(ready||leaving){
 bridge.phase.animateTo(if(leaving)0f else 1f,tween(((if(leaving&&bridge.ending)ms*6.9f else if(leaving)ms*4.1f else ms*5.3f)*weight.time*abs((if(leaving)0f else 1f)-bridge.phase.value)).roundToInt(),easing=LinearEasing))
 if(leaving)close()
 }
 }
 DisposableEffect(bridge){onDispose{if(bridge.phase.value>0f)activity.lifecycleScope.launch{bridge.phase.snapTo(0f)}}}
 BackHandler{when{edge!=null->edge=null;desk.isNotEmpty()->desk="";writing->writing=false;tools->dismissSettings();else->leaving=true}}

 val openingFlow=remember(b.id()){b.bindingFlow()}
 val bars=WindowInsets.systemBars.union(WindowInsets.displayCutout)
 val sideInset=max(bars.getLeft(LocalDensity.current,LayoutDirection.Ltr),bars.getRight(LocalDensity.current,LayoutDirection.Ltr))
 val topInset=bars.getTop(LocalDensity.current)
 val bottomInset=bars.getBottom(LocalDensity.current)
 Box(Modifier.fillMaxSize().pointerInput(Unit){awaitPointerEventScope{while(true)awaitPointerEvent()}}.drawBehind{
 val t=easeBook(bridge.open)
 if(t>0f)drawRect(Color(0xff151515),alpha=t)
 }){
 BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer{
 val t=bridge.push
 val w0=this.size.width
 val h0=this.size.height
 val base=min(w0/680f,min(h0*.378f,w0*.83f)/930f)
 val safeH=max(1f,h0)
 // Keep the right edge visible while crossing the spine.
 val opening=bridge.open
 val spread=easeBook(opening/.36f)*(1f-easeBook((opening-.56f)/.42f))
 val fullWidth=480*base*(1-t)+w0*t
 val framedWidth=fullWidth*(1f-.29f*spread)
 translationX=openingFlow*min(w0*.19f*spread,(w0-framedWidth)*.5f)
 scaleX=framedWidth/w0
 val reflow=easeBook((opening-.42f)/.54f)
 val pageHeight=1.5f*framedWidth
 scaleY=(pageHeight+(safeH-pageHeight)*reflow)/safeH
 translationY=-h0*.096f*(1-t)
 alpha=if(bridge.open>0f)1f else 0f
 }.drawBehind{if(bridge.open>.68f)drawRect(Color(PaperStock.tone(stock,dark,wearOf(b))),alpha=easeBook((bridge.open-.68f)/.32f))}){
 val w=constraints.maxWidth;val h=constraints.maxHeight
 val archived=b.optInt("archiveId")
 val customText=b.str("paperText")
 val warm=remember(b.id(),archived,customText){bridge.preload?.takeIf{it.id==b.id()&&it.archive==archived&&it.source==customText}}
 val bundledText by produceState(customText,archived,customText){
 if(online!=null){value=customText;return@produceState}
 val cached=warm?.work?.await()
 if(cached!=null){value=cached.first;return@produceState}
 if(customText.isBlank()&&archived>0){
 value=withContext(Dispatchers.IO){runCatching{bookParagraphs(StarterFiles.read(activity,archived))}.getOrDefault("")}
 if(value.isBlank()){lib.error="This book file is unavailable.";close()}
 }
 }
 val text=if(online!=null)customText else bundledText
 if(text.isEmpty())return@BoxWithConstraints
 val canSwap=remember{mutableStateOf(false)}
 val currentBook=rememberUpdatedState(b)
 var wide by remember(b.id()){mutableStateOf(false)}
 val pageWidth=if(wide)spreadWidth(w,h) else w
 val pages by produceState<Pages?>(null,pageWidth,h,text,streaming,size,spacing,margins,dark,topInset,bottomInset,sideInset){
 val requestedSize=size
 if(tools)delay(160)
 if(!ready&&warm?.config==listOf(w,h,size,spacing,margins,dark,topInset,bottomInset,sideInset)){
 val prepared=warm.work.await()?.second
 if(prepared!=null){
 value=prepared
 if(!prepared.partial)return@produceState
 withFrameNanos{}
 }
 }
 android.util.Log.d("ShelfTiming","Reflow, opening preview="+(value?.partial==true))
 val initialStock=stock;val initialStrength=strength
 val warmOpening=value==null && !ready && ms>0
 val complete=withContext(Dispatchers.Default){
 val result=Pages(pageWidth,h,text,art.font,density,requestedSize,spacing,margins,dark,if(customText.isEmpty())editionStart(text,b.optInt("archiveStart"),archived) else b.optInt("proseStart"),b.id().hashCode(),streaming,topInset,bottomInset,sideInset,readingFlow(text,b.str("language")))
 ensureActive()
 result.refresh(b,initialStock,initialStrength)
 val start=result.resumeIndex(b)
 for(page in (if(warmOpening)max(0,start-2) else if(wide)max(0,start-1) else start)..start){
 ensureActive()
 result.at(page).prepareToDraw()
 }
 result
 }
 if(value?.partial==true){
 snapshotFlow{canSwap.value}.first{it}
 val page=complete.resumeIndex(currentBook.value)
 withContext(Dispatchers.Default){complete.at(page).prepareToDraw()}
 snapshotFlow{canSwap.value}.first{it}
 }
 value=complete
 }
 val layout=pages
 if(layout==null){
 CircularProgressIndicator(Modifier.align(Alignment.Center).size(26.dp),color=if(dark)Color.White else bg,strokeWidth=2.dp)
 return@BoxWithConstraints
 }
 var i by remember(layout){mutableIntStateOf(layout.resumeIndex(b))}
 SideEffect{ready=true}
 val mapping=remember(layout,i){layout.ink(i)}
 remember(layout,stock,strength,b.optJSONArray("marks"),b.optJSONArray("folds"),wearOf(b)){
 layout.refresh(b,stock,strength)
 }
 val fit=spreadFit(w,layout.w)
 val span=2f*layout.w*fit
 // The opening preview can outlive its pagination through the deferred load.
 DisposableEffect(layout){onDispose{layout.cache.evictAll()}}
 LaunchedEffect(wide,dark,barsLight,sheetVisible){
 ctrl.isAppearanceLightStatusBars=!wide&&!dark&&barsLight
 ctrl.isAppearanceLightNavigationBars=!wide&&!dark&&barsLight&&!sheetVisible
 }
 // A turn exposes four faces.
 DisposableEffect(layout,wide){
 val capacity=if(layout.w.toLong()*layout.h*24L<=Runtime.getRuntime().maxMemory()/5)6 else 4
 if(wide)layout.cache.resize(capacity)
 onDispose{layout.cache.resize(3)}
 }
 var progress by remember(layout){mutableFloatStateOf(0f)}
 val lastTurn=remember(layout){mutableIntStateOf(1)}
 LaunchedEffect(layout,i,opened,wide,stock,strength,b.optJSONArray("marks"),b.optJSONArray("folds")){
 if(opened){
 withFrameNanos { }
 if(progress==0f)withContext(Dispatchers.Default){
 val targets=when{
 !wide->intArrayOf(i,i+1,i-1)
 lastTurn.intValue<0->intArrayOf(i,i-1,i-2,i-3)
 else->intArrayOf(i,i-1,i+1,i+2)
 }
 val ahead=if(wide&&layout.cache.maxSize()>=6)
 targets+(if(lastTurn.intValue<0)intArrayOf(i+1,i+2) else intArrayOf(i-2,i-3)) else targets
 for(n in ahead){
 ensureActive()
 if(progress!=0f)break
 if(n in layout.lines.indices)layout.at(n).prepareToDraw()
 }
 }
 }
 }
 val showButtons by remember(layout,bridge){derivedStateOf{bridge.open>.87f&&progress==0f}}
 val controlOpacity by animateFloatAsState(if(showButtons)1f else 0f,tween(if(ms==0)0 else 145),label="Reader controls")
 val controls=Modifier.graphicsLayer{alpha=controlOpacity*easeBook((bridge.open-.87f)/.13f)}
 var angle by remember{mutableFloatStateOf(0f)}
 var anchor by remember{mutableFloatStateOf(0f)}
 var dir by remember{mutableIntStateOf(1)}
 var busy by remember(layout){mutableStateOf(false)}
 val scope=rememberCoroutineScope()
 val latest by rememberUpdatedState(b)
 if(online!=null&&layout.partial){
  LaunchedEffect(layout,i){
   if(layout.lines.lastIndex-i<=5)online.requested=layout.block.text.length
  }
 }
 val liveLayout by rememberUpdatedState(layout)
 LaunchedEffect(layout){
 snapshotFlow{edge==null&&opened&&!leaving&&!busy&&progress==0f&&!writing&&desk.isBlank()}.collect{canSwap.value=it}
 }

 val section=remember(mapping){text.substring(mapping.start.coerceIn(0,text.length),mapping.end.coerceIn(0,text.length))}
 val related by produceState(emptyList<Passage>(),section,entries){
 value=withContext(Dispatchers.Default){connections(section,entries,b.id())}
 }
 val collectLight=lib.data.optBoolean("dynamicLight",false)&&b.optBoolean("rememberLight",true)&&System.currentTimeMillis()-b.optLong("lightSample")>1800000L
 DisposableEffect(b.id(),collectLight){
 val sensors=activity.getSystemService(android.hardware.SensorManager::class.java)
 val listener=object:android.hardware.SensorEventListener{
 override fun onAccuracyChanged(sensor:android.hardware.Sensor?,accuracy:Int){}
 override fun onSensorChanged(e:android.hardware.SensorEvent){
 sample.floatValue=e.values[0]
 sensors.unregisterListener(this)
 }
 }
 if(collectLight)sensors.getDefaultSensor(android.hardware.Sensor.TYPE_LIGHT)?.let{sensors.registerListener(listener,it,android.hardware.SensorManager.SENSOR_DELAY_NORMAL)}
 onDispose{sensors.unregisterListener(listener)}
 }
 LaunchedEffect(opened){
 if(opened&&!leaving){
 val today=LocalDate.now()
 if(returnDue(previous,today)||b.str("lastLetter").isNotBlank()&&b.str("status")==states[2])desk="Slip"
 if(previous!=today.toString() || collectLight)
 updateBook((if(collectLight)latest.readAtmosphere(dark,lux=sample.floatValue) else latest).with("lastOpened" to today.toString()))
 }
 }
 fun jump(n:Int,turn:Boolean=false){
 val previous=i
 i=n
 val offset=layout.block.getLineStart(layout.lines[n])
 val visits=(latest.optJSONArray("visitedOffsets")?.strings().orEmpty()+offset.toString()).takeLast(100)
 updateBook((if(turn)latest.recordReadingDay().readPages(previous,n) else latest).with("progressText" to (if(layout.partial)layout.ink(n).end.toDouble()/text.length else (n+1.0)/layout.lines.size),"turns" to latest.optInt("turns")+1,"paperIndex" to n,"paperOffset" to offset,"visitedOffsets" to JSONArray(visits)))
 }

 fun settle(commit:Boolean,speed:Float=0f){
 if(busy)return
 val step=dir*layout.flow
 if(i+step !in layout.lines.indices){progress=0f;if(commit&&step==1&&!layout.partial)desk="Last page";return}
 busy=true
 val start=progress;val tilt=angle
 val stockRate=when(stock){"Recycled"->.88f;"Fine"->1.13f;"Linen"->.94f;else->1f}
 if(commit){
 val flick=(abs(speed)/1800f).coerceIn(0f,1f)
 handling.play(if(flick>.78f)R.raw.flutter else R.raw.paper,if(flick>.78f).29f else .48f,(stockRate+.12f+flick*.18f).coerceIn(1f,1.31f))
 }else if(start>.06f)handling.play(R.raw.riffle,.17f,.87f)
 scope.launch{
 val spreadTurn=wide
 val remaining=if(commit)1f-start else start
 val along=if(commit)speed else -speed
 val velocity=along*density/(if(spreadTurn)span else .88f*w)
 val duration=if(spreadTurn){
 val base=if(commit)470f else 305f
 (base*(.47f+.53f*sqrt(remaining))/(stockRate*(1f+.14f*velocity.coerceIn(0f,2f)))).roundToInt().coerceIn(155,535)
 }else if(commit)470 else 280
 val slope=velocity*duration*.001f/max(.001f,remaining)
 if(ms>0)animate(0f,1f,animationSpec=tween(duration,easing=if(spreadTurn)LinearEasing else FastOutSlowInEasing)){time,_->
 val u=if(spreadTurn)spreadSettle(time,slope) else time
 progress=start+((if(commit)1f else 0f)-start)*u
 angle=tilt*(1-u)
 }
 if(commit && !leaving && layout===liveLayout){
 lastTurn.intValue=step
 jump(if(wide)(i+2*step).coerceIn(0,layout.lines.lastIndex) else i+step,true)
 }
 progress=0f;busy=false
 }
 }

 val down=remember(layout){android.graphics.PointF()}
 var trailing by remember(layout){mutableFloatStateOf(0f)}
 val movingLeaf by remember(layout){derivedStateOf{wide&&progress>0f&&progress<1f}}
 LaunchedEffect(layout,movingLeaf){
 if(!movingLeaf){trailing=0f;return@LaunchedEffect}
 val spring=LeafInertia()
 var previous=withFrameNanos{it}
 while(progress>0f&&progress<1f){
 val time=withFrameNanos{it}
 val target=progress
 trailing=spring.follow(target,(time-previous)*1e-9f)
 previous=time
 if(abs(trailing)<.0002f){
 trailing=0f
 snapshotFlow{progress}.first{it!=target}
 previous=withFrameNanos{it}
 }
 }
 }
 var camera by remember(b.id(),w,h){mutableStateOf(SpreadCamera())}
 fun exitSpread(){if(!busy){wide=false}}

 val spreadLamp=rememberLamp(wide&&lib.data.optBoolean("dynamicLight",false))
 val overview=animateFloatAsState(if(wide||layout.w<w)1f else 0f,if(ms==0)snap() else spring(1f,180f),label="Open spread")
 androidx.activity.compose.BackHandler(wide){exitSpread()}
 Canvas(Modifier.fillMaxSize().pointerInput(layout,writing,tools){
 if(!tools&&!writing)awaitEachGesture{
 val grip=awaitFirstDown(false,PointerEventPass.Initial)
 down.set(grip.position.x,grip.position.y)
 val p=grip.position
 if(opened&&!leaving&&!busy&&!wide&&edge==null&&(p.x>w*.87f||p.x<w*.13f)&&holdStill(grip)){
 handling.tick()
 edge=EdgeBrowse(i,if(p.x>w*.5f)1 else -1,p.y/h,layout.flow)
 }
 if(currentEvent.changes.none{it.pressed})return@awaitEachGesture
 var ratio=1f
 var multi=false
 val beganWide=wide
 do{
 val event=awaitPointerEvent(PointerEventPass.Initial)
 val fan=edge
 if(fan!=null&&!fan.released){
 val pt=event.changes.firstOrNull{it.id==grip.id}
 if(event.changes.size>1||pt==null){
 fan.cancelled=true;fan.released=true
 }else{
 fan.move(pt.position.y.coerceIn(0f,h.toFloat())/h,layout.lines.lastIndex,handling,pt.uptimeMillis)
 if(!pt.pressed){
 if(fan.moved)fan.released=true else{edge=null;desk="Fan"}
 }
 }
 event.changes.forEach{it.consume()}
 continue
 }
 if(event.changes.count{it.pressed}>1&&!busy&&opened&&!leaving&&edge==null){
 multi=true
 if(beganWide){
 val focus=event.calculateCentroid(useCurrent=false)
 if(focus!=androidx.compose.ui.geometry.Offset.Unspecified){
 val pan=event.calculatePan()
 camera=camera.transform(w.toFloat(),h.toFloat(),focus.x,focus.y,pan.x,pan.y,event.calculateZoom(),fit,span/(2f*w))
 }
 }else{
 ratio*=event.calculateZoom()
 if(ratio<.86f){camera=SpreadCamera();wide=true}
 }
 }
 if(multi)event.changes.forEach{it.consume()}
 }while(event.changes.any{it.pressed})
 }
 }.pointerInput(layout){
 detectTapGestures{p->if(opened&&!leaving&&!writing&&!busy&&edge==null&&desk.isBlank()){
 if(wide&&p.x in w*.32f..w*.68f)return@detectTapGestures else if(tools)dismissSettings() else if(p.x in w*.32f..w*.68f)tools=true
 else{dir=if(p.x>w*.5f)1 else -1;anchor=if(wide)spreadGrip(camera.localY(p.y,h.toFloat()),h.toFloat(),fit) else if(p.y>h/2)h.toFloat() else 0f;angle=if(wide)0f else if(p.y>h/2).42f else -.42f;settle(true)}
 }}
 }.pointerInput(layout){
 var startX=0f
 var startY=0f
 var tracking=false
 var directionLocked=false
 val velocity=androidx.compose.ui.input.pointer.util.VelocityTracker()
 detectDragGestures(onDragStart={p->
 tracking=edge==null&&!busy&&!tools&&!writing&&!leaving&&desk.isBlank()&&opened
 directionLocked=false
 if(tracking){
 velocity.resetTracking()
 dir=if(p.x>w/2)1 else -1
 startX=if(wide)down.x else p.x;startY=if(wide)down.y else p.y
 anchor=if(wide)spreadGrip(camera.localY(startY,h.toFloat()),h.toFloat(),fit) else if(p.y<h/2)0f else h.toFloat()
 angle=0f
 }
 },onDragEnd={
 if(tracking&&!busy&&directionLocked){
 val speed=-dir*velocity.calculateVelocity().x/density
 settle(commitTurn(if(wide)progress else progress*2*cos(angle),speed),speed)
 }
 },onDragCancel={if(tracking&&!busy)settle(false)}){change,_->
 if(tracking&&!busy){
 velocity.addPosition(change.uptimeMillis,change.position)
 if(!directionLocked){
 val motion=startX-change.position.x
 if(abs(motion)<3*density)return@detectDragGestures
 dir=if(motion>0f)1 else -1
 directionLocked=true
 }
 val dx=max(0f,(startX-change.position.x)*dir-2*density)
 if(wide){
 progress=(dx/span).coerceIn(0f,.995f)
 angle=((change.position.y-startY)/(fit*h*camera.scale)).coerceIn(-.42f,.42f)
 change.consume()
 return@detectDragGestures
 }
 val dy=if(anchor==0f)min(0f,startY-change.position.y) else max(0f,startY-change.position.y)
 val cornerWeight=(abs(startY/h-.5f)*2).coerceIn(0f,1f)
 val sense=if(anchor==0f)-1f else 1f
 val curl=(.22f+.12f*cornerWeight)*(1f-.54f*(dx/w).coerceIn(0f,1f))
 val manual=atan2(dy,max(dx,36*density))
 angle=(manual*(.48f+.52f*cornerWeight)+sense*curl*(1f-abs(manual).coerceIn(0f,1f))).coerceIn(-.82f,.82f)
 progress=(dx/(2*w*cos(angle))).coerceIn(0f,.7f)
 change.consume()
 }
 }
 }){
 b.optJSONArray("marks");stock;strength
 val canvas=drawContext.canvas.nativeCanvas
 if(overview.value>0f){
 val view=camera
 val blend=overview.value.coerceIn(0f,1f)
 val zoom=1f+(view.scale-1f)*blend
 canvas.save()
 canvas.translate(view.x*blend,view.y*blend)
 canvas.scale(zoom,zoom,w*.5f,h*.5f)
 layout.spread(canvas,i,overview.value.coerceIn(0f,1f),dir,progress,angle,anchor,b,spreadLamp.value,trailing,w)
 canvas.restore()
 }
 else layout.paint(canvas,i,dir,progress,angle,anchor)
 }
 // Ink uses page coordinates. Insets apply only to controls.
 if(writing)Stationery(updateBook,b,mapping,dark){writing=false}
 Box(Modifier.fillMaxSize().windowInsetsPadding(bars)){
 if(online!=null&&layout.partial&&i>=layout.lines.lastIndex-1&&opened&&!tools&&online.error.isEmpty()){
  LinearProgressIndicator(Modifier.align(Alignment.TopCenter).width(84.dp).padding(top=6.dp),color=muted,trackColor=Color.Transparent)
 }
 if(!writing&&wide){
 TextButton({exitSpread()},Modifier.align(Alignment.BottomCenter).background(Color(0xcc151515),RoundedCornerShape(24.dp))){Text("Return to page",color=Color.White)}
 }else if(!tools&&!writing){
 if(showButtons && related.isNotEmpty()){
 Box(controls.align(Alignment.CenterEnd).size(42.dp,74.dp).systemGestureExclusion().pointerInput(related){detectHorizontalDragGestures{change,dx->if(dx<0){change.consume();desk="Margins"}}}.clickable{desk="Margins"},contentAlignment=Alignment.CenterEnd){
 Box(Modifier.padding(end=4.dp).size(6.dp,44.dp).background(Color(layout.ink).copy(alpha=.34f),RoundedCornerShape(4.dp)))
 }
 }
 if(showButtons){
 TextButton({writing=true},controls.align(Alignment.BottomCenter).offset(x=(-78).dp)){Text("Mark",color=Color(layout.ink))}
 }
 for(corner in listOf(Alignment.TopStart,Alignment.TopEnd,Alignment.BottomStart,Alignment.BottomEnd)){
 Box(Modifier.align(corner).size(40.dp,62.dp).systemGestureExclusion())
 }
 if(showButtons)TextButton({tools=true},controls.align(Alignment.BottomCenter).offset(x=70.dp)){Text("Aa",color=Color(layout.ink))}
 }
 AnimatedVisibility(tools,Modifier.align(Alignment.BottomCenter),
 enter=EnterTransition.None,exit=ExitTransition.None){
 Box(Modifier.fillMaxSize(),contentAlignment=Alignment.BottomCenter){
 Box(Modifier.matchParentSize().clickable(interactionSource=null,indication=null){dismissSettings()})
 Surface(Modifier.widthIn(max=600.dp).fillMaxWidth().fillMaxHeight(.74f).animateEnterExit(enter=slideInVertically(tween(ms)){it},exit=slideOutVertically(tween(ms)){it}).pullDown{dismissSettings()},color=bg,shape=RoundedCornerShape(topStart=20.dp,topEnd=20.dp)){
 Column(Modifier.padding(horizontal=18.dp)){
 Row(Modifier.fillMaxWidth().sheetHandle{dismissSettings()},verticalAlignment=Alignment.CenterVertically){
 Title("Reading settings",21,Modifier.weight(1f));CloseButton{dismissSettings()}
 }
 Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom=18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
 Disclosure("Page tools & folds"){
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Action("Open spread"){dismissSettings();camera=SpreadCamera();wide=true}
 Action("Fan pages"){dismissSettings();desk="Fan"}
 Action("Slip"){dismissSettings();desk="Slip"}
 if(!layout.partial&&i==layout.lines.lastIndex)Action("Finish"){dismissSettings();desk="Last page"}
 }
 Hint("Hold an edge and slide up or down to browse. Release to open. Pull a margin mark for related notes.")
 val folds=b.optJSONArray("folds")?.strings().orEmpty().mapNotNull{it.toIntOrNull()}
 val here=folds.firstOrNull{it in mapping.start until mapping.end}
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Action(if(here==null)"Fold corner" else "Unfold"){
 updateBook(b.with("folds" to JSONArray(if(here==null)folds+mapping.start else folds-here)));dismissSettings()
 }
 for(pos in folds.sorted().distinct().filter{it>=0}){
 val target=layout.lines.indexOfLast{layout.block.getLineStart(it)<=pos}.coerceAtLeast(0)
 Action("Fold"+" · "+(target+1)){
 i=target;updateBook(b.with("paperIndex" to i,"paperOffset" to pos));dismissSettings()
 }
 }
 }

 }
 if(online!=null)Hint("Online · Marks, folds and progress last until you close the book.")
 if(layout.partial&&online==null)Hint("Calculating page count...") else if(layout.lines.size>1){
 var target by remember(layout,i){mutableFloatStateOf(i.toFloat())}
 Hint("Page "+(target.roundToInt()+1)+" of "+layout.lines.size+if(layout.partial)" loaded" else "")
 Slider(target,{target=it},valueRange=0f..layout.lines.lastIndex.toFloat(),onValueChangeFinished={
 i=target.roundToInt()
 updateBook(latest.with("progressText" to (i+1.0)/layout.lines.size,"turns" to latest.optInt("turns")+1,"paperIndex" to i,"paperOffset" to layout.block.getLineStart(layout.lines[i])))
 })
 }
 Row(verticalAlignment=Alignment.CenterVertically){
 Text("Text size",Modifier.weight(1f))
 Text(size.toString())
 TextButton({size=17},enabled=size!=17){Text("Default")}
 }
 val sampleLine=remember(text,tools){
  val offset=mapping.start.coerceIn(0,text.length)
  text.substring(offset,min(text.length,offset+180)).trim().replace(Regex("""\s+""")," ")
 }
 val previewSize=with(LocalDensity.current){size.dp.toSp()}
 Box(Modifier.fillMaxWidth().height(62.dp).background(Color(layout.paper),RoundedCornerShape(10.dp)).padding(horizontal=12.dp),contentAlignment=Alignment.CenterStart){
  Text(sampleLine,fontFamily=serif,fontSize=previewSize,color=Color(layout.ink),maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
 }
 Row(verticalAlignment=Alignment.CenterVertically){
 TextButton({size=max(14,size-1)},enabled=size>14){Text("A−")}
 Slider(size.toFloat(),{size=it.roundToInt()},Modifier.weight(1f),valueRange=14f..32f,steps=17,
  colors=SliderDefaults.colors(inactiveTrackColor=card,inactiveTickColor=muted))
 TextButton({size=min(32,size+1)},enabled=size<32){Text("A+")}
 }
 Row(verticalAlignment=Alignment.CenterVertically){
 Text("Dark paper",Modifier.weight(1f))
 Switch(dark,{dark=it})
 }
 Disclosure("Paper & spacing"){
 PaperControls(stock,strength,dark,wearOf(b),art.font){kind,amount->
 stock=kind;strength=amount
 }
 Hint("Line spacing");Slider(spacing,{spacing=it},valueRange=1.05f..1.65f)
 Hint("Margins");Slider(margins.toFloat(),{margins=it.toInt()},valueRange=12f..46f)
 TextButton({size=17;spacing=1.15f;margins=20}){Text("Reset text layout")}
 }
 TextButton({dismissSettings();leaving=true}){Text("Close book")}
 }
 }
 }
 }
 }
 AnimatedVisibility(opened&&desk.isNotBlank(),enter=EnterTransition.None,exit=ExitTransition.None){
 val mode=desk.ifBlank{deskTitle}
 var letter by remember(mode){mutableStateOf(b.str("lastLetter"))}
 Box(Modifier.fillMaxSize(),contentAlignment=Alignment.BottomCenter){
 Box(Modifier.matchParentSize().clickable(interactionSource=null,indication=null){desk=""})
 Surface(Modifier.widthIn(max=600.dp).fillMaxWidth().heightIn(max=this@BoxWithConstraints.maxHeight*.75f).animateEnterExit(enter=slideInVertically(tween(ms)){it},exit=slideOutVertically(tween(ms)){it}).imePadding().pullDown{desk=""},color=bg,shape=RoundedCornerShape(topStart=22.dp,topEnd=22.dp)){
 Column(Modifier.padding(horizontal=18.dp)){
 Row(Modifier.fillMaxWidth().sheetHandle{desk=""},verticalAlignment=Alignment.CenterVertically){
 Title(when(mode){"Fan"->"Page fan";"Slip"->"Reading slip";"Last page"->"The last page";else->"Connections"},21,Modifier.weight(1f))
 CloseButton{desk=""}
 }
 Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom=18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 when(mode){
 "Fan"->PageFan(layout,i,b){jump(it);desk=""}
 "Slip"->{
 Hint("Page "+(i+1)+" of "+layout.lines.size)
 ReturnSlip(b.with("lastOpened" to previous.ifBlank{"Today"}),b.str("lastLetter").ifBlank{entries.firstOrNull{it.book==b.id()}?.text?:section}){note->
 updateBook(latest.with("slipNote" to note));desk=""
 }
 }
 "Last page"->{
 Title(b.str("title"),26)
 Field("A note to your future self (optional)",letter){letter=it}
 Action(if(online==null)"Finish and return to shelf" else "Finish and return to search"){
 val today=LocalDate.now().toString()
 val final=latest.recordReadingDay().with("lastLetter" to letter,"finished" to today,"status" to states[2],"progressText" to 1.0,"page" to latest.optInt("total"))
 updateBook(final)
 desk="";bridge.ending=true;leaving=true
 }
 }
 else->MarginPages(related)
 }
 }
 }
 }
 }
 }
 }
 edge?.let{fan->
 EdgeLeaves(layout,fan,ms,{jump(it)},{edge=null})
 }
 if(!opened){
 BookEntrance(b,bridge,layout,i)
 Box(Modifier.fillMaxSize().clickable(interactionSource=null,indication=null){})
 }

}
}
}


@Composable private fun PaperControls(stock:String,strength:Int,dark:Boolean,wear:Float,
 font:android.graphics.Typeface,apply:(String,Int)->Unit){
 val density=LocalDensity.current.density
 var draft by remember(strength){mutableIntStateOf(strength)}
 val sample=remember(stock,dark,density){PaperStock.brush(37,density,dark,stock,100)}
 val color=PaperStock.tone(stock,dark,wear)
 Hint("Paper")
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)){
 for(kind in PaperStock.types){
 FilterChip(selected=kind==stock,onClick={apply(kind,draft)},label={Text(kind)})
 }
 }
 Canvas(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(12.dp))){
 val c=drawContext.canvas.nativeCanvas
 c.drawColor(color)
 sample.alpha=PaperStock.opacity(draft,dark)
 c.drawRect(0f,0f,size.width,size.height,sample)
 val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{
 typeface=font;textSize=19*density;textAlign=Paint.Align.CENTER
 this.color=if(dark)android.graphics.Color.WHITE else 0xff202020.toInt()
 }
 c.drawText("A page of your own",size.width/2,(size.height-pen.ascent()-pen.descent())/2,pen)
 }
 Hint("Texture  ·  "+if(draft==0)"Off" else "$draft%")
 Slider(draft.toFloat(),{draft=it.roundToInt()},valueRange=0f..100f,onValueChangeFinished={apply(stock,draft)})
}
