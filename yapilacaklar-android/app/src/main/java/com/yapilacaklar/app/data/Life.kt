package com.yapilacaklar.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import java.util.Calendar
import java.util.Locale

val trLocaleLife: Locale = Locale.forLanguageTag("tr-TR")

// =====================================================================
// Yemek planı ve tarifler
// =====================================================================

data class Recipe(
    val id: String = "",
    val name: String,
    /** Her satır bir malzeme, ör. "2 su bardağı pirinç". */
    val ingredients: List<String> = emptyList(),
    val instructions: String = "",
    val createdBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

enum class MealSlot(val key: String, val label: String) {
    LUNCH("ogle", "Öğle"),
    DINNER("aksam", "Akşam");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: DINNER
    }
}

/** Bir günün bir öğünü: ya kayıtlı bir tarif ya da serbest yazı. */
data class MealEntry(
    val day: Long,
    val slot: MealSlot,
    val recipeId: String? = null,
    val text: String = "",
    val createdBy: String = "",
) {
    val id: String get() = mealId(day, slot)
}

fun mealId(day: Long, slot: MealSlot): String {
    val c = Calendar.getInstance().apply { timeInMillis = day }
    return String.format(
        Locale.US, "%04d-%02d-%02d_%s",
        c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), slot.key,
    )
}

object LifeMapping {
    fun recipeFrom(doc: DocumentSnapshot): Recipe? {
        val name = doc.getString("name") ?: return null
        @Suppress("UNCHECKED_CAST")
        return Recipe(
            id = doc.id,
            name = name,
            ingredients = (doc.get("ingredients") as? List<String>) ?: emptyList(),
            instructions = doc.getString("instructions") ?: "",
            createdBy = doc.getString("createdBy") ?: "",
            createdAt = doc.getLong("createdAt") ?: 0L,
        )
    }

