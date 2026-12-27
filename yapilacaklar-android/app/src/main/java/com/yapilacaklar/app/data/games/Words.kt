package com.yapilacaklar.app.data.games

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.Random

/**
 * Kelime tahmini: günün 5 harfli kelimesini 6 denemede bulma.
 * Kelimeler küçük harfle tutulur; ekranda Türkçe büyük harfe çevrilir (i→İ, ı→I).
 */
object Words {
    const val LENGTH = 5
    const val TRIES = 6

    /** Tahmin harfinin durumu. */
    const val ABSENT = 0
    const val PRESENT = 1
    const val CORRECT = 2

    val TR: Locale = Locale.forLanguageTag("tr-TR")

    /** Türkçe Q klavyede kullanılan harfler (Q, W, X yok). */
    val KEY_ROWS = listOf(
        "ertyuıopğü",
        "asdfghjklşi",
        "zcvbnmöç",
    )

    private val LETTERS = KEY_ROWS.joinToString("").toSet()

    fun upper(s: String): String = s.uppercase(TR)

    fun isWordChars(s: String) = s.length == LENGTH && s.all { it in LETTERS }

    /**
     * Her harf için durum. Tekrarlı harfler doğru sayılır: cevapta bir tane "a" varsa
     * tahmindeki ikinci "a" gri kalır.
     */
    fun score(guess: String, answer: String): IntArray {
        val res = IntArray(LENGTH)
        val left = HashMap<Char, Int>()
        for (i in 0 until LENGTH) {
            if (guess[i] == answer[i]) res[i] = CORRECT
            else left[answer[i]] = (left[answer[i]] ?: 0) + 1
        }
        for (i in 0 until LENGTH) {
            if (res[i] == CORRECT) continue
            val n = left[guess[i]] ?: 0
            if (n > 0) {
                res[i] = PRESENT
                left[guess[i]] = n - 1
            }
        }
        return res
    }

    /** Klavyede her harfin bilinen en iyi durumu. */
    fun keyStates(guesses: List<String>, answer: String): Map<Char, Int> {
        val m = HashMap<Char, Int>()
        for (g in guesses) {
            val s = score(g, answer)
            for (i in 0 until LENGTH) m[g[i]] = maxOf(m[g[i]] ?: -1, s[i])
        }
        return m
    }

    private val EPOCH: LocalDate = LocalDate.of(2025, 1, 1)

    /** Cevap sırası sabit bir karıştırmayla belirlenir; liste bitince başa döner. */
    private val order: List<String> by lazy {
        ANSWERS.toMutableList().apply { shuffleWith(Random(20250101L)) }
    }

    fun dailyAnswer(day: String): String {
        val n = ChronoUnit.DAYS.between(EPOCH, LocalDate.parse(day)).toInt()
        return order[Math.floorMod(n, order.size)]
    }

    fun randomAnswer(seed: Long): String = ANSWERS[Math.floorMod(Random(seed).nextInt(), ANSWERS.size)]

    /** "🟩🟨⬜" biçiminde paylaşılabilir özet. */
    fun shareGrid(guesses: List<String>, answer: String): String =
        guesses.joinToString("\n") { g ->
            score(g, answer).joinToString("") { s ->
                when (s) {
                    CORRECT -> "🟩"
                    PRESENT -> "🟨"
                    else -> "⬜"
                }
            }
        }

    /** Günün kelimesi olabilecek, günlük hayatta bilinen kelimeler (hepsi geçerli listede de var). */
    val ANSWERS: List<String> = """
        araba ayran bahçe balık beyaz bilgi bıçak çiçek çorba deniz dünya elmas erkek fidan fikir gelin gölge
        güneş hafta hayat hayal hırka ırmak kadın kalem kapak kasım kavak kayık kazak kebap keman kemer kiraz
        kitap kömür köprü kumaş kuzey lamba limon maden makas masal meyve merak nisan orman pazar perde pilav
        radyo resim roman saray sabun sahil salon sanat sebze sepet simit sokak soğan sonuç sorun şarkı şehir
        şeker tabak tarih tavan tavuk tepsi terzi vapur yalan yatak yemek yolcu zaman aslan altın armut bacak
        badem bakır balon barış başak bayan belge biber bilet birey boyun bulut burun buzul ceket ceviz çadır
        çamur çanta çarşı çatal çekiç çelik çocuk çorap dalga damla davul defne demir dergi doğum dolap dolma
        duvar düğme düğün ekmek emlak esnaf evlat fener fırın gitar göğüs gönül güzel hamur hasta havlu hekim
        hesap heves horoz hurma insan işlem jilet kabak kahve kalıp kanat karga kasap kaşık kavun kaygı kazan
        kekik kemik kepçe kılıç kışla kızak komşu konak koyun kumru kurul kuşak küçük leğen lokma manav mantı
        marul mısır mimar müzik nehir nokta nohut özgür pamuk pasta pınar polis sabah sakız saksı sayfa sazan
        seçim sefer sehpa seyir sıcak sınav sirke soğuk somun sucuk şapka şerit tahta takım tarla tatil tekne
        tilki tohum tokat turna yanak yayla yazar yeşil yonca yumak yüzük zebra zurna ahşap akşam alıcı ambar
        atlas avize bakla balta banyo baraj basın bebek bekçi beşik bilye biçim bölge börek canlı çakal çakıl
        çayır çeşme çimen dağcı dilek doğal dokuz domuz dönem dürüm emzik esmer etkin evren fayda fiyat gazoz
        gelir geyik gurur hakem halat hamak hamsi hasat havuç havuz helva incir irmik istek kafes kağıt kalay
        kamış kaşar kavga kayak kepek keski kilim kiler kilit kirpi kitle kombi kovan köpek lider liman lokum
        lüfer makam martı mayıs mesaj metin mezar mizah mobil motor nazik olgun otlak ördek paket palto papaz
        pembe petek rakam reçel robot sakal salça salep sargı satır sedef selam sergi sevgi sicim silgi soylu
        sunum şahin tablo tabut taksi tamir tarak teras torba tulum turşu tutam tutku uzman ülker vatan vergi
        vezir viraj yarış yelek yemiş yığın yorum yufka yunus zarar zemin zihin gözcü karar kural kusur sabır
        sayaç dikiş ahenk bağış büyük cesur çalgı çaput davet derin dilim duygu gölet ikram kader kanun kavis
        kayın keyif kurum mutlu neden niyet rahat ritim sakin taşıt tören vakit yaşam yetki yıkım zafer
    """.trim().split(Regex("\\s+")).distinct()
}
