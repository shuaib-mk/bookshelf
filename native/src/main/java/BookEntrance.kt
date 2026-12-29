package app.q04ti.shelf.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import java.util.concurrent.atomic.AtomicReferenceArray
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import android.graphics.*
import org.json.JSONObject
import kotlin.math.*

internal fun easeBook(value:Float):Float {
    val t=value.coerceIn(0f,1f)
    return t*t*(3f-2f*t)
}

// Draw both sides around one hinge. The projected free edge crosses the hinge
// at ninety degrees, so a face change only happens when its area is zero.
internal class LeafPainter(val rtl:Boolean) {
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val matrix=Matrix()
    val source=FloatArray(8)
    val target=FloatArray(8)
    val outline=Path()
    fun draw(canvas:Canvas, bitmap:Bitmap?, width:Float,height:Float,
             paper:Int,progress:Float,board:Boolean, rim:Float?=null, top:Float?=null, bottom:Float?=null) {
        // Keep the inside cover under the turning leaves after it lands.
        val angle=PI.toFloat()*progress
        val lift=sin(angle).coerceAtLeast(0f)
        val perspective=1f/(1f-.13f*lift)
        val x=rim ?: (width*cos(angle)*perspective)
        outline.rewind()
        // A closed board has a cloth-wrapped edge even when seen edge-on.
        if(board&&rim==null&&lift>.001f){
            val thick=width*.014f*lift
            val over=height*(perspective-1f)*.5f
            paint.shader=null
            paint.color=0xff493a2e.toInt()
            canvas.drawRect(x-thick*.5f,-over,x+thick*.5f,height+over,paint)
            paint.color=0xffb39c76.toInt()
            canvas.drawRect(x-thick*.46f,-over,x-thick*.28f,height+over,paint)
        }
        if(abs(x)<.25f)return
        val dy=height*(perspective-1f)*.5f
        target[2]=x;target[3]=top ?: -dy
        target[4]=x;target[5]=bottom ?: (height+dy)
        target[7]=height
        outline.rewind()
        outline.moveTo(0f,0f);outline.lineTo(x,target[3])
        outline.lineTo(x,target[5]);outline.lineTo(0f,height);outline.close()
        paint.shader=null
        paint.color=paper
        canvas.drawPath(outline,paint)
        if(x>0f&&bitmap!=null){
            source[0]=if(rtl)bitmap.width.toFloat() else 0f;source[6]=source[0]
            source[2]=bitmap.width-source[0];source[4]=source[2]
            source[5]=bitmap.height.toFloat();source[7]=source[5]
            if(matrix.setPolyToPoly(source,0,target,0,4)){
                paint.color=Color.WHITE
                canvas.drawBitmap(bitmap,matrix,paint)
            }
        }
        if(lift>0f){
            val depth=if(board) .24f else .16f
            paint.color=Color.BLACK
            paint.alpha=(255*depth*lift).roundToInt()
            canvas.drawPath(outline,paint)
            if(board&&rim==null){
                canvas.save()
                canvas.clipPath(outline)
                val seam=width*.064f*lift
                paint.shader=LinearGradient(0f,0f,if(x>0f)seam else -seam,0f,0x99000000.toInt(),Color.TRANSPARENT,Shader.TileMode.CLAMP)
                paint.alpha=190
                canvas.drawPath(outline,paint)
                paint.shader=null
                canvas.restore()
            }
            if(x>0f && rim==null&&x<width){
                val length=width*.13f*lift
                paint.color=Color.BLACK
                paint.alpha=(72*lift).roundToInt()
                paint.shader=LinearGradient(x,0f,x+length,0f,Color.BLACK,Color.TRANSPARENT,Shader.TileMode.CLAMP)
                canvas.drawRect(x,0f,min(width,x+length),height,paint)
                paint.shader=null
            }
        }
    }
}

// Oldest leaf lifts first. Slightly uneven spacing gives a fast middle
// flutter and a slower final landing. At most three leaves bend together.
internal object OpeningLeaves{
 fun cover(t:Float)=easeBook(t/.405f)
 val starts=floatArrayOf(.185f,.31f,.431f,.548f,.67f)
 val durations=floatArrayOf(.316f,.291f,.274f,.281f,.315f)
 val corners=floatArrayOf(-.64f,.84f,-.38f,-.76f,1f)
 fun phase(i:Int,t:Float)=easeBook((t-starts[i])/durations[i])
}