    fun recipeMap(r: Recipe): Map<String, Any?> = mapOf(
        "name" to r.name,
        "ingredients" to r.ingredients,
        "instructions" to r.instructions,
        "createdBy" to r.createdBy,
        "createdAt" to r.createdAt,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun mealFrom(doc: DocumentSnapshot): MealEntry? {
        val day = doc.getLong("day") ?: return null
        return MealEntry(
            day = day,
            slot = MealSlot.of(doc.getString("slot")),
            recipeId = doc.getString("recipeId"),
            text = doc.getString("text") ?: "",
            createdBy = doc.getString("createdBy") ?: "",
        )
    }

    fun mealMap(m: MealEntry): Map<String, Any?> = mapOf(
        "day" to m.day,
        "slot" to m.slot.key,
        "recipeId" to m.recipeId,
        "text" to m.text,
        "createdBy" to m.createdBy,
    )
}

/** Yerleşik örnek tarifler (kullanıcı isterse bir dokunuşla ekler, sonra düzenleyebilir). */
val SampleRecipes: List<Recipe> = listOf(
    Recipe(name = "Mercimek çorbası", ingredients = listOf("1 su bardağı kırmızı mercimek", "1 adet soğan", "1 adet havuç", "1 adet patates", "1 yemek kaşığı tereyağı", "1 yemek kaşığı salça", "1 adet limon")),
    Recipe(name = "Ezogelin çorbası", ingredients = listOf("1 su bardağı kırmızı mercimek", "2 yemek kaşığı bulgur", "2 yemek kaşığı pirinç", "1 adet soğan", "1 yemek kaşığı salça", "1 tatlı kaşığı nane")),
    Recipe(name = "Kuru fasulye", ingredients = listOf("2 su bardağı kuru fasulye", "250 gr kuşbaşı et", "1 adet soğan", "2 yemek kaşığı salça", "2 yemek kaşığı sıvı yağ")),
    Recipe(name = "Pirinç pilavı", ingredients = listOf("2 su bardağı pirinç", "2 yemek kaşığı tereyağı", "1 avuç şehriye")),
    Recipe(name = "Bulgur pilavı", ingredients = listOf("2 su bardağı bulgur", "1 adet soğan", "1 adet sivri biber", "1 adet domates", "1 yemek kaşığı salça")),
    Recipe(name = "Karnıyarık", ingredients = listOf("6 adet patlıcan", "300 gr kıyma", "2 adet soğan", "2 adet domates", "4 adet sivri biber", "2 diş sarımsak")),
    Recipe(name = "İzmir köfte", ingredients = listOf("500 gr kıyma", "4 adet patates", "3 adet domates", "4 adet sivri biber", "1 adet soğan", "1 yemek kaşığı salça", "1 dilim bayat ekmek")),
    Recipe(name = "Tavuk sote", ingredients = listOf("500 gr tavuk göğsü", "2 adet sivri biber", "1 adet kapya biber", "1 adet soğan", "2 adet domates", "1 yemek kaşığı salça")),
    Recipe(name = "Fırında tavuk ve patates", ingredients = listOf("1 kg tavuk baget", "5 adet patates", "2 yemek kaşığı salça", "3 yemek kaşığı zeytinyağı")),
    Recipe(name = "Nohut yemeği", ingredients = listOf("2 su bardağı nohut", "250 gr kuşbaşı et", "1 adet soğan", "2 yemek kaşığı salça")),
    Recipe(name = "Taze fasulye", ingredients = listOf("750 gr taze fasulye", "2 adet soğan", "3 adet domates", "4 yemek kaşığı zeytinyağı")),
    Recipe(name = "Mantı", ingredients = listOf("1 paket mantı", "1 kase yoğurt", "2 diş sarımsak", "2 yemek kaşığı tereyağı", "1 tatlı kaşığı pul biber")),
    Recipe(name = "Menemen", ingredients = listOf("4 adet yumurta", "3 adet domates", "3 adet sivri biber", "1 yemek kaşığı tereyağı")),
    Recipe(name = "Çoban salata", ingredients = listOf("3 adet domates", "2 adet salatalık", "1 adet soğan", "2 adet sivri biber", "1 demet maydanoz", "1 adet limon")),
)

// =====================================================================
// Miktar + ürün ayırma ("2 kilo domates" -> "domates", "2 kilo")
// =====================================================================

private val unitWords = listOf(
    "su bardağı", "çay bardağı", "yemek kaşığı", "tatlı kaşığı", "çay kaşığı",
    "kilo", "kg", "gram", "gr", "g", "litre", "lt", "ml", "adet", "tane", "paket", "şişe",
    "kutu", "demet", "diş", "dilim", "avuç", "kase", "bağ", "düzine", "koli", "poşet",
)
private val quantityRegex = Regex(
    """^((?:\d+(?:[.,]\d+)?|yarım|bir|iki|üç|dört|beş|altı|yedi|sekiz|dokuz|on)(?:\s*buçuk)?)(?:\s*(""" +
        unitWords.joinToString("|") { Regex.escape(it) } + """)(?=\s))?\s+(.+)$""",
)

/** Bir satırı (ürün adı, miktar) olarak ayırır. */
fun splitQuantity(line: String): Pair<String, String> {
    val t = line.trim()
    val m = quantityRegex.find(t.lowercase(trLocaleLife)) ?: return t to ""
    val qty = listOfNotNull(m.groupValues[1].takeIf { it.isNotBlank() }, m.groupValues[2].takeIf { it.isNotBlank() })
        .joinToString(" ")
    val name = t.substring(t.length - m.groupValues[3].length).trim()
    if (name.isEmpty()) return t to ""
    return name to qty
}

/** "domates, 2 kilo patates ve ekmek" -> üç ürün. */
fun splitShoppingSpeech(text: String): List<Pair<String, String>> =
    text.split(Regex("""\s*(?:,|;|\n|\s+ve\s+|\s+bir de\s+)\s*""", RegexOption.IGNORE_CASE))
        .map { it.trim().trim('.') }
        .filter { it.isNotEmpty() }
        .map { splitQuantity(it) }
        .map { (n, q) -> n.replaceFirstChar { it.titlecase(trLocaleLife) } to q }

// =====================================================================
// Sesle iş ekleme: "yarın saat 3'te annemi ara" -> başlık + zaman
// =====================================================================

data class VoiceTask(val title: String, val dueAt: Long?)

object VoiceParser {
    private val numberWords = mapOf(
        "bir" to 1, "iki" to 2, "üç" to 3, "dört" to 4, "beş" to 5, "altı" to 6, "yedi" to 7,
        "sekiz" to 8, "dokuz" to 9, "on" to 10, "on bir" to 11, "on iki" to 12,
    )
    private val months = listOf(
        "ocak", "şubat", "mart", "nisan", "mayıs", "haziran",
        "temmuz", "ağustos", "eylül", "ekim", "kasım", "aralık",
    )
    private val weekdays = mapOf(
        "pazartesi" to Calendar.MONDAY, "salı" to Calendar.TUESDAY, "çarşamba" to Calendar.WEDNESDAY,
        "perşembe" to Calendar.THURSDAY, "cumartesi" to Calendar.SATURDAY, "cuma" to Calendar.FRIDAY,
        "pazar" to Calendar.SUNDAY,
    )
    private const val SUFFIX = """(?:'?(?:da|de|ta|te|ya|ye|a|e|dan|den|tan|ten|ki|günü|akşamı|sabahı))?"""
    private const val PERIOD = """(sabah|öğleden sonra|öğlen|öğle|akşam|gece)"""
    private val hourPart = """(\d{1,2}|on bir|on iki|bir|iki|üç|dört|beş|altı|yedi|sekiz|dokuz|on)"""

