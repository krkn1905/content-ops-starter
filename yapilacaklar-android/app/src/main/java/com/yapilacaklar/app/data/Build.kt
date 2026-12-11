package com.yapilacaklar.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import java.text.NumberFormat
import java.util.Locale

// ---------------- İnşaat: kalemler ve teklifler ----------------

/** İnşaat için alınacak bir ürün ya da yaptırılacak bir iş (ör. "C30 hazır beton", "Elektrik tesisatı işçiliği"). */
data class BuildItem(
    val id: String = "",
    val name: String,
    val category: String = "",
    val quantity: Double = 1.0,
    val unit: String = "adet",
    val note: String = "",
    val createdBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** Bir kalem için bir firmadan alınan fiyat teklifi. */
data class Quote(
    val id: String = "",
    val itemId: String,
    val supplier: String,
    val phone: String = "",
    /** Birim fiyat (TL). */
    val unitPrice: Double,
    /** KDV oranı (%), ör. 20. */
    val vatRate: Int = 20,
    /** Birim fiyata KDV dahil mi? */
    val vatIncluded: Boolean = true,
    val delivery: String = "",
    /** Teklifin geçerlilik tarihi (epoch ms), yoksa null. */
    val validUntil: Long? = null,
    val note: String = "",
    val createdBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    /** KDV hariç toplam. */
    fun totalExVat(quantity: Double): Double {
        val base = unitPrice * quantity
        return if (vatIncluded) base / (1 + vatRate / 100.0) else base
    }

    /** KDV dahil toplam (ödenecek tutar). */
    fun total(quantity: Double): Double {
        val base = unitPrice * quantity
        return if (vatIncluded) base else base * (1 + vatRate / 100.0)
    }

    fun isExpired(now: Long = System.currentTimeMillis()): Boolean =
        validUntil != null && validUntil < now
}

val BuildCategories = listOf(
    "Kaba İnşaat", "Demir-Çelik", "Beton", "Duvar", "Çatı", "Yalıtım",
    "Elektrik", "Sıhhi Tesisat", "Isıtma-Soğutma", "Doğrama (Kapı-Pencere)",
    "Seramik-Fayans", "Boya-Badana", "Mutfak-Banyo", "İşçilik", "Diğer",
)

val BuildUnits = listOf("adet", "m²", "m³", "m", "kg", "ton", "torba", "paket", "götürü")

val VatRates = listOf(20, 10, 1, 0)

object BuildMapping {
    fun itemFrom(doc: DocumentSnapshot): BuildItem? {
        val name = doc.getString("name") ?: return null
        return BuildItem(
            id = doc.id,
            name = name,
            category = doc.getString("category") ?: "",
            quantity = doc.getDouble("quantity") ?: 1.0,
            unit = doc.getString("unit") ?: "adet",
            note = doc.getString("note") ?: "",
            createdBy = doc.getString("createdBy") ?: "",
            createdAt = doc.getLong("createdAt") ?: 0L,
        )
    }

    fun itemMap(i: BuildItem): Map<String, Any?> = mapOf(
        "name" to i.name,
        "category" to i.category,
        "quantity" to i.quantity,
        "unit" to i.unit,
        "note" to i.note,
        "createdBy" to i.createdBy,
        "createdAt" to i.createdAt,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun quoteFrom(doc: DocumentSnapshot): Quote? {
        val itemId = doc.getString("itemId") ?: return null
        return Quote(
            id = doc.id,
            itemId = itemId,
            supplier = doc.getString("supplier") ?: "",
            phone = doc.getString("phone") ?: "",
            unitPrice = doc.getDouble("unitPrice") ?: 0.0,
            vatRate = (doc.getLong("vatRate") ?: 20L).toInt(),
            vatIncluded = doc.getBoolean("vatIncluded") ?: true,
            delivery = doc.getString("delivery") ?: "",
            validUntil = doc.getLong("validUntil"),
            note = doc.getString("note") ?: "",
            createdBy = doc.getString("createdBy") ?: "",
            createdAt = doc.getLong("createdAt") ?: 0L,
        )
    }

    fun quoteMap(q: Quote): Map<String, Any?> = mapOf(
        "itemId" to q.itemId,
        "supplier" to q.supplier,
        "phone" to q.phone,
        "unitPrice" to q.unitPrice,
        "vatRate" to q.vatRate,
        "vatIncluded" to q.vatIncluded,
        "delivery" to q.delivery,
        "validUntil" to q.validUntil,
        "note" to q.note,
        "createdBy" to q.createdBy,
        "createdAt" to q.createdAt,
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

// ---------------- Sayı biçimleri ----------------

private val trLocale = Locale.forLanguageTag("tr-TR")

/** 1250.5 -> "1.250,50 ₺" */
fun formatMoney(amount: Double): String {
    val f = NumberFormat.getNumberInstance(trLocale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return f.format(amount) + " ₺"
}

/** 2.5 -> "2,5", 3.0 -> "3" */
fun formatNumber(value: Double): String {
    val f = NumberFormat.getNumberInstance(trLocale).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 3
    }
    return f.format(value)
}

/**
 * Kullanıcının yazdığı sayıyı okur. Türkçe yazımı destekler:
 * "1.250,50" -> 1250.5, "1250,5" -> 1250.5, "2.5" -> 2.5, "12.500" -> 12500.
 * Okunamazsa null döner.
 */
fun parseNumber(input: String): Double? {
    var s = input.trim().replace(" ", "").replace("₺", "").replace("TL", "", ignoreCase = true)
    if (s.isEmpty()) return null
    val hasDot = s.contains('.')
    val hasComma = s.contains(',')
    s = when {
        hasDot && hasComma -> s.replace(".", "").replace(',', '.')
        hasComma -> s.replace(',', '.')
        // Yalnız nokta: "12.500" ya da "1.250.000" binlik ayırıcıdır, "2.5" ondalıktır.
        hasDot && Regex("""^\d{1,3}(\.\d{3})+$""").matches(s) -> s.replace(".", "")
        else -> s
    }
    return s.toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0 }
}

/** Sayıyı düzenleme kutusunda gösterilecek hale getirir: 1250.5 -> "1250,5". */
fun editableNumber(value: Double): String =
    if (value == Math.floor(value) && value < 1e15) value.toLong().toString()
    else value.toString().replace('.', ',')
