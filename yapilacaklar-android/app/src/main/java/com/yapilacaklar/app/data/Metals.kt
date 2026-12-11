package com.yapilacaklar.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue

/**
 * Altın / gümüş portföyü.
 *
 * Ortak listede (Firestore) tutulanlar:
 *  metalTxns/{id}    – alış ve satış kayıtları
 *  metalPrices/{key} – elle girilen banka fiyatları (VakıfBank, Dünya Katılım)
 *  priceAlarms/{id}  – fiyat alarmları
 *
 * Kuyumcu fiyatları (Malatya Kuyumcular) telefondan canlı okunur, kaydedilmez.
 */

/** Varlığın tutulduğu yer: banka hesabı ya da elde (fiziki). */
enum class Place(val label: String, val isBank: Boolean) {
    VAKIF("VakıfBank", true),
    DUNYA("Dünya Katılım", true),
    FIZIKI("Fiziki altın", false);

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name }
    }
}

/** Varlık türü. Banka hesabında altın/gümüş gram olarak, fizikide türüne göre tutulur. */
enum class Asset(val label: String, val unit: String, val bank: Boolean) {
    ALTIN("Altın", "gr", true),
    GUMUS("Gümüş", "gr", true),
    GRAM("Gram altın", "gr", false),
    CEYREK("Çeyrek altın", "adet", false),
    BILEZIK22("22 ayar bilezik", "gr", false),
    BILEZIK24("24 ayar bilezik", "gr", false);

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name }
        fun forPlace(place: Place) = entries.filter { it.bank == place.isBank }
    }
}

enum class TxnKind(val label: String) {
    BUY("Alış"),
    SELL("Satış");

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name }
    }
}

/** Bir alış ya da satış kaydı. [unitPrice] birim (gram/adet) başına TL'dir. */
data class MetalTxn(
    val id: String = "",
    val kind: TxnKind = TxnKind.BUY,
    val place: Place = Place.VAKIF,
    val asset: Asset = Asset.ALTIN,
    val date: Long = 0L,
    val quantity: Double = 0.0,
    val unitPrice: Double = 0.0,
    val note: String = "",
    val createdBy: String = "",
    val createdAt: Long = 0L,
) {
    val total: Double get() = quantity * unitPrice
}

/**
 * Bir fiyat. [buy] = karşı tarafın alış fiyatı (siz satarken alacağınız),
 * [sell] = karşı tarafın satış fiyatı (siz alırken ödeyeceğiniz).
 */
data class MetalPrice(
    val key: String,
    val buy: Double?,
    val sell: Double?,
    val updatedAt: Long,
    val updatedBy: String = "",
)

/** Fiyat anahtarları ve ekranda görünen adları. */
object PriceKeys {
    const val KUY_24 = "KUY_24"
    const val KUY_22 = "KUY_22"
    const val KUY_CEYREK = "KUY_CEYREK"
    const val KUY_HAS = "KUY_HAS"

    fun bank(place: Place, asset: Asset) = "${place.name}_${asset.name}"

    /** Elle fiyat girilen banka anahtarları. */
    val bankKeys: List<String> = Place.entries.filter { it.isBank }
        .flatMap { p -> Asset.forPlace(p).map { bank(p, it) } }

    val jewelerKeys = listOf(KUY_24, KUY_22, KUY_CEYREK, KUY_HAS)

    val all = bankKeys + jewelerKeys

    fun label(key: String): String = when (key) {
        KUY_24 -> "Kuyumcu 24 ayar (gr)"
        KUY_22 -> "Kuyumcu 22 ayar bilezik (gr)"
        KUY_CEYREK -> "Kuyumcu çeyrek (adet)"
        KUY_HAS -> "Has altın (gr)"
        else -> {
            val parts = key.split("_")
            val place = Place.of(parts.getOrNull(0))
            val asset = Asset.of(parts.getOrNull(1))
            if (place != null && asset != null) "${place.label} ${asset.label.lowercase()} (gr)" else key
        }
    }

    /** Elinizdeki varlığı değerlemek için kullanılan fiyat anahtarı. */
    fun forHolding(place: Place, asset: Asset): String = when {
        place.isBank -> bank(place, asset)
        asset == Asset.CEYREK -> KUY_CEYREK
        asset == Asset.BILEZIK22 -> KUY_22
        else -> KUY_24
    }
}

