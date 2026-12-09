package com.yapilacaklar.app.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.yapilacaklar.app.MainActivity
import com.yapilacaklar.app.R
import com.yapilacaklar.app.data.AppDatabase
import com.yapilacaklar.app.data.Task

/** Yapılacak işler için telefonda bildirim (hatırlatma) kurar. */
object ReminderScheduler {
    const val CHANNEL_ID = "hatirlatmalar"
    const val EXTRA_TASK_ID = "task_id"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Hatırlatmalar",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = "Yapılacak işlerin zamanı geldiğinde bildirim gösterir" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun pendingIntent(context: Context, taskId: Long, flags: Int): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_TASK_ID, taskId)
        return PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Görev için hatırlatmayı kurar ya da (gerekmiyorsa) iptal eder. */
    fun schedule(context: Context, task: Task) {
        val due = task.dueAt
        if (task.done || !task.remind || due == null || due <= System.currentTimeMillis()) {
            cancel(context, task.id)
            return
        }
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(context, task.id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pi)
        }
    }

    fun cancel(context: Context, taskId: Long) {
        val pi = pendingIntent(context, taskId, PendingIntent.FLAG_NO_CREATE) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pi)
        pi.cancel()
    }

    fun rescheduleAll(context: Context) {
        AppDatabase.get(context).tasks().forEach { schedule(context, it) }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(ReminderScheduler.EXTRA_TASK_ID, -1L)
        if (taskId < 0) return
        val task = AppDatabase.get(context).task(taskId) ?: return
        if (task.done) return

        ReminderScheduler.createChannel(context)
        val openApp = PendingIntent.getActivity(
            context,
            taskId.toInt(),
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(task.title)
            .setContentText(task.note.ifBlank { "Yapılacak işin zamanı geldi!" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(task.note.ifBlank { "Yapılacak işin zamanı geldi!" }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(taskId.toInt(), notification)
        } catch (e: SecurityException) {
            // Bildirim izni verilmemiş.
        }
    }
}

/** Telefon yeniden başlatılınca alarmlar silinir; burada yeniden kurulur. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            ReminderScheduler.rescheduleAll(context)
        }
    }
}
