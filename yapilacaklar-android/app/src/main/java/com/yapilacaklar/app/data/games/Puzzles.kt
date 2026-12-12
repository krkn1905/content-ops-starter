package com.yapilacaklar.app.data.games

import java.util.Random

/**
 * Bulmaca üreticileri ve kural denetimleri. Saf Kotlin; Android'e bağlı değildir.
 * Aynı tohum (seed) her telefonda aynı bulmacayı üretir; böylece "günün bulmacası"
 * iki eşte de aynıdır.
 */

enum class GameKind(val key: String, val title: String, val tagline: String) {
    CROWNS("taclar", "Taçlar", "Her satır, sütun ve renkte bir taç"),
    TRAIL("iz", "İz", "Sayıları sırayla birleştir, tüm kareleri doldur"),
    SUNMOON("gunesay", "Güneş–Ay", "Eşit güneş ve ay, üç tane yan yana olmaz"),
    SUDOKU("sudoku", "Mini Sudoku", "6×6, her satır, sütun ve kutuda 1–6");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key }
    }
}

/** Gün + oyun için sabit tohum (her cihazda aynı). */
fun dailySeed(day: String, kind: GameKind): Long {
    var h = 1125899906842597L
    for (ch in "$day|${kind.key}") h = 31 * h + ch.code
    return h
}

internal fun <T> MutableList<T>.shuffleWith(rnd: Random) {
    for (i in size - 1 downTo 1) {
        val j = rnd.nextInt(i + 1)
        val t = this[i]
        this[i] = this[j]
        this[j] = t
    }
}

// =====================================================================
// Taçlar: N×N ızgara, N renk bölgesi. Her satır/sütun/bölgede tam bir taç,
// taçlar birbirine (çapraz dahil) değmez.
// =====================================================================

class CrownsPuzzle(val n: Int, val regions: IntArray, val solution: IntArray) {
    fun region(r: Int, c: Int) = regions[r * n + c]

    /** Oyuncunun taçlarına göre kural ihlali olan hücreler. */
    fun conflicts(crowns: Set<Int>): Set<Int> {
        val bad = mutableSetOf<Int>()
        val list = crowns.toList()
        for (i in list.indices) for (j in i + 1 until list.size) {
            val a = list[i]
            val b = list[j]
            val ra = a / n; val ca = a % n; val rb = b / n; val cb = b % n
            val clash = ra == rb || ca == cb || regions[a] == regions[b] ||
                (Math.abs(ra - rb) <= 1 && Math.abs(ca - cb) <= 1)
            if (clash) { bad += a; bad += b }
        }
        return bad
    }

    fun isSolved(crowns: Set<Int>): Boolean = crowns.size == n && conflicts(crowns).isEmpty()

