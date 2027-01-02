package app.q04ti.shelf.compose
import org.junit.Test
import org.junit.Assert.*
import org.json.*
import java.time.LocalDate

class MemoryTest {
 @Test fun savedPhotoDoesNotFlattenCollectionFinishes(){
  val photo=ShelfFinish("",100,50,"data:image/jpeg;base64,stored")
  for(index in 1..4){
   val selected=photo.copy(preset=index)
   val db=JSONObject().put("shelfFinishes",JSONObject().put("",selected.json()))
   val restored=db.shelfFinish("Classics")
   assertTrue(restored.usesCabinet)
   assertEquals("preset:$index",restored.background)
   assertEquals(photo,restored.copy(preset=0))
   assertFalse(photo.usesCabinet)
   assertEquals(photo.image,photo.background)
  }
 }
 @Test fun projectedBookFacesHaveMirroredTouchTargets(){
  for(side in listOf(-1f,1f)){
   val edge=androidx.compose.ui.geometry.Offset(24f*side,-16f)
   fun touch(x:Float,y:Float)=onBindingDepth(x*side,y,40f,210f,edge)
   assertTrue(touch(34f,-100f))
   assertTrue(touch(12f,-218f))
   assertFalse(touch(46f,-100f))
   assertFalse(touch(-30f,-100f))
   assertFalse(touch(42f,-2f))
   assertFalse(touch(-19f,-225f))
  }
 }
 @Test fun foregroundBookNeverCarriesAHoleFromTheShelf(){
  var previous=1f
  for(i in 0..1000){
   val raw=shelfTimeline(i/1000f)
   val mask=slotOcclusion(raw)
   assertTrue(mask in 0f..previous)
   if(raw>=clearShelf)assertEquals(0f,mask,0f)
   if(raw<=gripEnd)assertEquals(1f,mask,0f)
   previous=mask
  }
 }
 @Test fun liftedSpineFitsBothSidesBeforeItClearsTheShelf(){
  val path=PickupPath()
  for(lean in -55..55 step 5)for(dx in listOf(-40f,0f,40f))
   for(width in listOf(18f,90f,350f))for(a in listOf(0f,3f,50f))for(b in listOf(0f,3f,50f)){
    val room=SlotClearance().apply{left=a;right=b}
    val angle=Math.toRadians(lean.toDouble())
    for(i in 0..40){
     val raw=clearShelf*i/40
     path.update(raw,0f,androidx.compose.ui.geometry.Offset(dx,-22f),lean.toFloat(),510f,930f,1f,room,width)
     val center=room.outward(dx)*exposedLength(raw)-path.lift*kotlin.math.sin(angle)+path.correction*kotlin.math.cos(angle)
     val extra=width*(path.widthScale-1f)*.5f
     assertTrue(center-extra >= -a-.0001 && center+extra <= b+.0001)
    }
   }
 }
 @Test fun tightNeighborsDoNotChangeFootClearance(){
  val path=PickupPath()
  for(lean in listOf(-35f,0f,35f))for(dx in listOf(-28f,28f)){
   val edge=androidx.compose.ui.geometry.Offset(dx,-16f)
   val angle=Math.toRadians(lean.toDouble())
   for(gap in listOf(0f,4f,50f)){
    val room=SlotClearance().apply{left=gap;right=gap}
    val shift=(-dx).coerceIn(-gap,gap)
    assertEquals(shift,room.outward(dx),.0001f)
    for(i in 0..100){
     val raw=clearShelf*i/100
     path.update(raw,0f,edge,lean,400f,940f,.9f,room)
     val drop=(shift*kotlin.math.sin(angle)-edge.y*kotlin.math.cos(angle))*exposedLength(raw)
     assertEquals(400*.031*exposedLength(raw),path.lift-drop,.0001)
    }
   }
  }
 }

