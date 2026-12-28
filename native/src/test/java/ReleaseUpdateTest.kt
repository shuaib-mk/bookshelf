package app.q04ti.shelf.compose

import org.json.*
import org.junit.Assert.*
import org.junit.Test

class ReleaseUpdateTest {
 @Test fun promptChoicesApplyOnlyToThisRelease(){
  fun due(v:String,ignored:String="",later:String="",now:Long=10L)=promptDue(v,"0.4.16",ignored,later,20L,now)
  assertFalse(due("0.4.16"))
  assertTrue(due("0.4.17"))
  assertFalse(due("0.4.17",ignored="0.4.17"))
  assertFalse(due("0.4.17",later="0.4.17"))
  assertTrue(due("0.4.17",later="0.4.17",now=20L))
  assertTrue(due("0.4.18","0.4.17","0.4.17"))
 }
 private fun release(v:String="0.4.10"):JSONObject{
  val apk=ReleaseApk(v,3456L,"a".repeat(64))
  val asset=JSONObject().put("name","Readify-$v.apk").put("size",apk.bytes)
   .put("state","uploaded").put("digest","sha256:"+apk.digest).put("browser_download_url",apk.url)
  return JSONObject().put("tag_name","readify-v$v").put("draft",false)
   .put("prerelease",false).put("assets",JSONArray().put(asset))
 }
 @Test fun selectsNewestStable(){
  val all=JSONArray().put(release("0.4.8")).put(release()).put(release("0.4.9"))
   .put(release("1.0.0").put("prerelease",true)).put(release("2.0.0").put("draft",true))
  assertEquals("0.4.10",releaseFor(all,"0.4.9")?.version)
  assertNull(releaseFor(all,"0.4.10"))
  assertNull(releaseFor(all,"1.1.0"))
 }
 @Test fun rejectsUnsafeAssets(){
  for((k,value) in listOf("name" to "Readify-Lite.apk","digest" to "sha256:bad","size" to 0,
    "size" to 400000000,"browser_download_url" to "https://example.org/file","state" to "open")){
   val r=release()
   r.getJSONArray("assets").getJSONObject(0).put(k,value)
   assertNull(releaseFor(JSONArray().put(r),"0.4.9"))
  }
 }
 @Test fun rejectsOtherChannels(){
  for(tag in listOf("readify-lite-v0.4.10","readify-v0.4.10-beta","readify-v../evil","readify-v999999999999.0.1"))
   assertNull(releaseFor(JSONArray().put(release().put("tag_name",tag)),"0.4.9"))
 }

 @Test fun checksumFallbackOnlyAcceptsStandardApks(){
  val digest="a".repeat(64)
  assertEquals("0.4.20" to digest,releaseChecksum("$digest  Readify-0.4.20.apk\r\n"))
  for(name in listOf("Readify-lite-1.0.0.apk","Readify-../x.apk","Readify-0.4.20.apk\nother","Readify-1.2.apk"))
   assertTrue(runCatching{releaseChecksum("$digest  $name")}.isFailure)
 }
}
