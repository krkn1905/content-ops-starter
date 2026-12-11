package com.yapilacaklar.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Telefona özel ayarlar ve küçük önbellekler (ortak değildir). */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)

    var familyCode: String?
        get() = sp.getString("family_code", null)
        set(v) = sp.edit().putString("family_code", v).apply()

    var memberId: String?
        get() = sp.getString("member_id", null)
        set(v) = sp.edit().putString("member_id", v).apply()

    var myName: String
        get() = sp.getString("my_name", "") ?: ""
        set(v) = sp.edit().putString("my_name", v).apply()

    /** Seçilen takvim; -1 ise otomatik (ana takvim). */
    var calendarId: Long
        get() = sp.getLong("calendar_id", -1L)
        set(v) = sp.edit().putLong("calendar_id", v).apply()

    var legacyMigrated: Boolean
        get() = sp.getBoolean("legacy_migrated", false)
        set(v) = sp.edit().putBoolean("legacy_migrated", v).apply()

    var firstSyncDone: Boolean
        get() = sp.getBoolean("first_sync_done", false)
        set(v) = sp.edit().putBoolean("first_sync_done", v).apply()

    var knownTaskIds: Set<String>
        get() = HashSet(sp.getStringSet("known_task_ids", emptySet()) ?: emptySet())
        set(v) = sp.edit().putStringSet("known_task_ids", HashSet(v)).apply()

    /** görev id -> "takvimEtkinlikId|imza" */
    var calendarEvents: Map<String, String>
        get() {
            val obj = JSONObject(sp.getString("calendar_events", "{}") ?: "{}")
            return obj.keys().asSequence().associateWith { obj.getString(it) }
        }
        set(v) = sp.edit().putString("calendar_events", JSONObject(v).toString()).apply()

    /** Hatırlatmaları telefon yeniden başlayınca kurabilmek için görevlerin kopyası. */
    var cachedTasks: List<Task>
        get() {
            val arr = JSONArray(sp.getString("cached_tasks", "[]") ?: "[]")
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Task(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    note = o.optString("note"),
                    dueAt = if (o.has("dueAt")) o.getLong("dueAt") else null,
                    done = o.optBoolean("done"),
                    remind = o.optBoolean("remind", true),
                    assignee = o.optString("assignee"),
                )
            }
        }
        set(v) {
            val arr = JSONArray()
            v.forEach { t ->
                arr.put(JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("note", t.note)
                    if (t.dueAt != null) put("dueAt", t.dueAt)
                    put("done", t.done)
                    put("remind", t.remind)
                    put("assignee", t.assignee)
                })
            }
            sp.edit().putString("cached_tasks", arr.toString()).apply()
        }

    /** Borç vadesi bildirimlerini telefon yeniden başlayınca kurabilmek için taksitlerin kopyası. */
    var cachedInstallments: List<Installment>
        get() {
            val arr = JSONArray(sp.getString("cached_installments", "[]") ?: "[]")
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Installment(
                    id = o.getString("id"),
                    paymentId = o.optString("paymentId"),
                    purchaseId = o.optString("purchaseId"),
                    no = o.optInt("no", 1),
                    count = o.optInt("count", 1),
                    amount = o.optDouble("amount", 0.0),
                    dueDate = if (o.has("dueDate")) o.getLong("dueDate") else null,
                    paid = o.optBoolean("paid"),
                    creditor = o.optString("creditor"),
                    title = o.optString("title"),
                    debtType = DebtType.of(o.optString("debtType")),
                )
            }
        }
        set(v) {
            val arr = JSONArray()
            v.forEach { t ->
                arr.put(JSONObject().apply {
                    put("id", t.id)
                    put("paymentId", t.paymentId)
                    put("purchaseId", t.purchaseId)
                    put("no", t.no)
                    put("count", t.count)
                    put("amount", t.amount)
                    if (t.dueDate != null) put("dueDate", t.dueDate)
                    put("paid", t.paid)
                    put("creditor", t.creditor)
                    put("title", t.title)
                    put("debtType", t.debtType.key)
                })
            }
            sp.edit().putString("cached_installments", arr.toString()).apply()
        }

    fun clearFamily() {
        sp.edit()
            .remove("family_code")
            .remove("member_id")
            .remove("first_sync_done")
            .remove("known_task_ids")
            .remove("cached_tasks")
            .remove("cached_installments")
            .apply()
    }
}
