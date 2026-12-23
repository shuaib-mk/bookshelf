package app.q04ti.shelf.compose

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class QueueOpeningTest {
    @Test fun booksComeFirst() {
        val books=(0..6).map { JSONObject().put("id","$it").put("status",states[if(it==6)1 else 0]) }
        val visible=homeBooks(books,"",setOf("0"))
        assertEquals(listOf("6","1","2","3","4"),visible.map { it.id() })
        val slots=listOf(Slot("end",decor="studio:bookend"),Slot("clock",decor="studio:clock"),
            Slot("bust",decor="studio:bust"),Slot("stack",listOf("2","6")))
        assertTrue(queueShelf(slots,emptyList(),600f).isEmpty())
        assertEquals(visible.size,queueShelf(slots,visible,900f).size)
        val wide=queueShelf(slots,visible,900f,listOf(slots[1].copy(leftSide=true)))
        assertEquals(listOf("clock","6","1","2","3","4"),wide.map { it.key })
        assertEquals(wide.drop(1),queueShelf(slots,visible,60f,slots.drop(1)))
    }

    @Test fun turnsStayOrderedAndBounded() {
        val seq=OpeningLeaves
        assertEquals(5,seq.starts.size)
        for(step in 0..1000) {
            val turns=seq.starts.indices.map { seq.phase(it,step/1000f) }
            assertTrue(turns.zipWithNext().all { (a,b)->a>=b })
            assertTrue(turns.count { it>0f && it<1f }<=3)
            if(step==1000)assertTrue(turns.all { it==1f })
        }
    }
}