 @Test fun returningStackHasOneBookPerPosition(){
  for(count in 2..6)for(pick in 0 until count){
   for(progress in listOf(1f,.5f,clearShelf,gripEnd,0f)){
    val positions=(0 until count).map{it+stackOffset(it,pick,true,progress)}
    assertEquals(0f,positions[pick],0f)
    assertEquals((0 until count).map{it.toFloat()},positions.sorted())
   }
   for(index in 0 until count){
    assertEquals(0f,stackOffset(index,pick,false,clearShelf),0f)
    if(index!=pick)assertEquals(stackOffset(index,pick,false,1f),stackOffset(index,pick,true,1f),0f)
   }
  }
 }
 @Test fun stackDepthFollowsTheReturningBook(){
  for(index in 0..5){
   assertEquals(1f,stackVacancy(index,false,1f),.0001f)
   assertEquals(1f,stackVacancy(index,true,1f),.0001f)
   var previous=1f
   for(i in 100 downTo 0){
    val gap=stackVacancy(index,true,i/100f)
    assertTrue(gap in 0f..previous)
    previous=gap
   }
   assertEquals(0f,previous,0f)
   if(index>0)assertEquals(0f,stackVacancy(index,false,clearShelf),0f)
  }
 }
 @Test fun stackReturnPreservesShelfAndOtherBooks(){
  val stack=Slot("s",listOf("a","b","c")).json()
  val row=JSONObject().with("items" to JSONArray().put(stack).put(Slot("else",listOf("d")).json()),"starterCount" to 2)
  val data=JSONObject().with("layouts" to JSONObject().put("All books",row))
  val pick=StackPickup("","s","c",2,0f)
  val after=reorderedStack(data,pick)
  val layout=after.getJSONObject("layouts").getJSONObject("All books")
  assertEquals(2,layout.getInt("starterCount"))
  assertEquals(listOf("c","a","b"),layout.getJSONArray("items").getJSONObject(0).getJSONArray("ids").strings())
  assertEquals("else",layout.getJSONArray("items").getJSONObject(1).str("key"))
  assertSame(after,reorderedStack(after,pick))
  assertSame(data,reorderedStack(data,pick.copy(id="gone")))
  assertEquals(0f,stackFall(clearShelf),0f)
  assertEquals(1f,stackFall(1f),.0001f)
 }
 @Test fun onlyBindingsTouchingThePillRebound(){
  val pill=androidx.compose.ui.geometry.Rect(40f,600f,360f,660f)
  fun hits(x:Float,y:Float,angle:Float=0f)=touchesPill(androidx.compose.ui.geometry.Rect(x,415f,x+22f,y),angle,pill)
  assertFalse(hits(140f,599f))
  assertTrue(hits(140f,620f))
  assertTrue(hits(140f,730f))
  assertTrue(hits(140f,599f,22f))
  assertTrue(hits(140f,599f,-22f))
  assertFalse(hits(20f,604f))
  assertFalse(hits(372f,670f))
 }