/** Bir yerdeki bir varlığın özeti (ortalama maliyet yöntemiyle). */
data class Holding(
    val place: Place,
    val asset: Asset,
    val quantity: Double,
    /** Elde kalan miktarın maliyeti. */
    val cost: Double,
    /** Satışlardan gerçekleşen kâr/zarar. */
    val realized: Double,
    /** Güncel değer (karşı tarafın alış fiyatıyla); fiyat yoksa null. */
    val value: Double?,
    val estimated: Boolean,
) {
    val avgCost: Double get() = if (quantity > 1e-9) cost / quantity else 0.0
    val unrealized: Double? get() = value?.let { it - cost }
}

/**
 * Kayıtlardan elde kalanları hesaplar. Satışta, satılan miktarın maliyeti
 * o ana kadarki ortalama maliyetten düşülür; aradaki fark gerçekleşen kâr/zarardır.
 */
fun computeHoldings(txns: List<MetalTxn>, prices: Map<String, MetalPrice>): List<Holding> {
    data class Acc(var qty: Double = 0.0, var cost: Double = 0.0, var realized: Double = 0.0)
    val acc = linkedMapOf<Pair<Place, Asset>, Acc>()
    txns.sortedWith(compareBy<MetalTxn> { it.date }.thenBy { it.createdAt }).forEach { t ->
        val a = acc.getOrPut(t.place to t.asset) { Acc() }
        when (t.kind) {
            TxnKind.BUY -> {
                a.qty += t.quantity
                a.cost += t.total
            }
            TxnKind.SELL -> {
                val sold = minOf(t.quantity, a.qty)
                val avg = if (a.qty > 1e-9) a.cost / a.qty else 0.0
                a.realized += t.total - avg * t.quantity
                a.cost -= avg * sold
                a.qty -= sold
                if (a.qty < 1e-9) {
                    a.qty = 0.0
                    a.cost = 0.0
                }
            }
        }
    }
    return acc.map { (k, a) ->
        val (place, asset) = k
        var price = prices[PriceKeys.forHolding(place, asset)]?.buy
        var estimated = false
        // Banka altın fiyatı girilmemişse has altın fiyatıyla yaklaşık değer verilir.
        if (price == null && place.isBank && asset == Asset.ALTIN) {
            price = prices[PriceKeys.KUY_HAS]?.buy
            estimated = price != null
        }
        Holding(
            place = place,
            asset = asset,
            quantity = a.qty,
            cost = a.cost,
            realized = a.realized,
            value = price?.let { it * a.qty },
            estimated = estimated,
        )
    }.sortedWith(compareBy<Holding> { it.place.ordinal }.thenBy { it.asset.ordinal })
}

/** Belirli bir yerde elde kalan miktar (satış girerken sınır olarak). */
fun availableQuantity(txns: List<MetalTxn>, place: Place, asset: Asset, exceptId: String? = null): Double =
    txns.filter { it.place == place && it.asset == asset && it.id != exceptId }
        .sumOf { if (it.kind == TxnKind.BUY) it.quantity else -it.quantity }

/** Fiyat alarmı: [side] fiyatı [level]'ın üstüne çıkınca ya da altına inince haber ver. */
data class PriceAlarm(
    val id: String = "",
    val key: String = PriceKeys.KUY_24,
    /** "buy" ya da "sell" */
    val side: String = "sell",
    val above: Boolean = true,
    val level: Double = 0.0,
    val active: Boolean = true,
    val triggeredAt: Long? = null,
    val triggeredPrice: Double? = null,
    val createdBy: String = "",
    val createdAt: Long = 0L,
) {
    fun sideLabel() = if (side == "buy") "alış" else "satış"

    fun describe(): String =
        "${PriceKeys.label(key)} ${sideLabel()} fiyatı ${formatMoney(level)} " +
            if (above) "üstüne çıkınca" else "altına inince"

    /** Fiyat koşulu sağlıyor mu? */
    fun matches(price: MetalPrice?): Double? {
        val p = (if (side == "buy") price?.buy else price?.sell) ?: return null
        return if ((above && p >= level) || (!above && p <= level)) p else null
    }
}

