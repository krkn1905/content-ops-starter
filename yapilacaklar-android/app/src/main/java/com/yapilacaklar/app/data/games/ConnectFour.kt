package com.yapilacaklar.app.data.games

import com.google.firebase.firestore.DocumentSnapshot
import java.util.Random

/**
 * Dört Taş: 7 sütun × 6 satır. Taşlar sütunun en altındaki boş yere düşer;
 * yatay, dikey ya da çapraz dört taşı ilk dizen kazanır.
 * Tahta 42 elemanlı dizi: indeks = satır * 7 + sütun, satır 0 en üst. 0 boş, 1 ve 2 oyuncular.
 */
object ConnectFour {
    const val COLS = 7
    const val ROWS = 6
    const val CELLS = COLS * ROWS

    fun empty() = IntArray(CELLS)

    /** Taşın düşeceği satır; sütun doluysa -1. */
    fun dropRow(b: IntArray, col: Int): Int {
        if (col !in 0 until COLS) return -1
        for (r in ROWS - 1 downTo 0) if (b[r * COLS + col] == 0) return r
        return -1
    }

    /** Hamleyi uygular, yeni tahtayı döndürür; geçersizse null. */
    fun play(b: IntArray, col: Int, player: Int): IntArray? {
        val r = dropRow(b, col)
        if (r < 0) return null
        return b.copyOf().also { it[r * COLS + col] = player }
    }

    fun legalCols(b: IntArray): List<Int> = (0 until COLS).filter { b[it] == 0 }

    fun isFull(b: IntArray) = (0 until COLS).none { b[it] == 0 }

    private val DIRS = arrayOf(intArrayOf(0, 1), intArrayOf(1, 0), intArrayOf(1, 1), intArrayOf(1, -1))

    /** Kazanan dörtlünün hücreleri (yoksa null). */
    fun winLine(b: IntArray): List<Int>? {
        for (r in 0 until ROWS) for (c in 0 until COLS) {
            val p = b[r * COLS + c]
            if (p == 0) continue
            for (d in DIRS) {
                val cells = ArrayList<Int>(4)
                for (k in 0 until 4) {
                    val rr = r + d[0] * k
                    val cc = c + d[1] * k
                    if (rr !in 0 until ROWS || cc !in 0 until COLS || b[rr * COLS + cc] != p) break
                    cells += rr * COLS + cc
                }
                if (cells.size == 4) return cells
            }
        }
        return null
    }

    fun winner(b: IntArray): Int = winLine(b)?.let { b[it[0]] } ?: 0

    fun encode(b: IntArray): String = b.joinToString("")

    fun decode(s: String?): IntArray {
        val b = empty()
        if (s == null || s.length != CELLS) return b
        for (i in 0 until CELLS) b[i] = (s[i] - '0').coerceIn(0, 2)
        return b
    }

    // ------------------------------------------------------------------
    // Bilgisayar rakip: alfa-beta budamalı negamax.
    // ------------------------------------------------------------------

    enum class Level(val label: String, val depth: Int, val randomness: Double) {
        EASY("Kolay", 2, 0.35),
        MEDIUM("Orta", 5, 0.0),
        HARD("Zor", 8, 0.0),
    }

    private val ORDER = intArrayOf(3, 2, 4, 1, 5, 0, 6)
    private const val WIN = 1_000_000

    fun bestMove(board: IntArray, player: Int, level: Level, rnd: Random = Random()): Int {
        val legal = legalCols(board)
        if (legal.isEmpty()) return -1
        if (level.randomness > 0 && rnd.nextDouble() < level.randomness) return legal[rnd.nextInt(legal.size)]
        val b = board.copyOf()
        val opp = 3 - player
        // Hemen kazanma ya da rakibin kazanmasını engelleme her seviyede önce denenir.
        for (c in ORDER) if (c in legal && wins(b, c, player)) return c
        if (level != Level.EASY) for (c in ORDER) if (c in legal && wins(b, c, opp)) return c

        var best = legal.first()
        var bestScore = Int.MIN_VALUE
        var alpha = -WIN * 2
        val beta = WIN * 2
        val ties = ArrayList<Int>()
        for (c in ORDER) {
            if (c !in legal) continue
            val r = dropRow(b, c)
            b[r * COLS + c] = player
            val s = -negamax(b, level.depth - 1, -beta, -alpha, opp, 1)
            b[r * COLS + c] = 0
            if (s > bestScore) {
                bestScore = s
                best = c
                ties.clear()
                ties += c
            } else if (s == bestScore) ties += c
            if (s > alpha) alpha = s
        }
        // Eşit iyi hamleler arasında küçük çeşitlilik (her oyun aynı gitmesin).
        return if (ties.size > 1 && level != Level.HARD) ties[rnd.nextInt(ties.size)] else best
    }

    private fun wins(b: IntArray, col: Int, p: Int): Boolean {
        val r = dropRow(b, col)
        if (r < 0) return false
        b[r * COLS + col] = p
        val w = winner(b) == p
        b[r * COLS + col] = 0
        return w
    }