    companion object {
        fun generate(seed: Long, n: Int = 7): CrownsPuzzle {
            val rnd = Random(seed)
            while (true) {
                val sol = randomQueens(n, rnd) ?: continue
                val regions = growRegions(n, sol, rnd)
                if (fixUntilUnique(n, regions, sol, rnd)) return CrownsPuzzle(n, regions, sol)
            }
        }

        /** Satır başına bir sütun; aynı sütun yok, ardışık satırlar komşu sütunda değil. */
        private fun randomQueens(n: Int, rnd: Random): IntArray? {
            val cols = IntArray(n) { -1 }
            fun place(r: Int): Boolean {
                if (r == n) return true
                val order = (0 until n).toMutableList().apply { shuffleWith(rnd) }
                for (c in order) {
                    if ((0 until r).any { cols[it] == c }) continue
                    if (r > 0 && Math.abs(cols[r - 1] - c) <= 1) continue
                    cols[r] = c
                    if (place(r + 1)) return true
                }
                cols[r] = -1
                return false
            }
            return if (place(0)) cols else null
        }

        private fun neighbors(n: Int, cell: Int): List<Int> {
            val r = cell / n; val c = cell % n
            return buildList {
                if (r > 0) add(cell - n)
                if (r < n - 1) add(cell + n)
                if (c > 0) add(cell - 1)
                if (c < n - 1) add(cell + 1)
            }
        }

        private fun growRegions(n: Int, sol: IntArray, rnd: Random): IntArray {
            val reg = IntArray(n * n) { -1 }
            for (r in 0 until n) reg[r * n + sol[r]] = r
            var left = n * n - n
            while (left > 0) {
                // Rastgele bir bölgeyi rastgele bir boş komşusuna büyüt.
                val g = rnd.nextInt(n)
                val frontier = (0 until n * n).filter { reg[it] == g }
                    .flatMap { neighbors(n, it) }.filter { reg[it] == -1 }
                if (frontier.isEmpty()) continue
                reg[frontier[rnd.nextInt(frontier.size)]] = g
                left--
            }
            return reg
        }

        /** En fazla [limit] çözüm bulur. */
        fun solve(n: Int, regions: IntArray, limit: Int = 2): List<IntArray> {
            val out = mutableListOf<IntArray>()
            val cols = IntArray(n)
            val usedCol = BooleanArray(n)
            val usedReg = BooleanArray(n)
            fun rec(r: Int) {
                if (out.size >= limit) return
                if (r == n) { out += cols.copyOf(); return }
                for (c in 0 until n) {
                    if (usedCol[c]) continue
                    val g = regions[r * n + c]
                    if (usedReg[g]) continue
                    if (r > 0 && Math.abs(cols[r - 1] - c) <= 1) continue
                    cols[r] = c; usedCol[c] = true; usedReg[g] = true
                    rec(r + 1)
                    usedCol[c] = false; usedReg[g] = false
                }
            }
            rec(0)
            return out
        }

        private fun connected(n: Int, regions: IntArray, g: Int): Boolean {
            val cells = (0 until n * n).filter { regions[it] == g }
            if (cells.isEmpty()) return false
            val seen = mutableSetOf(cells[0])
            val stack = ArrayDeque(listOf(cells[0]))
            while (stack.isNotEmpty()) {
                val x = stack.removeLast()
                for (y in neighbors(n, x)) if (regions[y] == g && seen.add(y)) stack += y
            }
            return seen.size == cells.size
        }

        /** Başka çözüm varsa, o çözümün kullandığı hücreleri komşu bölgelere aktararak tek çözüme indirger. */
        private fun fixUntilUnique(n: Int, regions: IntArray, sol: IntArray, rnd: Random): Boolean {
            val queenCells = (0 until n).map { it * n + sol[it] }.toSet()
            repeat(300) {
                val sols = solve(n, regions)
                if (sols.size == 1) return true
                val alt = sols.first { !it.contentEquals(sol) }
                val candidates = (0 until n).filter { alt[it] != sol[it] }.map { it * n + alt[it] }
                    .filter { it !in queenCells }.toMutableList().apply { shuffleWith(rnd) }
                var changed = false
                for (cell in candidates) {
                    val old = regions[cell]
                    val opts = neighbors(n, cell).map { regions[it] }.filter { it != old }.distinct().toMutableList()
                    opts.shuffleWith(rnd)
                    for (g in opts) {
                        regions[cell] = g
                        if (connected(n, regions, old)) { changed = true; break }
                        regions[cell] = old
                    }
                    if (changed) break
                }
                if (!changed) return false
            }
            return false
        }
    }
}

// =====================================================================
// İz: N×N ızgarada tek bir çizgi; 1'den başlar, sayılara sırayla uğrar,
// en büyük sayıda biter ve tüm kareleri bir kez dolaşır.
// =====================================================================

class TrailPuzzle(val n: Int, /** hücre -> sayı (1'den başlar) */ val numbers: Map<Int, Int>, val solution: List<Int>) {
    val last: Int get() = numbers.values.max()

    /** Bir yolun bir sonraki adımı geçerli mi (komşu, daha önce geçilmemiş, sayı sırası bozulmuyor)? */
    fun canExtend(path: List<Int>, cell: Int): Boolean {
        if (path.isEmpty()) return numbers[cell] == 1
        if (cell in path) return false
        val prev = path.last()
        val adjacent = (Math.abs(prev / n - cell / n) + Math.abs(prev % n - cell % n)) == 1
        if (!adjacent) return false
        val num = numbers[cell] ?: return true
        val reached = path.mapNotNull { numbers[it] }.maxOrNull() ?: 0
        return num == reached + 1
    }

    fun isSolved(path: List<Int>): Boolean {
        if (path.size != n * n || path.toSet().size != n * n) return false
        if (numbers[path.first()] != 1 || numbers[path.last()] != last) return false
        var expect = 1
        for ((i, cell) in path.withIndex()) {
            if (i > 0) {
                val p = path[i - 1]
                if (Math.abs(p / n - cell / n) + Math.abs(p % n - cell % n) != 1) return false
            }
            numbers[cell]?.let { if (it != expect) return false; expect++ }
        }
        return true
    }

