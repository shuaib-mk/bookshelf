package app.q04ti.shelf.compose

import org.junit.Assert.*
import org.junit.Test

class RightEdgeTest {
 private val books=listOf("a","b","c").map{Slot(it,listOf(it))}
 private val places=books.mapIndexed{i,b->b.key to Place(22f+i*31,54f,30f,140f)}.toMap()
 @Test fun releaseAtRightPreservesGap(){
 val order=reorderAt(books,places,"a",266f,194f,300f)
 assertEquals(listOf("b","c","a"),order.map{it.key})
 assertTrue(order.last().json().getBoolean("atRight"))
 val raw=order.mapIndexed{i,b->b.key to places.getValue(books[i].key)}.toMap()
 val placed=alignRightEdges(order,raw,300f)
 assertEquals(267f,placed.getValue("a").x,.001f)
 assertEquals(22f,placed.getValue("b").x,.001f)
 assertEquals(567f,alignRightEdges(order,raw,600f).getValue("a").x,.001f)
 assertFalse(restingContacts(order,placed,300f).containsKey("a"))
 assertTrue(reorderAt(order,placed,"a",60f,194f,300f).none{it.atRight})
 }
 @Test fun rowsAndAdjacentRightBooks(){
 val base=places+("c" to Place(22f,267f,30f,140f))
 val order=reorderAt(books,base,"c",270f,194f,300f)
 assertEquals("c",order.last().key)
 val both=order.map{it.copy(atRight=it.key!="a")}
 val out=alignRightEdges(both,places,300f)
 assertEquals(31f,out.getValue("c").x-out.getValue("b").x,.001f)
 assertEquals(22f,out.getValue("a").x,.001f)
 }
 @Test fun interiorPlacementMovesNeighborsWithoutOverlap(){
 val order=reorderAt(books,places,"c",171f,194f,300f)
 val out=alignRightEdges(order,places,300f)
 assertEquals(171f,out.getValue("c").x,.01f)
 assertEquals(22f,out.getValue("a").x,.01f)
 val swapped=reorderAt(order,out,"a",110f,194f,300f)
 assertEquals(listOf("b","a","c"),swapped.map{it.key})
 }
}
