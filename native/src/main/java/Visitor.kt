package app.q04ti.shelf.compose

import android.graphics.*
import kotlin.math.*

internal data class Habitat(val pot:Place,val neighbor:Place?,val lower:Boolean,val tilt:Float,val decor:Place?,val edge:Float)

internal class Perch{
 var x=0f;var y=0f;var pitch=0f;var length=0f
}

internal class Visitor(private val home:Habitat,private val seed:Int){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 private val wing=Path().apply{
  moveTo(0f,0f);cubicTo(2f,-7f,11f,-13f,13f,-10f)
  cubicTo(14f,-6f,10f,-1f,8f,0f);cubicTo(13f,7f,4f,11f,0f,3f);close()
 }
 private val box=RectF()
 private val amber=RadialGradient(5f,-2f,11f,0xffffc462.toInt(),0xffa34314.toInt(),Shader.TileMode.CLAMP)
 private val shell=RadialGradient(-2f,-2f,9f,0xfffd6c39.toInt(),0xff7e120a.toInt(),Shader.TileMode.CLAMP)
 private val vein=Path().apply{
  for(j in -2..2){moveTo(.4f,0f);quadTo(4f,j*.75f,11f,4.5f*j-1f)}
  moveTo(3f,-1f);quadTo(6f,-4f,5f,-9f)
 }
 private val phase=trait(seed,67)*2.2f
 private val crawlMs=kotlin.random.Random.nextInt(10500,16900)
 val duration get()=when(kind){1->crawlMs;2->if(home.lower)3850 else 2700;else->path.duration}
 fun shoot(c:Canvas,h:Float,days:Float,leaf:Bitmap){
  val pot=home.pot
  val k=h/pot.height
  val start=pot.width*.49f*k
  val obstacle=home.decor
  val dir=if(obstacle!=null){if(obstacle.x<pot.x)-1f else 1f}
   else if(pot.x+pot.width*.5f<home.edge*.5f)1f else -1f
  val edge=if(dir>0f)obstacle?.x?:home.edge else obstacle?.let{it.x+it.width}?:15f
  val room=(abs((edge-pot.x)*k-start)/h-.06f).coerceAtLeast(.23f)
  // Arc positions stay fixed as new tissue is added at the tip.
  val reach=min(room+.85f,days*(.078f+.013f*trait(seed,91)))
  val steps=ceil(reach/.046f).toInt()
  var x=start
  var y=h*.65f
  var bud=.19f
  var node=0
  for(i in 1..steps){
   val arc=min(reach,i*.046f)
   val wrap=max(0f,arc-room)
   val nx=start+dir*h*(min(arc,room)+.048f*sin(wrap*8))
   val ny=h*(.65f+.36f*openingStep(arc,0f,.42f)+.028f*sin(arc*10+phase)*openingStep(arc,0f,.45f)-wrap*.76f)
   p.color=0x42000000;p.strokeWidth=h*.017f;c.drawLine(x,y+h*.018f,nx,ny+h*.018f,p)
   p.color=0xff435421.toInt();p.strokeWidth=h*(.006f+.009f*openingStep(reach-arc,0f,.45f));c.drawLine(x,y,nx,ny,p)
   p.color=0xff9ba75b.toInt();p.strokeWidth=h*.003f;c.drawLine(x,y,nx,ny,p)
   if(arc>=bud){
    val side=if(node%2==0)1f else -1f
    val age=openingStep(reach-bud,0f,.22f)
    val len=h*(.06f+.16f*age)*(1+.19f*trait(seed,90+node))
    val px=nx+dir*len*.17f
    val py=ny+side*len*.26f
    p.color=0xff6b7730.toInt();p.strokeWidth=h*.009f;c.drawLine(nx,ny,px,py,p)
    c.save();c.translate(px,py);c.rotate(dir*(if(side>0)-38f else -128f)+22*trait(seed,node+67))
    val width=len*(.19f+.24f*age)
    box.set(-width,0f,width,len)
    p.color=Color.WHITE;c.drawBitmap(leaf,null,box,p);c.restore()
    bud+=.235f+.045f*trait(seed,node+43);node++
   }
   x=nx;y=ny
  }
  p.color=0xff9ca943.toInt()
  c.drawOval(x-h*.015f,y-h*.012f,x+h*.015f,y+h*.012f,p)
 }
 private var path=ButterflyFlight(seed,home.edge/home.pot.height)
 private var kind=-1
 private val sign=if(seed%2==0)1f else -1f
 val falling get()=kind==2
 private var leafIndex=0
 private var route=0f
 fun next(drop:Boolean,index:Int){
  leafIndex=index
  route=kotlin.random.Random.nextFloat()*6.283185f
  kind=if(drop&&kotlin.random.Random.nextFloat()<.25f)2 else 0
  if(kind==0)path=ButterflyFlight(kotlin.random.Random.nextInt(),home.edge/home.pot.height)
 }
 var alert=false
  private set
 private var lastX=Float.NaN
 private var lastY=0f
 private var lastTurn=0f
 private var escape=false
 private var fromX=0f
 private var fromY=0f
 private var fromTurn=0f
 private var beatOffset=0f
 fun near(x:Float,y:Float){
  if(kind==0 && hypot(x-lastX,y-lastY)<32f)alert=true
 }
 fun startle(elapsed:Long):Long{
  if(kind!=0 || !lastX.isFinite() || elapsed>=path.departure*duration)return 0L
  escape=true
  fromX=lastX
  fromY=lastY
  fromTurn=lastTurn
  val skip=(path.departure*duration).toLong()-elapsed
  beatOffset=skip*.001f
  return skip
 }
 fun visitBook(){
  route=kotlin.random.Random.nextFloat()*6.283185f
  kind=1
 }
 fun deflection(t:Float):Float{
  if(kind!=0||t<path.arrival)return 0f
  val seconds=path.duration*.001f
  fun response(age:Float):Float{
   if(age<=0f)return 0f
   return 1f-exp(-5.8f*age)*(cos(16f*age)+.3625f*sin(16f*age))
  }
  return 6.4f*(response((t-path.arrival)*seconds)-response((t-path.departure)*seconds))
 }
 fun draw(c:Canvas,x:Float,y:Float,pitch:Float,length:Float,t:Float,h:Float,image:Bitmap){
  p.strokeWidth=.56f
  val a=pitch*.017453293f
  val u=x-length*.56f*sin(a)
  val v=y+length*.56f*cos(a)
  val fade=1f
  c.save()
  when(kind){
   0->{
    val k=1f/home.pot.height
    val left=-(home.pot.x+18)*k-.4f-u/h
    val right=(home.edge-home.pot.x+38)*k+.4f-u/h
    val d=path.distance(t)
    val seconds=t*path.duration*.001f-beatOffset
    val since=(t-path.departure)*path.duration*.001f
    val air=if(escape)openingStep(since,0f,.11f) else openingStep(d,0f,.097f)
    val beat=seconds*39f+2.2f*sin(seconds*4+path.rhythm)+.6f*sin(seconds*9)
    val dx=path.x(t+.008f,left,right)-path.x(t-.008f,left,right)
    val dy=path.y(t+.008f)-path.y(t-.008f)
    val bank=(dx*9f).coerceIn(-1f,1f)
    var flightX=u+h*path.x(t,left,right)
    var flightY=v+h*(path.y(t)+.012f*air*sin(beat)-.046f*(1-air))
    var turn=(if(home.neighbor!=null && length==0f)home.tilt else path.restAngle)*(1-air)+air*atan2(dx,.052f-dy*.42f)*49f
    if(escape){
     // Take off from the last rendered point, even mid-approach.
     val release=openingStep(since,0f,.23f)
     val out=openingStep(d,0f,1f)
     val sx=(fromX-home.pot.x)*k*h
     val sy=(fromY-home.pot.y)*k*h
     flightX+=(sx-u)*(1-out)
     flightY+=(sy-v+.046f*h)*(1-out)-h*.20f*release*(1-out)
     turn+= (fromTurn-turn)*(1-release)
    }
    lastX=home.pot.x+flightX/h/k
    lastY=home.pot.y+flightY/h/k
    lastTurn=turn
    c.translate(flightX,flightY)
    c.rotate(turn)
    val scale=h*(.0108f+.0012f*air)
    c.scale(scale,scale)
    p.color=0x33000000;p.alpha=(54*(1-air)).toInt();c.drawOval(-5f,1f,6f,7f,p)
    val glide=openingStep(sin(seconds*4.5f+phase),.51f,.97f)*openingStep(d,.19f,.4f)
    val fold=(.61f+.57f*sin(beat))*(1-glide)*air+glide*.22f+(.74f+.37f*sin(seconds*3+phase))*(1-air)
    for(i in -1..1 step 2){
     val opening=(fold+i*.115f*bank).coerceIn(.07f,1.36f)
     val span=cos(opening)
     val rise=sin(opening)
     c.save()
     c.scale(i*span,1f)
     c.skew(0f,-rise*.43f)
     c.rotate(-8f*rise)
     p.color=0xff422711.toInt()
     c.drawOval(1f,-1f,8f,8f,p)
     p.color=0xffc47526.toInt()
     c.drawOval(2f,0f,7f,6.8f,p)
     p.color=0xff2c2119.toInt();p.alpha=(255*fade).toInt();c.drawPath(wing,p)
     c.scale(.81f,.82f);p.shader=amber;p.alpha=(252-85*rise).toInt();c.drawPath(wing,p);p.shader=null
     p.color=0xff573019.toInt();p.alpha=(220*fade).toInt();p.strokeWidth=.48f
     c.save();c.clipPath(wing);p.style=Paint.Style.STROKE;c.drawPath(vein,p);p.style=Paint.Style.FILL;c.restore()
     p.color=0xfff6e4bc.toInt();p.alpha=(244*fade).toInt()
     for(j in 0..3)c.drawCircle(14f-j,-10f+2*j,.65f,p)
     c.restore()
    }
    p.color=0xff211b14.toInt();p.alpha=(255*fade).toInt();c.drawOval(-.9f,-4f,.9f,5f,p)
    p.strokeWidth=.42f
    for(i in -1..1 step 2){
     c.drawLine(0f,-3f,i*2f,-7f,p)
     if(air<.95f)for(j in -1..1)c.drawLine(0f,j*2f,i*(1-air)*3f,j*2f+2.2f,p)
    }
   }
   1->{
    val b=home.neighbor!!
    val k=h/home.pot.height
    val pause=.27f+.07f*sin(route)
    val progress=.34f*openingStep(t,0f,pause)+.28f*openingStep(t,pause+.08f,.64f)+.38f*openingStep(t,.71f,1f)
    c.translate((b.x+b.width*.5f-home.pot.x)*k,(b.y+b.height-home.pot.y)*k)
    c.rotate(home.tilt)
    if(cos(route)<0f){c.translate(0f,-b.height*k);c.rotate(180f)}
    val scale=min(h*.0072f,k*b.width/21f)
    val run=b.height*k
    val margin=scale*14f
    c.clipRect(-b.width*k*.5f,-run,b.width*k*.5f,0f)
    val walk=progress*run/scale*.76f+phase
    val gaitPhase=progress*13f+route
    val span=min(b.width*k*.27f,(b.width*k*.5f-8*scale).coerceAtLeast(0f))
    val sideways=span*(.74f*sin(gaitPhase)+.2f*sin(gaitPhase*2.2f))
    val slope=span*(.74f*cos(gaitPhase)+.44f*cos(gaitPhase*2.2f))*13f
    val rest=openingStep(t,pause-.03f,pause+.025f)*(1-openingStep(t,pause+.055f,pause+.10f))
    val pitchOver=openingStep(progress,.86f,1f)
    c.translate(sideways,margin-(run+margin*2)*progress)
    c.scale(scale,scale*(1-.42f*pitchOver))
    c.rotate(atan2(slope,run+margin*2)*57.29578f+2*sin(walk)+rest*18*sin(t*54))
    p.color=Color.BLACK;p.alpha=(70*fade).toInt();c.drawOval(-5f,-5f,8f,10f,p)
    p.color=0xff241913.toInt();p.alpha=(255*fade).toInt();p.strokeWidth=.96f
    for(i in -1..1 step 2)for(j in -1..1){
     val gait=sin(walk+j*PI.toFloat())*i
     val knee=j*4f+gait*1.25f
     c.drawLine(i*2f,j*3f,i*5f,knee,p)
     c.drawLine(i*5f,knee,i*(7.4f+.7f*gait),j*5f+gait*2,p)
    }
    for(i in -1..1 step 2)c.drawLine(i*2f,-6f,i*4f+sin(t*32),-10f,p)
    c.drawOval(-4f,-8f,4f,-2f,p);c.drawOval(-6f,-6f,6f,8f,p)
    p.shader=shell;p.alpha=(255*fade).toInt();c.drawOval(-5f,-5f,5f,7f,p);p.shader=null
    p.color=0xff271c16.toInt();p.alpha=(255*fade).toInt();c.drawLine(0f,-5f,0f,7f,p)
    for(i in -1..1 step 2)for(j in 0..1)c.drawCircle(i*2.8f,j*5f-2,1.25f,p)
    p.color=Color.WHITE;p.alpha=(140*fade).toInt();c.drawCircle(-2f,-3f,1.3f,p)
   }
   else->{
    val f=(t/.83f).coerceAtMost(1f)
    val floor=home.floorY(h)
    val target=home.landingX(leafIndex,h,seed)
    if(f>=1f){
     restingLeaf(c,p,box,image,target,floor,h,leafIndex)
    }else{
     val settle=openingStep(f,.77f,1f)
     val flutter=f*(13f+phase)
     val travel=f*f*(2f-f)
     val along=u+(target-u)*travel+h*.19f*sin(flutter)*sin(PI.toFloat()*f)
     val drop=v+(floor-v)*travel
     p.color=Color.BLACK;p.alpha=(89*settle).toInt()
     c.drawOval(along-h*.125f,floor-h*.01f,along+h*.125f,floor+h*.032f,p)
     c.translate(along,drop)
     c.scale(1f,1f-.56f*settle)
     c.rotate((pitch+55*sin(flutter))*(1-settle)+settle*(76f+leafIndex*19))
     val half=h*.13f
     val width=h*.111f*(.68f+.32f*cos(flutter*2)*(1-settle)+.32f*settle)
     p.color=Color.WHITE
     box.set(-width,-half,width,half)
     c.drawBitmap(image,null,box,p)
    }
   }
  }
  c.restore()
 }
}
