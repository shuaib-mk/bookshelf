package app.q04ti.shelf.compose

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.*

internal data class ReadingWeek(val start:LocalDate,val days:List<List<JSONObject>>,val previous:Long,val finished:Int){
 val seconds=days.map{day->day.sumOf{it.readSeconds()}}
 val total=seconds.sum()
 val counts=days.map{entries->entries.distinctBy{it.id()}.size}
 val pages=days.sumOf{day->day.sumOf{it.optInt("pages")}}
 val ranking=days.flatten().groupBy{it.id()}.entries.sortedWith(
  compareByDescending<Map.Entry<String,List<JSONObject>>>{it.value.sumOf{row->row.readSeconds()}}
   .thenByDescending{it.value.sumOf{row->row.optInt("pages")}})
}

internal fun readingWeek(start:LocalDate,activity:List<JSONObject>,books:List<JSONObject>):ReadingWeek{
 val end=start.plusDays(6)
 val days=activity.groupBy{it.str("date")}
 val previous=(1L..7L).sumOf{days[start.minusDays(it).toString()].orEmpty().sumOf{row->row.readSeconds()}}
 val finished=(start.year..end.year).sumOf{year->finishedIn(books,year).count{it.str("finished") in start.toString()..end.toString()}}
 return ReadingWeek(start,List(7){days[start.plusDays(it.toLong()).toString()].orEmpty()},previous,finished)
}

internal val weekLeft=intArrayOf(10,268,521,775,1026,1279,1527)
internal val weekRight=intArrayOf(251,504,757,1009,1261,1511,1764)
internal fun timeLabel(s:Long)=when{
 s<60->"${s}s"
 s<3600->"${s/60}m"
 else->"${s/3600}h ${s/60%60}m"
}

@Composable internal fun WeeklyShelf(lib:Library){
 val today=LocalDate.now()
 val monday=today.minusDays(today.dayOfWeek.value-1L)
 var offset by remember{mutableIntStateOf(0)}
 val selection=remember(offset){mutableIntStateOf(-1)}
 var all by remember(offset){mutableStateOf(false)}
 val activity=remember(lib.logs,lib.books){lib.data.readingActivity()}
 val week=remember(activity,lib.books,monday,offset){readingWeek(monday.minusWeeks(offset.toLong()),activity,lib.books)}
 val titles=remember(lib.books){lib.books.associateBy{it.id()}}
 val streak=remember(activity,today){streak(activity).first}
 val motion=lib.data.optInt("motionMs",310)>0
 val format=remember{DateTimeFormatter.ofPattern("MMM d")}
 val options=remember{mutableStateOf(false)}
 Column(Modifier.fillMaxWidth().padding(top=14.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Title("Stats",32,Modifier.weight(1f))
   Box{
    TextButton({options.value=true}){Text((if(offset==0)"This week" else if(offset==1)"Last week" else week.start.format(format)+" – "+week.start.plusDays(6).format(format))+"  ⌄",fontFamily=serif,fontSize=17.sp)}
    DropdownMenu(options.value,{options.value=false},containerColor=card){
     listOf("This week" to 0,"Previous week" to offset+1,"Next week" to offset-1).filter{it.second>=0}.forEach{(label,index)->
      DropdownMenuItem({Text(label)},onClick={offset=index;options.value=false})
     }
    }
   }
  }
  HorizontalDivider(color=lineColor)
  Column(Modifier.guide("goal")){
   Text(if(week.total==0L)"Books read" else "Reading time",fontFamily=serif,color=muted,fontSize=17.sp)
   Title(if(week.total==0L)week.ranking.size.toString() else timeLabel(week.total),44)
   val delta=week.total-week.previous
   Hint(when{
    week.previous==0L->if(week.total==0L)"Books per day · No timed sessions" else "No timed sessions the week before"
    delta==0L->"Same as the previous week"
    else->(if(delta>0)"↑ " else "↓ ")+(abs(delta)*100.0/week.previous).roundToInt()+"% from the previous week"
   })
  }
  WeekInteraction(week,selection,titles,motion,all){all=false}
  // Slide this group as a unit without recording each cover again during expansion.
  Column(Modifier.graphicsLayer(),verticalArrangement=Arrangement.spacedBy(14.dp)){
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   listOf(week.pages to "Pages read",streak to "Day streak",week.finished to "Books finished").forEachIndexed{i,(value,label)->
    if(i>0)VerticalDivider(Modifier.height(38.dp),color=lineColor)
    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
     Title(value.toString(),28)
     Text(label,color=muted,fontSize=12.sp)
    }
   }
  }
  HorizontalDivider(color=lineColor)
  Row(verticalAlignment=Alignment.CenterVertically){
   Title("Most read",24,Modifier.weight(1f))
   if(week.ranking.size>2)TextButton({all=!all}){Text(if(all)"Show less" else "View all  ›")}
  }
  if(week.ranking.isEmpty())Hint("No books recorded for this week.")
  var limit by remember(week,all){mutableIntStateOf(if(all)12 else 2)}
  week.ranking.take(limit).forEach{(id,rows)->
   val book=titles[id]
   val seconds=rows.sumOf{it.readSeconds()}
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
    if(book!=null)Pic(book,false,Modifier.size(46.dp,68.dp).clip(RoundedCornerShape(4.dp))){selection.intValue=week.days.indexOfLast{d->d.any{it.id()==id}}}
    Column(Modifier.weight(1f)){
     Text(book?.str("title")?:"Removed book",fontFamily=serif,fontSize=18.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
     Text(book?.str("author").orEmpty(),fontSize=13.sp,color=muted,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
    Text(if(seconds>0)timeLabel(seconds) else "Untimed",fontFamily=serif,fontSize=16.sp)
   }
  }
  if(all&&limit<week.ranking.size)TextButton({limit+=12}){Text("More books")}
  HorizontalDivider(color=lineColor)
  }
 }
}

