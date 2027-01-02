package app.q04ti.shelf.compose

import android.app.*
import android.appwidget.*
import android.content.*
import android.graphics.*
import android.widget.RemoteViews
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.Executors

private val executor=Executors.newSingleThreadExecutor()
private fun readLibrary(ctx:Context):JSONObject{
 val store=ctx.openOrCreateDatabase("shelf.db",0,null)
 return try{loadState(store,includeText=false)}finally{store.close()}
}
internal fun launchTab(ctx:Context,tab:Int,action:String=""):PendingIntent{
 val intent=Intent(ctx,MainActivity::class.java).putExtra("tab",tab).putExtra("command",action).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
 return PendingIntent.getActivity(ctx,tab+action.hashCode(),intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
open class ShelfWidget:AppWidgetProvider(){
 override fun onAppWidgetOptionsChanged(context:Context,manager:AppWidgetManager,id:Int,options:android.os.Bundle){
 onUpdate(context,manager,intArrayOf(id))
 }
 override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray){
 val pending=goAsync()
 executor.execute{try{refreshWidgets(context,readLibrary(context),javaClass,ids)}finally{pending.finish()}}
 }
}
class ProgressWidget:ShelfWidget()
class NotesWidget:ShelfWidget()
class StreakWidget:ShelfWidget()
fun widgetImage(ctx:Context,db:JSONObject):Bitmap{
 val art=BookArt(ctx);val decor=Decor(art)
 val bitmap=Bitmap.createBitmap(680,344,Bitmap.Config.ARGB_8888);val c=Canvas(bitmap)

 val paint=Paint(Paint.FILTER_BITMAP_FLAG)
 val chosen=db.str("chosen")
 val finish=db.shelfFinish(chosen)
 val wood=shelfTexture(ctx,if(finish.usesCabinet)finish.background else "preset:1")?:BitmapFactory.decodeResource(ctx.resources,R.drawable.walnut)
 val wall=if(!finish.usesCabinet&&finish.image.isNotBlank())shelfTexture(ctx,finish.image) else null
 val cabinet=CabinetPlanes(wood,680f,172f,finish.preset,finish.color,wall)
 val tone=runCatching{Color.parseColor(finish.wood)}.getOrNull()
 for(y in listOf(0,172)){
 c.save()
 c.translate(0f,y.toFloat())
 c.clipRect(0,0,680,172)
 cabinet.render(c,0f,0f)
 if(tone!=null)c.drawColor((tone and 0xffffff) or 0x4d000000)
 val oak=finish.background=="preset:1"
 val edgeShade=if(oak)oakEdge else 0x66000000
 paint.shader=if(oak)LinearGradient(0f,0f,0f,172f,oakShading.map{it.second}.toIntArray(),oakShading.map{it.first}.toFloatArray(),Shader.TileMode.CLAMP)
 else LinearGradient(0f,0f,0f,158f,intArrayOf(0x77000000,0,0x48000000),null,Shader.TileMode.CLAMP)
 c.drawPaint(paint)
 paint.shader=LinearGradient(0f,0f,680f,0f,intArrayOf(edgeShade,0,0,edgeShade),null,Shader.TileMode.CLAMP)
 c.drawPaint(paint)
 paint.shader=null
 val light=(finish.light-50)/50f
 if(light<0)c.drawColor(Color.argb((-light*148).toInt(),0,0,0))
 if(light>0){
 paint.shader=RadialGradient(340f,21f,585f,Color.argb((light*92).toInt(),255,255,255),Color.TRANSPARENT,Shader.TileMode.CLAMP)
 c.drawPaint(paint)
 paint.shader=null
 }
 c.restore()
 }
 val books=db.getJSONArray("books").objects().filter{it.belongs(chosen)}.associateBy{it.id()}.toMutableMap()
 val layout=db.optJSONObject("layouts")?.optJSONObject(chosen.ifBlank{"All books"})
 layout?.optJSONArray("hidden")?.strings()?.forEach{books.remove(it)}
 var x=36;var y=155
 fun place(images:List<Bitmap>,w:Int,h:Int,stack:Boolean=false,mirror:Boolean=false){
 if(x+w>648){x=36;y+=172}
 if(y>340)return
 images.forEachIndexed{i,img->
 if(stack){
 c.save();c.translate(x.toFloat(),(y-i*20).toFloat());c.rotate(-90f);c.drawBitmap(img,null,Rect(0,0,19,w),paint);c.restore()
 }else{
 c.save()
 if(mirror)c.scale(-1f,1f,x+w*.5f,y.toFloat())
 c.drawBitmap(img,null,Rect(x,y-h,x+w,y),paint)
 c.restore()
 }
 }
 x+=w+4
 }
 fun draw(list:List<JSONObject>,front:Boolean){
 if(y>340)return
 val b=list.firstOrNull()?:return
 val stack=list.size>1
 place(list.map{art.face(it,if(front&&!stack)"image" else "spine")},if(stack)122 else if(front)76 else b.shelfWidth().toInt(),if(front)125 else (b.shelfHeight()*.83f).toInt(),stack)
 }

 for(slot in layout?.optJSONArray("items")?.objects().orEmpty()){
 if(slot.str("d").isNotEmpty()){val size=slot.optInt("size",54);val item=ornamentFor(slot.str("d"));place(listOf(decor.image(slot.str("d"))),item?.width(size)?.toInt()?:size,item?.height(size)?.toInt()?:size,mirror=slot.optBoolean("leftSide"))}
 else draw(slot.optJSONArray("ids")?.strings()?.mapNotNull{books.remove(it)}.orEmpty(),slot.optBoolean("face"))
 }
 books.values.take(45).forEach{draw(listOf(it),it.optBoolean("face"))}
 return bitmap
}
fun refreshWidgets(ctx:Context,db:JSONObject,provider:Class<out ShelfWidget>?=null,requested:IntArray?=null){
 val manager=AppWidgetManager.getInstance(ctx)
 listOf(ShelfWidget::class.java,ProgressWidget::class.java,NotesWidget::class.java,StreakWidget::class.java).forEachIndexed{i,cls->
 if(provider!=null&&provider!=cls)return@forEachIndexed
 val ids=requested?:manager.getAppWidgetIds(ComponentName(ctx,cls))
 if(ids.isNotEmpty()){
 val shelf=if(i==0)widgetImage(ctx,db) else null
 for(id in ids){
 val views=RemoteViews(ctx.packageName,R.layout.widget)
 val (bitmap,description)=if(shelf!=null)shelf to "Open library" else widgetCard(ctx,db,i,manager.getAppWidgetOptions(id))
 views.setImageViewBitmap(R.id.image,bitmap)
 views.setViewVisibility(R.id.image,android.view.View.VISIBLE)
 views.setViewVisibility(R.id.caption,android.view.View.GONE)
 views.setContentDescription(R.id.image,description)
 views.setOnClickPendingIntent(R.id.widgetRoot,launchTab(ctx,listOf(1,2,3,4)[i]))
 manager.updateAppWidget(id,views)
 }
 }
 }
}
private const val channel="q04ti-reading"
private fun notifyReading(ctx:Context,db:JSONObject,finished:Boolean){
 if(ctx.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED&&android.os.Build.VERSION.SDK_INT>=33)return
 val manager=ctx.getSystemService(NotificationManager::class.java)
 manager.createNotificationChannel(NotificationChannel(channel,"Reading sessions",NotificationManager.IMPORTANCE_DEFAULT))
 val title=db.getJSONArray("books").objects().find{it.id()==db.str("timerId")}?.str("title")?:"Reading"
 val start=db.optLong("timerStart");val saved=db.optLong("elapsed")
 val n=Notification.Builder(ctx,channel).setSmallIcon(android.R.drawable.ic_menu_agenda).setContentTitle(title).setOnlyAlertOnce(!finished).setContentIntent(launchTab(ctx,2))
 if(!finished&&start>0)n.setWhen(start-saved).setUsesChronometer(true).setOngoing(true)
 n.setContentText(if(finished)"Reading time complete" else if(start==0L)"Session paused" else "Reading session")
 if(!finished)n.addAction(Notification.Action.Builder(null,if(start>0)"Pause" else "Resume",launchTab(ctx,2,"toggle")).build())
 n.addAction(Notification.Action.Builder(null,"Log pages",launchTab(ctx,2,"stop")).build())
 manager.notify(86,n.build())
}
class ReadingAlarm:BroadcastReceiver(){
 override fun onReceive(ctx:Context,intent:Intent){
 val db=readLibrary(ctx)
 if(db.optLong("timerStart")==intent.getLongExtra("start",-1L))notifyReading(ctx,db,true)
 }
}
fun schedule(ctx:Context,db:JSONObject){
 val alarms=ctx.getSystemService(AlarmManager::class.java)
 val start=db.optLong("timerStart");val elapsed=db.optLong("elapsed")
 val pending=PendingIntent.getBroadcast(ctx,86,Intent(ctx,ReadingAlarm::class.java).putExtra("start",start),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
 alarms.cancel(pending)
 if(start==0L&&elapsed==0L){ctx.getSystemService(NotificationManager::class.java).cancel(86);return}
 val limit=db.optLong("limit")
 if(start>0&&limit>elapsed)alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,start+limit-elapsed,pending)
 notifyReading(ctx,db,limit>0&&elapsed>=limit)
}

