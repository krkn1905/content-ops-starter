package com.yapilacaklar.app.data.games

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Random

class WordsTest {
    private val c = Words.CORRECT
    private val p = Words.PRESENT
    private val a = Words.ABSENT

    @Test
    fun scoringHandlesRepeatedLetters() {
        assertArrayEquals(intArrayOf(c, c, c, c, c), Words.score("kalem", "kalem"))
        // Cevapta tek "a" var: ilk "a" doğru yerde, ikinci gri.
        assertArrayEquals(intArrayOf(a, c, a, a, a), Words.score("taraf", "kalem"))
        // İki "a"dan biri yer değiştirmiş.
        assertArrayEquals(intArrayOf(p, a, a, p, c), Words.score("araba", "balta"))
        assertArrayEquals(intArrayOf(a, a, a, a, a), Words.score("çüğün", "kitap"))
    }

    @Test
    fun answersAreValidAndDailyIsStable() {
        val valid = File("src/main/assets/kelimeler5.txt").readLines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        assertTrue(valid.size > 5000)
        assertTrue(Words.ANSWERS.size > 350)
        Words.ANSWERS.forEach { assertTrue("$it geçerli listede yok", it in valid && Words.isWordChars(it)) }
        assertEquals(Words.dailyAnswer("2026-12-27"), Words.dailyAnswer("2026-12-27"))
        assertNotEquals(Words.dailyAnswer("2026-12-27"), Words.dailyAnswer("2026-12-28"))
        // Bir yıl içinde kelime tekrar etmez.
        val year = (0 until 365).map { Words.dailyAnswer(java.time.LocalDate.of(2027, 1, 1).plusDays(it.toLong()).toString()) }
        assertEquals(365, year.toSet().size)
    }

    @Test
    fun turkishUppercase() {
        assertEquals("İNCİR", Words.upper("incir"))
        assertEquals("IRMAK", Words.upper("ırmak"))
    }
}

class ConnectFourTest {
    private fun playAll(vararg cols: Int): IntArray {
        var b = ConnectFour.empty()
        cols.forEachIndexed { i, c -> b = ConnectFour.play(b, c, i % 2 + 1)!! }
        return b
    }

    @Test
    fun detectsWinsInAllDirections() {
        assertEquals(1, ConnectFour.winner(playAll(0, 0, 1, 1, 2, 2, 3))) // yatay
        assertEquals(1, ConnectFour.winner(playAll(0, 1, 0, 1, 0, 1, 0))) // dikey
        assertEquals(1, ConnectFour.winner(playAll(0, 1, 1, 2, 2, 3, 2, 3, 3, 6, 3))) // çapraz /
        assertEquals(0, ConnectFour.winner(playAll(0, 1, 2, 3)))
    }

    @Test
    fun fullColumnRejected() {
        val b = playAll(0, 0, 0, 0, 0, 0)
        assertEquals(-1, ConnectFour.dropRow(b, 0))
        assertNull(ConnectFour.play(b, 0, 1))
        assertEquals("encode/decode", ConnectFour.encode(b), ConnectFour.encode(ConnectFour.decode(ConnectFour.encode(b))))
    }

    @Test
    fun computerWinsAndBlocks() {
        // Sarı (2) 3 dikey dizmiş: kazanmalı.
        val win = playAll(0, 6, 1, 6, 0, 6, 1)
        assertEquals(6, ConnectFour.bestMove(win, 2, ConnectFour.Level.MEDIUM))
        // Kırmızı yatay üçlü (0,1,2): sarı 3'ü kapatmalı.
        val block = playAll(0, 6, 1, 6, 2)
        assertEquals(3, ConnectFour.bestMove(block, 2, ConnectFour.Level.MEDIUM))
        assertEquals(3, ConnectFour.bestMove(block, 2, ConnectFour.Level.HARD))
    }

    @Test
    fun hardBeatsRandomPlayerQuickly() {
        val rnd = Random(7)
        var worst = 0L
        repeat(6) {
            var b = ConnectFour.empty()
            var turn = 1
            while (ConnectFour.winner(b) == 0 && !ConnectFour.isFull(b)) {
                val col = if (turn == 2) {
                    val t = System.currentTimeMillis()
                    ConnectFour.bestMove(b, 2, ConnectFour.Level.HARD).also { worst = maxOf(worst, System.currentTimeMillis() - t) }
                } else ConnectFour.legalCols(b).let { it[rnd.nextInt(it.size)] }
                b = ConnectFour.play(b, col, turn)!!
                turn = 3 - turn
            }
            assertEquals(2, ConnectFour.winner(b))
        }
        println("Zor seviye en uzun hamle: $worst ms")
        assertTrue(worst < 3000)
    }

    @Test
    fun recordCounts() {
        fun g(id: String, winner: String) = C4Game(id, "a", "b", ConnectFour.empty(), "", true, winner, 10, 0, "a", false, 0, 0)
        val r = c4Record(listOf(g("1", "a"), g("2", "b"), g("3", ""), g("4", "a")), "a", "b")
        assertEquals(C4Record(2, 1, 1), r)
    }
}
