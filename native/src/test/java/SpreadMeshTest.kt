package app.q04ti.shelf.compose

import org.junit.Assert.*
import org.junit.Test

class SpreadMeshTest {
 @Test fun freeEdgeFollowsThenSettles(){
 for(rate in listOf(30,60,90,120)){
 val spring=LeafInertia()
 assertTrue(spring.follow(.48f,1f/rate)<0f)
 repeat(rate/2){spring.follow(.48f,1f/rate)}
 assertEquals(0f,spring.follow(.48f,1f/rate),.0001f)
 assertTrue(spring.follow(.23f,1f/rate)>0f)
 }
 }
 @Test fun releaseNeverOvershootsOrReverses(){
 for(speed in listOf(-5f,0f,.8f,2f,12f)){
 var last=0f
 for(i in 0..100){
 val current=spreadSettle(i/100f,speed)
 assertTrue(current>=last&&current<=1f)
 last=current
 }
 assertEquals(1f,last,.0001f)
 }
 }
 @Test fun pinchKeepsFocusAndResetsAtFit(){
 for((w,h) in listOf(1080f to 2340f,1600f to 2560f,2560f to 1600f)){
 val camera=SpreadCamera().transform(w,h,w*.7f,h*.6f,0f,0f,2f)
 assertEquals(w*.7f,(w*.7f-w*.5f)*camera.scale+w*.5f+camera.x,.001f)
 assertEquals(h*.6f,camera.localY(h*.6f,h),.001f)
 val moved=camera.transform(w,h,w*.5f,h*.5f,12f,-20f,1f)
 assertEquals(camera.x+12f,moved.x,.001f)
 assertEquals(camera.y-20f,moved.y,.001f)
 assertEquals(SpreadCamera(),moved.transform(w,h,0f,0f,0f,0f,.1f))
 }
 }
 @Test fun bindingIsAttachedToPaperRatherThanTheScreen(){
 for(side in listOf(1,-1)){
 assertEquals(.4f,bindingLight(0f,side),.001f)
 assertEquals(1f,bindingLight(.17f,side),.001f)
 assertEquals(1f,bindingLight(1f,side),.001f)
 }
 }
 @Test fun mapsVisibleSheetOnly(){
 assertEquals(0f,spreadGrip(150f,1000f),.001f)
 assertEquals(500f,spreadGrip(500f,1000f),.001f)
 assertEquals(1000f,spreadGrip(840f,1000f),.001f)
 }
 @Test fun gripLeadsAndGutterStaysFixed(){
 val mesh=SpreadMesh()
 for(dir in listOf(1,-1))for(row in listOf(0,12,24)){
 mesh.update(500f,900f,dir,.3f,0f,row/24f)
 fun tip(j:Int)=dir*mesh.back[2*(j*33+if(dir==1)0 else 32)]
 if(row==12)assertEquals(tip(0),tip(24),.01f) else assertTrue(tip(row)<tip(24-row)-40f)
 for(j in 0..24){
 val k=2*(j*33+if(dir==1)0 else 32)
 assertEquals(0f,mesh.front[k],.01f)
 assertEquals(j*37.5f,mesh.front[k+1],.01f)
 }
 }
 }
 @Test fun edgeDoesNotCupAtTheFinger(){
 val mesh=SpreadMesh()
 for(dir in listOf(-1,1))for(grip in listOf(.02f,.5f,.9f))for(lag in listOf(-.11f,0f,.11f))for(i in 1..99){
 mesh.update(500f,900f,dir,i/100f,.32f,grip,inertia=lag)
 fun tip(j:Int)=mesh.back[2*(j*33+if(dir==1)0 else 32)]
 for(j in 1..23)assertEquals((tip(j-1)+tip(j+1))/2,tip(j),.001f)
 }
 }
 @Test fun curvedSheetsJoinAtBothEnds(){
 val mesh=SpreadMesh()
 for(side in listOf(-1,1))for(grip in listOf(.01f,.5f,.99f))for(end in listOf(0f,1f)){
 mesh.update(500f,900f,side,end,.42f,grip)
 val vertices=if(end==0f)mesh.front else mesh.back
 val sign=if(end==0f)side else -side
 for(row in 0..24)for(col in 0..32){
 val u=col/32f
 val index=2*(row*33+if(sign>0)col else 32-col)
 assertEquals(sign*500f*u,vertices[index],.001f)
 assertEquals(900f*row/24-500f*arch(u),vertices[index+1],.001f)
 }
 }
 }
 @Test fun liftedSheetHasOnlyGestureCurl(){
 val mesh=SpreadMesh()
 for(side in listOf(-1,1))for(t in listOf(.36f,.5f,.64f)){
 mesh.update(500f,900f,side,t,.28f,.8f)
 val front=mesh.front.copyOf()
 val back=mesh.back.copyOf()
 mesh.update(500f,900f,side,t,.28f,.8f,0f)
 assertArrayEquals(front,mesh.front,.001f)
 assertArrayEquals(back,mesh.back,.001f)
 }
 }
 @Test fun singlePageStartsFlat(){
 val mesh=SpreadMesh()
 mesh.update(500f,900f,1,0f,0f,.5f,0f)
 for(k in 0..32)assertEquals(0f,mesh.front[2*k+1],.001f)
 assertTrue(arch(.42f)>arch(1f))
 }
 @Test fun fullTravelAndReversal(){
 val mesh=SpreadMesh()
 for(step in 0..100){
 mesh.update(500f,900f,1,step*.01f,.32f,.1f)
 assertTrue(mesh.front.all{it.isFinite()})
 assertTrue(mesh.back.all{it.isFinite()})
 }
 assertEquals(-500f,mesh.back[0],.01f)
 mesh.update(500f,900f,1,0f,0f,.1f)
 assertEquals(500f,mesh.front[64],.01f)
 }
}
