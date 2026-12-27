package com.yapilacaklar.app.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.yapilacaklar.app.MainActivity
import com.yapilacaklar.app.R
import com.yapilacaklar.app.data.Prefs
import com.yapilacaklar.app.data.Task
import com.yapilacaklar.app.sync.InstallmentReminders
import com.yapilacaklar.app.sync.SyncWorker

/** Yapılacak işler için telefonda bildirim (hatırlatma) kurar. */
object ReminderScheduler {
    const val CHANNEL_ID = "hatirlatmalar"
    const val CHANNEL_NEW = "yeni_isler"
    const val CHANNEL_PRICE = "fiyat_alarmi"
    const val CHANNEL_GAME = "oyun_sirasi"
    const val EXTRA_KIND = "kind"
    private const val EXTRA_TITLE = "title"
    private const val EXTRA_NOTE = "note"
    private const val EXTRA_ID = "task_id"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Hatırlatmalar", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Yapılacak işlerin zamanı geldiğinde bildirim gösterir" }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_NEW, "Yeni işler", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Size yeni bir iş verildiğinde bildirim gösterir" }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_PRICE, "Fiyat alarmları", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Altın/gümüş fiyatı belirlediğiniz seviyeye gelince haber verir" }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_GAME, "Oyun sırası", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Dört Taş'ta sıra size gelince ya da oyun bitince haber verir" }
        )
    }

    private fun intent(context: Context, taskId: String) =
        Intent(context, ReminderReceiver::class.java).setData(Uri.parse("yapilacaklar://task/$taskId"))

    /** Görev için hatırlatmayı kurar ya da (gerekmiyorsa) iptal eder. */
    fun schedule(context: Context, task: Task) {
        val due = task.dueAt
        if (task.done || !task.remind || due == null || due <= System.currentTimeMillis()) {
            cancel(context, task.id)
            return
        }
        val pi = PendingIntent.getBroadcast(
            context,
            task.id.hashCode(),
            intent(context, task.id)
                .putExtra(EXTRA_ID, task.id)
                .putExtra(EXTRA_TITLE, task.title)
                .putExtra(EXTRA_NOTE, task.note),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pi)
        }
    }

    fun cancel(context: Context, taskId: String) {
        val pi = PendingIntent.getBroadcast(
            context,
            taskId.hashCode(),
            intent(context, taskId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pi)
        pi.cancel()
    }

    fun rescheduleFromCache(context: Context) {
        val prefs = Prefs(context)
        val me = prefs.memberId ?: return
        prefs.cachedTasks.filter { it.isFor(me) }.forEach { schedule(context, it) }
    }

    fun notify(context: Context, channel: String, notificationId: Int, title: String, text: String) {
        createChannels(context)
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(
                if (channel == CHANNEL_ID || channel == CHANNEL_PRICE) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (e: SecurityException) {
            // Bildirim izni verilmemiş.
        }
    }

    internal fun onAlarm(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val note = intent.getStringExtra(EXTRA_NOTE).orEmpty()
        // Bu arada iş tamamlandıysa ya da silindiyse bildirim gösterme.
        val cached = Prefs(context).cachedTasks.firstOrNull { it.id == id }
        if (cached == null || cached.done) return
        notify(context, CHANNEL_ID, id.hashCode(), title, note.ifBlank { "Yapılacak işin zamanı geldi!" })
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getStringExtra(ReminderScheduler.EXTRA_KIND) == InstallmentReminders.KIND) {
            InstallmentReminders.onAlarm(context, intent)
        } else {
            ReminderScheduler.onAlarm(context, intent)
        }
    }
}

/** Telefon yeniden başlatılınca alarmlar silinir; burada yeniden kurulur. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            ReminderScheduler.rescheduleFromCache(context)
            InstallmentReminders.rescheduleFromCache(context)
            SyncWorker.schedule(context)
        }
    }
}
