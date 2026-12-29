package app.q04ti.shelf.compose

import kotlin.math.*

// Distances in pot heights. The independent approach and departure arcs
// meet the moving perch with zero velocity. No path objects per frame.
internal class ButterflyFlight(private val seed:Int,span:Float){
 private fun sample(i:Int)=trait(seed,i)
 val enterLeft=sample(1)>0
 val exitLeft=sample(2)>0
 val arrival=.35f+.041f*sample(3)
 val departure=.61f+.048f*sample(4)
 val duration=(11900+sample(5)*1400+max(0f,span-4f)*720).toInt().coerceIn(10500,18000)
 val restAngle=sample(6)*29
 val rhythm=sample(7)*3
 private val arcA=sample(8)*2.6f
 private val arcB=sample(9)*2.6f
 private val liftA=.8f+.23f*sample(10)
 private val liftB=.77f+.21f*sample(11)
 fun distance(t:Float)=when{
  t<arrival->(arrival-t)/arrival
  t>departure->(t-departure)/(1-departure)
  else->0f
 }.coerceIn(0f,1f)
 fun x(t:Float,left:Float,right:Float):Float{
  val d=distance(t)
  val inbound=t<arrival
  val edge=if(if(inbound)enterLeft else exitLeft)left else right
  val phase=if(inbound)arcA else arcB
  val envelope=sin(PI.toFloat()*d)*openingStep(d,0f,.21f)
  val excursion=if(inbound).36f*sin(11*d+phase) else .42f*sin(9*d+phase)
  return edge*d*d*(1.46f-.46f*d)+envelope*excursion
 }
 fun y(t:Float):Float{
  val d=distance(t)
  val inbound=t<arrival
  val phase=if(inbound)arcA else arcB
  val rise=if(inbound)liftA else liftB
  val float=sin(d*14+phase)*.17f+sin(d*23+phase*.43f)*.056f
  return -openingStep(d,0f,.27f)*(rise*(.67f+.33f*d)+float)
 }
}
