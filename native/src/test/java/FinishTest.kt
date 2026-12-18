package app.q04ti.shelf.compose
import org.junit.Test
import org.junit.Assert.*
import org.json.JSONObject

class FinishTest {
 @Test fun individualSpines(){
    val original=JSONObject().put("binding","Leather")
    val changed=original.with("spineMaterial" to "Linen","spineTexture" to "0")
    assertEquals("Leather",original.material())
    assertEquals("Linen",changed.material())
    assertEquals(0,changed.textureLevel())
    assertEquals(25,original.with("spine" to "photo").textureLevel())
    assertEquals(100,original.with("spineTexture" to 134).textureLevel())
 }
 @Test fun overridesAndFallback(){
    val default=ShelfFinish("",20,46)
    val custom=ShelfFinish("#73482c",85,60)
    val styles=JSONObject().put("",default.json()).put("Art",custom.json())
    val data=JSONObject().put("shelfFinishes",styles)
    assertEquals(default,data.shelfFinish("Other"))
    assertEquals(custom,data.shelfFinish("Art"))
    styles.remove("Art")
    assertEquals(default,data.shelfFinish("Art"))
 }
}