 @Test fun contactPatchTracksTheLowerCorner(){
  for(w in listOf(14f,24f,48f)){
   assertEquals(0f,contactBias(0f,w),0f)
   var last=0f
   for(step in 0..80){
    val sine=step/100f
    val patch=contactBias(sine,w)
    assertEquals(-patch,contactBias(-sine,w),.0001f)
    assertTrue(patch in last..1f)
    last=patch
   }
   assertEquals(1f,last,0f)
  }
 }
 @Test fun shelfDepthFollowsIdentityAcrossRows(){
  val offsets=(0..100).map{n->
   val book=Slot("row1-$n",listOf("edition-$n"))
   val inset=book.setback()
   assertEquals(inset,book.copy(key="row2-$n").setback(),0f)
   assertTrue(inset in 0f..3.7f)
   inset
  }
  assertTrue(offsets.distinct().size>35)
  assertEquals(0f,Slot("plant").setback(),0f)
  assertEquals(0f,Slot("stack",listOf("a","b")).setback(),0f)
 }
 @Test fun wristTurnsContinuouslyAfterClearingTheSlot(){
  val path=PickupPath()
  var last=0f
  for(i in 0..1000){
   val raw=shelfTimeline(i/1000f)
   path.update(raw,freeTravel(raw),androidx.compose.ui.geometry.Offset.Zero,0f,380f,950f,1f)
   assertTrue(path.wrist>=last && path.wrist-last<.004f)
   if(raw<=clearShelf)assertEquals(0f,path.wrist,0f)
   last=path.wrist
  }
  assertEquals(1f,last,.00001f)
 }
 @Test fun leaningBookTopsRemainVisibleAndClearTheRail(){
  for(angle in -55..55 step 5)for(x in -24..24 step 3)for(top in 9..48){
   val a=Math.toRadians(angle.toDouble())
   val sin=kotlin.math.sin(a).toFloat()
   val cos=kotlin.math.cos(a).toFloat()
   val p=pageProjection(top.toFloat(),1f,x.toFloat(),sin,cos)
   assertTrue(-p.y in minOf(4f,(top-9)*.75f)..9f)
   assertTrue(top+p.x*sin+p.y*cos>=8.999f)
  }
 }
 @Test fun pageTopsRespectTheShelfLip(){
  for(d in listOf(.32f,.91f,1f)){
   assertEquals(8.5f*d,visiblePageRise(44f,d),.001f)
   for(top in 0..90)assertTrue(visiblePageRise(top.toFloat(),d) in 0f..maxOf(0f,top-9f))
  }
 }
 @Test fun handoffFinishesBeforeTheBookLeavesTheRow(){
  assertEquals(0f,pickupBlend(gripEnd*.5f),0f)
  assertEquals(.5f,pickupBlend(gripEnd*.75f),.001f)
  assertEquals(1f,pickupBlend(gripEnd),0f)
  assertEquals(0f,shelfTimeline(0f),0f)
  assertEquals(1f,shelfTimeline(1f),.0001f)
  var last=0f
  for(i in 0..1000){
   val t=shelfTimeline(i/1000f)
   assertTrue(t>=last)
   if(exposedLength(t)>0f)assertEquals(1f,pickupBlend(t),.0001f)
   if(freeTravel(t)>0f)assertEquals(1f,exposedLength(t),.0001f)
   last=t
  }
  assertTrue(freeTravel(shelfTimeline(.35f))<.001f)
  assertTrue(exposedLength(shelfTimeline(.33f))>.99f)
 }
 @Test fun projectionsRespectNeighborsOnBothSides(){
  for(count in 1..32){
   val order=ShelfDepthOrder(count)
   for(eye in -2..count+2){
    order.reset()
    for(i in 0 until count)if(i%5!=3)order.add(i,(eye-i)*(.5f+i%3))
    val row=(0 until count).filter{it%5!=3}
    val actual=(0 until order.size).map{order[it]}
    assertEquals(row.sorted(),actual.sorted())
    for((a,b) in row.zipWithNext()){
     if(a>eye)assertTrue(actual.indexOf(a)>actual.indexOf(b))
     if(b<=eye)assertTrue(actual.indexOf(a)<actual.indexOf(b))
    }
   }
  }
 }
 @Test fun reversibleShelfFlight(){
 val gap=Place(42.8f,44f,24f,150f)
 val a=gapResponse(Place(22f,44f,20f,150f),gap)
 val b=gapResponse(Place(67.6f,44f,20f,150f),gap)
 assertTrue(a>0&&b<0)
 assertEquals(0f,gapResponse(Place(90f,44f,20f,150f),gap),0f)
 for(rest in listOf(-22f,-.4f,0f,.4f,22f))for(delta in listOf(a,b)){
  for(i in 100 downTo 0){
   val t=i/100f
   val lean=Pressure(delta,0f,1f).angle(rest,t)
   if(rest!=0f)assertTrue(rest*lean>0f)
   if(i<=8)assertEquals(rest,lean,0f)
  }
 }
 }
 @Test fun slideNeverDropsBelowTheShelfOrRotatesInTheSlot(){
  val path=PickupPath()
  for(lean in listOf(-26f,0f,26f))for(dx in listOf(-20f,0f,20f)){
   val edge=androidx.compose.ui.geometry.Offset(dx,-18f)
   val angle=Math.toRadians(lean.toDouble())
   val projected=-(edge.y*kotlin.math.cos(angle)+edge.x*kotlin.math.sin(angle))
   var last=0.0
   for(i in 0..100){
    val raw=clearShelf*i/100
    path.update(raw,0f,edge,lean,400f,940f,.9f)
    val base=path.lift-projected*exposedLength(raw)-(path.scale-1)*200
    assertTrue(base>=last-.0001)
    assertEquals(0f,path.wrist,0f)
    last=base
   }
   path.update(1f,1f,edge,lean,400f,940f,.9f)
   assertEquals(1f,path.wrist,0f)
   assertEquals(0f,path.lift,0f)
   assertEquals(1f,path.scale,0f)
  }
 }
 @Test fun pressureStopsAtGapsAndDecors(){
  val line=(0..8).map{Slot("$it",listOf("$it"))}
  val places=line.indices.associate{"$it" to Place(it*24f,44f,24f,150f)}
  fun release(items:List<Slot>,layout:Map<String,Place> = places,total:Int=400)=
   shelfPressure(items,layout,"4",emptyMap(),mapOf("4" to JSONObject().put("total",total)))
  val wave=release(line)
  assertTrue(wave.getValue("3").degrees>0 && wave.getValue("5").degrees<0)
  assertTrue(wave.getValue("2").delay>wave.getValue("3").delay)
  assertTrue(wave.getValue("3").degrees>wave.getValue("2").degrees)
  assertTrue(release(line,total=24).getValue("3").degrees<release(line,total=1600).getValue("3").degrees)
  for(r in wave.values){
   assertEquals(0f,r.angle(0f,clearShelf),0f)
   assertEquals(r.degrees,r.angle(0f,leanSettled),.001f)
  }
  val blocked=line.toMutableList()
  blocked[2]=Slot("2",decor="clock")
  assertFalse("1" in release(blocked))
  assertFalse("6" in release(line,places+("6" to Place(149f,44f,24f,150f))))
  assertFalse("3" in release(line,places+("3" to Place(72f,257f,24f,150f))))
 }
 @Test fun touchingBooksYieldAndReturnWithoutPushingThroughSupports(){
  val line=(0..4).map{Slot("$it",listOf("$it"))}
  val places=line.indices.associate{"$it" to Place(46f+24f*it,44f,24f,150f)}
  val wave=shelfPressure(line,places,"2",emptyMap(),emptyMap(),emptyMap(),200f)
  for(side in listOf(-1,1)){
   val near=wave.getValue((2+side).toString())
   val far=wave.getValue((2+side*2).toString())
   assertTrue(near.angle(0f,.15f)*side>0f)
   assertEquals(near.yieldDegrees,far.yieldDegrees,0f)
   assertEquals(0f,near.angle(0f,0f),0f)
   assertTrue(near.angle(0f,1f)*side<0f)
  }
  val tight=shelfPressure(line,places,"2",emptyMap(),emptyMap(),emptyMap(),169f)
  assertEquals(0f,tight.getValue("3").yieldDegrees,0f)
 }
 @Test fun loneBookSlidesToItsSupport(){
 for(row in 0..1){
 val book=Place(22f,44f+213f*row,24f,150f)
 val c=restingContacts(listOf(Slot("x",listOf("x"))),mapOf("x" to book),340f).getValue("x")
 val angle=kotlin.math.abs(c.degrees)*.017453293f
 assertTrue(angle in .1f.. .524f)
 val reach=12*kotlin.math.cos(angle)+150*kotlin.math.sin(angle)
 assertEquals(if(row==0)337f else 22f,c.left+12+(if(row==0)reach else -reach),.002f)
 }
 }
 @Test fun variedBindingsReachSupportOnPhoneAndTablet(){
 for(row in 0..2)for(count in 1..14)for(extra in listOf(5f,27f,96f,740f)){
  val slots=(0 until count).map{Slot("s$it",listOf("b$it"))}
  var x=22f
  val places=slots.mapIndexed{i,b->
   val w=14f+(i*11)%29
   val h=115f+(i*17)%54
   val place=Place(x,194f+row*213-h,w,h)
   x+=w+.8f
   b.key to place
  }.toMap()
  val contacts=restingContacts(slots,places,x+extra)
  for((a,b) in slots.zipWithNext()){
   val p=contacts.getValue(a.key)
   val q=contacts.getValue(b.key)
   val w=places.getValue(a.key).width
   val v=places.getValue(b.key).width
   val angle=p.degrees*.017453293f
   val cos=kotlin.math.cos(angle)
   if(p.degrees==q.degrees){
    // Project the lifted bottom centers onto the shared cover normal.
    val dx=q.left+v/2-p.left-w/2
    val dy=(w-v)*.5f*kotlin.math.abs(kotlin.math.sin(angle))
    assertEquals((w+v)*.5f,dx*cos+dy*kotlin.math.sin(angle),.002f)
   }else{
    val other=kotlin.math.cos(q.degrees*.017453293f)
    assertTrue(p.left+w*(1+cos)*.5f<=q.left+v*(1-other)*.5f)
   }
  }
  var left=Float.MAX_VALUE
  var right=0f
  for(slot in slots){
   val book=places.getValue(slot.key)
   val pose=contacts.getValue(slot.key)
   val a=pose.degrees*.017453293f
   val reach=book.height*kotlin.math.sin(a)
   val half=book.width*.5f
   val span=half*kotlin.math.cos(a)
   left=minOf(left,pose.left+half-span+minOf(0f,reach))
   right=maxOf(right,pose.left+half+span+maxOf(0f,reach))
   assertTrue(kotlin.math.abs(pose.degrees)<=30.001f)
  }
  assertTrue(left>=21.998f&&right<=x+extra-2.998f)
  if(row==1||row==2&&count>=6)assertEquals(22f,left,.002f)
  if(row!=1)assertEquals(x+extra-3f,right,.002f)
 }
 }

