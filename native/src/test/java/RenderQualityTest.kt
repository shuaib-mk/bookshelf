package app.q04ti.shelf.compose

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class RenderQualityTest {
 @Test fun shortDecorSupportsAtItsTopWithoutReachingTheNextBook(){
 val items=listOf(Slot("a",listOf("a")),Slot("pot",decor="pot"),Slot("b",listOf("b")))
 val places=mapOf("a" to Place(22f,44f,22f,150f),"pot" to Place(84f,114f,100f,80f),"b" to Place(189f,44f,21f,150f))
 val hit=restingContacts(items,places,260f).getValue("a")
 val a=hit.degrees*PI/180
 val pivot=hit.left+11*(1+cos(a))
 assertEquals(84.0,pivot+80*tan(a),.002)
 assertTrue(pivot+150*sin(a)<=134.001)
 }
 @Test fun tallPdfKeepsAspect(){
 assertEquals(250 to 5000,pagePixels(100,2000,2160))
 assertEquals(2400 to 1200,pagePixels(1200,600,3000))
 }
 @Test fun epubRecognizesPublisherAssets(){
 assertEquals("text/css",publicationMime("a.CSS","application/octet-stream"))
 assertEquals("font/woff2",publicationMime("a.woff2",""))
 assertEquals("image/svg+xml",publicationMime("map.svg","text/plain"))
 assertEquals("image/png",publicationMime("noextension","image/png; charset=utf-8"))
 }
 @Test fun coverDecodePreservesOutputResolution(){
 assertEquals(8,faceSample(4000,6000,480,720))
 assertEquals(1,faceSample(800,1800,480,720))
 assertEquals(1,faceSample(-1,-1,120,180))
 }
}
