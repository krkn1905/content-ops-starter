package com.yapilacaklar.app.data.games

import com.google.firebase.firestore.DocumentSnapshot
import java.util.Calendar
import java.util.Locale

/** Bir kişinin bir günün bulmacasını çözme sonucu (ortak listede, eşle karşılaştırmak için). */
data class GameResult(
    val kind: GameKind,
    val day: String,
    val memberId: String,
    val seconds: Int,
    val hints: Int,
    val finishedAt: Long,
    /** Kelime oyununda deneme sayısı. */
    val moves: Int = 0,
    /** Kelime oyununda 6 denemede bulunamadıysa true (seriye sayılmaz). */
    val failed: Boolean = false,
) {
    /** Sıralama puanı: küçük olan önde. */
    val rank: Int get() = if (kind == GameKind.WORD) (if (failed) 100_000 else moves * 10_000) + seconds else seconds + hints * 30
    val id: String get() = resultId(day, kind, memberId)
}

fun resultId(day: String, kind: GameKind, memberId: String) = "${day}_${kind.key}_$memberId"

fun dayKey(millis: Long): String {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
}

fun formatSeconds(s: Int): String = String.format(Locale.US, "%d:%02d", s / 60, s % 60)

/** Bugünden (ya da dün bitmişse dünden) geriye, en az bir bulmaca çözülen ardışık gün sayısı. */
fun streak(days: Set<String>, now: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = now }
    if (dayKey(c.timeInMillis) !in days) c.add(Calendar.DAY_OF_MONTH, -1)
    var n = 0
    while (dayKey(c.timeInMillis) in days) {
        n++
        c.add(Calendar.DAY_OF_MONTH, -1)
    }
    return n
}

object GameMapping {
    fun from(doc: DocumentSnapshot): GameResult? {
        val kind = GameKind.of(doc.getString("game")) ?: return null
        return GameResult(
            kind = kind,
            day = doc.getString("day") ?: return null,
            memberId = doc.getString("memberId") ?: return null,
            seconds = (doc.getLong("seconds") ?: 0L).toInt(),
            hints = (doc.getLong("hints") ?: 0L).toInt(),
            finishedAt = doc.getLong("finishedAt") ?: 0L,
            moves = (doc.getLong("moves") ?: 0L).toInt(),
            failed = doc.getBoolean("failed") ?: false,
        )
    }

    fun map(r: GameResult): Map<String, Any> = mapOf(
        "game" to r.kind.key,
        "day" to r.day,
        "memberId" to r.memberId,
        "seconds" to r.seconds,
        "hints" to r.hints,
        "finishedAt" to r.finishedAt,
        "moves" to r.moves,
        "failed" to r.failed,
    )
}
