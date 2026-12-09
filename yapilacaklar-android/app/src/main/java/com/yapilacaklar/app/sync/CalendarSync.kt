package com.yapilacaklar.app.sync

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.yapilacaklar.app.data.Prefs
import com.yapilacaklar.app.data.Task
import java.util.TimeZone

/**
 * "Takvime ekle" işaretli işleri, işi yapacak kişinin telefonunda
 * o kişinin takvimine otomatik ekler, değişince günceller, iş silinince kaldırır.
 */
object CalendarSync {

    data class PhoneCalendar(val id: Long, val name: String, val account: String, val primary: Boolean)

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun calendars(context: Context): List<PhoneCalendar> {
        if (!hasPermission(context)) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.IS_PRIMARY,
        )
        val selection = "${CalendarContract.Calendars.VISIBLE} = 1 AND " +
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ${CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR}"
        return try {
            context.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, projection, selection, null, null)
                ?.use { c ->
                    buildList {
                        while (c.moveToNext()) {
                            add(
                                PhoneCalendar(
                                    id = c.getLong(0),
                                    name = c.getString(1) ?: "Takvim",
                                    account = c.getString(2) ?: "",
                                    primary = !c.isNull(3) && c.getInt(3) == 1,
                                )
                            )
                        }
                    }
                } ?: emptyList()
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    /** Kullanıcının seçtiği takvim, yoksa ana takvim, o da yoksa ilk yazılabilir takvim. */
    fun targetCalendar(context: Context): PhoneCalendar? {
        val all = calendars(context)
        val chosen = Prefs(context).calendarId
        return all.firstOrNull { it.id == chosen }
            ?: all.firstOrNull { it.primary && it.account.contains("@") }
            ?: all.firstOrNull { it.primary }
            ?: all.firstOrNull()
    }

    private fun signature(t: Task) = "${t.title}|${t.note}|${t.dueAt}"

    fun sync(context: Context, tasks: List<Task>, memberId: String) {
        if (!hasPermission(context)) return
        val prefs = Prefs(context)
        val map = prefs.calendarEvents.toMutableMap()
        val wanted = tasks.filter { it.addToCalendar && it.dueAt != null && it.isFor(memberId) }
        val wantedIds = wanted.map { it.id }.toSet()
        val resolver = context.contentResolver

        try {
            // Artık takvimde olmaması gerekenleri kaldır.
            for (taskId in map.keys - wantedIds) {
                val eventId = map[taskId]?.substringBefore('|')?.toLongOrNull()
                if (eventId != null) {
                    resolver.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId), null, null)
                }
                map.remove(taskId)
            }

            var calendar: PhoneCalendar? = null
            for (task in wanted) {
                val sig = signature(task)
                val existing = map[task.id]
                val start = task.dueAt!!
                val values = ContentValues().apply {
                    put(CalendarContract.Events.DTSTART, start)
                    put(CalendarContract.Events.DTEND, start + 60 * 60 * 1000L)
                    put(CalendarContract.Events.TITLE, task.title)
                    put(CalendarContract.Events.DESCRIPTION, task.note)
                    put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
                }
                if (existing == null) {
                    if (calendar == null) calendar = targetCalendar(context) ?: return
                    values.put(CalendarContract.Events.CALENDAR_ID, calendar.id)
                    val uri = resolver.insert(CalendarContract.Events.CONTENT_URI, values) ?: continue
                    map[task.id] = "${ContentUris.parseId(uri)}|$sig"
                } else if (existing.substringAfter('|') != sig) {
                    val eventId = existing.substringBefore('|').toLongOrNull() ?: continue
                    // Etkinlik kullanıcı tarafından takvimden silindiyse yeniden eklenmez.
                    resolver.update(
                        ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId), values, null, null
                    )
                    map[task.id] = "$eventId|$sig"
                }
            }
        } catch (e: SecurityException) {
            // İzin geri alınmış.
        } finally {
            prefs.calendarEvents = map
        }
    }
}