 @Test fun openingIncludesResumeAndCompleteParagraphs(){
 val body="A sentence.\n".repeat(25000)
 for(pos in listOf(0,10000,140000)){
 val prefix=openingPrefix(body,pos)
 assertTrue(prefix.length>=pos+32000 && prefix.length<body.length)
 assertTrue(prefix.endsWith("\n") && body.startsWith(prefix))
 }
 assertSame(body,openingPrefix(body,body.length-1))
 assertSame(body,openingPrefix(body,-1))
 }

 @Test fun contactReachesWallWithoutOverlap(){
 val row=listOf(Slot("a",listOf("a")),Slot("b",listOf("b")))
 val places=mapOf("a" to Place(20f,0f,30f,165f),"b" to Place(51f,38f,25f,127f))
 val contacts=restingContacts(row,places,160f)
 val a=contacts.getValue("a")
 val b=contacts.getValue("b")
 val angle=a.degrees*.017453293f
 val c=kotlin.math.cos(angle)
 val s=kotlin.math.sin(angle)
 val first=a.left+15*(1+c)
 val second=b.left+12.5f*(1+c)
 assertEquals(157f,maxOf(first+165*s,second+127*s),.001f)
 assertEquals(25f,(second-first)*c,.001f)
 assertTrue(angle>.3f)
 }

