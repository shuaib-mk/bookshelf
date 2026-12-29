package app.q04ti.shelf.compose

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import kotlin.math.*
import kotlinx.coroutines.delay

internal val Ornament.plantDecor get()=when(key){
 "jade","bonsai","pothos","fern","echeveria"->true
 else->false
}
internal const val dayMs=86400000L
// Slot IDs survive reordering and backups. Mix adjacent IDs before sampling
// independent traits so neighbouring pots do not inherit the same habit.
internal fun trait(seed:Int,index:Int):Float{
 if(seed==0)return 0f
 var x=seed+index*0x9e3779b9.toInt()
 x=(x xor (x ushr 16))*0x7feb352d
 x=(x xor (x ushr 15))*0x846ca68b.toInt()
 return ((x xor (x ushr 16)) ushr 8)/8388608f-1f
}
internal data class Plant(val growing:Boolean=false,val length:Float=10f,val moisture:Float=1f,val stamp:Long=0L,val variant:Int=0,val wildlife:Boolean=true,val shootDays:Float=0f,val spreading:Boolean=true){
 fun pruneShoot(remove:Boolean)=copy(shootDays=if(remove)0f else max(0f,shootDays-6f),spreading=!remove)
 // Integrate only the interval with water available. Offline time counts once.
 fun at(now:Long):Plant{
 if(!growing||now<=stamp)return this
 val days=(now-stamp).toDouble()/dayMs
 val wet=min(days,moisture*8.0)
 val added=wet*(.42+.28*moisture)-.0175*wet*wet
 return copy(shootDays=if(spreading)min(48f,shootDays+wet.toFloat()) else 0f,length=min(38f,length+added.toFloat()*(1f+.22f*trait(variant,1))),moisture=max(0f,moisture-(days/8).toFloat()),stamp=now)
 }
 fun json()=JSONObject().with("shootDays" to shootDays.toDouble(),"spreading" to spreading,"wildlife" to wildlife,"growing" to growing,"length" to length.toDouble(),"moisture" to moisture.toDouble(),"stamp" to stamp)
}
internal fun JSONObject.plant(id:String):Plant{
 val p=optJSONObject("plants")?.optJSONObject(id)?:return Plant()
 return Plant(p.optBoolean("growing"),p.optDouble("length",10.0).toFloat().coerceIn(5f,38f),p.optDouble("moisture",1.0).toFloat().coerceIn(0f,1f),p.optLong("stamp"),wildlife=p.optBoolean("wildlife",true),shootDays=p.optDouble("shootDays",0.0).toFloat().coerceIn(0f,48f),spreading=p.optBoolean("spreading",true))
}
@Composable internal fun plantNow(data:JSONObject,id:String):Plant{
 val stored=remember(data.optJSONObject("plants"),id){data.plant(id).copy(variant=id.hashCode())}
 if(!stored.growing)return stored
 val now by produceState(System.currentTimeMillis(),stored){
 value=System.currentTimeMillis()
 while(stored.growing&&stored.at(value).moisture>0f){delay(900000);value=System.currentTimeMillis()}
 }
 return stored.at(now)
}
@Composable internal fun PlantControls(lib:Library,id:String,modifier:Modifier,pothos:Boolean=false){
 val plant=plantNow(lib.data,id)
 fun save(transform:(Plant)->Plant){
 val time=System.currentTimeMillis()
 val fresh=transform(lib.data.plant(id).copy(variant=id.hashCode()).at(time)).copy(stamp=time)
 val plants=lib.data.optJSONObject("plants")?:JSONObject()
 lib.save(lib.data.with("plants" to plants.with(id to fresh.json())))
 }
 Surface(modifier,color=bg,shape=RoundedCornerShape(22.dp)){
 Column(Modifier.padding(horizontal=16.dp,vertical=6.dp)){
 Row(verticalAlignment=Alignment.CenterVertically){
 Text("Grow over time",Modifier.weight(1f))
 Switch(plant.growing,{on->save{it.copy(growing=on)}})
 }
 if(pothos){
 val pile=fallenLeaves(id)
 if(pile.count>0)TextButton({pile.change(true)}){Text("Sweep fallen leaves ("+pile.count+")",color=androidx.compose.ui.graphics.Color.White)}
 }
 Row(verticalAlignment=Alignment.CenterVertically){
 Text("Shelf wildlife",Modifier.weight(1f))
 Switch(plant.wildlife,{on->save{it.copy(wildlife=on)}})
 }
 if(pothos&&(plant.growing||plant.shootDays>0f||!plant.spreading)){
 Row(verticalAlignment=Alignment.CenterVertically){
 Text(if(!plant.spreading)"Shoot removed" else if(plant.shootDays<2f)"New shoot" else "Shelf shoot",Modifier.weight(1f))
 if(plant.spreading){
 TextButton({save{it.pruneShoot(false)}},enabled=plant.shootDays>.05f){Text("Trim")}
 TextButton({save{it.pruneShoot(true)}}){Text("Remove")}
 }else TextButton({save{it.copy(spreading=true,growing=true)}}){Text("Regrow")}
 }
 }
 if(plant.growing){
 LinearProgressIndicator(progress={plant.moisture},modifier=Modifier.fillMaxWidth())
 Row(verticalAlignment=Alignment.CenterVertically){
 Text(when{plant.moisture<=0f->"Dry · paused";plant.moisture<.3f->"Thirsty";else->"Soil ${(plant.moisture*100).roundToInt()}%"},Modifier.weight(1f))
 TextButton({save{it.copy(moisture=1f)}},enabled=plant.moisture<.999f){Text("Water")}
 TextButton({save{it.copy(length=max(5f,it.length-3f))}},enabled=plant.length>5f){Text("Trim")}
 }
 }
 }
 }
 }
