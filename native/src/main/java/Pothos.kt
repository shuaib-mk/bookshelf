package app.q04ti.shelf.compose

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.nativeCanvas
import kotlinx.coroutines.*


import kotlinx.coroutines.flow.first
import androidx.compose.animation.core.*
import kotlin.math.*


internal fun bloomAt(seed:Int,branch:Int,node:Int,age:Float):Float {
 val first=if(branch==0)8 else 3
 if(node<first || (node-first)!=Math.floorMod(seed+branch*31,3))return 0f
 return openingStep(age,2f,5f)
}

private fun android.graphics.Canvas.blossom(p:Paint,h:Float,open:Float){
 val radius=h*.075f*sqrt(open)
 val spread=openingStep(open,.18f,.94f)
 p.strokeWidth=h*.009f
 p.color=0xff728641.toInt()
 drawLine(0f,0f,-radius*1.5f,radius,p)
 translate(-radius*1.5f,radius)
 drawCircle(0f,0f,radius*.42f,p)
 for(j in 0..4){
  rotate(72f)
  p.color=if(j%2==0)0xfffdfaf0.toInt() else 0xffe6e6d3.toInt()
  val width=radius*(.19f+.18f*spread)
  drawOval(-width,-radius*(.43f+.57f*spread),width,0f,p)
 }
 p.color=0xffe6b653.toInt()
 drawCircle(0f,0f,radius*.24f*spread,p)
}

// Distances are in units of pot height. Each node keeps its position as
// the tip grows. Shorten the supported part when it reaches a side wall.
internal class Runner(val side:Int,room:Float,drop:Float=10f,val seed:Int=0){
 private val phase=trait(seed,2+side)*3.14f
 private val wave=trait(seed,5+side)
 val handed=if(trait(seed,8+side)<0f)-1f else 1f
 val fork=(if(side==0)12 else if(side<0)7 else 5)+(trait(seed,11+side)*3).roundToInt()
 private val startNode=if(side==0)0f else (12f+side*(if(seed==0)2f else 3.8f*trait(seed,15))+trait(seed,16+side)*1.8f)
 private val rate=(if(side<0).94f else .85f)*(1f+.16f*wave)
 val run=((room-.41f)/.153f).coerceIn(0f,(if(side<0)10.3f else 6.35f)+2.9f*wave)
 val airborneAngles=FloatArray(38){i->
  if(side==0).27f*sin(i*1.34f+phase)+(.47f+.16f*wave)*sin(i*(.52f+.11f*wave)+phase)
  else side*(.94f*exp(-i*.23f)+.32f*sin(i*.76f+phase))
 }
 val supported=if(side==0)0 else (run+3).toInt()
 val angles=if(side==0)airborneAngles.copyOf() else FloatArray(38){i->
 val start=if(side<0).62f else .48f
 val horizontal=1.48f+.22f*sin(i*1.41f+side+phase)
 val along=start+(horizontal-start)*openingStep(i.toFloat(),2f,4f)
 val fall=openingStep(i.toFloat(),2f+run,4f+run)
 side*(along*(1f-fall)+fall*(.24f*sin(i*.85f+phase)+.16f*sin(i*.42f+wave)))
 }
 init{
 // Find the next shelf from the accumulated vertical arc, not the node
 // index. Guide the tip across the lip and release it back into gravity.
 if(side==0&&drop<6f){
 var y=.545f
 val direction=if(room<0f)-1f else 1f
 var x=0f
 var caught=false
 var remaining=0f
 for(i in angles.indices){
 if(!caught&&y>=1f+drop-.03f){
 caught=true
 remaining=min(1.08f+.38f*wave,(abs(room)-direction*x-.26f).coerceAtLeast(0f))
 }
 if(remaining>0f){
 val blend=(remaining/.22f).coerceAtMost(1f)
 angles[i]=angles[i]*(1-blend)+direction*(1.49f+.16f*sin(i*1.3f+phase))*blend
 remaining-=.153f
 }
 x+=.153f*sin(angles[i]);y+=.153f*cos(angles[i])
 }
 }
 }
 fun nodes(total:Float)=if(side==0)total else ((total-startNode)*rate).coerceAtLeast(0f)
}
private val leader=Runner(0,0f)
// Sample the undisturbed centreline so deflection cannot switch its own
// collision off. Convert the required clearance into a joint angle.
internal data class VineLoad(val angle:Float=0f,val joint:Int=0,val anchor:Float=0f)
private val still=VineLoad()
internal fun vinePush(pot:Place,book:Place?,length:Float=10f)=vineContact(pot,book,length).angle
internal fun vineContact(pot:Place,book:Place?,length:Float,pressure:Float=1f,runner:Runner=leader):VineLoad{
 if(book==null)return still
 val h=pot.height.coerceAtLeast(1f)
 val root=pot.x+pot.width*.49f
 val start=pot.y+h*.545f
 if(book.y+book.height<pot.y+h-3f||book.y>start+h*(.153f*length+.28f))return still
 var x=root
 var y=start
 var push=0f;var joint=0
 var direction=1f
 for(i in runner.angles.indices){
 val part=(length-i).coerceIn(0f,1f)
 if(part==0f||y>book.y+book.height)break
 val reach=h*(.31f-.010f*min(i,10))*part
 if(i>=runner.supported&&y+reach>=book.y&&x+reach>=book.x&&x-reach<=book.x+book.width){
 val sign=if(book.x+book.width*.5f>(if(runner.side==0)root else x))-1f else 1f
 val dx=if(sign<0)x-book.x+reach else book.x+book.width-x+reach
 val force=asin((dx/max(h*.46f,y-start)).coerceIn(0f,.86f))
 if(force>push){push=force;joint=i;direction=sign}
 }
 x+=h*.153f*part*sin(runner.angles[i])
 y+=h*.153f*part*cos(runner.angles[i])
 }
 return if(push==0f)still else VineLoad(direction*push*pressure,max(1,joint))
}

