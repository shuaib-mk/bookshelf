package app.q04ti.shelf.compose
import org.junit.Test
import org.junit.Assert.*
import org.json.*
import java.time.LocalDate

class MemoryTest {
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
