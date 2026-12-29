package app.q04ti.shelf.compose

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

internal class TourTargets {
 val nodes=mutableMapOf<String,LayoutCoordinates>()
}
internal val localTour=staticCompositionLocalOf<TourTargets?>{null}
@Composable internal fun Modifier.guide(id:String):Modifier{
 val tour=localTour.current?:return this
 return onGloballyPositioned{tour.nodes[id]=it}
}
internal data class Tip(val id:String,val tab:Int,val title:String,val body:String,val panel:String="")
private val tips=listOf(
 Tip("add",1,"Start with a book","Tap + to add a book you own, or enter its title and author yourself."),
 Tip("lookup",1,"Find your edition","Enter a title, author or ISBN here, then tap Find editions. Check the details and tap Save book.","Add book"),
 Tip("barcode",1,"Scan a physical copy","Scan the ISBN or choose a barcode photo. Use Book photos below to add the front, spine and back.","Add book"),
 Tip("search",1,"Find books online","This search looks through your library and online catalogs."),
 Tip("source",1,"Choose a source","Try Gutenberg, Internet Archive, Open Library or Wikisource. Download text to read offline. A catalog entry alone only saves details.","Search"),
 Tip("book",1,"Pick up a book","Tap a cover or spine to open the 3D book. Drag to rotate it. Tap Read to begin, or attach a text file if the book has no text."),
 Tip("organize",1,"Arrange your shelves","Use this menu to move books, add decorations and bookends, or change the wood finish."),
 Tip("queue",0,"Your reading queue","Set a book’s status in Details. Home keeps current reads and your next four picks together."),
 Tip("resume",0,"Read your way","Drag a corner to turn a page. Pinch inward for two pages. Tap the center for paper, type size and page tools."),
 Tip("timer",2,"Time a session","Choose your book and duration. Tap the hourglass to rotate it. Stop the session to log your pages."),
 Tip("pencil",3,"Capture a thought","Use the pencil to save a note or quote. Long-press a note to pin or unpin it."),
 Tip("goal",4,"See your progress","Check reading time, streaks and finished books. Set your goals in Home settings."),
 Tip("settings",0,"Bring your library","Open Settings for imports, backups and the option to replay this tour."),
 Tip("imports",0,"Import from another app","Open Backups & imports for CSV book lists, Kindle clippings or a Readvyn backup.","Settings")
)

@Composable internal fun Walkthrough(tour:TourTargets,hasBooks:Boolean,barHeight:Dp,show:(Tip)->Unit,close:()->Unit){
 val steps=remember(hasBooks){tips.filter{hasBooks||it.id !in listOf("book","resume","timer","pencil")}}
 var index by rememberSaveable{mutableIntStateOf(0)}
 val step=steps[index.coerceIn(steps.indices)]
 val ms=motionDuration.current
 BackHandler{if(index>0)index-- else close()}
 BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit){detectTapGestures{}}){
 val w=constraints.maxWidth.toFloat()
 val h=constraints.maxHeight.toFloat()
 val density=LocalDensity.current
 var target by remember(index,w,h){mutableStateOf<Rect?>(null)}
 var fallback by remember(index,w,h){mutableStateOf(false)}
 LaunchedEffect(index,w,h){
 show(step)
 // Follow layout and graphics-layer motion while the destination settles.
 delay(ms.toLong().coerceAtMost(240))
 repeat(24){frame->
 val node=tour.nodes[step.id]?.takeIf{it.isAttached}
 val rect=node?.boundsInRoot()
 if(rect!=null&&rect.width>4&&rect.height>4)target=rect
 if(frame==23&&target==null)target=tour.nodes[listOf("Home","Library","Reading","Notes","Stats")[step.tab]]?.takeIf{it.isAttached}?.boundsInRoot()
 delay(35)
 }
 fallback=true
 }
 if(target==null&&!fallback)return@BoxWithConstraints
 val r=target
 val safeTop=with(density){WindowInsets.safeDrawing.getTop(this).toDp()}+6.dp
 val safeBottom=with(density){WindowInsets.safeDrawing.getBottom(this).toDp()}+barHeight
 val above=r!=null && r.top-with(density){safeTop.toPx()}>h-r.bottom-with(density){safeBottom.toPx()}
 val offset=with(density){(if(above)h-(r?.top?:h) else r?.bottom?:0f).toDp()}
 Canvas(Modifier.matchParentSize()){
 val hole=r?.inflate(3.dp.toPx())?.let{RoundRect(it,CornerRadius(minOf(it.width,it.height)*.32f))}
 if(hole!=null){
 val contour=Path().apply{addRoundRect(hole)}
 drawPath(contour,Color.Black,style=Stroke(3.dp.toPx()))
 drawPath(contour,Color.White,style=Stroke(1.5.dp.toPx()))
 val anchor=Offset(r.center.x,if(above)hole.top else hole.bottom)
 val tip=Offset(r.center.x.coerceIn(size.width*.12f,size.width*.88f),anchor.y+(if(above)-28f else 28f)*density.density)
 drawLine(Color.Black,anchor,tip,3.dp.toPx())
 drawLine(Color.White,anchor,tip,1.dp.toPx())
 drawCircle(Color.White,3.dp.toPx(),tip)
 }
 }
 val top=if(above)safeTop else maxOf(safeTop,offset+30.dp)
 val bottom=if(above)maxOf(safeBottom,offset+30.dp) else safeBottom
 Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(top=top,bottom=bottom),contentAlignment=if(above)Alignment.BottomCenter else Alignment.TopCenter){
 Column(Modifier.widthIn(max=440.dp).fillMaxWidth().padding(horizontal=14.dp).background(Color(0xfa080808),androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).padding(horizontal=12.dp,vertical=6.dp)){
 Column(Modifier.weight(1f,false).verticalScroll(key(index){rememberScrollState()}).padding(4.dp)){
 Title(step.title,21)
 Spacer(Modifier.height(6.dp))
 Text(step.body,fontSize=14.sp,lineHeight=19.sp,color=Color.White)
 }
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
 TextButton(close){Text("Skip")}
 Text("${index+1} / ${steps.size}",Modifier.weight(1f),fontSize=12.sp,maxLines=1)
 if(index>0)TextButton({index--}){Text("Back")}
 Button({if(index==steps.lastIndex)close() else index++}){Text(if(index==steps.lastIndex)"Done" else "Next")}
 }
 }
 }
 }
}