// Joint angles preserve stem length through sudden reversals.
internal class Tendril{
 val bend=FloatArray(38)
 val flutter=FloatArray(38)
 private val speed=FloatArray(38)
 private val twist=FloatArray(38)
 private var anchor=0f

 // The stem hangs freely below the contact point.
 private fun rest(load:VineLoad,i:Int):Float{
 val n=load.joint
 if(n==0)return load.angle
 val span=min(9f,n.toFloat())
 val u=((n-i-.5f)/span).coerceIn(0f,1f)
 val force=load.angle*n/span
 return (force*(.32f+.98f*sin(PI.toFloat()*u))).coerceIn(-1.02f,1.02f)*
   (1f-(i-n+1)*.35f).coerceIn(0f,1f)*((n+1-i)/2f).coerceIn(0f,1f)*
   ((i-n+span+2)*.5f).coerceIn(0f,1f)
 }
 fun snap(load:VineLoad){
 anchor=load.anchor
 for(i in bend.indices)bend[i]=rest(load,i)
 speed.fill(0f);twist.fill(0f);flutter.fill(0f)
 }
 fun step(target:Float,seconds:Float)=step(VineLoad(target),seconds)
 fun step(load:VineLoad,seconds:Float):Boolean{
 val steps=ceil(seconds*120).toInt().coerceIn(1,8)
 val dt=seconds.coerceIn(0f,.06f)/steps
 val shift=(load.anchor-anchor).coerceIn(-.38f,.38f)
 anchor=load.anchor
 var moving=false
 for(i in bend.indices){
 val target=rest(load,i)
 val mass=min(i,14)
 val spring=238f-11f*mass
 val damping=19f-.72f*mass
 // A stationary pot should let the leaves settle.
 speed[i]-=shift*18f/(1f+i*.29f)
 repeat(steps){
 val coupling=if(i==0)0f else (speed[i-1]-speed[i])*6f
 speed[i]+=((target-bend[i])*spring+coupling-damping*speed[i])*dt
 bend[i]+=speed[i]*dt
 twist[i]+=(-flutter[i]*(168f+12f*(i%4))-twist[i]*10f-speed[i]*9f)*dt
 flutter[i]+=twist[i]*dt
 }
 if(abs(bend[i]-target)>.001f||abs(speed[i])>.005f||abs(flutter[i])>.002f||abs(twist[i])>.01f)moving=true
 }
 if(!moving)snap(load)
 return moving
 }
}

// Only one animal or falling leaf can be moving, even across adjacent pots.