 @Test fun mirroredAndSplitRowsKeepOrder(){
 val slots=(0..5).map{Slot("b$it",listOf("$it"))}
 fun row(n:Int)=restingContacts(slots,slots.mapIndexed{i,b->b.key to Place(22f+i*21,44f+n*213,20f,150f)}.toMap(),190f)
 val left=row(1)
 val first=left.getValue("b0")
 val angle=-first.degrees*.017453293f
 assertTrue(angle>0)
 assertEquals(22f,first.left+10*(1-kotlin.math.cos(angle))-150*kotlin.math.sin(angle),.002f)
 val split=row(2)
 assertTrue(split.getValue("b2").degrees<0 && split.getValue("b3").degrees>0)
 for(contacts in listOf(left,split))assertTrue(slots.map{contacts.getValue(it.key).left}.zipWithNext().all{it.first<it.second})
 }

 @Test fun shelfContact(){
 val row=listOf(Slot("a",listOf("a")),Slot("v",decor="studio:lamp"),Slot("b",listOf("b")),Slot("c",listOf("c")))
 val places=row.mapIndexed{i,s->s.key to Place(i*21f,0f,20f,150f)}.toMap()
 val tilt=restingAngles(row,places,110f)
 assertEquals(0f,tilt.getValue("a"),0f)
 assertTrue(tilt.getValue("b") in 1f..tilt.getValue("c"))
 assertEquals(0f,restingAngles(row,places,85f).getValue("c"),0f)
 }