// Isolate interaction from the rankings, covers and header.
@Composable private fun ColumnScope.WeekInteraction(week:ReadingWeek,selection:MutableIntState,titles:Map<String,JSONObject>,motion:Boolean,all:Boolean,collapse:()->Unit){
 var chosen by selection
 BackHandler(chosen>=0||all){if(chosen>=0)chosen=-1 else collapse()}
  val dateFormat=remember{DateTimeFormatter.ofPattern("EEEE, MMM d")}
  val dayLabels=remember(week.start,dateFormat){List(7){week.start.plusDays(it.toLong()).format(dateFormat)}}
  // Keep one bounded panel measured. Clip the reveal in layout, without rebuilding
  // the panel or drawing it while closed. Retain the last day during the exit.
  var lastDay by remember(week.start){mutableIntStateOf(week.days.indexOfLast{it.isNotEmpty()}.coerceAtLeast(0))}
  val visible=chosen>=0
  if(visible && chosen!=lastDay)SideEffect{lastDay=chosen}
  val current=if(visible)chosen else lastDay
  val reveal by animateFloatAsState(if(visible)1f else 0f,
   if(motion)tween(if(visible)240 else 210) else snap(),label="Day reveal")
  val opacity by animateFloatAsState(if(visible)1f else 0f,
   if(motion)spring() else snap(),label="Day fade")
  Column{
   WeekChart(week,selection,motion){chosen=if(chosen==it)-1 else it}
   val index=current
   Column(Modifier.fillMaxWidth().clipToBounds().layout{measurable,constraints->
    val panel=measurable.measure(constraints)
    val height=(panel.height*reveal).roundToInt().coerceIn(0,panel.height)
    layout(panel.width,height){
     if(height>0)panel.placeRelativeWithLayer(0,height-panel.height){alpha=opacity}
    }
   }.padding(top=14.dp).background(card,RoundedCornerShape(16.dp)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){
     Title(dayLabels[index],18,Modifier.weight(1f))
     TextButton({chosen=-1}){Text("Close")}
    }
    val rows=week.days[index]
    if(rows.isEmpty())Hint("No reading recorded")
    var count by remember(index){mutableIntStateOf(5)}
    if(!visible&&count>5)LaunchedEffect(index){kotlinx.coroutines.delay(250);count=5}
    rows.take(count).forEach{entry->
     Text(titles[entry.id()]?.str("title")?:"Removed book",fontFamily=serif)
     Hint(if(entry.optBoolean("readerDay"))"Read without timer" else listOf(entry).durationLabel()+" · "+entry.optInt("pages")+" pages")
    }
    if(count<rows.size)TextButton({count+=10}){Text("More sessions")}
   }
  }
}

private data class ChartArt(val bindings:ImageBitmap,val wood:ImageBitmap)
private var cachedChart:ChartArt?=null

