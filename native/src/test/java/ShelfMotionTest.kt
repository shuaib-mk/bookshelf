package app.q04ti.shelf.compose

import org.junit.Assert.*
import org.junit.Test

class ShelfMotionTest {
 @Test fun coverAlwaysClearsFirstLeaf(){
  for(i in 0..1000){
   val t=i/1000f
   assertTrue(OpeningLeaves.cover(t)>=OpeningLeaves.phase(0,t))
  }
 }
 @Test fun boardOpensContinuouslyAndLocksFlat(){
  var last=0f
  for(i in 0..100){
   val depth=deckDepth(i/100f)
   assertTrue(depth>=last&&depth<=1f)
   assertTrue(depth-last<.07f)
   last=depth
  }
  assertEquals(1f,last,.0001f)
 }
 @Test fun onlyNewBooksOverflowingARowUnfold(){
  assertTrue(shouldUnfold(3,4,21,22,true))
  assertFalse(shouldUnfold(3,3,21,22,true))
  assertFalse(shouldUnfold(3,4,21,21,true))
  assertFalse(shouldUnfold(3,4,21,22,false))
  assertFalse(shouldUnfold(0,4,0,21,true))
 }
}
