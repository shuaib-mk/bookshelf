package app.q04ti.shelf.compose

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class OrnamentTest {
 @Test fun everyPieceFitsAndRespondsToLight(){
 assertEquals(17,studio.count{it !in bookends})
 assertEquals(4,bookends.size)
 assertEquals(21,studioByCode.size)
 for(piece in studio){
 val mesh=ObjectMesh(piece)
 val w=piece.width(piece.size)
 val h=piece.height(piece.size)
 assertEquals(piece.size.toFloat(),max(w,h),.01f)
 assertEquals(w,Slot("test",decor=piece.code,size=piece.size).widthOf(null),.01f)
 mesh.update(w,h,0f,0f,Lamp(-.8f,.5f,.5f))
 val flat=mesh.vertices.copyOf()
 val light=mesh.colors.copyOf()
 mesh.update(w,h,0f,0f,Lamp(.8f,.5f,.5f))
 assertFalse(piece.label,light.contentEquals(mesh.colors))
 mesh.update(w,h,.35f,.2f,Lamp())
 assertTrue(mesh.vertices.all{it.isFinite()})
 assertFalse(piece.label,flat.contentEquals(mesh.vertices))
 assertEquals(h,mesh.vertices.last(),.001f)
 assertTrue(mesh.depths.max()>mesh.depths.min())
 }
 }
 @Test fun existingDecorStillUsesItsFullWidth(){
 assertEquals(54f,Slot("legacy",decor="ornament:282").widthOf(null),0f)
 }
}
