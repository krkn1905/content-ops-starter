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

// ---------------- İnşaat: satın alma, ödeme, borç ----------------

/** Bir kalemin satın alınması (genelde bir tekliften). */
data class Purchase(
    val id: String = "",
    val itemId: String,
    val quoteId: String? = null,
    val supplier: String,
    val quantity: Double,
    val unit: String,
    /** Ödenecek son tutar (KDV dahil, pazarlık sonrası). */
    val total: Double,
    val date: Long = System.currentTimeMillis(),
    val delivered: Boolean = false,
    val note: String = "",
    val createdBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

enum class PayMethod(val key: String, val label: String) {
    CASH("nakit", "Nakit"),
    TRANSFER("havale", "Havale/EFT"),
    CARD("kart", "Kredi kartı"),
    DEBT("borc", "Borç");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: CASH
    }
}

enum class DebtType(val key: String, val label: String) {
    INSTALLMENT("taksit", "Taksitli"),
    CHEQUE("cek", "Çek / senet"),
    PERSONAL("elden", "Elden borç"),
    DEFERRED("vadeli", "Tek seferlik vadeli");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: DEFERRED
    }
}

/**
 * Bir satın alma için yapılan ödeme. Borç ise [installments] ile vadeleri ayrıca tutulur;
 * peşin ödemelerde (nakit, havale, kart) tutar ödenmiş sayılır.
 */