@Composable internal fun Pothos(mod:Modifier,plant:Plant,left:Float=1.45f,right:Float=1.3f,drop:Float=10f,seed:Int=0,habitat:Habitat?=null,visiting:State<Boolean>?=null,touch:WildlifeTouch?=null,pile:FallenLeaves?=null,flightArea:Modifier?=null,lift:()->Float={0f},contact:(Runner)->VineLoad){
 val texture=artLocal.current.leafTexture
 val leaf by produceState<Bitmap?>(if(texture.isInitialized())texture.value else null,texture){
 if(value==null)value=withContext(Dispatchers.IO){texture.value}
 }
 val image=leaf?:return
 val runners=remember(left,right,drop,seed){
 val room=if(left>right)-left else right
 listOf(Runner(-1,left,seed=seed),Runner(1,right,seed=seed),Runner(0,room,drop,seed))
 }
 val length=animateFloatAsState(plant.length,tween(if(motionDuration.current==0)0 else 420),label="New growth")
 for(runner in runners)key(runner.side){
 if(runner.side==0||runner.nodes(length.value)>0f)Shoot(mod,plant,runner,length,lift,contact,image,if(runner.side==0)habitat else null,visiting,pile,flightArea,touch)
 }
}
@Composable private fun Shoot(mod:Modifier,plant:Plant,runner:Runner,length:State<Float>,lift:()->Float,contact:(Runner)->VineLoad,image:Bitmap,habitat:Habitat?,visiting:State<Boolean>?,pile:FallenLeaves?,flightArea:Modifier?,touch:WildlifeTouch?){
 val focused=visiting!=null&&habitat!=null
 val visitor=remember(habitat,runner,focused){habitat?.let{Visitor(it,runner.seed).apply{
  if(focused)next(pile?.available()==true,pile?.count?:0)
 }}}
 val clock=if(visitor!=null&&visiting!=null)visitClock(visitor,visiting,touch=touch){
  if(visitor.falling)pile?.change(false)
 }else remember{mutableFloatStateOf(0f)}
 val stem=remember{Tendril()}
 val paint=remember{Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)}
 val rect=remember{RectF()}
 val root=remember{android.graphics.Path()}
 val desired by rememberUpdatedState(contact)
 val reduced=motionDuration.current==0
 var frame by remember{mutableIntStateOf(0)}
 LaunchedEffect(reduced,runner){
 while(true){
 var target=desired(runner)
 if(reduced){stem.snap(target);frame++}
 else{
 var last=0L
 do{
 val now=withFrameNanos{it}
 target=desired(runner)
 val moving=stem.step(target,if(last==0L)1f/90 else (now-last)/1e9f)
 last=now;frame++
 }while(moving)
 }
 snapshotFlow{desired(runner)}.first{it!=target}
 }
 }
 // Android tracks damage inside a drawing node. The pot alone is much
 // narrower than a flight, so use the entire travel region for this node.
 val wide=habitat!=null&&flightArea!=null
 val pose=potPose.current
 val lamp=lampLocal.current
 val perched=remember{Perch()}
 Canvas(if(wide)flightArea!! else mod.roomPart(Part.VINE)){
 frame

 val c=drawContext.canvas.nativeCanvas
 val h=if(wide)habitat!!.pot.height*density else size.height
 if(wide){
  c.save()
  c.translate(habitat!!.pot.x*density,h*1.65f)
 }
 val airborne=lift()
 if(plant.spreading&&plant.shootDays>0f)visitor?.shoot(c,h,plant.shootDays,image)
 val turn=pose?.turn
 val anchor=stemAnchor(if(wide)habitat!!.pot.width*density else size.width,h,
  (turn?.x?:0f)*airborne+lamp.value.tilt*.085f,(turn?.y?:0f)*airborne+lamp.value.elevation*.035f)
 var x=anchor.x
 var y=anchor.y
 for(i in stem.bend.indices){
 val portion=(runner.nodes(length.value)-i).coerceIn(0f,1f)
 if(portion==0f)break
 val support=if(runner.side==0)1f else openingStep(i.toFloat(),runner.supported-2f,runner.supported+1f)
 val delay=.38f*i/38f
 val free=openingStep(airborne,delay,.62f+delay)
 val hanging=runner.airborneAngles[i]
 val angle=stem.bend[i]*(support+(1-support)*free)+runner.angles[i]*(1-free)+hanging*free
 val nextX=x+h*.153f*portion*sin(angle)
 val nextY=y+h*.153f*portion*cos(angle)
 paint.color=0xff344516.toInt();paint.strokeWidth=h*.021f
 c.drawLine(x,y,nextX,nextY,paint)
 paint.color=0xff899346.toInt();paint.strokeWidth=h*.006f
 c.drawLine(x,y,nextX,nextY,paint)
 val side=if(i%2==0)-runner.handed else runner.handed
 val age=runner.nodes(length.value)-i
 val phase=i*2.37f+runner.side*1.7f+runner.seed%29
 val mature=openingStep(age,1f,4f)
 if(i>2&&mature>0f&&sin(phase)>.03f){
 val reach=h*mature*(.068f+.061f*sin(phase))
 val dx=side*reach*.54f
 root.rewind();root.moveTo(x,y)
 root.cubicTo(x+dx,y+reach*.22f,x-dx*.18f,y+reach*.74f,x+dx*.62f,y+reach)
 paint.color=0xff664727.toInt();paint.strokeWidth=h*.009f;c.drawPath(root,paint)
 paint.color=0xffad8752.toInt();paint.strokeWidth=h*.003f;c.drawPath(root,paint)
 }
 val fork=runner.fork
 if(i==fork&&age>3f){
 val count=min(if(runner.side==0)8f else 6f,(age-3f)*.68f)
 var bx=x;var by=y
 val sign=if(runner.side==0)-runner.handed else runner.side.toFloat()
 for(j in 0 until ceil(count).toInt()){
 val part=(count-j).coerceIn(0f,1f)
 val arc=sign*(.93f*exp(-j*.54f)+.34f*sin(phase+j*.99f))+stem.bend[i+j]*.65f
 val nx=bx+h*.135f*part*sin(arc);val ny=by+h*.135f*part*cos(arc)
 paint.color=0xff53622b.toInt();paint.strokeWidth=h*.012f
 c.drawLine(bx,by,nx,ny,paint)
 val size=h*(.195f-.008f*j)*part
 val face=if(j%2==0)1f else -1f
 c.save();c.translate(nx,ny);c.rotate(face*39f-arc*47f+stem.flutter[i+j]*24f)
 c.scale(face,1f);rect.set(-size*.43f,0f,size*.43f,size)
 paint.color=android.graphics.Color.WHITE;c.drawBitmap(image,null,rect,paint);c.restore()
 bx=nx;by=ny
 }
 }
 val length=h*(1f+.12f*sin(phase))*(.31f-.010f*min(i,10))*portion*(if(runner.side==0)1f else .89f+.11f*sin(i*1.4f))
 val swing=stem.flutter[i].coerceIn(-.55f,.55f)*support
 val time=if(visitor!=null&&focused&&i==3)clock.value else 0f
 val pitch=swing*46f+side*(43f+14f*cos(phase)-min(10,i)*2f-22f*(1-plant.moisture))-angle*54f-side*(visitor?.deflection(time)?:0f)
 c.save();c.translate(x,y);c.rotate(pitch)
 c.scale(side*cos(swing),1f)
 rect.set(-length*.42f,0f,length*.42f,length)
 paint.color=android.graphics.Color.WHITE
 c.drawBitmap(image,null,rect,paint)
 if(plant.growing){
  val bloom=bloomAt(runner.seed,runner.side,i,age)
  if(bloom>0f)c.blossom(paint,h,bloom)
 }
 c.restore()
 if(i==3&&wide){
  perched.x=x;perched.y=y;perched.pitch=pitch;perched.length=length
 }
 x=nextX;y=nextY
 }
 if(wide)c.restore()
 }
 if(visitor!=null&&habitat!=null&&flightArea!=null&&focused){
  Canvas(flightArea.zIndex(40f)){
   val t=clock.value
   frame
   if(t>0f&&t<1f&&perched.length>0f){
    val c=drawContext.canvas.nativeCanvas
    val h=habitat.pot.height*density
    c.save()
    c.translate(habitat.pot.x*density,h*1.65f)
    visitor.draw(c,perched.x,perched.y,perched.pitch,perched.length,t,h,image)
    c.restore()
   }
  }
 }
}
