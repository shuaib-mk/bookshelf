package app.q04ti.shelf.compose

import org.junit.Assert.*
import org.junit.Test

class PaperStockTest {
    @Test fun strengthIsBoundedAndDimmerAtNight(){
        for(night in listOf(true,false)){
            assertEquals(0,PaperStock.opacity(0,night))
            assertEquals(0,PaperStock.opacity(-1,night))
            assertEquals(PaperStock.opacity(100,night),PaperStock.opacity(101,night))
            for(i in 1..100)assertTrue(PaperStock.opacity(i,night)>PaperStock.opacity(i-1,night))
        }
        assertEquals(255,PaperStock.opacity(100,false))
        assertTrue(PaperStock.opacity(100,true)<255)
    }
}
