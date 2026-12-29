package app.q04ti.shelf.compose

import android.graphics.Bitmap
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.sync.withLock
import kotlin.math.*

/** One scheduler for all rows without a trailing vine. Select the landing
 * surface only once the shared flight path is free, after any scroll. */
@Composable internal fun ShelfVisitors(items:List<Slot>,places:Map<String,Place>,contacts:Map<String,ShelfContact>,
 edge:Float,viewport:State<IntRange>,scroll:ScrollState,home:Boolean,height:Int,density:Float){
 if(!LocalWindowInfo.current.isWindowFocused)return
 val art=artLocal.current
 val hosts=remember(items,places,contacts,edge){
  items.filter{it.ids.size==1||studioByCode[it.decor]?.plantDecor==true}.groupBy{
   val p=places.getValue(it.key);((p.y+p.height)/213).toInt()
  }.filterValues{row->row.none{it.decor=="studio:pothos"}}
 }
 if(hosts.isEmpty())return
 val clock=remember{Animatable(0f)}
 var current by remember{mutableStateOf<Habitat?>(null)}
 var leaf by remember{mutableStateOf<Bitmap?>(null)}
 val visitor=remember(current){current?.let{Visitor(it,it.pot.hashCode())}}
 val latest by rememberUpdatedState(visitor)
 LaunchedEffect(hosts,viewport,height,home){
  var last=-1
  delay(5200)
  while(isActive){
   wildlifeTurn.withLock{
    val visible=viewport.value
    val candidates=hosts.keys.filter{row->row in visible&&(home||(row*213+105)*density-scroll.value in 0f..height.toFloat())}
    val index=candidates.filter{it!=last}.randomOrNull()?:candidates.firstOrNull()
    if(index!=null&&!scroll.isScrollInProgress){
     val row=hosts.getValue(index)
     val green=row.firstOrNull{it.decor.isNotEmpty()}
     val slot=row.filter{it.ids.size==1}.randomOrNull()
     val book=slot?.let{places[it.key]}
     val pose=slot?.let{contacts[it.key]}
     val plant=green?.let{places[it.key]}
     val perch=plant?:Place(edge*.5f-42,index*213+110f,84f,84f)
     leaf=withContext(Dispatchers.IO){art.leafTexture.value}
     current=Habitat(perch,book?.copy(x=pose?.left?:book.x),false,pose?.degrees?:0f,null,edge)
     try{
      val animal=snapshotFlow{latest}.filterNotNull().first()
      if(plant==null||book!=null&&kotlin.random.Random.nextBoolean())animal.visitBook() else animal.next(false,0)
      last=index
      clock.snapTo(0f)
      clock.animateTo(1f,tween(animal.duration,easing=LinearEasing))
     }finally{current=null}
     delay(14000L)
    }
   }
   delay(36000L)
  }
 }
 val perch=current?.pot?:return
 val insect=visitor?:return
 val image=leaf?:return
 val top=perch.y+perch.height-213f
 Canvas(Modifier.fillMaxWidth().offset(y=(top-80f).dp).height(320.dp).zIndex(8f)){
  val t=clock.value
  if(t>0f&&t<1f){
   val c=drawContext.canvas.nativeCanvas
   val h=perch.height*this.density
   c.save();c.translate(perch.x*this.density,(perch.y-top+80f)*this.density)
   insect.draw(c,perch.width*.5f*this.density,h*.21f,0f,h*.12f,t,h,image)
   c.restore()
  }
 }
}
