package app.q04ti.shelf.compose

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.*
import android.os.Bundle
import android.text.*
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.*

internal fun widgetCard(ctx:Context,db:JSONObject,kind:Int,options:Bundle):Pair<Bitmap,String>{
 val landscape=ctx.resources.configuration.orientation==2
 fun dimension(a:String,b:String,fallback:Int)=options.getInt(if(landscape)b else a).takeIf{it>0}?:fallback
 val width=dimension(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,435)
 val height=dimension(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,233)
 val scale=minOf(ctx.resources.displayMetrics.density,1000f/width,750f/height)
 val image=Bitmap.createBitmap((width*scale).roundToInt().coerceAtLeast(1),(height*scale).roundToInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888)
 val c=Canvas(image)
 c.scale(scale,scale)
 val w=width.toFloat();val h=height.toFloat()
 val serif=ctx.resources.getFont(R.font.serif)
 val sans=Typeface.create("sans-serif-medium",Typeface.NORMAL)
 val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 val meter=Color.LTGRAY
 val white=0xffeeeeee.toInt()
 val grey=0xffb6b6b6.toInt()
 val ink=0xff30251f.toInt()
 val unit=min(h/200f,w/340f).coerceIn(.5f,1.4f)
 val pad=minOf(22f*unit,h*.14f,w*.08f)
 val zoom=ctx.resources.configuration.fontScale.coerceIn(.9f,1.25f)
 fun box(left:Float,top:Float,right:Float,bottom:Float,color:Int,r:Float=0f){
 p.color=color;c.drawRoundRect(left,top,right,bottom,r,r,p)
 }
 fun label(text:String,x:Float,y:Float,span:Float,size:Float,col:Int,lines:Int=1,face:Typeface=sans,center:Boolean=false){
 val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{typeface=face;textSize=size*zoom;color=col}
 val clean=text.trim().replace('\n',' ').take(500)
 val layout=StaticLayout.Builder.obtain(clean,0,clean.length,paint,span.toInt().coerceAtLeast(1))
 .setIncludePad(false).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
 .setAlignment(if(center)Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL).build()
 c.save();c.translate(x,y-layout.height/2f);layout.draw(c);c.restore()
 }
 val books=db.optJSONArray("books")?.objects().orEmpty()
 val notes=db.optJSONArray("notes")?.objects().orEmpty()
 var description=""
 c.drawColor(if(kind==1)0xff232323.toInt() else 0xff151515.toInt())
 fun asset(id:Int,sample:Int=1)=BitmapFactory.decodeResource(ctx.resources,id,BitmapFactory.Options().apply{inScaled=false;inSampleSize=sample})
 when(kind){
 1->{
 val book=books.firstOrNull{it.str("status")==states[1]}?:books.firstOrNull()
 if(book==null){
 label("Currently reading",pad,h*.34f,w-2*pad,16*unit,meter)
 label("Choose a book",pad,h*.62f,w-2*pad,26*unit,white,1,serif)
 description="Choose a book to start reading"
 }else{
 val coverH=min(h-2*pad,w*.47f)
 val coverW=coverH*.66f
 val y=(h-coverH)/2
 val rect=RectF(pad,y,pad+coverW,y+coverH)
 box(pad+3,y+5,rect.right+4,rect.bottom+6,0x66000000,4f)
 box(pad,y,rect.right,rect.bottom,0xff635344.toInt(),4f)
 val cover=runCatching{BookArt(ctx).face(book,"image")}.getOrNull()
 if(cover!=null){
 c.save();c.clipPath(Path().apply{addRoundRect(rect,4f,4f,Path.Direction.CW)})
 p.color=Color.WHITE;c.drawBitmap(cover,null,rect,p);c.restore()
 }
 box(pad+coverW*.055f,y,pad+coverW*.085f,rect.bottom,0x33000000)
 val x=rect.right+pad;val span=w-x-pad
 val total=book.optInt("total");val page=book.optInt("page").coerceAtLeast(0)
 val f=(if(total>0)page.toFloat()/total else book.optDouble("progressText",0.0).toFloat()).coerceIn(0f,1f)
 val amount=if(total>0)"$page / $total pages   ·   ${(100*f).roundToInt()}%" else if(f>0)"${(100*f).roundToInt()}% read" else "Page $page"
 val title=book.str("title")
 label(book.str("status"),x,h*.15f,span,13*unit,grey)
 label(title,x,h*.375f,span,22*unit,white,2,serif)
 label(book.str("author"),x,h*.60f,span,14*unit,white)
 box(x,h*.755f,x+span,h*.755f+5*unit,0xff414141.toInt(),5f)
 if(f>0)box(x,h*.755f,x+span*f,h*.755f+5*unit,meter,5f)
 label(amount,x,h*.875f,span,13*unit,white)
 description="$title, $amount"
 }
 }
 2->{
 val note=notes.maxByOrNull{it.optLong("pinnedAt")}
 val book=books.find{it.id()==note?.id()}
 val title=book?.str("title")?.ifBlank{null}?:"Notes"
 val author=book?.str("author").orEmpty()
 val page=note?.optInt("page")?:0
 val text=note?.str("text")?.ifBlank{if(note.str("image").isNotBlank())"Photo" else null}?:"Write a note"
 val pinned=(note?.optLong("pinnedAt")?:0)>0
 val top=h*.106f
 val paper=asset(R.drawable.note_paper)
 val dst=RectF(w*.02f,top,w*.98f,h*.97f)
 fun sheet(){p.color=Color.WHITE;c.drawBitmap(paper,Rect(0,49,1536,991),dst,p)}
 if(!pinned){c.save();c.rotate(2f,w/2,h/2);c.translate(0f,3*unit);sheet();c.restore()}
 sheet()
 val x=pad+w*.025f
 val span=w-2*x
 label(title,x,h*.274f,span-if(page>0)64*unit else 0f,15*unit,ink,1,Typeface.create(serif,Typeface.ITALIC))
 if(page>0)label("p. $page",w-x-58*unit,h*.274f,58*unit,13*unit,ink,1,serif)
 box(x,h*.342f,w-x,h*.342f+unit,0x88964432.toInt())
 for(i in 1..4)box(x,h*(.342f+i*.128f),w-x,h*(.342f+i*.128f)+.65f*unit,0x44657883)
 val lines=if(author.isBlank())4 else 3
 val font=min(18*unit,h*.095f)/zoom
 val bodyPaint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{typeface=serif;textSize=font*zoom;color=ink}
 val excerpt=text.take(800)
 val layout=StaticLayout.Builder.obtain(excerpt,0,excerpt.length,bodyPaint,span.toInt().coerceAtLeast(1))
 .setIncludePad(false).setLineSpacing(h*.128f-bodyPaint.fontSpacing,1f)
 .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build()
 c.save();c.translate(x,h*.458f-layout.getLineBaseline(0));layout.draw(c);c.restore()
 if(author.isNotEmpty())label("— $author",x,h*.792f,span,14*unit,ink,1,serif)
 if(pinned){
 val r=9*unit
 p.color=Color.WHITE
 p.shader=RadialGradient(w/2-r*.28f,top-r*.36f,r*1.28f,intArrayOf(0xfffffae2.toInt(),0xffffd581.toInt(),0xffac6e25.toInt(),0xff633711.toInt(),0xffedbf75.toInt()),null,Shader.TileMode.CLAMP)
 c.drawCircle(w/2,top,r,p);p.shader=null
 }else{
 val side=42*unit
 p.color=Color.WHITE;c.drawBitmap(asset(R.drawable.note_clip,4),null,RectF((w-side)/2,0f,(w+side)/2,side),p)
 }
 description="$title, $text, $author"
 }
 else->{
 val activity=db.readingActivity()
 val run=streak(activity).first
 val today=LocalDate.now()
 val week=readingWeek(today.minusDays(today.dayOfWeek.value-1L),activity,books)
 val bindings=asset(R.drawable.week_bindings,2)
 val stride=(w-2*pad)/7
 val base=h*.545f
 val peak=week.seconds.maxOrNull()?.coerceAtLeast(1L)?:1L
 for(i in 0..6){
 val active=week.days[i].isNotEmpty()
 val fraction=when{
 week.total==0L&&active->week.counts[i].toFloat()/week.counts.maxOrNull()!!.coerceAtLeast(1)
 week.total==0L->.58f
 else->week.seconds[i].toFloat()/peak
 }
 val x=pad+stride*i
 val height=max(h*.14f,h*.405f*fraction)
 val top=base-height
 val band=min(height*.18f,stride*.42f)
 val stamp=min(height*.46f,stride*.85f)
 val mid=(top+base-stamp)/2
 val amount=when{!active->"–";week.total==0L->week.counts[i].toString();week.seconds[i]>0->timeLabel(week.seconds[i]);else->"Read"}
 label(amount,x,top-h*.066f,stride,12*unit,if(active)white else grey,1,serif,true)
 val left=weekLeft[i]*bindings.width/1776
 val right=weekRight[i]*bindings.width/1776
 p.color=Color.WHITE;p.alpha=if(active)255 else 94
 fun strip(a:Int,b:Int,y:Float,end:Float){
 if(end>y)c.drawBitmap(bindings,Rect(left,a*bindings.height/888,right,b*bindings.height/888),RectF(x+2*unit,y,x+stride-2*unit,end),p)
 }
 strip(5,96,top,top+band)
 strip(96,292,top+band,mid)
 strip(292,512,mid,mid+stamp)
 strip(512,789,mid+stamp,base-band)
 strip(789,882,base-band,base)
 label(week.start.plusDays(i.toLong()).dayOfWeek.getDisplayName(TextStyle.NARROW,Locale.getDefault()),x,h*.655f,stride,13*unit,grey,1,serif,true)
 }
 p.color=Color.WHITE;p.alpha=170
 c.drawBitmap(asset(R.drawable.walnut,4),null,RectF(pad-4,base,w-pad+4,base+h*.05f),p)
 p.alpha=255
 val col=(w-2*pad)/3
 listOf(week.pages to "Pages read",run to "Day streak",week.finished to "Books finished").forEachIndexed{i,(value,name)->
 val x=pad+i*col
 if(i>0)box(x,h*.76f,x+unit,h*.94f,0xff383838.toInt())
 label(value.toString(),x,h*.795f,col,22*unit,white,1,serif,true)
 label(name,x,h*.922f,col,11*unit,grey,center=true)
 }
 description="Reading streak $run days, ${week.pages} pages, ${week.finished} books finished"
 }
 }
 return image to description
}
