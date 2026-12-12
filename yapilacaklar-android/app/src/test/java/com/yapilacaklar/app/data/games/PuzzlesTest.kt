package com.yapilacaklar.app.data.games

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzlesTest {
    private val seeds = (1..40).map { dailySeed("2026-12-%02d".format(it % 28 + 1), GameKind.CROWNS) + it }

    @Test
    fun crownsAreUniqueAndValid() {
        val t = System.currentTimeMillis()
        seeds.forEach { s ->
            val p = CrownsPuzzle.generate(s)
            val sols = CrownsPuzzle.solve(p.n, p.regions)
            assertEquals(1, sols.size)
            assertTrue(sols[0].contentEquals(p.solution))
            assertEquals(p.n, p.regions.distinct().size)
            assertTrue(p.isSolved(p.solution.withIndex().map { (r, c) -> r * p.n + c }.toSet()))
        }
        println("Taçlar: ${(System.currentTimeMillis() - t) / seeds.size} ms/bulmaca")
    }

    @Test
    fun crownsDetectConflicts() {
        val p = CrownsPuzzle.generate(7)
        assertFalse(p.conflicts(setOf(0, 1)).isEmpty())
        assertFalse(p.conflicts(setOf(0, p.n + 1)).isEmpty())
    }

    @Test
    fun trailIsHamiltonianWithOrderedNumbers() {
        val t = System.currentTimeMillis()
        seeds.forEach { s ->
            val p = TrailPuzzle.generate(s)
            assertTrue(p.isSolved(p.solution))
            assertTrue(p.numbers.size >= 5)
            // Adım adım uzatma kuralı da çözümü kabul etmeli.
            val path = mutableListOf<Int>()
            p.solution.forEach { assertTrue(p.canExtend(path, it)); path += it }
            assertFalse(p.isSolved(p.solution.reversed()))
        }
        println("İz: ${(System.currentTimeMillis() - t) / seeds.size} ms/bulmaca")
    }

    @Test
    fun sunMoonUnique() {
        val t = System.currentTimeMillis()
        seeds.forEach { s ->
            val p = SunMoonPuzzle.generate(s)
            val sols = SunMoonPuzzle.fill(p.n, p.givens.copyOf(), p.clues, null, 2)
            assertEquals(1, sols.size)
            assertTrue(p.isSolved(p.solution))
            assertTrue(p.givens.withIndex().all { (i, v) -> v == 0 || v == p.solution[i] })
        }
        println("Güneş-Ay: ${(System.currentTimeMillis() - t) / seeds.size} ms/bulmaca, verilen ort. " +
            seeds.map { SunMoonPuzzle.generate(it).givens.count { v -> v != 0 } }.average())
    }

    @Test
    fun sudokuUnique() {
        seeds.forEach { s ->
            val p = SudokuPuzzle.generate(s)
            assertEquals(1, SudokuPuzzle.solve(6, p.givens.copyOf(), null, 2).size)
            assertTrue(p.isSolved(p.solution))
        }
        println("Sudoku verilen ort. " + seeds.map { SudokuPuzzle.generate(it).givens.count { v -> v != 0 } }.average())
    }

    @Test
    fun sudoku9Unique() {
        val t = System.currentTimeMillis()
        seeds.take(20).forEach { s ->
            val p = SudokuPuzzle.generate(s, 9)
            assertEquals(81, p.givens.size)
            assertEquals(1, SudokuPuzzle.solve(9, p.givens.copyOf(), null, 2).size)
            assertTrue(p.isSolved(p.solution))
            assertEquals(27, p.units.size)
        }
        println("Sudoku 9x9: ${(System.currentTimeMillis() - t) / 20} ms/bulmaca, verilen ort. " +
            seeds.take(20).map { SudokuPuzzle.generate(it, 9).givens.count { v -> v != 0 } }.average())
    }

    @Test
    fun sudokuDigitComplete() {
        val p = SudokuPuzzle.generate(3)
        val g = p.solution.copyOf()
        assertTrue(p.isComplete(g, 4))
        g[g.indexOfFirst { it == 4 }] = 0
        assertFalse(p.isComplete(g, 4))
        // Kutu numarası: 6×6'da ilk satırın 4. hücresi ikinci kutudadır.
        assertEquals(1, p.box(3))
        assertEquals(2, p.box(12))
    }

    @Test
    fun sameSeedSamePuzzle() {
        val a = CrownsPuzzle.generate(dailySeed("2026-12-12", GameKind.CROWNS))
        val b = CrownsPuzzle.generate(dailySeed("2026-12-12", GameKind.CROWNS))
        assertTrue(a.regions.contentEquals(b.regions))
    }
}

class StreakTest {
    @Test
    fun streakCounts() {
        val now = java.util.Calendar.getInstance().apply { set(2026, 11, 12, 10, 0) }.timeInMillis
        assertEquals(3, streak(setOf("2026-12-12", "2026-12-11", "2026-12-10", "2026-12-08"), now))
        assertEquals(2, streak(setOf("2026-12-11", "2026-12-10"), now))
        assertEquals(0, streak(setOf("2026-12-09"), now))
    }
}
