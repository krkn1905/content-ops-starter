package com.yapilacaklar.app.sync

import com.yapilacaklar.app.data.BuildMapping
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.data.LifeMapping
import com.yapilacaklar.app.data.MetalMapping
import com.yapilacaklar.app.data.PurchaseMapping
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tüm ortak kayıtları, kullanıcının Google E-Tablosuna bağlı bir Apps Script
 * web uygulamasına gönderir. Script her sekmeyi baştan yazar (bkz. google-sheets-yedek.gs).
 */
object SheetsBackup {
    const val DOC = "sheets"
    private const val AUTO_INTERVAL = 20L * 60 * 60 * 1000

    private val dayFmt = SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("tr-TR"))
    private val timeFmt = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.forLanguageTag("tr-TR"))
    private fun day(ms: Long?) = if (ms == null || ms <= 0) "" else dayFmt.format(Date(ms))
    private fun time(ms: Long?) = if (ms == null || ms <= 0) "" else timeFmt.format(Date(ms))

    /** Son yedekten bu yana yeterli süre geçtiyse yedek alır (arka plan işi için). */
    suspend fun autoIfDue(store: FamilyStore, code: String) {
        val doc = store.settings.document(DOC).get().await()
        val url = doc.getString("url")?.takeIf { it.isNotBlank() } ?: return
        val last = doc.getLong("lastBackupAt") ?: 0L
        if (System.currentTimeMillis() - last < AUTO_INTERVAL) return
        run(store, code, url)
    }

    suspend fun run(store: FamilyStore, code: String, url: String) {
        val payload = build(store, code)
        post(url, payload.toString())
        store.settings.document(DOC)
            .set(mapOf("lastBackupAt" to System.currentTimeMillis()), com.google.firebase.firestore.SetOptions.merge())
            .await()
    }

    private suspend fun build(store: FamilyStore, code: String): JSONObject {
        val members = store.members.get().await().documents.mapNotNull { FamilyStore.memberFrom(it) }.associate { it.id to it.name }
        fun who(id: String) = if (id.isEmpty()) "Herkes" else members[id] ?: ""
        val cats = store.categories.get().await().documents.mapNotNull { FamilyStore.categoryFrom(it) }.associate { it.id to it.name }
        val tasks = store.tasks.get().await().documents.mapNotNull { FamilyStore.taskFrom(it) }
        val shopping = store.shopping.get().await().documents.mapNotNull { FamilyStore.itemFrom(it) }
        val items = store.buildItems.get().await().documents.mapNotNull { BuildMapping.itemFrom(it) }
        val itemName = items.associate { it.id to it.name }
        val quotes = store.buildQuotes.get().await().documents.mapNotNull { BuildMapping.quoteFrom(it) }
        val purchases = store.buildPurchases.get().await().documents.mapNotNull { PurchaseMapping.purchaseFrom(it) }
        val payments = store.buildPayments.get().await().documents.mapNotNull { PurchaseMapping.paymentFrom(it) }
        val inst = store.buildInstallments.get().await().documents.mapNotNull { PurchaseMapping.installmentFrom(it) }
        val metals = store.metalTxns.get().await().documents.mapNotNull { MetalMapping.txnFrom(it) }
        val recipes = store.recipes.get().await().documents.mapNotNull { LifeMapping.recipeFrom(it) }
        val recipeName = recipes.associate { it.id to it.name }
        val meals = store.mealPlan.get().await().documents.mapNotNull { LifeMapping.mealFrom(it) }

        val sheets = linkedMapOf<String, List<List<Any>>>()
        sheets["İşler"] = listOf(listOf("İş", "Not", "Zaman", "Kategori", "Yapacak", "Durum", "Ekleyen")) +
            tasks.sortedBy { it.dueAt ?: Long.MAX_VALUE }.map {
                listOf(it.title, it.note, time(it.dueAt), cats[it.categoryId] ?: "", who(it.assignee), if (it.done) "Tamamlandı" else "Bekliyor", who(it.createdBy))
            }
        sheets["Alışveriş"] = listOf(listOf("Ürün", "Miktar", "Durum", "Ekleyen")) +
            shopping.map { listOf(it.name, it.quantity, if (it.bought) "Alındı" else "Alınacak", who(it.addedBy)) }
        sheets["İnşaat kalemleri"] = listOf(listOf("Kalem", "Kategori", "Miktar", "Birim", "Not")) +
            items.map { listOf(it.name, it.category, it.quantity, it.unit, it.note) }
        sheets["Teklifler"] = listOf(listOf("Kalem", "Firma", "Telefon", "Birim fiyat", "KDV %", "KDV dahil mi", "Toplam (KDV dahil)", "Teslim", "Geçerlilik", "Not")) +
            quotes.map { q ->
                val qty = items.firstOrNull { it.id == q.itemId }?.quantity ?: 1.0
                listOf(itemName[q.itemId] ?: "", q.supplier, q.phone, q.unitPrice, q.vatRate, if (q.vatIncluded) "Dahil" else "Hariç", Math.round(q.total(qty) * 100) / 100.0, q.delivery, day(q.validUntil), q.note)
            }
        sheets["Satın almalar"] = listOf(listOf("Tarih", "Kalem", "Firma", "Miktar", "Birim", "Tutar", "Teslim", "Not")) +
            purchases.sortedBy { it.date }.map {
                listOf(day(it.date), itemName[it.itemId] ?: "", it.supplier, it.quantity, it.unit, it.total, if (it.delivered) "Teslim alındı" else "Bekliyor", it.note)
            }
        val purchaseTitle = purchases.associate { it.id to "${itemName[it.itemId] ?: ""} – ${it.supplier}" }
        sheets["Ödemeler"] = listOf(listOf("Tarih", "Satın alma", "Yöntem", "Borç türü", "Alacaklı", "Tutar", "Not")) +
            payments.sortedBy { it.date }.map {
                listOf(day(it.date), purchaseTitle[it.purchaseId] ?: "", it.method.label, it.debtType?.label ?: "", it.creditor, it.amount, it.note)
            }
        sheets["Borç vadeleri"] = listOf(listOf("Vade", "Satın alma", "Alacaklı", "Tür", "Taksit", "Tutar", "Durum", "Ödeme tarihi")) +
            inst.sortedBy { it.dueDate ?: Long.MAX_VALUE }.map {
                listOf(day(it.dueDate), purchaseTitle[it.purchaseId] ?: it.title, it.creditor, it.debtType.label, "${it.no}/${it.count}", it.amount, if (it.paid) "Ödendi" else "Ödenmedi", day(it.paidDate))
            }
        sheets["Altın ve gümüş"] = listOf(listOf("Tarih", "İşlem", "Yer", "Tür", "Miktar", "Birim", "Birim fiyat", "Toplam", "Not", "Ekleyen")) +
            metals.sortedBy { it.date }.map {
                listOf(day(it.date), it.kind.label, it.place.label, it.asset.label, it.quantity, it.asset.unit, it.unitPrice, Math.round(it.total * 100) / 100.0, it.note, who(it.createdBy))
            }
        sheets["Tarifler"] = listOf(listOf("Tarif", "Malzemeler", "Yapılışı")) +
            recipes.map { listOf(it.name, it.ingredients.joinToString("\n"), it.instructions) }
        sheets["Yemek planı"] = listOf(listOf("Gün", "Öğün", "Yemek")) +
            meals.sortedWith(compareBy({ it.day }, { it.slot.ordinal })).map {
                listOf(day(it.day), it.slot.label, recipeName[it.recipeId] ?: it.text)
            }

        val json = JSONObject()
        sheets.forEach { (name, rows) ->
            json.put(name, JSONArray(rows.map { JSONArray(it) }))
        }
        return JSONObject().put("family", code).put("sheets", json)
    }

    private suspend fun post(url: String, body: String) = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 20_000
            conn.readTimeout = 60_000
            // Apps Script işi yaptıktan sonra sonucu başka adrese yönlendirir (302); bu da başarı sayılır.
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code in 300..399) return@withContext
            val text = try {
                (if (code < 400) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            } catch (e: Exception) {
                ""
            }
            if (code !in 200..299) throw IllegalStateException("Sunucu $code döndü")
            if (text.contains("yetkisiz")) throw IllegalStateException("Bu e-tablo başka bir aileye bağlı")
        } finally {
            conn.disconnect()
        }
    }
}