    companion object {
        fun generate(seed: Long, n: Int = 6): TrailPuzzle {
            val rnd = Random(seed)
            while (true) {
                val path = hamiltonian(n, rnd) ?: continue
                // Sayılar: başlangıç, bitiş ve aralarda 3-5 adımda bir.
                val idx = mutableListOf(0)
                var i = 0
                while (true) {
                    i += 3 + rnd.nextInt(3)
                    if (i >= path.size - 2) break
                    idx += i
                }
                idx += path.size - 1
                val numbers = idx.withIndex().associate { (k, pos) -> path[pos] to k + 1 }
                return TrailPuzzle(n, numbers, path)
            }
        }

        private fun hamiltonian(n: Int, rnd: Random): List<Int>? {
            val total = n * n
            val visited = BooleanArray(total)
            val path = ArrayList<Int>(total)
            var steps = 0
            fun free(cell: Int) = neighbors(n, cell).count { !visited[it] }
            fun rec(cell: Int): Boolean {
                if (++steps > 200_000) return false
                visited[cell] = true
                path += cell
                if (path.size == total) return true
                val next = neighbors(n, cell).filter { !visited[it] }.toMutableList()
                next.shuffleWith(rnd)
                // Warnsdorff: en az çıkışı olan komşuya önce git (eşitlikte rastgele).
                next.sortBy { free(it) }
                for (x in next) if (rec(x)) return true
                visited[cell] = false
                path.removeAt(path.size - 1)
                return false
            }
            return if (rec(rnd.nextInt(total))) path else null
        }

        private fun neighbors(n: Int, cell: Int): List<Int> {
            val r = cell / n; val c = cell % n
            return buildList {
                if (r > 0) add(cell - n)
                if (r < n - 1) add(cell + n)
                if (c > 0) add(cell - 1)
                if (c < n - 1) add(cell + 1)
            }
        }
    }
}

// =====================================================================
// Güneş–Ay: 6×6. Her satır/sütunda 3 güneş 3 ay; aynı simgeden üçü yan yana
// (yatay/dikey) gelemez; "=" işaretli komşular aynı, "×" işaretliler farklı olmalı.
// Değerler: 0 boş, 1 güneş, 2 ay.
// =====================================================================

/** İki komşu hücre arasındaki ipucu. [b] = [a]+1 (sağ) ya da [a]+n (alt). */
data class EdgeClue(val a: Int, val b: Int, val same: Boolean)

class SunMoonPuzzle(val n: Int, val givens: IntArray, val clues: List<EdgeClue>, val solution: IntArray) {

    /** Kural ihlali olan hücreler (yalnızca dolu hücrelere bakar). */
    fun conflicts(grid: IntArray): Set<Int> {
        val bad = mutableSetOf<Int>()
        val half = n / 2
        for (line in lines()) {
            for (v in 1..2) {
                val cells = line.filter { grid[it] == v }
                if (cells.size > half) bad += cells
            }
            for (i in 0 until line.size - 2) {
                val a = grid[line[i]]
                if (a != 0 && a == grid[line[i + 1]] && a == grid[line[i + 2]]) {
                    bad += line[i]; bad += line[i + 1]; bad += line[i + 2]
                }
            }
        }
        for (cl in clues) {
            val x = grid[cl.a]; val y = grid[cl.b]
            if (x != 0 && y != 0 && (x == y) != cl.same) { bad += cl.a; bad += cl.b }
        }
        return bad
    }

    fun isSolved(grid: IntArray) = grid.none { it == 0 } && conflicts(grid).isEmpty()

    private fun lines(): List<List<Int>> =
        (0 until n).map { r -> (0 until n).map { r * n + it } } + (0 until n).map { c -> (0 until n).map { it * n + c } }

