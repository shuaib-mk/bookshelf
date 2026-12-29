package app.q04ti.shelf.compose

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import org.json.*
import kotlinx.coroutines.*

import android.app.*
import android.appwidget.AppWidgetManager
import android.content.*
import android.os.Build
import java.time.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission

private const val CHANNEL="reading_daily"
private const val NUMBER=8641
internal fun nextReadingTime(now:ZonedDateTime,minute:Int):ZonedDateTime {
 val time=LocalTime.of(minute/60,minute%60)
 fun on(date:LocalDate)=date.atTime(time).atZone(now.zone)
 val today=on(now.toLocalDate())
 return if(today>now)today else on(now.toLocalDate().plusDays(1))
}
private fun Context.settingsDaily()=getSharedPreferences(CHANNEL,Context.MODE_PRIVATE)
private fun Context.canRemind():Boolean{
 val manager=getSystemService(NotificationManager::class.java)
 manager.createNotificationChannel(NotificationChannel(CHANNEL,"Reading reminders",NotificationManager.IMPORTANCE_DEFAULT))
 return manager.areNotificationsEnabled()&&manager.getNotificationChannel(CHANNEL)?.importance!=NotificationManager.IMPORTANCE_NONE
}
private fun Context.scheduleReading(){
 val alarms=getSystemService(AlarmManager::class.java)
 val intent=PendingIntent.getBroadcast(this,NUMBER,Intent(this,DailyReminder::class.java).setAction(CHANNEL),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
 val prefs=settingsDaily()
 if(prefs.getBoolean("enabled",false)){
 val time=nextReadingTime(ZonedDateTime.now(),prefs.getInt("minute",1200))
 alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time.toInstant().toEpochMilli(),intent)
 }else{
 alarms.cancel(intent)
 getSystemService(NotificationManager::class.java).cancel(NUMBER)
 }
}
class DailyReminder:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
 if(!context.settingsDaily().getBoolean("enabled",false))return
 context.scheduleReading()
 if(intent.action!=CHANNEL||!context.canRemind())return
 val notice=Notification.Builder(context,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_agenda)
 .setContentTitle("Time to read").setContentText("Pick up where you left off in Readify.")
 .setContentIntent(launchTab(context,2)).setAutoCancel(true).build()
 context.getSystemService(NotificationManager::class.java).notify(NUMBER,notice)
 }
}
@Composable internal fun ReadingTools(){
 val ctx=LocalContext.current
 Disclosure("Widgets & reminders"){
 val prefs=remember{ctx.settingsDaily()}
 var enabled by remember{mutableStateOf(prefs.getBoolean("enabled",false))}
 var minute by remember{mutableIntStateOf(prefs.getInt("minute",1200))}
 var denied by remember{mutableStateOf(false)}
 fun set(value:Boolean){
 denied=value&&!ctx.canRemind()
 enabled=value&&!denied
 prefs.edit().putBoolean("enabled",enabled).putInt("minute",minute).apply()
 ctx.scheduleReading()
 }
 val request=rememberLauncherForActivityResult(RequestPermission()){set(true)}
 Row(verticalAlignment=Alignment.CenterVertically){
 Column(Modifier.weight(1f)){
 Text("Daily reading reminder")
 Hint("Around %02d:%02d local time".format(minute/60,minute%60))
 }
 Switch(enabled,{if(it&&Build.VERSION.SDK_INT>=33&&!ctx.canRemind())request.launch(android.Manifest.permission.POST_NOTIFICATIONS) else set(it)})
 }
 Action("Change time"){
 TimePickerDialog(ctx,{_,hour,m->minute=hour*60+m;set(enabled)},minute/60,minute%60,android.text.format.DateFormat.is24HourFormat(ctx)).show()
 }
 if(denied||enabled&&!ctx.canRemind())Action("Allow notifications in Settings"){
 ctx.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,ctx.packageName))
 }
 Text("Add a home screen widget")
 val manager=remember{AppWidgetManager.getInstance(ctx)}
 var manual by remember{mutableStateOf(!manager.isRequestPinAppWidgetSupported)}
 if(manual)Hint("Hold a blank area on your home screen, choose Widgets, then Readify.")
 else listOf("Shelf" to ShelfWidget::class.java,"Progress" to ProgressWidget::class.java,"Notes" to NotesWidget::class.java,"Streak" to StreakWidget::class.java).forEach{(label,type)->
 PickerButton(label){manual=!runCatching{manager.requestPinAppWidget(ComponentName(ctx,type),null,null)}.getOrDefault(false)}
 }
 }
}
