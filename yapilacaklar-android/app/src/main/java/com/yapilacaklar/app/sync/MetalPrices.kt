package com.yapilacaklar.app.sync

import android.content.Context
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.data.JewelerParser
import com.yapilacaklar.app.data.MetalMapping
import com.yapilacaklar.app.data.MetalPrice
import com.yapilacaklar.app.data.PriceAlarm
import com.yapilacaklar.app.data.PriceKeys
import com.yapilacaklar.app.data.formatMoney
import com.yapilacaklar.app.reminder.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Kuyumcu fiyatlarını okur ve fiyat alarmlarını kontrol eder. */
object MetalPrices {
    const val JEWELER_URL = "https://malatyakuyumcular.net/"
    private const val PREFS = "altin"

    /** Kuyumcu sayfasını indirip fiyatları çıkarır; başarılıysa telefona da saklar. */
    suspend fun fetchJeweler(context: Context): Map<String, MetalPrice> = withContext(Dispatchers.IO) {
        val conn = URL(JEWELER_URL).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) AjandaPlus")
            val html = conn.inputStream.bufferedReader().use { it.readText() }
            val prices = JewelerParser.parse(html, System.currentTimeMillis())
            if (prices.isEmpty()) throw IllegalStateException("Kuyumcu sayfasında fiyat bulunamadı")
            saveCache(context, prices)
            prices
        } finally {
            conn.disconnect()
        }
    }

    fun cached(context: Context): Map<String, MetalPrice> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("jeweler", null) ?: return emptyMap()
        return try {
            val o = JSONObject(raw)
            o.keys().asSequence().associateWith { k ->
                val p = o.getJSONObject(k)
                MetalPrice(
                    key = k,
                    buy = if (p.has("buy")) p.getDouble("buy") else null,
                    sell = if (p.has("sell")) p.getDouble("sell") else null,
                    updatedAt = p.optLong("at"),
                    updatedBy = "Malatya Kuyumcular",
                )
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun saveCache(context: Context, prices: Map<String, MetalPrice>) {
        val o = JSONObject()
        prices.forEach { (k, p) ->
            o.put(k, JSONObject().apply {
                p.buy?.let { put("buy", it) }
                p.sell?.let { put("sell", it) }
                put("at", p.updatedAt)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("jeweler", o.toString()).apply()
    }

    /**
     * Arka planda çalışır: kuyumcu fiyatlarını ve elle girilen banka fiyatlarını
     * alarmlarla karşılaştırır, koşulu sağlanan alarmı tetikler.
     */
    suspend fun checkAlarms(context: Context, store: FamilyStore) {
        val alarms = store.priceAlarms.get().await().documents.mapNotNull { MetalMapping.alarmFrom(it) }
        if (alarms.isEmpty()) return
        val prices = mutableMapOf<String, MetalPrice>()
        store.metalPrices.get().await().documents.forEach { prices[it.id] = MetalMapping.priceFrom(it) }
        if (alarms.any { it.active && it.key in PriceKeys.jewelerKeys }) {
            prices += try {
                fetchJeweler(context)
            } catch (e: Exception) {
                emptyMap()
            }
        }
        evaluate(context, store, alarms, prices)
    }

    /** Alarmları verilen fiyatlarla değerlendirir (uygulama açıkken de çağrılır). */
    suspend fun evaluate(context: Context, store: FamilyStore, alarms: List<PriceAlarm>, prices: Map<String, MetalPrice>) {
        val now = System.currentTimeMillis()
        alarms.filter { it.active }.forEach { alarm ->
            val hit = alarm.matches(prices[alarm.key]) ?: return@forEach
            try {
                store.priceAlarms.document(alarm.id)
                    .update(mapOf("active" to false, "triggeredAt" to now, "triggeredPrice" to hit))
                    .await()
            } catch (e: Exception) {
                return@forEach
            }
            notifyOnce(context, alarm.copy(active = false, triggeredAt = now, triggeredPrice = hit))
        }
        // Eşin telefonunda tetiklenen alarmları bu telefonda da bir kez göster.
        alarms.filter { !it.active && it.triggeredAt != null && now - it.triggeredAt < 24 * 3600_000L }
            .forEach { notifyOnce(context, it) }
    }

    private fun notifyOnce(context: Context, alarm: PriceAlarm) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val tag = "${alarm.id}@${alarm.triggeredAt}"
        val seen = HashSet(sp.getStringSet("notified", emptySet()) ?: emptySet())
        if (tag in seen) return
        seen += tag
        sp.edit().putStringSet("notified", seen).apply()
        ReminderScheduler.notify(
            context,
            ReminderScheduler.CHANNEL_PRICE,
            alarm.id.hashCode() + 7,
            "Fiyat alarmı: ${PriceKeys.label(alarm.key)}",
            "${alarm.sideLabel().replaceFirstChar { it.uppercase() }} fiyatı " +
                "${alarm.triggeredPrice?.let { formatMoney(it) } ?: ""} oldu (hedef: " +
                (if (alarm.above) "≥ " else "≤ ") + formatMoney(alarm.level) + ")",
        )
    }
}
