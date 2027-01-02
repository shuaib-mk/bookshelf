package app.q04ti.shelf.compose
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
class GrowthTest{
 @Test fun bloomsOpenGraduallyAtStableNodes(){
  for(seed in -10..10)for(branch in -1..1){
   val node=(0..37).single{bloomAt(seed,branch,it,6f)==1f}
   assertEquals(0f,bloomAt(seed,branch,node,2f),0f)
   assertTrue(bloomAt(seed,branch,node,3f) in .01f.. .99f)
  }
 }
 @Test fun leavesAccumulateSlowly(){
  assertTrue(canDrop(0,0,1))
  assertFalse(canDrop(0,10,dayMs/4))
  assertFalse(canDrop(1,10,2*dayMs))
  assertTrue(canDrop(0,10,2*dayMs))
  assertFalse(canDrop(3,10,dayMs))
 }
 @Test fun pruningAndDrySoilStopSpread(){
  val start=Plant(true,stamp=1)
  val a=start.at(1+dayMs)
  assertEquals(1f,a.shootDays,.001f)
  val b=a.at(1+dayMs*50)
  assertEquals(8f,b.shootDays,.001f)
  assertEquals(2f,b.pruneShoot(false).shootDays,.001f)
  val removed=b.pruneShoot(true).copy(moisture=1f).at(1+dayMs*52)
  assertEquals(0f,removed.shootDays,0f)
  assertFalse(JSONObject().put("plants",JSONObject().put("a",removed.json())).plant("a").spreading)
 }
 @Test fun oldSwitchRetiresWithoutChangingGrowth(){
  val old=JSONObject().put("plants",JSONObject().put("a",JSONObject().put("growing",true).put("wildlife",false)))
  assertTrue(old.plant("a").growing)
  assertFalse(old.plant("a").json().has("wildlife"))
 }
 @Test fun butterflyPerchFollowsSpine(){
  val book=Place(30f,20f,20f,160f)
  assertEquals(40f to 20f,bookPerch(book,0f))
  val a=bookPerch(book,30f)
  val b=bookPerch(book,-30f)
  assertEquals(120f,a.first,.001f)
  assertEquals(80f,a.first+b.first,.001f)
  assertEquals(36.436f,a.second,.001f)
  assertEquals(a.second,b.second,.001f)
 }
 @Test fun visitsRotate(){
  val rng=kotlin.random.Random(42)
  val waits=List(100){nextVisit(5000L,rng)-5000L}
  assertTrue(waits.all{it in 38000L..118000L})
  val visitors=List(20){guestAt(it)}
  assertEquals(2,visitors.count{it==Guest.BUTTERFLY})
  assertEquals(2,visitors.count{it==Guest.LADYBUG})
  assertEquals(16,visitors.count{it==Guest.RANDOM})
  assertTrue(waits.distinct().size>90)
  val recent=listOf("a","b","c")
  assertEquals("d",pickHost(recent+"d",recent))
  assertEquals("b",pickHost(listOf("a","b"),recent))
  assertNull(pickHost(emptyList(),recent))
 }
 @Test fun independentPotsRemainStable(){
 val seeds=(0..31).map{"pot-$it".hashCode()}
 val vines=seeds.map{Runner(0,-2f,2.4f,it)}
 assertEquals(32,vines.map{it.angles.take(10)}.distinct().size)
 assertTrue(vines.map{it.fork}.distinct().size>=4)
 assertTrue(seeds.map{Runner(-1,2f,seed=it).nodes(22f)}.distinct().size>25)
 val pots=seeds.map{Plant(true,stamp=1,variant=it).at(4*dayMs+1)}
 assertTrue(pots.map{it.length}.distinct().size>25)
 for((i,seed) in seeds.withIndex()){
  assertArrayEquals(vines[i].angles,Runner(0,-2f,2.4f,seed).angles,0f)
  val saved=JSONObject().put("plants",JSONObject().put("pot-$i",pots[i].json()))
  val restored=saved.plant("pot-$i").copy(variant=seed)
  assertEquals(pots[i],restored)
  assertEquals(Plant(true,stamp=1,variant=seed).at(8*dayMs+1).length,restored.at(8*dayMs+1).length,.001f)
 }
 }
 @Test fun offlineGrowth(){
 val pot=Plant(stamp=1L)
 assertEquals(pot,pot.at(300*dayMs))
 val live=pot.copy(growing=true)
 val dry=live.at(8*dayMs+1)
 assertTrue(dry.length>live.length)
 assertEquals(0f,dry.moisture,.001f)
 assertEquals(dry.length,dry.at(50*dayMs).length,.001f)
 val stepped=live.at(2*dayMs+1).at(8*dayMs+1)
 assertEquals(dry.length,stepped.length,.001f)
 val watered=dry.copy(moisture=1f)
 assertTrue(watered.at(12*dayMs).length>dry.length)
 val root=JSONObject().put("plants",JSONObject().put("jar",watered.json()))
 assertEquals(watered,root.plant("jar"))
 assertFalse(root.plant("new").growing)
 }
 @Test fun curvedTip(){
 val pot=Place(55f,100f,80f,90f)
 val book=Place(120f,230f,28f,120f)
 assertTrue(vinePush(pot,book,10f)<0f)
 assertEquals(0f,vinePush(pot,book,5f),.001f)
 }
 @Test fun runnersSpillOverShelf(){
 for(side in listOf(-1,1)){
 val runner=Runner(side,2f)
 assertEquals(0f,runner.nodes(10f),0f)
 assertTrue(runner.nodes(38f)>runner.supported)
 assertTrue(runner.angles[6]*side>1.2f)
 assertTrue(kotlin.math.abs(runner.angles[17])<.5f)
 assertTrue(Runner(side,.4f).supported<runner.supported)
 }
 }
 @Test fun localBendAndInertia(){
 for(rate in listOf(30,60,120)){
 val vine=Tendril()
 val load=VineLoad(.28f,18)
 repeat(rate*2){vine.step(load,1f/rate)}
 assertTrue(vine.bend[14]>.3f)
 assertEquals(0f,vine.bend[0],.002f)
 assertEquals(0f,vine.bend[22],.002f)
 val drag=VineLoad(anchor=.3f)
 repeat(rate/10){vine.step(drag,1f/rate)}
 assertTrue(vine.bend.first()<0f)
 assertTrue(vine.flutter.any{kotlin.math.abs(it)>.01f})
 repeat(rate*5){vine.step(drag,1f/rate)}
 assertFalse(vine.step(drag,1f/rate))
 }
 }
 @Test fun catchesSecondShelf(){
 val supported=Runner(0,-1.8f,2.39f)
 val free=Runner(0,0f)
 assertTrue(supported.angles.take(12)==free.angles.take(12))
 assertTrue(supported.angles.count{it< -1.2f}>=4)
 assertEquals(free.angles.last(),supported.angles.last(),.001f)
 }
 @Test fun contactAndReturn(){
 val pot=Place(55f,100f,80f,90f)
 assertEquals(0f,vinePush(pot,Place(200f,240f,36f,140f)),0f)
 assertTrue(vinePush(pot,Place(90f,240f,36f,140f))<0f)
 assertTrue(vinePush(pot,Place(60f,240f,36f,140f))>0f)
 assertEquals(0f,vinePush(pot,Place(90f,430f,36f,140f)),0f)
 assertTrue(vinePush(pot,Place(90f,430f,36f,140f),34f)<0f)
 val vine=Tendril()
 repeat(30){vine.step(.75f,.016f)}
 assertTrue(vine.bend[2]>.5f)
 repeat(300){vine.step(0f,.016f)}
 assertFalse(vine.step(0f,.016f))
 assertTrue(vine.bend.all{it==0f})
 }
}