@Composable private fun WeekChart(week:ReadingWeek,selection:IntState,motion:Boolean,select:(Int)->Unit){
 val resources=LocalContext.current.resources
 val art by produceState(cachedChart){
  if(value==null){
   value=withContext(Dispatchers.Default){
    fun decode(id:Int)=BitmapFactory.decodeResource(resources,id,BitmapFactory.Options().apply{inSampleSize=2}).also{it.prepareToDraw()}.asImageBitmap()
    ChartArt(decode(R.drawable.week_bindings),decode(R.drawable.walnut))
   }
   cachedChart=value
  }
 }
 val chartHeight by animateDpAsState(if(week.total==0L)170.dp else 192.dp,if(motion)tween(280) else snap(),label="Shelf space")
 val peak=week.seconds.maxOrNull()!!.coerceAtLeast(1L)
 Box(Modifier.fillMaxWidth().graphicsLayer(),contentAlignment=Alignment.Center){
 Column(Modifier.widthIn(max=540.dp).fillMaxWidth()){
  Row(Modifier.fillMaxWidth()){
   week.seconds.forEachIndexed{i,seconds->
    DayBinding(i,seconds,week,selection,motion,peak,chartHeight,art,select)
   }
  }
  Canvas(Modifier.fillMaxWidth().height(13.dp).clip(RoundedCornerShape(3.dp))){
   drawRect(Color(0xff6b4025))
   art?.wood?.let{drawImage(it,dstSize=IntSize(size.width.toInt(),size.height.toInt()),alpha=.65f)}
   drawRect(Brush.verticalGradient(0f to Color(0x92000000),.23f to Color(0x44edbb89),.38f to Color.Transparent,1f to Color(0xce000000)))
  }
  Row(Modifier.fillMaxWidth().padding(top=4.dp)){
   "MTWTFSS".forEachIndexed{i,c->
    Box(Modifier.weight(1f).clickable{select(i)},contentAlignment=Alignment.Center){
     Text(c.toString(),fontFamily=serif,color=if(selection.intValue==i)Color.White else muted)
    }
   }
  }
 }
 }
}

@Composable private fun RowScope.DayBinding(i:Int,seconds:Long,week:ReadingWeek,selection:IntState,motion:Boolean,peak:Long,chartHeight:Dp,art:ChartArt?,select:(Int)->Unit){
    val isSelected by remember(selection,i){derivedStateOf{selection.intValue==i}}
    val active=week.days[i].isNotEmpty()
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val lift by animateFloatAsState(if(pressed)1.22f else if(isSelected)1f else 0f,
     animationSpec=if(motion)spring(.68f,380f) else snap(),label="Binding lift")
    val target=when{
     week.total==0L&&active->week.counts[i].toFloat()/week.counts.maxOrNull()!!.coerceAtLeast(1)
     week.total==0L->.58f
     else->seconds.toFloat()/peak
    }
    val fraction by animateFloatAsState(target,
     animationSpec=if(motion)spring(.88f,260f) else snap(),label="Reading duration")
    val label=when{week.total==0L&&active->week.counts[i].toString()
     seconds>=3600->if(seconds<6000)"${seconds/60}m" else "%.1fh".format(seconds/3600.0)
     seconds>0->timeLabel(seconds)
     active->"Read"
     else->"–"}
    val date=week.start.plusDays(i.toLong())
    Column(Modifier.weight(1f).height(chartHeight).semantics{
     contentDescription="$date, "+(if(seconds==0L&&active)"Untimed reading, ${week.counts[i]} books" else timeLabel(seconds))
     this.selected=isSelected
    }.clickable(source,null,role=Role.Button,onClickLabel="Show sessions"){select(i)},
     horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Bottom){
     Column(Modifier.fillMaxWidth().padding(horizontal=2.dp).graphicsLayer{
       translationY=-lift*13.dp.toPx()
       rotationZ=lift*(i-3)*.85f
       rotationY=lift*(3-i)*3f
       scaleX=1f+.035f*lift
       transformOrigin=TransformOrigin(.5f,1f)
      },horizontalAlignment=Alignment.CenterHorizontally){
      Text(label,Modifier.graphicsLayer{
       val space=(chartHeight-47.dp).toPx()
       translationY=space-max(28.dp.toPx(),space*fraction)
      },fontSize=13.sp,fontFamily=serif,maxLines=1,color=if(active)Color.White else muted)
      Spacer(Modifier.height(5.dp))
      Canvas(Modifier.fillMaxWidth().height(chartHeight-47.dp).graphicsLayer{alpha=if(active)1f else .37f}){
       val img=art?.bindings?:return@Canvas
       val h=max(28.dp.toPx(),size.height*fraction)
       val left=weekLeft[i]*img.width/1776
       val right=weekRight[i]*img.width/1776
       val w=size.width.roundToInt()
       val bottom=size.height.roundToInt()
       val top=bottom-h.roundToInt()
       // Keep the gilt bands and centre stamp independent of the length of the cloth.
       val band=min(h*.18f,w*.42f).roundToInt()
       val stamp=min(h*.46f,w*.85f).roundToInt()
       val mid=(top+bottom-stamp)/2
       fun strip(a:Int,b:Int,y:Int,end:Int){
        if(end>y)drawImage(img,IntOffset(left,a*img.height/888),IntSize(right-left,(b-a)*img.height/888),IntOffset(0,y),IntSize(w,end-y))
       }
       strip(5,96,top,top+band)
       strip(96,292,top+band,mid)
       strip(292,512,mid,mid+stamp)
       strip(512,789,mid+stamp,bottom-band)
       strip(789,882,bottom-band,bottom)
      }
     }
    }
}
