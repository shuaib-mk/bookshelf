package app.q04ti.shelf.compose

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch

private data class Lesson(val title:String,val topics:List<Pair<String,String>>)
private val lessons=listOf(
 Lesson("Your first book",listOf(
 "Add a book" to "Tap + on Home or Library. Search by title, author or ISBN, or enter the details yourself. Tap Save book.",
 "Have a physical copy?" to "Use Scan ISBN for the barcode. Open Book photos to capture the front, spine and back.",
 "Already have a list?" to "Home → Settings → Backups & imports accepts CSV lists, Kindle clippings and Readify backups."
 )),
 Lesson("Find something to read",listOf(
 "Search beyond your shelf" to "In Library, tap the magnifying glass. Tap Search in to switch from My library to Gutenberg, Open Library, Internet Archive or Wikisource.",
 "Read offline" to "Choose a result and download the text if available. A catalog entry alone saves the details. Wikisource downloads one page at a time.",
 "Bring your own text" to "Save a book, tap its cover and choose Read to open a plain text file or paste text. For an existing download, use Details → Edit book & photos."
 )),
 Lesson("Make the shelf yours",listOf(
 "Pick up a book" to "Tap a spine, then drag to rotate the book. Use the menu at the top right for photos and binding changes.",
 "Arrange your library" to "In Library, tap ⋯ for Arrange books, Decor & bookends or Shelf appearance. Drag a book to the right wall to keep it there.",
 "Choose what’s next" to "Set the status in Details. Home shows Currently reading and up to four Want to read books. Use ⋯ beside Reading & up next for Home decor."
 )),
 Lesson("Turn the page",listOf(
 "Read at your pace" to "Tap Read, then drag a corner to turn the page. Arabic books turn in the opposite direction.",
 "See the whole book" to "Pinch inward for two pages. Pinch to zoom, then tap Return to page to go back.",
 "Make it comfortable" to "Tap the center for text size, paper and spacing. Page tools & folds lets you browse pages and fold a corner. Use Mark to write on the page."
 )),
 Lesson("Keep your place",listOf(
 "Reading" to "Choose a book and a timer, then start a session. Tap the hourglass to examine it. Stop to log your progress.",
 "Notes" to "Tap the pencil to save a thought or quote. Long-press a note to pin or unpin it. Search also lets you export your notes.",
 "Stats" to "Review your reading time, streak and progress. On Home, tap the sliders for goals or to replay this walkthrough."
 ))
)

@Composable internal fun Walkthrough(close:()->Unit){
 val pager=rememberPagerState{lessons.size}
 val scope=rememberCoroutineScope()
 val motion=motionDuration.current
 fun jump(page:Int){
 if(page !in lessons.indices){close();return}
 scope.launch{if(motion==0)pager.scrollToPage(page) else pager.animateScrollToPage(page)}
 }
 Dialog(onDismissRequest=close){
 BackHandler(pager.currentPage>0){jump(pager.currentPage-1)}
 Surface(shape=RoundedCornerShape(22.dp),color=panelColor){
 Column(Modifier.widthIn(max=440.dp).heightIn(max=550.dp).padding(horizontal=20.dp,vertical=8.dp)){
 Row(verticalAlignment=Alignment.CenterVertically){
 Text("Readify guide  ·  ${pager.currentPage+1} / ${lessons.size}",Modifier.weight(1f),fontSize=13.sp,color=muted)
 TextButton(close){Text("Skip")}
 }
 Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
 lessons.indices.forEach{i->Box(Modifier.weight(1f).height(2.dp).background(if(i<=pager.currentPage)Color.White else lineColor))}
 }
 HorizontalPager(state=pager,modifier=Modifier.weight(1f),verticalAlignment=Alignment.Top){i->
 val lesson=lessons[i]
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 Title(lesson.title,25)
 lesson.topics.forEach{(label,copy)->
 Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
 Text(label,style=MaterialTheme.typography.titleSmall)
 Text(copy,fontSize=14.sp,lineHeight=20.sp,color=Color(0xffc8c8c8))
 }
 }
 }
 }
 Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
 if(pager.currentPage>0)TextButton({jump(pager.currentPage-1)}){Text("Back")}
 Spacer(Modifier.weight(1f))
 Button({jump(pager.currentPage+1)},enabled=!pager.isScrollInProgress){Text(if(pager.currentPage==lessons.lastIndex)"Done" else "Next")}
 }
 }
 }
 }
}