    companion object {
        fun generate(seed: Long, n: Int = 6): SunMoonPuzzle {
            val rnd = Random(seed)
            val full = fill(n, IntArray(n * n), emptyList(), rnd, 1).first()
            // Birkaç "=" / "×" ipucu ekle.
            val clues = mutableListOf<EdgeClue>()
            val edges = buildList {
                for (r in 0 until n) for (c in 0 until n) {
                    val i = r * n + c
                    if (c < n - 1) add(i to i + 1)
                    if (r < n - 1) add(i to i + n)
                }
            }.toMutableList().apply { shuffleWith(rnd) }
            repeat(4 + rnd.nextInt(3)) { k ->
                val (a, b) = edges[k]
                clues += EdgeClue(a, b, full[a] == full[b])
            }
            // Verilenleri, çözüm tek kaldıkça azalt.
            val givens = full.copyOf()
            val order = (0 until n * n).toMutableList().apply { shuffleWith(rnd) }
            for (cell in order) {
                if (givens.count { it != 0 } <= 6) break
                val keep = givens[cell]
                givens[cell] = 0
                if (fill(n, givens.copyOf(), clues, null, 2).size != 1) givens[cell] = keep
            }
            return SunMoonPuzzle(n, givens, clues, full)
        }

        /** Çözer; rnd verilirse rastgele sırayla (yeni ızgara üretmek için). */
        fun fill(n: Int, start: IntArray, clues: List<EdgeClue>, rnd: Random?, limit: Int): List<IntArray> {
            val out = mutableListOf<IntArray>()
            val g = start
            val half = n / 2
            fun ok(cell: Int): Boolean {
                val r = cell / n; val c = cell % n; val v = g[cell]
                var rowCount = 0; var colCount = 0
                for (k in 0 until n) {
                    if (g[r * n + k] == v) rowCount++
                    if (g[k * n + c] == v) colCount++
                }
                if (rowCount > half || colCount > half) return false
                fun at(rr: Int, cc: Int) = if (rr in 0 until n && cc in 0 until n) g[rr * n + cc] else -1
                for (d in -2..0) {
                    if (at(r, c + d) == v && at(r, c + d + 1) == v && at(r, c + d + 2) == v) return false
                    if (at(r + d, c) == v && at(r + d + 1, c) == v && at(r + d + 2, c) == v) return false
                }
                for (cl in clues) {
                    if (cl.a == cell || cl.b == cell) {
                        val x = g[cl.a]; val y = g[cl.b]
                        if (x != 0 && y != 0 && (x == y) != cl.same) return false
                    }
                }
                return true
            }
            fun rec(i: Int) {
                if (out.size >= limit) return
                if (i == n * n) { out += g.copyOf(); return }
                if (g[i] != 0) { if (ok(i)) rec(i + 1); return }
                val vals = if (rnd != null && rnd.nextBoolean()) intArrayOf(2, 1) else intArrayOf(1, 2)
                for (v in vals) {
                    g[i] = v
                    if (ok(i)) rec(i + 1)
                    g[i] = 0
                }
            }
            rec(0)
            return out
        }
    }
}

// =====================================================================
// Mini Sudoku: 6×6, kutular 2 satır × 3 sütun.
// =====================================================================

class SudokuPuzzle(val givens: IntArray, val solution: IntArray) {
    val n = 6

    fun conflicts(grid: IntArray): Set<Int> {
        val bad = mutableSetOf<Int>()
        for (unit in units) {
            for (v in 1..6) {
                val cells = unit.filter { grid[it] == v }
                if (cells.size > 1) bad += cells
            }
        }
        return bad
    }

    fun isSolved(grid: IntArray) = grid.none { it == 0 } && conflicts(grid).isEmpty()

    companion object {
        val units: List<List<Int>> = buildList {
            for (r in 0 until 6) add((0 until 6).map { r * 6 + it })
            for (c in 0 until 6) add((0 until 6).map { it * 6 + c })
            for (br in 0 until 3) for (bc in 0 until 2) {
                add(buildList { for (r in 0 until 2) for (c in 0 until 3) add((br * 2 + r) * 6 + bc * 3 + c) })
            }
        }

        fun generate(seed: Long): SudokuPuzzle {
            val rnd = Random(seed)
            val full = solve(IntArray(36), rnd, 1).first()
            val givens = full.copyOf()
            val order = (0 until 36).toMutableList().apply { shuffleWith(rnd) }
            for (cell in order) {
                if (givens.count { it != 0 } <= 12) break
                val keep = givens[cell]
                givens[cell] = 0
                if (solve(givens.copyOf(), null, 2).size != 1) givens[cell] = keep
            }
            return SudokuPuzzle(givens, full)
        }

        fun solve(start: IntArray, rnd: Random?, limit: Int): List<IntArray> {
            val g = start
            val out = mutableListOf<IntArray>()
            fun ok(cell: Int, v: Int): Boolean {
                val r = cell / 6; val c = cell % 6
                for (k in 0 until 6) {
                    if (k != c && g[r * 6 + k] == v) return false
                    if (k != r && g[k * 6 + c] == v) return false
                }
                val br = r / 2 * 2; val bc = c / 3 * 3
                for (rr in br until br + 2) for (cc in bc until bc + 3) {
                    val i = rr * 6 + cc
                    if (i != cell && g[i] == v) return false
                }
                return true
            }
            fun rec(i: Int) {
                if (out.size >= limit) return
                if (i == 36) { out += g.copyOf(); return }
                if (g[i] != 0) { rec(i + 1); return }
                val vals = (1..6).toMutableList()
                if (rnd != null) vals.shuffleWith(rnd)
                for (v in vals) {
                    if (ok(i, v)) {
                        g[i] = v
                        rec(i + 1)
                        g[i] = 0
                    }
                }
            }
            rec(0)
            return out
        }
    }
}
