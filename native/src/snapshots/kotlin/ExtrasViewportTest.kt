package app.q04ti.shelf.compose

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.concurrent.TimeUnit
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w320dp-h568dp")
class ExtrasViewportTest {
 @Test fun dialogKeepsALongCatalogBounded(){
  val controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
  try{
   val seen=mutableSetOf<Int>()
   controller.get().setContent{
    ShelfDialog(onDismissRequest={},scrollContent=false,title={Text("Shelf extras")},confirmButton={Text("Close")}){
     Column(Modifier.fillMaxWidth()){
      LazyColumn(Modifier.weight(1f,fill=false)){
       items(650){i->
        SideEffect{seen.add(i)}
        Text("Decor $i",Modifier.height(72.dp))
       }
      }
     }
    }
   }
   shadowOf(Looper.getMainLooper()).idleFor(650,TimeUnit.MILLISECONDS)
   check(0 in seen && seen.size<20){"Expected a bounded set of rows, saw "+seen.size}
  }finally{controller.pause().stop().destroy()}
 }
}
