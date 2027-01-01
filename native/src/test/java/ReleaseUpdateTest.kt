package app.q04ti.shelf.compose

import org.json.*
import org.junit.Assert.*
import org.junit.Test

class ReleaseUpdateTest {
 private val lite=BuildConfig.APPLICATION_ID.endsWith(".lite")
 private val prefix=if(lite)"Readvyn-Lite" else "Readvyn"
 private val other=if(lite)"Readvyn" else "Readvyn-Lite"
 private val standardId="app.q04ti.shelf.compose"
 private val liteId="$standardId.lite"
 @Test fun websiteAndBackup(){
 val data=JSONObject().put("package",if(lite)liteId else standardId).put("version","0.4.38").put("bytes",500L).put("sha256","a".repeat(64))
 val site=siteRelease(data.toString())
 assertEquals("https://readvyn.vercel.app/releases/$prefix-0.4.38.apk",site.url)
 val backup=site.copy(website=false)
 assertEquals(site,bestRelease("0.4.37",{site},{error("unexpected fallback")}))
 assertEquals(backup,bestRelease("0.4.37",{siteRelease("<html>")},{backup}))
 assertNull(bestRelease("0.4.38",{site},{throw PrivateFeed()}))
 assertEquals(backup,bestRelease("0.4.37",{site.copy(version="0.4.36")},{backup}))
 for((key,value) in listOf("package" to (if(lite)standardId else liteId),"sha256" to "bad","bytes" to 0,"version" to "../bad")){
  assertTrue(runCatching{siteRelease(JSONObject(data.toString()).put(key,value).toString())}.isFailure)
 }
 }
 @Test fun rebrandBridge(){
  val bridge=release("0.4.28").put("tag_name","readify-v0.4.28")
  val apk=releaseFor(JSONArray().put(bridge),"0.4.27")!!
  assertTrue(apk.url.endsWith("readify-v0.4.28/$prefix-0.4.28.apk"))
  val legacy=apk.digest+"  Readify-0.4.28.apk"
  if(lite)assertTrue(runCatching{releaseChecksum(legacy)}.isFailure)
  else assertEquals(apk.version to apk.digest,releaseChecksum(legacy))
  assertTrue(ReleaseApk("0.4.29",3456,apk.digest).url.endsWith("readvyn-v0.4.29/$prefix-0.4.29.apk"))
 }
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
  val asset=JSONObject().put("name","$prefix-$v.apk").put("size",apk.bytes)
   .put("state","uploaded").put("digest","sha256:"+apk.digest).put("browser_download_url",apk.url)
  return JSONObject().put("tag_name","readvyn-v$v").put("draft",false)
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
  for((k,value) in listOf("name" to "Readvyn-Lite.apk","digest" to "sha256:bad","size" to 0,
    "size" to 400000000,"browser_download_url" to "https://example.org/file","state" to "open")){
   val r=release()
   r.getJSONArray("assets").getJSONObject(0).put(k,value)
   assertNull(releaseFor(JSONArray().put(r),"0.4.9"))
  }
 }
 @Test fun rejectsOtherChannels(){
  for(tag in listOf("readvyn-lite-v0.4.10","readvyn-v0.4.10-beta","readvyn-v../evil","readvyn-v999999999999.0.1"))
   assertNull(releaseFor(JSONArray().put(release().put("tag_name",tag)),"0.4.9"))
 }

 @Test fun checksumFallbackOnlyAcceptsMatchingEdition(){
  val digest="a".repeat(64)
  assertEquals("0.4.20" to digest,releaseChecksum("$digest  $prefix-0.4.20.apk\r\n"))
  for(name in listOf("$other-0.4.20.apk","Readvyn-lite-1.0.0.apk","$prefix-../x.apk","$prefix-0.4.20.apk\nother","$prefix-1.2.apk"))
   assertTrue(runCatching{releaseChecksum("$digest  $name")}.isFailure)
 }
}