@Composable internal fun BoxScope.BookEntrance(book:JSONObject,motion:ReadingMotion,pages:Pages,index:Int){
    val art=artLocal.current
    val cover=remember(book.id(),motion.ending){art.face(book,if(motion.ending)"back" else "image")}
    val completionSeal=remember{CompletionSeal()}
    val inscription=remember(book.str("lastLetter"),pages,motion.ending){
        if(!motion.ending||book.str("lastLetter").isBlank())null else {
            val ink=android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply{
                color=pages.ink;typeface=pages.font;textSize=19f*pages.density
            }
            val letter=book.str("lastLetter")
            android.text.StaticLayout.Builder.obtain(letter,0,letter.length,ink,(pages.w*.72f).roundToInt().coerceAtLeast(1))
                .setMaxLines(7).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        }
    }
    val renderer=remember(pages.flow){LeafPainter(pages.flow<0)}
    val sheets=remember(pages,book.id()){TurningSheets(pages.flow<0)}
    val sequence=OpeningLeaves
    val count=sequence.starts.size
    val images=remember(pages,index){AtomicReferenceArray<Bitmap>(count)}
    val phases=remember{FloatArray(count)}
    // Never evict the destination or typeset an older page in the draw loop.
    LaunchedEffect(pages,index,motion.ending){
        if(!motion.ending)withContext(Dispatchers.Default){
            for(i in 0 until count){
                ensureActive()
                val n=index-count+i
                val image=if(n>=0)pages.cache.get(n)?:pages.miniature(n)
                    else sheets.frontMatter(n,book,pages)
                image.prepareToDraw()
                images.set(i,image)
            }
        }
    }
    Canvas(Modifier.fillMaxSize()){
        val t=motion.open
        if(t<=0f||t>=1f)return@Canvas
        val canvas=drawContext.canvas.nativeCanvas
        val w=size.width
        val h=size.height
        // Mirror the hinge and shadows, but keep covers and Arabic print readable.
        canvas.save()
        if(pages.flow<0)canvas.scale(-1f,1f,w*.5f,0f)
        if(motion.ending){
            val close=easeBook((1f-t)/.39f)
            // The last leaf must reveal blank endpaper, not a second copy of itself.
            renderer.paint.shader=null
            renderer.paint.color=pages.paper
            canvas.drawRect(0f,0f,w,h,renderer.paint)
            canvas.drawRect(0f,0f,w,h,pages.grain(index+1))
            inscription?.let{
                canvas.save()
                if(pages.flow<0)canvas.scale(-1f,1f,w*.5f,0f)
                canvas.translate(w*.14f,h*.35f)
                it.draw(canvas)
                canvas.restore()
            }
            if(close<1f)sheets.draw(canvas,pages.at(index),w,h,pages.paper,close)
            if(t<.61f){
                canvas.save()
                if(pages.flow<0)canvas.scale(-1f,1f,w*.5f,0f)
                completionSeal(canvas,w,h,easeBook((.61f-t)/.14f))
                canvas.restore()
            }
            renderer.draw(canvas,cover,w,h,pages.paper,easeBook(t/.36f),true)
            canvas.restore()
            return@Canvas
        }
        val board=sequence.cover(t)
        var landed=-1
        var waiting=count
        for(i in 0 until count){
            phases[i]=sequence.phase(i,t)
            if(phases[i]>=1f)landed=i
            if(phases[i]<=0f&&waiting==count)waiting=i
        }
        fun turn(i:Int){
            val image=images.get(i)?:return
            sheets.draw(canvas,image,w,h,pages.paper,phases[i],sequence.corners[i])
        }
        if(board>=.5f)renderer.draw(canvas,cover,w,h,pages.paper,board,true)
        // Only the topmost resting sheet is visible on each side of the spine.
        if(landed>=0)turn(landed)
        if(waiting<count)turn(waiting)
        // The curled tip can still overlap the stack past the halfway point.
        for(i in landed+1 until waiting)if(phases[i]>=.5f)turn(i)
        for(i in waiting-1 downTo landed+1)if(phases[i]<.5f)turn(i)
        if(t<1f){
            val strength=(easeBook(t/.29f)*(1f-easeBook((t-.77f)/.23f))*84).toInt()
            renderer.paint.apply{
                color=Color.BLACK;alpha=strength
                shader=LinearGradient(0f,0f,w*.088f,0f,Color.BLACK,Color.TRANSPARENT,Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f,0f,w*.088f,h,renderer.paint)
            // Shade the inside board only where it has swung past the spine.
            if(board>.5f){
                val gutter=w*.075f*easeBook((board-.5f)/.12f)
                if(gutter>.1f){
                    renderer.paint.shader=LinearGradient(-gutter,0f,0f,0f,Color.TRANSPARENT,Color.BLACK,Shader.TileMode.CLAMP)
                    canvas.drawRect(-gutter,0f,0f,h,renderer.paint)
                }
            }
            renderer.paint.shader=null
        }
        if(board<.5f)renderer.draw(canvas,cover,w,h,pages.paper,board,true)
        canvas.restore()
    }
}



// Integrate the tangent of a bending sheet from the sewn edge. Each segment
// retains its length in 3D, even when it appears edge-on to the reader.
// Angular spring chain for a bound sheet. Integrate the mean bend and
// corner twist separately so all five leaves can share the same lookup.
// Time is normalized to a turn. Each link keeps its original arc length
// when SheetMesh integrates its angle into the projected surface.
internal object PaperFlex {
    const val columns=32
    private const val frames=120
    private const val stride=columns+1
    private val bend=FloatArray((frames+1)*stride)
    private val twist=FloatArray(bend.size)
    init {
        val dt=1f/(frames*3)
        for(mode in 0..1){
            val table=if(mode==0)bend else twist
            val q=FloatArray(stride)
            val v=FloatArray(stride)
            for(tick in 1..frames*3){
                val t=tick*dt
                val lift=sin(PI.toFloat()*t)
                val gravity=cos(PI.toFloat()*t)
                for(j in 0..columns){
                    val u=(j-.5f).coerceAtLeast(0f)/columns
                    val neighbors=q[max(0,j-1)]+q[min(columns,j+1)]-2*q[j]
                    // Tension near the binding leads the bend at crossover.
                    // The free corner lifts first, then trails the falling leaf.
                    val moment=if(mode==0)
                        lift*((.5f-u)*(1.56f-1.15f*gravity)+(u*u-.33f)*gravity*.86f)
                    else lift*(.18f+1.32f*u*u)
                    val stiffness=560f-155f*u
                    v[j]+=dt*(stiffness*(moment-q[j])+neighbors*3800f-(28f-9f*u)*v[j])
                }
                for(j in 0..columns){
                    q[j]+=dt*v[j]
                    if(tick%3==0)table[tick/3*stride+j]=q[j]*(1f-easeBook((t-.76f)/.24f))
                }
            }
        }
    }
    fun prepare()=Unit // Trigger shared initialization on the scene worker.
    fun sample(t:Float,angles:FloatArray,torsion:FloatArray){
        val frame=t.coerceIn(0f,1f)*frames
        val index=min(frame.toInt(),frames-1)
        val f=frame-index
        for(j in 0..columns){
            val k=index*stride+j
            angles[j]=bend[k]+f*(bend[k+stride]-bend[k])
            torsion[j]=twist[k]+f*(twist[k+stride]-twist[k])
        }
    }
}

internal class SheetMesh {
    val columns=PaperFlex.columns
    val rows=16
    val vertices=FloatArray(2*(columns+1)*(rows+1))
    val light=IntArray(vertices.size/2)
    val verso=IntArray(light.size)
    val edgeHeight=FloatArray(rows+1)
    private val angles=FloatArray(columns+1)
    private val torsion=FloatArray(columns+1)
    fun update(w:Float,h:Float,t:Float,paper:Int,corner:Float=1f){
        // At either stop the sheet is planar before the gutter curve.
        // Avoid evaluating two trig functions per vertex for stationary pages.
        if(t==0f||t==1f){
            val stride=(if(t==0f)w else -w)/columns
            for(row in 0..rows){
                val y=h*row/rows
                for(col in 0..columns){
                    val k=2*(row*(columns+1)+col)
                    vertices[k]=col*stride
                    vertices[k+1]=y
                }
            }
            edgeHeight.fill(0f)
            light.fill(-1)
            verso.fill(if(t==0f)paper and 0x00ffffff else paper)
            return
        }
        val lift=sin(PI.toFloat()*t).coerceAtLeast(0f)
        PaperFlex.sample(t,angles,torsion)
        val step=w/columns
        var i=0
        for(row in 0..rows){
            val v=row.toFloat()/rows
            // Twist propagates from the lifting corner and dies away as the leaf settles.
            val twist=corner*(v-.5f)
            var x=0f
            var z=0f
            for(col in 0..columns){
                val u=(col-.5f)/columns
                val angle=(PI.toFloat()*t+angles[col]+twist*torsion[col]).coerceIn(0f,PI.toFloat())
                val dx=cos(angle)
                if(col>0){
                    x+=step*dx
                    z+=step*sin(angle)
                }
                val lens=1f/(1f-.15f*z/w)
                vertices[2*i]=x*lens
                vertices[2*i+1]=h*(.5f+(v-.5f)*lens)
                val depth=z/w
                if(col==columns)edgeHeight[row]=depth
                val grazing=1f-abs(dx)
                val shade=(1f-lift*(.046f+.31f*grazing*grazing+.135f*(1f-u)*(1f-u))
                    +depth*(.055f+.028f*twist)).coerceIn(.52f,1f)
                val grey=(255*shade).roundToInt()
                light[i]=0xff000000.toInt() or (grey*0x010101)
                // Hide mirrored type as the local surface turns away.
                val alpha=(((.05f-dx)*10f).coerceIn(0f,1f)*(255f-14f*lift)).roundToInt()
                verso[i]=(alpha shl 24) or (((paper shr 16 and 255)*shade).toInt() shl 16) or
                    (((paper shr 8 and 255)*shade).toInt() shl 8) or ((paper and 255)*shade).toInt()
                i++
            }
        }
    }
}

internal class TurningSheets(val rtl:Boolean,private val reverse:Bitmap?=null) {
    private val mesh=SheetMesh()
    private val bounds=RectF()
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val shadow=Bitmap.createBitmap(32,2,Bitmap.Config.ARGB_8888).apply{
        val gradient=Paint().apply{shader=LinearGradient(0f,0f,32f,0f,intArrayOf(0x61000000,0x22000000,0),floatArrayOf(0f,.36f,1f),Shader.TileMode.CLAMP)}
        Canvas(this).drawPaint(gradient)
    }
    private val edge=Path()
    private val edgeInk=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE}
    private val shadowVerts=FloatArray((mesh.rows+1)*4)
    private val white=Bitmap.createBitmap(2,2,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.WHITE)}
    private val inserts=mutableMapOf<Int,Bitmap>()
    fun frontMatter(page:Int,book:JSONObject,pages:Pages)=inserts.getOrPut(page){
        val w=if(page< -2)320 else 540
        val h=(w.toFloat()*pages.h/pages.w).roundToInt().coerceIn(240,1500)
        val image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(image)
        canvas.drawColor(pages.paper)
        canvas.drawRect(0f,0f,w.toFloat(),h.toFloat(),pages.grain(page))
        val pen=android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply{
            color=pages.ink;typeface=pages.font;textSize=if(page == -2)30f else 41f
        }
        fun line(text:String,y:Float){
            val block=android.text.StaticLayout.Builder.obtain(text,0,text.length,pen,440)
                .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setMaxLines(3)
                .setEllipsize(android.text.TextUtils.TruncateAt.END).build()
            canvas.save()
            canvas.translate(50f,y-block.height*.5f)
            block.draw(canvas)
            canvas.restore()
        }
        // Flyleaves before the half-title show only the selected paper stock.
        if(page>=-2)line(book.str("title"),h*.38f)
        if(page == -1){
            pen.textSize=23f
            line(book.str("author"),h*.74f)
        }
        image
    }
    fun draw(c:Canvas,image:Bitmap,w:Float,h:Float,paper:Int,t:Float,corner:Float=1f,curve:Float=0f){
        if(t==0f&&curve==0f){
            bounds.set(0f,0f,w,h)
            c.save()
            if(rtl)c.scale(-1f,1f,w*.5f,0f)
            c.drawBitmap(image,null,bounds,paint)
            c.restore()
            return
        }
        if(t>=1f&&curve==0f){
            paint.color=paper
            c.drawRect(-w,0f,0f,h,paint)
            paint.color=Color.WHITE
            return
        }
        mesh.update(w,h,t,paper,corner)
        if(curve>0f){
            // The same spine and paper crown support the leaf before lift and after landing.
            val contact=curve*(1f-.91f*sin(PI.toFloat()*t))
            for(col in 0..mesh.columns){
                val u=col.toFloat()/mesh.columns
                val arch=sin(PI.toFloat()*u)
                val gutter=(1f-u)*(1f-u)*(1f-u)
                val dy=w*contact*(.026f*gutter-.067f*arch)
                val light=(1f+contact*(.055f*arch-.31f*gutter-.085f*u)).coerceAtMost(1f)
                for(row in 0..mesh.rows){
                    val k=row*(mesh.columns+1)+col
                    mesh.vertices[k*2+1]+=dy
                    val shade=((mesh.light[k] and 255)*light).toInt()
                    mesh.light[k]=0xff000000.toInt() or (shade*0x010101)
                    val back=mesh.verso[k]
                    mesh.verso[k]=(back and -0x1000000) or ((((back shr 16) and 255)*light).toInt() shl 16) or
                        ((((back shr 8) and 255)*light).toInt() shl 8) or ((back and 255)*light).toInt()
                }
            }
        }
        val lift=sin(PI.toFloat()*t)
        if(lift>.01f){
            // Follow the bent edge in each row so the shadow moves with the tip.
            edge.rewind()
            for(row in 0..mesh.rows){
                val edgeIndex=2*(row*(mesh.columns+1)+mesh.columns)
                val x=mesh.vertices[edgeIndex]
                val y=mesh.vertices[edgeIndex+1]
                if(row==0)edge.moveTo(x,y) else edge.lineTo(x,y)
                val width=w*(.009f+.30f*mesh.edgeHeight[row])
                val k=4*row
                shadowVerts[k]=x
                shadowVerts[k+1]=y
                shadowVerts[k+2]=x+width
                shadowVerts[k+3]=y
            }
            paint.alpha=(255f*min(1f,lift*4f)*(1f-.38f*lift)).roundToInt()
            c.save()
            c.clipRect(-w,0f,w,h)
            c.drawBitmapMesh(shadow,1,mesh.rows,shadowVerts,0,null,0,paint)
            c.restore()
            paint.alpha=255
        }
        if(rtl){
            // Reverse the UV order by swapping vertices after computing shadows.
            for(row in 0..mesh.rows)for(col in 0 until mesh.columns/2){
                val a=row*(mesh.columns+1)+col
                val b=a+mesh.columns-2*col
                for(k in 0..1){
                    val temp=mesh.vertices[2*a+k]
                    mesh.vertices[2*a+k]=mesh.vertices[2*b+k];mesh.vertices[2*b+k]=temp
                }
                val light=mesh.light[a];mesh.light[a]=mesh.light[b];mesh.light[b]=light
                val back=mesh.verso[a];mesh.verso[a]=mesh.verso[b];mesh.verso[b]=back
            }
        }
        c.drawBitmapMesh(image,mesh.columns,mesh.rows,mesh.vertices,0,mesh.light,0,paint)
        if(t>.24f)c.drawBitmapMesh(reverse?:white,mesh.columns,mesh.rows,mesh.vertices,0,mesh.verso,0,paint)
        if(lift>.01f){
            edgeInk.strokeWidth=max(1f,w*.00125f)
            edgeInk.color=if(Color.red(paper)>110)Color.WHITE else 0xff827e77.toInt()
            edgeInk.alpha=(135f*lift).roundToInt()
            c.drawPath(edge,edgeInk)
        }
    }
}