data class Payment(
    val id: String = "",
    val purchaseId: String,
    val method: PayMethod,
    val amount: Double,
    val date: Long = System.currentTimeMillis(),
    val debtType: DebtType? = null,
    /** Borçlanılan kişi/firma/banka. */
    val creditor: String = "",
    val note: String = "",
    val createdBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** Bir borcun tek bir vadesi (taksit, çek, senet ya da tek seferlik ödeme). */
data class Installment(
    val id: String = "",
    val paymentId: String,
    val purchaseId: String,
    val no: Int,
    val count: Int,
    val amount: Double,
    /** Vade günü (o günün başlangıcı, epoch ms); elden borçta boş olabilir. */
    val dueDate: Long?,
    val paid: Boolean = false,
    val paidDate: Long? = null,
    /** Bildirimlerde göstermek için: alacaklı ve kalem adı. */
    val creditor: String = "",
    val title: String = "",
    val debtType: DebtType = DebtType.DEFERRED,
) {
    fun isOverdue(now: Long = System.currentTimeMillis()): Boolean =
        !paid && dueDate != null && dueDate + DAY_MS <= now
}

const val DAY_MS = 24L * 60 * 60 * 1000

/** Satın almanın ödeme durumu. */
data class PurchaseStatus(
    val total: Double,
    /** Peşin ödenenler + ödenmiş taksitler. */
    val paid: Double,
    /** Ödenmemiş taksitler. */
    val debtRemaining: Double,
    /** Henüz hiçbir ödeme yoluna bağlanmamış tutar. */
    val unplanned: Double,
) {
    val fullyPaid: Boolean get() = paid >= total - 0.005
}

fun purchaseStatus(purchase: Purchase, payments: List<Payment>, installments: List<Installment>): PurchaseStatus {
    val mine = payments.filter { it.purchaseId == purchase.id }
    val cash = mine.filter { it.method != PayMethod.DEBT }.sumOf { it.amount }
    val debtTotal = mine.filter { it.method == PayMethod.DEBT }.sumOf { it.amount }
    val inst = installments.filter { it.purchaseId == purchase.id }
    val paidInst = inst.filter { it.paid }.sumOf { it.amount }
    val unpaidInst = inst.filter { !it.paid }.sumOf { it.amount }
    return PurchaseStatus(
        total = purchase.total,
        paid = cash + paidInst,
        debtRemaining = unpaidInst,
        unplanned = (purchase.total - cash - debtTotal).coerceAtLeast(0.0),
    )
}

/**
 * Borcu eşit taksitlere böler. Kuruş yuvarlaması son taksite eklenir.
 * [firstDue] ilk vadenin günü; sonrakiler her ay aynı gün.
 */
fun splitInstallments(total: Double, count: Int, firstDue: Long?): List<Pair<Double, Long?>> {
    val n = count.coerceAtLeast(1)
    val each = Math.floor(total / n * 100) / 100
    return (0 until n).map { i ->
        val amount = if (i == n - 1) Math.round((total - each * (n - 1)) * 100) / 100.0 else each
        val due = firstDue?.let {
            java.util.Calendar.getInstance().apply {
                timeInMillis = it
                add(java.util.Calendar.MONTH, i)
            }.timeInMillis
        }
        amount to due
    }
}

/** Verilen anı o günün başlangıcına (00:00) çeker. */
fun startOfDay(millis: Long): Long = java.util.Calendar.getInstance().apply {
    timeInMillis = millis
    set(java.util.Calendar.HOUR_OF_DAY, 0)
    set(java.util.Calendar.MINUTE, 0)
    set(java.util.Calendar.SECOND, 0)
    set(java.util.Calendar.MILLISECOND, 0)
}.timeInMillis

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

object PurchaseMapping {
    fun purchaseFrom(doc: DocumentSnapshot): Purchase? {
        val itemId = doc.getString("itemId") ?: return null
        return Purchase(
            id = doc.id,
            itemId = itemId,
            quoteId = doc.getString("quoteId"),
            supplier = doc.getString("supplier") ?: "",
            quantity = doc.getDouble("quantity") ?: 1.0,
            unit = doc.getString("unit") ?: "",
            total = doc.getDouble("total") ?: 0.0,
            date = doc.getLong("date") ?: 0L,
            delivered = doc.getBoolean("delivered") ?: false,
            note = doc.getString("note") ?: "",
            createdBy = doc.getString("createdBy") ?: "",
            createdAt = doc.getLong("createdAt") ?: 0L,
        )
    }

    fun purchaseMap(p: Purchase): Map<String, Any?> = mapOf(
        "itemId" to p.itemId,
        "quoteId" to p.quoteId,
        "supplier" to p.supplier,
        "quantity" to p.quantity,
        "unit" to p.unit,
        "total" to p.total,
        "date" to p.date,
        "delivered" to p.delivered,
        "note" to p.note,
        "createdBy" to p.createdBy,
        "createdAt" to p.createdAt,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun paymentFrom(doc: DocumentSnapshot): Payment? {
        val purchaseId = doc.getString("purchaseId") ?: return null
        val method = PayMethod.of(doc.getString("method"))
        return Payment(
            id = doc.id,
            purchaseId = purchaseId,
            method = method,
            amount = doc.getDouble("amount") ?: 0.0,
            date = doc.getLong("date") ?: 0L,
            debtType = if (method == PayMethod.DEBT) DebtType.of(doc.getString("debtType")) else null,
            creditor = doc.getString("creditor") ?: "",
            note = doc.getString("note") ?: "",
            createdBy = doc.getString("createdBy") ?: "",
            createdAt = doc.getLong("createdAt") ?: 0L,
        )
    }

    fun paymentMap(p: Payment): Map<String, Any?> = mapOf(
        "purchaseId" to p.purchaseId,
        "method" to p.method.key,
        "amount" to p.amount,
        "date" to p.date,
        "debtType" to p.debtType?.key,
        "creditor" to p.creditor,
        "note" to p.note,
        "createdBy" to p.createdBy,
        "createdAt" to p.createdAt,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun installmentFrom(doc: DocumentSnapshot): Installment? {
        val paymentId = doc.getString("paymentId") ?: return null
        return Installment(
            id = doc.id,
            paymentId = paymentId,
            purchaseId = doc.getString("purchaseId") ?: "",
            no = (doc.getLong("no") ?: 1L).toInt(),
            count = (doc.getLong("count") ?: 1L).toInt(),
            amount = doc.getDouble("amount") ?: 0.0,
            dueDate = doc.getLong("dueDate"),
            paid = doc.getBoolean("paid") ?: false,
            paidDate = doc.getLong("paidDate"),
            creditor = doc.getString("creditor") ?: "",
            title = doc.getString("title") ?: "",
            debtType = DebtType.of(doc.getString("debtType")),
        )
    }

    fun installmentMap(i: Installment): Map<String, Any?> = mapOf(
        "paymentId" to i.paymentId,
        "purchaseId" to i.purchaseId,
        "no" to i.no,
        "count" to i.count,
        "amount" to i.amount,
        "dueDate" to i.dueDate,
        "paid" to i.paid,
        "paidDate" to i.paidDate,
        "creditor" to i.creditor,
        "title" to i.title,
        "debtType" to i.debtType.key,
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
