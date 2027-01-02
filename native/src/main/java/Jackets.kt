package app.q04ti.shelf.compose

import android.graphics.*
import org.json.JSONObject
import kotlin.math.*

private fun JSONObject.editionSeed()=(str("title")+str("author")).hashCode().ushr(1)
internal fun JSONObject.shelfWidth():Float {
 val seed=editionSeed()
 val count=optInt("total").takeIf{it>0}?:optInt("estimatedPages").takeIf{it>0}?:((str("paperText").length/1700).takeIf{it>0}?:230)
 val stock=.045f+(seed%17)*.0018f
 return (count*stock+(if(str("binding")=="Paperback")4 else 8)+((seed/19)%7-3)).coerceIn(13f,43f)
}
internal fun JSONObject.shelfHeight():Float{
 val specified=optInt("height")
 val height=if(specified>0)(specified*.7f).coerceIn(110f,175f)
  else (if(str("binding")=="Paperback")121f else 132f)+(editionSeed()/137)%41
 // Reserve the underside, recessed page block and binding setback.
 return if(height<=147f)height else 147f+(height-147f)*.45f
}

// Use the actual jacket for the illustration panels. Never stamp over a spine photo.
internal fun paintJacket(c:Canvas,b:JSONObject,w:Float,ink:Int,cover:Bitmap?,font:Typeface):Boolean{
 val seed=b.editionSeed()
 val style=b.optInt("jacketStyle",(seed/11)%9)
 if(style==0||b.material()=="Leather")return false
 val pen=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 val title=b.str("title")
 val author=b.str("author").substringBefore(",").substringAfterLast(" ")
 val paper=Color.rgb(235-seed%16,230-seed%13,212-seed%18)
 val dark=Color.rgb(27,29,31)
 val red=Color.rgb(157,44,29)
 fun tone(color:Int,n:Float)=Color.rgb((Color.red(color)*n).toInt(),(Color.green(color)*n).toInt(),(Color.blue(color)*n).toInt())
 fun block(start:Float,end:Float,color:Int){
 pen.color=color;c.drawRect(0f,start,w,end,pen)
 }
 fun printLine(text:String,from:Float,to:Float,face:Typeface,color:Int,size:Float,up:Boolean=false){
 if(text.isBlank())return
 pen.typeface=face;pen.color=color;pen.textSize=size;pen.textAlign=Paint.Align.CENTER
 pen.textSize*=min(1f,(to-from)/pen.measureText(text).coerceAtLeast(1f))
 c.save();c.translate(w*.5f,(from+to)/2);c.rotate(if(up)-90f else 90f)
 c.drawText(text,0f,-(pen.ascent()+pen.descent())*.5f,pen);c.restore()
 }
 fun art(start:Float,end:Float){
 if(cover==null){block(start,end,ink);return}
 val sourceW=min(cover.width,(cover.height*.56f*w/(end-start)).roundToInt().coerceAtLeast(1))
 val sourceH=min(cover.height,(sourceW*(end-start)/w).roundToInt().coerceAtLeast(1))
 val x=(cover.width-sourceW)/2;val y=((cover.height-sourceH)*.64f).toInt()
 c.drawBitmap(cover,Rect(x,y,x+sourceW,y+sourceH),RectF(0f,start,w,end),pen.apply{alpha=255})
 }
 val condensed=Typeface.create("sans-serif-condensed",Typeface.BOLD)
 val italic=Typeface.create(Typeface.SERIF,Typeface.ITALIC)
 val face=if(style%2==0)font else condensed
 val accent=if(Color.luminance(ink)>.42f)dark else paper
 val banner=if(cover!=null)tone(cover.getPixel(cover.width/5,cover.height/2),.58f) else tone(ink,.55f)
 when(style){
 1,6->{
 block(0f,720f,paper)
 printLine(author.uppercase(),24f,153f,condensed,red,w*.36f)
 printLine(title,172f,if(style==1)560f else 628f,face,dark,w*.68f)
 if(style==1)art(582f,720f) else block(657f,720f,ink)
 }
 2,7->{
 block(0f,720f,banner)
 art(0f,if(style==2)176f else 112f)
 printLine(if(style==7)title.uppercase() else title,if(style==2)193f else 134f,551f,face,Color.WHITE,w*.69f)
 printLine(author,573f,696f,italic,paper,w*.45f)
 }
 3->{
 block(0f,720f,tone(ink,.77f))
 block(100f,580f,paper)
 printLine(title,122f,558f,font,dark,w*.56f,true)
 printLine(author.uppercase(),591f,702f,condensed,accent,w*.32f,true)
 }
 4->{
 art(0f,720f)
 block(0f,720f,0x80000000.toInt())
 printLine(title,68f,538f,Typeface.create(font,Typeface.BOLD),Color.WHITE,w*.72f)
 printLine(author,553f,685f,condensed,Color.WHITE,w*.38f)
 }
 5->{
 block(0f,720f,ink)
 printLine(title.uppercase(),45f,520f,condensed,accent,w*.74f,true)
 printLine(author,551f,697f,font,accent,w*.37f,true)
 }
 else->{
 block(0f,720f,dark)
 printLine(author.uppercase(),22f,171f,condensed,paper,w*.39f)
 printLine(title,193f,575f,italic,Color.WHITE,w*.68f)
 art(590f,698f)
 }
 }
 return true
}
