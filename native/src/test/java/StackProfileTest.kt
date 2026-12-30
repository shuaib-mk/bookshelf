package app.q04ti.shelf.compose

import org.junit.Assert.*
import org.junit.Test

class StackProfileTest {
 @Test fun stacksMirrorAndReverse(){
  for(i in 0..100){
   val t=i/100f
   val f=stackShare(8,10,17,t,1)
   assertEquals(f,stackShare(10,8,17,1-t,1),.00001f)
   assertEquals(1f-f,stackShare(8,10,17,t,-1),.00001f)
  }
  assertEquals(0f,stackShare(0,0,0,0f,1),0f)
  assertEquals(1f,stackShare(8,9,9,1f,1),0f)
 }
 @Test fun pagesMeetBothStacks(){
  val mesh=SpreadMesh()
  val profile=StackProfile()
  for(side in listOf(1,-1))for(share in listOf(0f,.5f,1f)){
   profile.set(share,42f,false)
   for(t in listOf(0f,1f)){
    mesh.update(1080f,2340f,side,t,.1f,.3f,profile=profile)
    val dest=if(t==0f)side else -side
    val verts=if(t==0f)mesh.front else mesh.back
    for(k in 0..SpreadMesh.X){
     val u=k.toFloat()/SpreadMesh.X
     val index=2*(if(dest>0)k else SpreadMesh.X-k)
     assertEquals(dest*1080f*u,verts[index],.001f)
     assertEquals(-1080f*profile.height(u,dest),verts[index+1],.001f)
    }
   }
  }
 }
 @Test fun edgeGrowsWhileSewingStaysFixed(){
  val profile=StackProfile()
  var previous=-1f
  for(i in 0..100){
   profile.set(i/100f,38f,true)
   assertEquals(0f,profile.height(0f,-1),0f)
   assertTrue(profile.height(1f,-1)>previous)
   previous=profile.height(1f,-1)
  }
 }
}
