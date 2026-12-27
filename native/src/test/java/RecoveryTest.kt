package app.q04ti.shelf.compose

import org.junit.Assert.*
import org.junit.Test
import org.json.*
class RecoveryTest {
 @Test fun legacyAndCompressed(){
 val body="الفصل الأول — こんにちは 🌙\n".repeat(20000)
 val packed=packText(body)
 assertTrue(packed.size<body.length/4)
 assertEquals(body,unpackText(packed))
 assertEquals(body,unpackText(body.toByteArray()))
 assertEquals(body,readBackup(packed.inputStream()))
 assertEquals(body,readBackup(body.byteInputStream()))
 assertTrue(runCatching{readBackup(packed.copyOf(packed.size-5).inputStream())}.isFailure)
 }
 @Test fun interruptedSave(){
 val db=demo()
 val book=db.getJSONArray("books").getJSONObject(0)
 val next=book.with("paperOffset" to 123,"resumeId" to "new","paperIndex" to 8)
 val raw=progressPoint(next,book).toString()
 val restored=recoverProgress(db,raw)
 assertEquals(123,restored.getJSONArray("books").getJSONObject(0).getInt("paperOffset"))
 assertFalse(book.has("paperOffset"))
 assertSame(restored,recoverProgress(restored,raw))
 assertSame(db,recoverProgress(db,"broken"))
 book.put("paperText","replacement")
 assertSame(db,recoverProgress(db,raw))
 }
 @Test fun directionHints(){
 for(hint in listOf("ar_EG","ckb","az-Arab","ps","עברית","Urdu","fa-IR"))assertEquals(-1,readingFlow("Chapter",hint))
 assertEquals(1,readingFlow("Chapter","az-Latn"))
 }
 @Test fun linkedBook(){
 val b=JSONObject().with("documentType" to "PDF")
 assertTrue(b.linked()&&b.readable())
 assertFalse(b.with("documentType" to "unknown").readable())
 }
}
