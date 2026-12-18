package app.q04ti.shelf.compose

import org.junit.Assert.assertEquals
import org.junit.Test

class TabDragTest {
    @Test fun tracksBetweenCentersAndClampsAtEnds(){
        for(i in 0..4)assertEquals(i.toFloat(),tabAtFinger(50f+i*100,500,5,false),.001f)
        assertEquals(1.75f,tabAtFinger(225f,500,5,false),.001f)
        assertEquals(0f,tabAtFinger(-25f,500,5,false),.001f)
        assertEquals(4f,tabAtFinger(600f,500,5,false),.001f)
        assertEquals(2.25f,tabAtFinger(225f,500,5,true),.001f)
    }
}
