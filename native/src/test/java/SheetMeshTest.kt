package app.q04ti.shelf.compose

import org.junit.Assert.*
import org.junit.Test

class SheetMeshTest {
    @Test fun staysBoundAndLandsFlat(){
        val m=SheetMesh()
        for(frame in 0..100){
            m.update(1080f,2200f,frame/100f,-1)
            for(row in 0..m.rows){
                val root=2*row*(m.columns+1)
                assertEquals(0f,m.vertices[root],.01f)
                assertEquals(2200f*row/m.rows,m.vertices[root+1],.01f)
                val edge=m.vertices[root+2*m.columns]
                if(frame==0)assertEquals(1080f,edge,.01f)
                if(frame==100)assertEquals(-1080f,edge,.01f)
                assertTrue(edge.isFinite())
            }
        }
    }
    @Test fun sheetBendsAndCornersCrossSeparately(){
        val m=SheetMesh()
        m.update(390f,800f,.5f,-1)
        assertTrue(m.vertices[2*m.columns]>0f)
        assertTrue(m.vertices[m.vertices.size-2]<0f)
        assertTrue(m.vertices[m.columns]<-10f)
    }
    @Test fun alternateCornerStillLandsFlat(){
        val m=SheetMesh()
        m.update(390f,800f,.5f,-1,-.56f)
        assertTrue(m.vertices[2*m.columns]<0f)
        assertTrue(m.vertices[m.vertices.size-2]>0f)
        m.update(390f,800f,1f,-1,-.56f)
        assertEquals(-390f,m.vertices[2*m.columns],.01f)
        assertEquals(800f,m.vertices.last(),.01f)
    }
}
