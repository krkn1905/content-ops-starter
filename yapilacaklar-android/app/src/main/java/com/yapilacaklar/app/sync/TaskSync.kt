package com.yapilacaklar.app.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.data.Member
import com.yapilacaklar.app.data.Prefs
import com.yapilacaklar.app.data.PurchaseMapping
import com.yapilacaklar.app.data.Task
import com.yapilacaklar.app.reminder.ReminderScheduler
import com.yapilacaklar.app.widget.TodayWidget
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Ortak listedeki işleri bu telefona uygular:
 * - bu kişiyi ilgilendiren işlerin hatırlatmalarını kurar
 * - "takvime ekle" işaretli işleri bu kişinin takvimine ekler
 * - başkasının bu kişiye verdiği yeni işler için bildirim gösterir
 */
object TaskSync {
    @Synchronized
    fun apply(context: Context, tasks: List<Task>, members: List<Member>, fromServer: Boolean) {
        val prefs = Prefs(context)
        val me = prefs.memberId ?: return

        val previous = prefs.cachedTasks
        prefs.cachedTasks = tasks
        val currentIds = tasks.map { it.id }.toSet()
        previous.filter { it.id !in currentIds }.forEach { ReminderScheduler.cancel(context, it.id) }
        tasks.forEach {
            if (it.isFor(me)) ReminderScheduler.schedule(context, it) else ReminderScheduler.cancel(context, it.id)
        }

        val known = prefs.knownTaskIds
        if (prefs.firstSyncDone) {
            tasks.filter { it.id !in known && !it.done && it.createdBy != me && it.isFor(me) }.forEach { task ->
                val by = members.firstOrNull { it.id == task.createdBy }?.name ?: "Biri"
                ReminderScheduler.notify(
                    context,
                    ReminderScheduler.CHANNEL_NEW,
                    task.id.hashCode() + 1,
                    "Yeni iş: ${task.title}",
                    "$by ekledi" + if (task.note.isNotBlank()) " – ${task.note}" else "",
                )
            }
        }
        prefs.knownTaskIds = currentIds
        if (fromServer) prefs.firstSyncDone = true

        CalendarSync.sync(context, tasks, me)
        TodayWidget.update(context)
    }
}

/**
 * Uygulama kapalıyken de yaklaşık 15 dakikada bir ortak listeyi kontrol eder;
 * böylece eşinizin eklediği işin hatırlatması ve takvim kaydı telefonunuza gelir.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        val code = prefs.familyCode ?: return Result.success()
        return try {
            FamilyStore.signIn()
            val store = FamilyStore(code)
            val taskSnap = store.tasks.get().await()
            val members = store.members.get().await().documents.mapNotNull { FamilyStore.memberFrom(it) }
            val tasks = taskSnap.documents.mapNotNull { FamilyStore.taskFrom(it) }
            TaskSync.apply(applicationContext, tasks, members, fromServer = !taskSnap.metadata.isFromCache)
            val installments = store.buildInstallments.get().await().documents
                .mapNotNull { PurchaseMapping.installmentFrom(it) }
            InstallmentReminders.apply(applicationContext, installments)
            try {
                SheetsBackup.autoIfDue(store, code)
            } catch (e: Exception) {
                // Yedek bir sonraki çalışmada tekrar denenir.
            }
            try {
                GameNotify.check(applicationContext, store, prefs.memberId, members)
            } catch (e: Exception) {
                // Oyun bildirimleri okunamadı (ör. kurallar güncellenmedi).
            }
            try {
                MetalPrices.checkAlarms(applicationContext, store)
            } catch (e: Exception) {
                // Fiyat alarmları okunamadı (ör. kurallar güncellenmedi); diğer işleri etkilemesin.
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("ortak-liste", ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork("ortak-liste")
        }
    }
}
