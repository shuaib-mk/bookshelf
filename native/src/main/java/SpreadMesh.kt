package app.q04ti.shelf.compose

import android.graphics.*
import kotlin.math.*

internal data class SpreadCamera(val scale:Float=1f,val x:Float=0f,val y:Float=0f){
 fun localY(screen:Float,h:Float)=(screen-y-h*.5f)/scale+h*.5f
 fun transform(w:Float,h:Float,fx:Float,fy:Float,dx:Float,dy:Float,factor:Float):SpreadCamera{
  if(!factor.isFinite()||factor<=0f)return this
  val next=(scale*factor).coerceIn(1f,4f)
  if(next==1f)return SpreadCamera()
  fun shift(pos:Float,focus:Float,delta:Float,size:Float,half:Float):Float{
   val center=focus-size*.5f
   val limit=size*min((next-1)*.5f,half*next-.12f)
   return (center+delta+(pos-center)*next/scale).coerceIn(-limit,limit)
  }
  return SpreadCamera(next,shift(x,fx,dx,w,.44f),shift(y,fy,dy,h,.22f))
 }
}

// Cubic with the measured release velocity at lift-off and zero velocity
// at contact. Limit the slope so fast flicks cannot overshoot the stack.
internal fun spreadSettle(t:Float,slope:Float):Float =
 t*t*(3f-2f*t)+slope.coerceIn(0f,2.65f)*t*(1f-t)*(1f-t)

// Exact damped spring response for the unheld edge. Time is in seconds.
internal class LeafInertia {
 private var position=0f
 private var velocity=0f
 fun reset(){position=0f;velocity=0f}
 fun follow(target:Float,seconds:Float):Float{
  val dt=seconds.coerceIn(0f,.1f)
  val displacement=position-target
  val decay=exp(-30f*dt)
  val c=cos(22f*dt)
  val s=sin(22f*dt)/22f
  position=target+decay*(displacement*c+(velocity+30f*displacement)*s)
  velocity=decay*(velocity*c-(30f*velocity+1384f*displacement)*s)
  return (position-target).coerceIn(-.11f,.11f)
 }
}

internal fun spreadGrip(screenY:Float,height:Float)=
 ((screenY-height*.28f)/.44f).coerceIn(0f,height)

// Normalized binding-to-edge profile. The hinge stays at zero at every height.
// The paper rises quickly out of the sewing, then flattens over the fore edge.
internal fun arch(u:Float):Float {
 val a=1f-u
 return .121f*(1f-a*a*a)-.086f*u*u
}

// A spread transfers one leaf (two printed sides). Ease the transfer as
// the leaf unloads from one stack and makes contact with the other.
internal fun stackShare(index:Int,target:Int,last:Int,turn:Float,flow:Int):Float{
 val p=turn.coerceIn(0f,1f)
 val f=if(last<=0)0f else ((index+(target-index)*p*p*(3f-2f*p))/last).coerceIn(0f,1f)
 return if(flow<0)1f-f else f
}

// Heights are expressed in page widths. The two stacks share a fixed paper
// budget. A thin stack flexes near the stitching and lies flat at the edge.
internal class StackProfile{
 var stock=0f
  private set
 private var leftBend=0f
 private var rightBend=0f
 private var leftRise=0f
 private var rightRise=0f
 fun set(left:Float,width:Float,soft:Boolean){
  stock=(.025f+.092f*(width/43f).coerceIn(0f,1f))*(if(soft).82f else 1f)
  val stiffness=if(soft).62f else .78f
  leftBend=.15f+stiffness*sqrt(left)
  rightBend=.15f+stiffness*sqrt(1f-left)
  leftRise=left*stock*.55f
  rightRise=(1f-left)*stock*.55f
 }
 fun height(u:Float,side:Int):Float=if(side<0)arch(u)*leftBend+u*leftRise else arch(u)*rightBend+u*rightRise
}

internal fun pageLight(u:Float,side:Int,tilt:Float,amount:Float):Float {
 val grazing=.05f*(1f-u)*(1f-u)+.055f*u*u
 val light=bindingLight(u,side)*(1f-grazing+.032f*side*tilt*(2*u-1))
 return 1f+amount*(light-1f)
}

// Shade in paper coordinates. The free edge
// stays bright even when it crosses the screen centre.
internal fun bindingLight(u:Float,side:Int):Float {
 if(u>=.17f)return 1f
 val shoulder=if(side>0)48f else 36f
 val opacity=if(u<.0408f)153f+(shoulder-153f)*(u/.0408f)
 else shoulder*(.17f-u)/.1292f
 return 1f-opacity/255f
}