    private fun negamax(b: IntArray, depth: Int, alphaIn: Int, beta: Int, p: Int, ply: Int): Int {
        val w = winner(b)
        if (w != 0) return if (w == p) WIN - ply else -(WIN - ply)
        if (isFull(b)) return 0
        if (depth == 0) return evaluate(b, p)
        var alpha = alphaIn
        var best = -WIN * 2
        for (c in ORDER) {
            val r = dropRow(b, c)
            if (r < 0) continue
            b[r * COLS + c] = p
            val s = -negamax(b, depth - 1, -beta, -alpha, 3 - p, ply + 1)
            b[r * COLS + c] = 0
            if (s > best) best = s
            if (s > alpha) alpha = s
            if (alpha >= beta) break
        }
        return best
    }

    /** Konum puanı (p'nin bakışından): açık üçlüler/ikililer ve orta sütun. */
    internal fun evaluate(b: IntArray, p: Int): Int {
        val o = 3 - p
        var score = 0
        for (r in 0 until ROWS) if (b[r * COLS + 3] == p) score += 3 else if (b[r * COLS + 3] == o) score -= 3
        for (r in 0 until ROWS) for (c in 0 until COLS) for (d in DIRS) {
            val er = r + d[0] * 3
            val ec = c + d[1] * 3
            if (er !in 0 until ROWS || ec !in 0 until COLS) continue
            var mine = 0
            var theirs = 0
            for (k in 0 until 4) {
                when (b[(r + d[0] * k) * COLS + c + d[1] * k]) {
                    p -> mine++
                    o -> theirs++
                }
            }
            if (theirs == 0) score += when (mine) { 3 -> 50; 2 -> 10; 1 -> 1; else -> 0 }
            else if (mine == 0) score -= when (theirs) { 3 -> 60; 2 -> 10; 1 -> 1; else -> 0 }
        }
        return score
    }
}

/** Eşler arasında Firebase üzerinden oynanan Dört Taş oyunu. p1 kırmızı, p2 sarı. */
data class C4Game(
    val id: String,
    val p1: String,
    val p2: String,
    val board: IntArray,
    val turn: String,
    val finished: Boolean,
    /** Kazananın üye kimliği; berabere ise boş. */
    val winner: String,
    val moves: Int,
    val lastIdx: Int,
    val lastBy: String,
    val resigned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
) {
    fun playerOf(member: String) = if (member == p1) 1 else if (member == p2) 2 else 0
    fun opponentOf(member: String) = if (member == p1) p2 else p1
    fun involves(member: String) = member == p1 || member == p2

    override fun equals(other: Any?) = other is C4Game && other.id == id && other.updatedAt == updatedAt &&
        other.board.contentEquals(board) && other.turn == turn && other.finished == finished
    override fun hashCode() = id.hashCode() * 31 + updatedAt.hashCode()
}

object C4Mapping {
    fun from(doc: DocumentSnapshot): C4Game? {
        if (!doc.exists()) return null
        return C4Game(
            id = doc.id,
            p1 = doc.getString("p1") ?: return null,
            p2 = doc.getString("p2") ?: return null,
            board = ConnectFour.decode(doc.getString("board")),
            turn = doc.getString("turn") ?: "",
            finished = doc.getBoolean("finished") ?: false,
            winner = doc.getString("winner") ?: "",
            moves = (doc.getLong("moves") ?: 0L).toInt(),
            lastIdx = (doc.getLong("lastIdx") ?: -1L).toInt(),
            lastBy = doc.getString("lastBy") ?: "",
            resigned = doc.getBoolean("resigned") ?: false,
            createdAt = doc.getLong("createdAt") ?: 0L,
            updatedAt = doc.getLong("updatedAt") ?: 0L,
        )
    }

    fun newGame(p1: String, p2: String, firstTurn: String, creator: String, now: Long): Map<String, Any> = mapOf(
        "p1" to p1,
        "p2" to p2,
        "board" to ConnectFour.encode(ConnectFour.empty()),
        "turn" to firstTurn,
        "finished" to false,
        "winner" to "",
        "moves" to 0,
        "lastIdx" to -1,
        // Açan kişi; eşi davet bildirimini buradan anlar.
        "lastBy" to creator,
        "resigned" to false,
        "createdAt" to now,
        "updatedAt" to now,
    )
}

/** Bir rakibe karşı kazanma/kaybetme/beraberlik sayıları. */
data class C4Record(val wins: Int, val losses: Int, val draws: Int)

fun c4Record(games: List<C4Game>, me: String, opponent: String): C4Record {
    val done = games.filter { it.finished && it.involves(me) && it.involves(opponent) }
    return C4Record(
        wins = done.count { it.winner == me },
        losses = done.count { it.winner == opponent },
        draws = done.count { it.winner.isEmpty() },
    )
}
