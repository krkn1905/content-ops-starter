package com.yapilacaklar.app.sync

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.yapilacaklar.app.data.Installment
import com.yapilacaklar.app.data.Prefs
import com.yapilacaklar.app.data.formatMoney
import com.yapilacaklar.app.reminder.ReminderReceiver
import com.yapilacaklar.app.reminder.ReminderScheduler

/**
 * Ödenmemiş borç vadeleri için iki bildirim kurar: vadeden 3 gün önce ve vade günü, saat 10:00'da.
 * Borçlar ortak olduğundan bildirim listedeki herkese gelir.
 */
object InstallmentReminders {
    const val KIND = "taksit"
    private const val EXTRA_ID = "inst_id"
    private const val EXTRA_DAYS = "days_before"
    private val OFFSETS = listOf(3, 0)
    private const val HOUR_MS = 60L * 60 * 1000

    private fun intent(context: Context, id: String, daysBefore: Int) =
        Intent(context, ReminderReceiver::class.java)
            .setData(Uri.parse("yapilacaklar://taksit/$id/$daysBefore"))

    private fun requestCode(id: String, daysBefore: Int) = ("taksit/$id/$daysBefore").hashCode()

    @Synchronized
    fun apply(context: Context, installments: List<Installment>) {
        val prefs = Prefs(context)
        val previous = prefs.cachedInstallments
        prefs.cachedInstallments = installments
        val ids = installments.map { it.id }.toSet()
        previous.filter { it.id !in ids }.forEach { cancel(context, it.id) }
        installments.forEach { schedule(context, it) }
    }

    fun rescheduleFromCache(context: Context) {
        Prefs(context).cachedInstallments.forEach { schedule(context, it) }
    }

    private fun schedule(context: Context, inst: Installment) {
        val due = inst.dueDate
        if (inst.paid || due == null) {
            cancel(context, inst.id)
            return
        }
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        for (days in OFFSETS) {
            val at = due - days * 24 * HOUR_MS + 10 * HOUR_MS
            if (at <= System.currentTimeMillis()) {
                cancelOne(context, inst.id, days)
                continue
            }
            val pi = PendingIntent.getBroadcast(
                context,
                requestCode(inst.id, days),
                intent(context, inst.id, days)
                    .putExtra(ReminderScheduler.EXTRA_KIND, KIND)
                    .putExtra(EXTRA_ID, inst.id)
                    .putExtra(EXTRA_DAYS, days),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            if (canExact) alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun cancel(context: Context, id: String) = OFFSETS.forEach { cancelOne(context, id, it) }

    private fun cancelOne(context: Context, id: String, days: Int) {
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode(id, days),
            intent(context, id, days),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pi)
        pi.cancel()
    }

    /** Alarm çaldığında: taksit hâlâ ödenmemişse bildirim gösterir. */
    fun onAlarm(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val days = intent.getIntExtra(EXTRA_DAYS, 0)
        val inst = Prefs(context).cachedInstallments.firstOrNull { it.id == id } ?: return
        if (inst.paid) return
        val whenText = if (days == 0) "bugün" else "$days gün sonra"
        val part = if (inst.count > 1) " (${inst.no}/${inst.count}. ${inst.debtType.label.lowercase()})" else ""
        ReminderScheduler.notify(
            context,
            ReminderScheduler.CHANNEL_ID,
            requestCode(id, days),
            "Borç ödemesi $whenText: ${formatMoney(inst.amount)}",
            buildString {
                append(inst.creditor.ifBlank { "Borç" })
                append(part)
                if (inst.title.isNotBlank()) append(" – ").append(inst.title)
            },
        )
    }
}
