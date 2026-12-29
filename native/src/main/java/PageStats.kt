package app.q04ti.shelf.compose

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import org.json.*
import kotlinx.coroutines.*

import java.time.LocalDate
import androidx.compose.ui.graphics.Color

internal fun JSONObject.readPages(start:Int,end:Int,day:LocalDate=LocalDate.now()):JSONObject {
 if(end<=start)return this
 val date=day.toString()
 val counts=optJSONObject("readPages")?:JSONObject()
 val high=if(str("countDate")==date)optInt("countEnd") else 0
 val delta=(end-maxOf(high,start)).coerceAtLeast(0)
 if(delta==0)return this
 return with("readPages" to counts.with(date to counts.optInt(date)+delta),"countDate" to date,"countEnd" to end)
}

internal fun dailyPages(books:List<JSONObject>,logs:List<JSONObject>):Map<String,Int>{
 val totals=logs.groupingBy{it.id() to it.str("date")}.fold(0){sum,log->sum+log.optInt("pages").coerceAtLeast(0)}.toMutableMap()
 for(b in books){
 val counts=b.optJSONObject("readPages")?:continue
 for(day in counts.keys()){
 val key=b.id() to day
 totals[key]=maxOf(totals[key]?:0,counts.optInt(day))
 }
 }
 return totals.entries.groupingBy{it.key.second}.fold(0){sum,e->sum+e.value}
}

internal fun JSONObject.genreLabel()=str("genre").trim().lowercase().ifBlank{
 // Default classifications for the bundled editions only. A user edit takes priority.
 when(optInt("archiveId")){
 11,16,55,46 -> "fantasy"
 1342,1260,768,158,161,105,141,121 -> "romance"
 84,345,174,43,209 -> "gothic"
 1661,2852,244 -> "mystery"
 36,35,5230,159 -> "science fiction"
 2701,74,76,120,215,521,1257,1184 -> "adventure"
 98,135,2600,60 -> "historical fiction"
 236,113,45,514 -> "children’s fiction"
 205 -> "nature writing"
 2265 -> "drama"
 829,996 -> "satire"
 1400,730,766,1399,2554,28054 -> "literary fiction"
 else -> "unclassified"
 }
}

@Composable internal fun PageStats(lib:Library){
 val now=LocalDate.now()
 val pages=remember(lib.books,lib.logs){dailyPages(lib.books,lib.logs)}
 val run=remember(pages,now){
 var date=if((pages[now.toString()]?:0)>0)now else now.minusDays(1)
 var n=0
 while((pages[date.toString()]?:0)>0){n++;date=date.minusDays(1)}
 n
 }
 val week=(6 downTo 0).map{now.minusDays(it.toLong())}
 val high=week.maxOf{pages[it.toString()]?:0}.coerceAtLeast(1)
 Text("Pages per day · $run-day streak")
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
 for(day in week){
 val n=pages[day.toString()]?:0
 Column(horizontalAlignment=Alignment.CenterHorizontally){
 Hint(n.toString())
 Box(Modifier.height(46.dp).width(10.dp),contentAlignment=Alignment.BottomCenter){
 Box(Modifier.fillMaxWidth().height(maxOf(1f,46f*n/high).dp).background(if(n==0)Color.Gray else Color.White))
 }
 Hint(day.dayOfWeek.name.take(2))
 }
 }
 }
 val genres=remember(lib.books){lib.books.groupingBy{it.genreLabel()}.eachCount().entries.sortedByDescending{it.value}}
 Disclosure("Library genres"){
 for((name,count) in genres){
 Text(name.replaceFirstChar{it.uppercase()}+" · "+count)
 LinearProgressIndicator(progress={count.toFloat()/lib.books.size.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth(),color=Color.White,trackColor=Color.DarkGray)
 }
 Hint("Set a genre in Edit book → Collection & book details.")
 }
}
