package com.yapilacaklar.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.yapilacaklar.app.MainActivity
import com.yapilacaklar.app.R
import com.yapilacaklar.app.data.Prefs
import com.yapilacaklar.app.data.Task
import com.yapilacaklar.app.data.startOfDay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Ana ekran widget'ı: bugünün ve geciken işlerin listesi (bu telefondaki kişinin işleri). */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context, manager, ids)
    }

    companion object {
        const val ACTION_NEW_TASK = "com.yapilacaklar.app.YENI_IS"
        private val hm = SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr-TR"))
        private val dayTitle = SimpleDateFormat("d MMMM EEEE", Locale.forLanguageTag("tr-TR"))

        fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isNotEmpty()) render(context, manager, ids)
        }

        /** Widget'ta gösterilecek işler: gecikenler + bugünküler, zamana göre. */
        fun todayTasks(tasks: List<Task>, me: String, now: Long): List<Task> {
            val end = startOfDay(now) + 24L * 3600_000
            return tasks.filter { !it.done && it.isFor(me) && it.dueAt != null && it.dueAt < end }
                .sortedBy { it.dueAt }
        }

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val prefs = Prefs(context)
            val now = System.currentTimeMillis()
            val me = prefs.memberId ?: ""
            val list = if (prefs.familyCode == null) emptyList() else todayTasks(prefs.cachedTasks, me, now)
            val today = startOfDay(now)
            val body = if (prefs.familyCode == null) {
                "Ajanda+'yı açıp kurulumu tamamlayın"
            } else if (list.isEmpty()) {
                "Bugün için iş yok 🎉"
            } else {
                list.take(8).joinToString("\n") { t ->
                    val due = t.dueAt!!
                    val label = if (due < today) "⚠ gecikti" else hm.format(Date(due))
                    "• $label  ${t.title}"
                } + if (list.size > 8) "\n+${list.size - 8} iş daha" else ""
            }

            val open = PendingIntent.getActivity(
                context, 10,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val add = PendingIntent.getActivity(
                context, 11,
                Intent(context, MainActivity::class.java).setAction(ACTION_NEW_TASK)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val views = RemoteViews(context.packageName, R.layout.widget_today).apply {
                setTextViewText(R.id.widget_title, "Bugün · " + dayTitle.format(Date(now)))
                setTextViewText(R.id.widget_body, body)
                setOnClickPendingIntent(R.id.widget_root, open)
                setOnClickPendingIntent(R.id.widget_body, open)
                setOnClickPendingIntent(R.id.widget_add, add)
            }
            manager.updateAppWidget(ids, views)
        }
    }
}
