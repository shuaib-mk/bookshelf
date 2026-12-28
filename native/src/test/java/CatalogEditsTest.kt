package app.q04ti.shelf.compose

import java.io.File
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.runBlocking
import org.json.*
import org.junit.Assert.*
import org.junit.Test

class CatalogEditsTest {
 @Test fun realCatalog()=runBlocking {
 val text=GZIPInputStream(File("src/main/assets/gutenberg.tsv.gz").inputStream()).bufferedReader().use{it.readText()}
 val result=gutenberg(text,"Emma Austen",1)
 assertTrue(result.getJSONArray("docs").objects().any{it.str("identifier")=="pg-158"})
 val first=gutenberg(text,"Dickens",1).getJSONArray("docs").objects().map{it.str("identifier")}
 val next=gutenberg(text,"Dickens",2).getJSONArray("docs").objects().map{it.str("identifier")}
 assertEquals(24,(first+next).distinct().size)
 }
 @Test fun editPreservesInkAndFolds(){
 val mark=JSONObject("""{"at":8,"points":[[8,0.5,1]]}""")
 val book=JSONObject().with("paperText" to "old text here","marks" to JSONArray().put(mark),"folds" to JSONArray("[8]"),"paperOffset" to 9)
 val edited=editedBook(book,0,13,"longer text here")
 assertEquals(12,edited.getInt("paperOffset"))
 assertEquals(11,edited.getJSONArray("folds").getInt(0))
 assertEquals(11,edited.getJSONArray("marks").getJSONObject(0).getJSONArray("points").getJSONArray(0).getInt(0))
 assertEquals(8,mark.getInt("at"))
 assertEquals("old text here",editedBook(edited,0,6,"old").str("paperText"))
 }
 @Test fun sectionsKeepSurrogates(){
 val text="a".repeat(2799)+"\uD83D\uDE00"+"b".repeat(5000)
 val edges=sectionEdges(text)
 assertEquals(2799,edges[1])
 assertEquals(text.length,edges.last())
 }
 @Test fun originalArtOnly(){
 val doc=JSONObject("""{"files":[{"name":"a_spine.jpg"},{"name":"back-cover.png"},{"name":"front.jpg","private":true},{"name":"notspine.jpg"}]}""")
 assertEquals(mapOf("spine" to "a_spine.jpg","back" to "back-cover.png"),bindingFiles(doc))
 }
 @Test fun independentAccents(){
 val books=listOf(JSONObject().with("id" to "x"))
 val state=JSONObject().with("homeDecor" to JSONArray(listOf("studio:jade","studio:clock")))
 val accents=state.homeAccents()
 assertEquals(listOf("home-0","x","home-1"),queueShelf(emptyList(),books,400f,accents).map{it.key})
 assertTrue(queueShelf(emptyList(),emptyList(),400f,accents).isEmpty())
 }

 @Test fun homeBookendsFollowFiltersWithoutEditingLibrary(){
 val books=listOf(JSONObject().with("id" to "a"),JSONObject().with("id" to "b"))
 val raw=listOf(Slot("fern",decor="studio:fern"),Slot("b",listOf("b")),Slot("a",listOf("a")))
 val db=JSONObject().with("homeDecor" to JSONArray(listOf("studio:bookend0","studio:bookend3")))
 for(name in listOf("","All books","Finished","My collection")){
 val shelf=db.homeShelf(name,raw,books,260f)
 assertEquals(if(name.isBlank())listOf("home-0","a","b","home-1") else listOf("home-0","b","a","home-1"),shelf.map{it.key})
 assertTrue(shelf.first().isStop&&shelf.first().leftSide)
 assertTrue(shelf.last().isStop&&!shelf.last().leftSide)
 assertTrue(db.homeShelf(name,raw.take(1),emptyList(),260f).isEmpty())
 }
 val changed=db.adjustStop("Finished","home-0",.25f,.19f)
 assertEquals(.19f,changed.homeAccents().first().hinge,.001f)
 assertEquals(0f,changed.homeAccents().last().hinge,.001f)
 assertFalse(changed.has("layouts"))
 }

 @Test fun multipleHomePiecesAreIndependent(){
 val legacy=JSONObject().with("homeDecor" to JSONArray(listOf("studio:fern","studio:clock")))
 val second=Slot("home-extra",decor="studio:fern",leftSide=true)
 val stop=Slot("home-stop",decor="studio:bookend0",leftSide=true)
 val state=legacy.changeHome(legacy.homeAccents()+second+stop).adjustStop("","home-stop",.4f,.2f)
 assertEquals(4,state.homeAccents().size)
 val updated=state.changeHome(state.homeAccents().filterNot{it.key==second.key})
 assertEquals(listOf("home-0","home-1","home-stop"),updated.homeAccents().map{it.key})
 assertEquals(.2f,updated.homeAccents().last().hinge,.001f)
 assertTrue(updated.changeHome(emptyList()).homeAccents().isEmpty())
 assertEquals(2,legacy.homeAccents().size)
 }

 @Test fun moveBetweenBooksAndKeepAnchor(){
 val raw=listOf("a","b","c").map{Slot(it,listOf(it))}
 val db=JSONObject().with("homeDecor" to JSONArray(List(3){"studio:jade"}))
 val auto=db.placeAccents("",raw)
 assertEquals(3,auto.filter{it.ids.isEmpty()}.map{it.key}.distinct().size)
 assertFalse(auto.zipWithNext().any{it.first.ids.isEmpty()&&it.second.ids.isEmpty()})
 val moved=auto.toMutableList()
 val obj=moved.removeAt(0)
 moved.add(moved.indexOf(raw.last()),obj)
 val saved=JSONObject(db.positionHome("",moved).toString())
 assertEquals(moved,saved.placeAccents("",raw))
 assertEquals(auto,saved.placeAccents("All books",raw))
 val changed=saved.placeAccents("",listOf(Slot("d",listOf("d")))+raw)
 assertEquals(obj,changed[changed.indexOf(raw.last())-1])
 assertEquals(3,saved.placeAccents("",raw.dropLast(1)).count{it.ids.isEmpty()})
 }

 @Test fun visualHomeEditorKeepsLibraryUntouched(){
 val raw=listOf("a","b","c").map{Slot(it,listOf(it))}
 val jade=Slot("home-new",decor="studio:jade",size=104)
 val items=listOf(raw[2],jade,raw[0],raw[1])
 val lib=JSONObject().with("layouts" to JSONObject().with("All books" to "unchanged"))
 val saved=JSONObject(lib.editHome("All books",items,true).toString())
 assertEquals(items,saved.homeShelf("All books",raw,emptyList(),300f))
 assertEquals(raw,saved.homeShelf("Other",raw,emptyList(),300f).filter{it.ids.isNotEmpty()})
 val removed=saved.editHome("All books",items-jade)
 assertTrue(removed.homeAccents().isEmpty())
 assertEquals(items-jade,removed.homeShelf("All books",raw,emptyList(),300f))
 assertEquals("unchanged",removed.getJSONObject("layouts").getString("All books"))
 }
}
