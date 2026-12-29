package app.q04ti.shelf.compose

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlin.math.*

internal const val maxLeaves=1
internal fun canDrop(count:Int,last:Long,now:Long)=count<maxLeaves&&(last==0L||now-last>=dayMs)
internal class FallenLeaves(private val prefs:SharedPreferences,private val id:String){
 private val key="fallen:$id"
 var count by mutableIntStateOf(prefs.getInt(key,0).coerceIn(0,maxLeaves))
  private set
 fun available()=canDrop(count,prefs.getLong("time:$id",0),System.currentTimeMillis())
 fun change(clear:Boolean){
  if(!clear&&!available())return
  count=if(clear)0 else 1
  prefs.edit().putInt(key,count).putLong("time:$id",System.currentTimeMillis()).apply()
 }
 val listener=SharedPreferences.OnSharedPreferenceChangeListener{store,k->
  if(k==key)count=store.getInt(key,0).coerceIn(0,maxLeaves)
 }
 fun observe()=prefs.registerOnSharedPreferenceChangeListener(listener)
 fun stop()=prefs.unregisterOnSharedPreferenceChangeListener(listener)
}
@Composable internal fun fallenLeaves(id:String):FallenLeaves{
 val ctx=LocalContext.current
 val pile=remember(id,ctx){FallenLeaves(ctx.getSharedPreferences("shelf-litter",Context.MODE_PRIVATE),id)}
 DisposableEffect(pile){pile.observe();onDispose{pile.stop()}}
 return pile
}
internal fun Habitat.landingX(i:Int,h:Float,seed:Int):Float{
 val d=h/pot.height
 val natural=pot.width*.49f*d+h*((if(seed%2==0).29f else -.29f)+i*.26f*trait(seed,132+i))
 return natural.coerceIn((17f-pot.x)*d+h*.13f,max((17f-pot.x)*d+h*.13f,(edge-pot.x)*d-h*.13f))
}
internal fun Habitat.floorY(h:Float)=h*(1f+if(lower)213f/pot.height else 0f)
internal fun restingLeaf(c:Canvas,p:Paint,box:RectF,image:Bitmap,x:Float,y:Float,h:Float,i:Int){
 c.save()
 c.translate(x,y)
 p.color=0x59000000;c.drawOval(-h*.125f,-h*.01f,h*.125f,h*.032f,p)
 c.scale(1f,.44f);c.rotate(76f+i*19)
 p.color=Color.WHITE
 box.set(-h*.111f,-h*.13f,h*.111f,h*.13f)
 c.drawBitmap(image,null,box,p)
 c.restore()
}