object MetalMapping {
    fun txnFrom(doc: DocumentSnapshot): MetalTxn? {
        val place = Place.of(doc.getString("place")) ?: return null
        val asset = Asset.of(doc.getString("asset")) ?: return null
        return MetalTxn(
            id = doc.id,
            kind = TxnKind.of(doc.getString("kind")) ?: TxnKind.BUY,
            place = place,
            asset = asset,
            date = doc.getLong("date") ?: 0L,
            quantity = doc.getDouble("quantity") ?: 0.0,
            unitPrice = doc.getDouble("unitPrice") ?: 0.0,
            note = doc.getString("note") ?: "",
            createdBy = doc.getString("createdBy") ?: "",
            createdAt = doc.getLong("createdAt") ?: 0L,
        )
    }

    fun txnMap(t: MetalTxn): Map<String, Any?> = mapOf(
        "kind" to t.kind.name,
        "place" to t.place.name,
        "asset" to t.asset.name,
        "date" to t.date,
        "quantity" to t.quantity,
        "unitPrice" to t.unitPrice,
        "note" to t.note,
        "createdBy" to t.createdBy,
        "createdAt" to t.createdAt,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun priceFrom(doc: DocumentSnapshot): MetalPrice = MetalPrice(
        key = doc.id,
        buy = doc.getDouble("buy"),
        sell = doc.getDouble("sell"),
        updatedAt = doc.getLong("updatedAt") ?: 0L,
        updatedBy = doc.getString("updatedBy") ?: "",
    )

    fun priceMap(p: MetalPrice): Map<String, Any?> = mapOf(
        "buy" to p.buy,
        "sell" to p.sell,
        "updatedAt" to p.updatedAt,
        "updatedBy" to p.updatedBy,
    )

    fun alarmFrom(doc: DocumentSnapshot): PriceAlarm? {
        val key = doc.getString("key") ?: return null
        return PriceAlarm(
            id = doc.id,
            key = key,
            side = doc.getString("side") ?: "sell",
            above = doc.getBoolean("above") ?: true,
            level = doc.getDouble("level") ?: return null,
            active = doc.getBoolean("active") ?: true,
            triggeredAt = doc.getLong("triggeredAt"),
            triggeredPrice = doc.getDouble("triggeredPrice"),
            createdBy = doc.getString("createdBy") ?: "",
            createdAt = doc.getLong("createdAt") ?: 0L,
        )
    }

    fun alarmMap(a: PriceAlarm): Map<String, Any?> = mapOf(
        "key" to a.key,
        "side" to a.side,
        "above" to a.above,
        "level" to a.level,
        "active" to a.active,
        "triggeredAt" to a.triggeredAt,
        "triggeredPrice" to a.triggeredPrice,
        "createdBy" to a.createdBy,
        "createdAt" to a.createdAt,
    )
}

/**
 * malatyakuyumcular.net ana sayfasındaki fiyat tablosunu okur.
 * Sayfadaki "-" (fiyat yok) değerleri null olur.
 */
object JewelerParser {
    private val row = Regex(
        """class="item-name">\s*([^<]+?)\s*</div>.*?id="buy-\d+"[^>]*>\s*([^<]*?)\s*</div>.*?id="sell-\d+"[^>]*>\s*([^<]*?)\s*</div>""",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val has = Regex("""id="has-value"[^>]*>\s*([^<]+?)\s*<""")

    /** Sayfadaki ad -> bizim anahtarımız */
    private val names = mapOf(
        "24 ayar altın" to PriceKeys.KUY_24,
        "22 ayar bilezik" to PriceKeys.KUY_22,
        "paketli çeyrek" to PriceKeys.KUY_CEYREK,
    )

    fun parse(html: String, now: Long): Map<String, MetalPrice> {
        val out = mutableMapOf<String, MetalPrice>()
        row.findAll(html).forEach { m ->
            val name = m.groupValues[1].lowercase(java.util.Locale.forLanguageTag("tr-TR"))
            val key = names[name] ?: return@forEach
            if (key in out) return@forEach
            out[key] = MetalPrice(key, parseNumber(m.groupValues[2]), parseNumber(m.groupValues[3]), now, "Malatya Kuyumcular")
        }
        has.find(html)?.let { m ->
            parseNumber(m.groupValues[1])?.let { out[PriceKeys.KUY_HAS] = MetalPrice(PriceKeys.KUY_HAS, it, it, now, "Malatya Kuyumcular") }
        }
        return out
    }
}