    fun parse(input: String, now: Long = System.currentTimeMillis()): VoiceTask {
        val clean = input.trim().replace('’', '\'')
        var o = " $clean "
        var s = " " + clean.lowercase(trLocaleLife) + " "
        // Türkçe küçük harfe çevirme uzunluğu değiştirirse orijinal metin kullanılamaz.
        if (s.length != o.length) o = s
        var evening = false
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        var dayOffset: Int? = null
        var date: Triple<Int, Int, Int>? = null // yıl, ay, gün
        var hour: Int? = null
        var minute = 0

        fun cut(r: Regex, onMatch: (MatchResult) -> Unit): Boolean {
            val m = r.find(s) ?: return false
            onMatch(m)
            s = " " + s.removeRange(m.range) + " "
            o = " " + o.removeRange(m.range) + " "
            return true
        }

        // --- Gün ---
        cut(Regex("""\s(\d{1,2})\s+(${months.joinToString("|")})(?:\s+(\d{4}))?$SUFFIX(?=\s)""")) { m ->
            val d = m.groupValues[1].toInt()
            val mo = months.indexOf(m.groupValues[2])
            var y = m.groupValues[3].toIntOrNull() ?: cal.get(Calendar.YEAR)
            if (m.groupValues[3].isEmpty()) {
                val c = Calendar.getInstance().apply { set(y, mo, d, 23, 59) }
                if (c.timeInMillis < now) y++
            }
            date = Triple(y, mo, d)
        }
        if (date == null) {
            when {
                cut(Regex("""\s(yarından sonra|öbür gün|ertesi gün)$SUFFIX(?=\s)""")) {} -> dayOffset = 2
                cut(Regex("""\s(yarın)$SUFFIX(?=\s)""")) {} -> dayOffset = 1
                cut(Regex("""\s(bugün|bu gün)$SUFFIX(?=\s)""")) {} -> dayOffset = 0
                cut(Regex("""\s(bu akşam)$SUFFIX(?=\s)""")) { evening = true } -> dayOffset = 0
                else -> {
                    cut(Regex("""\s(\d+|bir|iki|üç|dört|beş|altı|yedi|on)\s+gün\s+sonra$SUFFIX(?=\s)""")) { m ->
                        dayOffset = m.groupValues[1].toIntOrNull() ?: numberWords[m.groupValues[1]]
                    }
                }
            }
        }
        if (date == null && dayOffset == null) {
            val names = weekdays.keys.joinToString("|")
            val r = Regex("""\s(?:(gelecek|haftaya|önümüzdeki|bu)\s+)?($names)(?:'?(?:ya|ye|a|e|da|de|ta|te)|\s+günü)?(?=\s)""")
            var m = r.find(s)
            // "pazar" tek başına çarşı da demek olabilir: yalnızca "pazar günü" ya da ön ekle kabul edilir.
            while (m != null && m.groupValues[2] == "pazar" && m.groupValues[1].isEmpty() && !m.value.endsWith("günü")) {
                m = r.find(s, m.range.last + 1)
            }
            if (m != null) {
                val target = weekdays.getValue(m.groupValues[2])
                var diff = (target - cal.get(Calendar.DAY_OF_WEEK) + 7) % 7
                if (diff == 0) diff = 7
                if (m.groupValues[1] in listOf("gelecek", "haftaya", "önümüzdeki") && diff < 7) diff += 7
                dayOffset = diff
                s = " " + s.removeRange(m.range) + " "
                o = " " + o.removeRange(m.range) + " "
            }
        }

        // --- Saat ---
        var period: String? = null
        val withSaat = Regex("""\s(?:$PERIOD\s+)?saat\s+$hourPart(?:[:.](\d{2}))?(\s+buçuk)?(?:'?(?:da|de|ta|te|ya|ye|a|e|ta|te))?(?=\s)""")
        val withPeriod = Regex("""\s$PERIOD\s+$hourPart(?:[:.](\d{2}))?(\s+buçuk)?(?:'?(?:da|de|ta|te|ya|ye|a|e))?(?=\s)""")
        val clock = Regex("""\s(\d{1,2})[:.](\d{2})(?:'?(?:da|de|ta|te|ya|ye|a|e))?(?=\s)""")
        val found = cut(withSaat) { m ->
            period = m.groupValues[1].ifEmpty { null }
            hour = m.groupValues[2].toIntOrNull() ?: numberWords[m.groupValues[2]]
            minute = m.groupValues[3].toIntOrNull() ?: if (m.groupValues[4].isNotEmpty()) 30 else 0
        } || cut(withPeriod) { m ->
            period = m.groupValues[1]
            hour = m.groupValues[2].toIntOrNull() ?: numberWords[m.groupValues[2]]
            minute = m.groupValues[3].toIntOrNull() ?: if (m.groupValues[4].isNotEmpty()) 30 else 0
        } || cut(clock) { m ->
            hour = m.groupValues[1].toInt()
            minute = m.groupValues[2].toInt()
            period = "kesin"
        }
        if (!found) {
            cut(Regex("""\s$PERIOD(?:'?(?:da|de|ta|te|ı|i|leyin|in))?(?=\s)""")) { m ->
                period = m.groupValues[1]
                hour = when (period) {
                    "sabah" -> 9
                    "öğle", "öğlen" -> 12
                    "öğleden sonra" -> 15
                    "akşam" -> 19
                    else -> 22
                }
                period = "kesin"
            }
        }
        if (hour == null && evening) hour = 19
        hour?.let { h ->
            hour = when (period) {
                "kesin" -> h
                "öğleden sonra", "akşam" -> if (h < 12) h + 12 else h
                "gece" -> if (h in 6..11) h + 12 else if (h == 12) 0 else h
                "öğle", "öğlen" -> if (h in 1..5) h + 12 else h
                "sabah" -> h
                // Dönem söylenmediyse 1-6 arası saatler öğleden sonra kabul edilir ("saat 3'te").
                else -> if (h in 1..6) h + 12 else h
            }
        }
        if (hour != null && (hour!! !in 0..23 || minute !in 0..59)) hour = null

        // --- Zamanı birleştir ---
        val due: Long? = if (date == null && dayOffset == null && hour == null) null else {
            val c = Calendar.getInstance().apply { timeInMillis = now; set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
            date?.let { (y, mo, d) -> c.set(y, mo, d) }
            dayOffset?.let { c.add(Calendar.DAY_OF_MONTH, it) }
            c.set(Calendar.HOUR_OF_DAY, hour ?: 9)
            c.set(Calendar.MINUTE, if (hour != null) minute else 0)
            // Yalnız saat söylendiyse ve geçtiyse ertesi gün.
            if (date == null && dayOffset == null && c.timeInMillis <= now) c.add(Calendar.DAY_OF_MONTH, 1)
            c.timeInMillis
        }

        val title = o.replace(Regex("""\s+"""), " ").trim().trim(',', '.', ' ')
            .let { if (it.lowercase(trLocaleLife).startsWith("için ")) it.substring(5) else it }.trim()
            .replaceFirstChar { it.titlecase(trLocaleLife) }
        return VoiceTask(title.ifEmpty { input.trim() }, due)
    }
}