 @Test fun memoryLight(){
 val b=JSONObject().readAtmosphere(false,23)
 assertEquals(1.0,b.getDouble("moon"),.001)
 assertEquals(.5,b.readAtmosphere(false,12).getDouble("moon"),.001)
 }
 @Test fun repairWear(){
 val b=JSONObject().with("aging" to true,"turns" to 120)
 val m=b.with("restored" to wearOf(b).toDouble())
 assertEquals(0f,wearOf(m),.00001f)
 assertTrue(wearOf(m.with("turns" to 200))>0f)
 }
 @Test fun pastFinish(){
 val b=JSONObject().with("status" to states[1],"reads" to JSONArray().put(JSONObject().put("finished","2024-10-01")))
 assertEquals(listOf(b),exhibits(listOf(b,JSONObject())))
 }
 @Test fun rewindPreservesMonths(){
 var state=demo()
 for(n in 1..170){
 val next=state.with("deskLamp" to (n%2==1))
 state=recordFrame(state,next,n*32L*86400000L)
 }
 assertEquals(150,state.getJSONArray("timeline").length())
 }

 @Test fun restoreShelf(){
 val db=demo()
 val rows=db.getJSONArray("books").objects()
 val changed=db.with("books" to JSONArray(rows.reversed().map{it.with("page" to 16,"turns" to 10)}))
 val history=recordFrame(db,changed,100L).getJSONArray("timeline").objects()
 assertEquals(2,history.size)
 val first=restoredBooks(history.first(),changed.getJSONArray("books").objects())
 assertEquals("sample0",first.first().id())
 assertEquals(94,first.first().optInt("page"))
 assertEquals(0,first.first().optInt("turns"))
 assertEquals(16,changed.getJSONArray("books").getJSONObject(0).optInt("page"))
 assertFalse(history.first().toString().contains("paperText"))
 }
 @Test fun excerpts(){
 val points=JSONArray().put(JSONArray().put(9)).put(JSONArray().put(5))
 val m=JSONObject().with("kind" to "Highlight","points" to points)
 assertEquals("garden",excerpt("The garden gate.",m))
 }
 @Test fun linksAndBinding(){
 val a=Passage("sample0","A","hidden garden mystery")
 val b=Passage("sample1","B","a mystery unfolds")
 assertEquals(listOf(b),connections("garden mystery",listOf(a,b),a.book))
 val made=anthology(demo(),listOf(a,b))
 assertEquals(2,made.getJSONArray("bands").length())
 assertTrue(made.str("paperText").contains(b.text))
 assertTrue(ties(JSONObject(),JSONObject(),terms(a.text),terms(b.text))>0f)
 }
 @Test fun slipWeek(){
 val today=LocalDate.parse("2026-10-10")
 assertFalse(returnDue("",today))
 assertFalse(returnDue("2026-10-04",today))
 assertTrue(returnDue("2026-10-03",today))
 }
}
