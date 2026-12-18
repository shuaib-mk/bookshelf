package app.q04ti.shelf.compose

import android.graphics.Canvas
import android.graphics.Paint
import android.text.*
import android.text.style.*
import kotlin.math.*

internal data class IndexRow(val from:Int,val until:Int,val number:String,val label:String,val page:String)
private val contentsTitle=Regex("""(?im)^[ \t\u2003]*(?:table of )?contents[ \t\u2060.]*$""")
private val contentsRow=Regex("""(?im)^[ \t\u2003]*(?:chapter[ \t]+)?(\d{1,3}|[IVXLCDM]{1,7})[.:)]?[ \t]+([^\n]{1,180}?(?:\n[ \t]{5,}(?!\d+\.)[^\n]+?)?)(?:[ .…·\t]{2,}|[ \t]+)(\d{1,4}|[ivxlcdm]{1,7})[ \t\u2060]*$""")
internal fun printedRows(text:String):List<IndexRow>{
 val start=contentsTitle.find(text.take(65000))?.range?.first?:return emptyList()
 val limit=min(text.length,start+17500)
 return contentsRow.findAll(text.substring(start,limit)).map{
 val (n,title,p)=it.destructured
 IndexRow(start+it.range.first,start+it.range.last+1,n+".",title.replace(Regex("""\s+""")," ").trimEnd(' ','.'),p)
 }.toList().takeIf{it.size>=3}.orEmpty()
}

private class Entry(val row:IndexRow,base:TextPaint,val width:Int):ReplacementSpan(){
 private val ink=TextPaint(base).apply{textSize=base.textSize*.81f}
 private val gutter=ink.measureText("88. ")
 private val right=width-ink.measureText("8888 ")
 private val body=StaticLayout.Builder.obtain(row.label,0,row.label.length,ink,max(1,(right-gutter).toInt())).setIncludePad(false).build()
 override fun getSize(paint:Paint,text:CharSequence,start:Int,end:Int,fm:Paint.FontMetricsInt?):Int{
 fm?.apply{
 ascent= -body.height
 top=ascent
 descent=(ink.textSize*.32f).toInt()
 bottom=descent
 }
 return width
 }
 override fun draw(canvas:Canvas,text:CharSequence,start:Int,end:Int,x:Float,top:Int,y:Int,bottom:Int,paint:Paint){
 val dy=y-body.height.toFloat()
 canvas.drawText(row.number,x+gutter-ink.measureText(row.number+" "),dy+body.getLineBaseline(0),ink)
 canvas.save();canvas.translate(x+gutter,dy);body.draw(canvas);canvas.restore()
 val last=body.lineCount-1
 val baseline=dy+body.getLineBaseline(last)
 val endX=x+width-ink.measureText(row.page)
 canvas.drawText(row.page,endX,baseline,ink)
 var dot=x+gutter+body.getLineRight(last)+ink.textSize*.5f
 while(dot<endX-ink.textSize*.45f){
 canvas.drawCircle(dot,baseline-ink.textSize*.09f,ink.textSize*.033f,ink)
 dot+=ink.textSize*.32f
 }
 }
}

internal fun printLayout(text:String,base:TextPaint,width:Int,breaks:MutableList<Int>):CharSequence{
 val rows=printedRows(text)
 val chars=(if(text.contains('\u2060'))text else bookParagraphs(text.replace('\r',' '))).toCharArray()
 val title=contentsTitle.find(text.take(65000))
 if(rows.isNotEmpty()&&title!=null){
 breaks.add(title.range.first)
 for(row in rows)for(i in row.from until row.until)if(chars[i]=='\n')chars[i]=' '
 }
 val headings=mutableListOf<IntRange>()
 val head=Regex("""(?i)(?:(?:part|letter|chapter|book|volume|stave)\s+(?:[a-z]{1,12}|\d+)\.?|(?:table of )?contents|[IVXLCDM]{1,7}\.?)""")
 val inContents=if(rows.isEmpty())IntRange.EMPTY else title!!.range.first..rows.last().until
 var offset=0
 for(line in String(chars).lineSequence()){
 val clean=line.trim{it.isWhitespace()||it=='\u2060'}
 val indent=line.indexOfFirst{!it.isWhitespace()}
 if(clean.isNotEmpty()&&clean.length<86&&(head.matches(clean)||indent>=18||offset in inContents&&indent>=12)){
 if(indent>0)for(j in 0 until indent)chars[offset+j]='\u2060'
 headings.add(offset until offset+line.length)
 }
 offset+=line.length+1
 }
 if(headings.isEmpty()&&rows.isEmpty())return String(chars)
 val result=SpannableStringBuilder(String(chars))
 for(r in headings){
 result.setSpan(AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER),r.first,r.last+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
 }
 for(row in rows)result.setSpan(Entry(row,base,width),row.from,row.until,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
 return result
}