// Integrate each horizontal strip over a half cylinder. The straight parts
// preserve the printed scale. Both faces share the tangent at the crest.
internal class SpreadMesh {
 companion object { const val X=32;const val Y=24 }
 val front=FloatArray(2*(X+1)*(Y+1))
 val back=FloatArray(front.size)
 private val shade=IntArray(front.size/2)
 private val verso=IntArray(shade.size)
 private val shadow=FloatArray(4*(Y+1))
 private val shadowColors=IntArray(2*(Y+1))
 private val black by lazy{Bitmap.createBitmap(2,2,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.BLACK)}}

 fun update(w:Float,h:Float,dir:Int,progress:Float,pull:Float,grip:Float,amount:Float=1f,tilt:Float=0f,inertia:Float=0f,profile:StackProfile?=null){
 // Measure the arch along the paper from the sewing, before projection.
 // Both faces inherit one profile and meet at the same material coordinate.
 val lift=4*progress*(1-progress)
 // A single tilted cylinder keeps generators straight. Never vary
 // curvature around an individual fingertip (that cups the sheet).
 val bias=(grip-.5f)*2f
 val pitch=(bias*(.115f+.035f*(1-progress)-.55f*inertia)+.24f*pull).coerceIn(-.22f,.22f)
 val phase=progress+lift*inertia*.22f
 val slope=lift*pitch
 val curl=(.30f+.025f*abs(pull)-.28f*abs(inertia))*lift
 for(j in 0..Y){
 val v=j.toFloat()/Y
 val travel=(phase+slope*(v-.5f)).coerceIn(0f,1f)
 val center=1-travel
 val half=min(min(center,travel),curl)
 val radius=half*(2f/PI.toFloat())
 val start=center-half
 val crest=start+radius
 val tip=2*center-1
 val rise=2*radius
 // Perspective grows with height above the block. Keep the sewn edge
 // stationary and limit the projection by the shorter dimension on tablets.
 // Project the raised sheet towards the viewer. Only the spread has
 // surround space. Retain the original projection in single-page mode.
 val depth=min(w/h,.55f)*rise
 val zoom=depth*.48f
 val flatLens=h*depth*(v-.5f)*(.090f+.048f*bias*(2*v-1f))
 // The camera looks slightly up the book from the foot. A downward
 // pull can steer the corner, but cannot translate the whole leaf.
 val raisedLens=h*depth*((v-.5f)*.48f/(1f-zoom)-.085f+.038f*bias)
 val lens=flatLens+(raisedLens-flatLens)*amount
 val drag=h*rise*(.30f*pull*(1f-amount)+amount*min(w/h,.55f)*.045f*tanh(4f*pull))
 val dy=drag+lens
 val spring=if(progress>.74f)sin((progress-.74f)*24.1661f)*(1-progress)*.047f else 0f
 val drift=w*spring*.32f
 // The receding crease is shared by both faces. Blend the unsupported
 // paper toward the landing stack without moving the sewn edge.
 fun heightAt(u:Float):Float{
  if(profile==null)return arch(u)
  val from=profile.height(u,dir)
  val to=profile.height(u,-dir)
  val mix=travel*travel*(3f-2f*travel)
  return from+(to-from)*mix
 }
 val crown=heightAt(center)
 val edge=j*4
 shadow[edge]=dir*w*tip
 shadow[edge+1]=h*v+dy+drift*tip*tip-w*amount*heightAt(1f)
 // Cast onto the exposed paper outside the free edge. The penumbra
 // widens with elevation and tightens near contact.
 val projected=max(-1f,tip-rise*(.37f+.14f*dir*tilt))
 shadow[edge+2]=dir*w*projected
 shadow[edge+3]=h*v+(drag+lens*(1f-amount))*.82f-w*amount*(profile?.height(abs(projected),if(projected<0)-dir else dir)?:arch(abs(projected)))
 shadowColors[2*j]=((sqrt(rise)*116f).toInt() shl 24)
 shadowColors[2*j+1]=0
 for(k in 0..X){
 val u=k.toFloat()/X
 val rad=if(radius>0f)((u-start)/radius).coerceIn(0f,PI.toFloat()) else 0f
 val x=when{
 u<=start->u
 u>=center+half->2*center-u
 else->start+radius*sin(rad)
 }
 val z=if(radius==0f)0f else .5f*(1-cos(rad))
 val f=j*(X+1)+if(dir>0)k else X-k
 val b=j*(X+1)+if(dir>0)X-k else k
 val fx=if(u<=center)x else crest
 val bx=if(u>=center)x else crest
 // Both sides meet at the same crest. Preserve the supported part and let
 // the unsupported corner spring back over the last quarter of the turn.
 val fy=h*v+dy*min(.5f,z)
 val by=h*v+dy*max(.5f,z)+drift*bx*bx*max(0f,2*z-1f)
 front[f*2]=dir*w*fx
 front[f*2+1]=fy-w*amount*(if(u<center)heightAt(u) else crown)
 back[b*2]=dir*w*bx
 back[b*2+1]=by-w*amount*(if(u>center)heightAt(u) else crown)
 val light=255-(57f-18f*tilt*dir)*sin(rad)*lift
 shade[f]=(light*pageLight(u,dir,tilt,amount)).roundToInt()*0x010101 or -0x1000000
 val reverse=((light-20*lift)*pageLight(u,-dir,tilt,amount)).roundToInt()
 verso[b]=reverse*0x010101 or -0x1000000
 }
 }
 }
 fun draw(canvas:Canvas,face:Bitmap,reverse:Bitmap,pen:Paint){
 canvas.drawBitmapMesh(face,X,Y,front,0,shade,0,pen)
 canvas.drawBitmapMesh(black,1,Y,shadow,0,shadowColors,0,pen)
 canvas.drawBitmapMesh(reverse,X,Y,back,0,verso,0,pen)
 }
}
