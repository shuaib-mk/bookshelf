package app.q04ti.shelf.compose

import android.graphics.*
import java.util.Random
import kotlin.math.*

/** Shared fiber stock. Page offsets are stable across cache evictions. */
internal object PaperStock {
    const val defaultKind="Recycled"
    const val defaultStrength=70
    private const val side=512
    val types=listOf("Classic","Fine","Linen","Recycled")
    private val tiles=(types+listOf("Hide","Canvas")).associateWith{kind->lazy{makeTile(kind)}}
    private fun makeTile(kind:String):Bitmap {
        val rng=Random(68741)
        val pixels=IntArray(side*side){
            val noise=rng.nextInt(14)+rng.nextInt(14)-13
            val value=when(kind){
                "Linen"->noise+when((it%side)%8){0->11;1->-10;else->0}+
                    when((it/side)%4){0->7;1->-7;else->0}
                "Canvas"->noise+if(((it%side)/3+(it/side)/3)%2==0)18 else -18
                "Fine"->noise*2/3
                else->noise
            }
            (abs(value) shl 24) or (if(value>0) 0xffffff else 0)
        }
        val bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels,0,side,0,0,side,side)
        val canvas=Canvas(bitmap)
        val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
        // Wrap strands across seams and alternate raised and recessed fibers.
        repeat(when(kind){"Fine"->450;"Recycled"->5600;else->3600}){
            val x=rng.nextFloat()*side
            val y=rng.nextFloat()*side
            val angle=rng.nextFloat()*PI
            val length=2f+10f*rng.nextFloat().pow(3)
            val dx=cos(angle).toFloat()*length
            val dy=sin(angle).toFloat()*length
            pen.strokeWidth=.45f+rng.nextFloat()*.85f
            pen.color=if(rng.nextBoolean()) Color.BLACK else Color.WHITE
            pen.alpha=5+rng.nextInt(13)
            if(kind=="Recycled" && rng.nextInt(7)==0){
                pen.strokeWidth=1f+rng.nextFloat()*1.8f
                pen.alpha=22+rng.nextInt(32)
            }
            fun strand(a:Float,b:Float)=canvas.drawLine(a,b,a+dx,b+dy,pen)
            strand(x,y)
            val ox=when{ x<13 -> side; x>side-13 -> -side; else -> 0 }
            val oy=if(y>side-13) -side else 0
            if(ox!=0)strand(x+ox,y)
            if(oy!=0)strand(x,y+oy)
            if(ox!=0 && oy!=0)strand(x+ox,y+oy)
        }
        if(kind=="Hide"){
            repeat(18000){
                val x=rng.nextFloat()*side
                val y=rng.nextFloat()*side
                val radius=.6f+rng.nextFloat()*1.9f
                pen.color=0x25ffffff
                canvas.drawCircle(x,y+.8f,radius,pen)
                pen.color=0x33000000
                canvas.drawCircle(x,y,radius,pen)
            }
        }
        return bitmap
    }

    fun tone(kind:String,night:Boolean,wear:Float):Int {
        val base=when(kind){
            "Fine"->if(night)0xff16181b else 0xfffafafa
            "Linen"->if(night)0xff1f1e1a else 0xfff3eddf
            "Recycled"->if(night)0xff201e1b else 0xffe7dfcf
            else->return bookPaper(night,wear)
        }.toInt()
        return if(night)base else Color.rgb(Color.red(base),Color.green(base)-(wear*15).toInt(),Color.blue(base)-(wear*40).toInt())
    }

    fun opacity(strength:Int,night:Boolean)=
        (strength.coerceIn(0,100)*(if(night)1.55f else 2.55f)).roundToInt()

    fun brush(seed:Int,density:Float,night:Boolean,kind:String,strength:Int):Paint {
        if(strength==0)return Paint().apply{color=Color.TRANSPARENT}
        val tile=tiles.getValue(kind).value
        val pattern=BitmapShader(tile,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
        val scale=(density*(if(kind=="Fine").38f else .56f)).coerceIn(1f,2.3f)
        pattern.setLocalMatrix(Matrix().apply{
            setScale(scale,scale)
            postTranslate((seed and 511)*scale,((seed ushr 9) and 511)*scale)
        })
        return Paint(Paint.FILTER_BITMAP_FLAG).apply{
            shader=pattern
            alpha=opacity(strength,night)
        }
    }
}
