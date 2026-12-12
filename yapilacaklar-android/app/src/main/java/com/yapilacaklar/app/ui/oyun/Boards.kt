package com.yapilacaklar.app.ui.oyun

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yapilacaklar.app.data.games.CrownsPuzzle
import com.yapilacaklar.app.data.games.SudokuPuzzle
import com.yapilacaklar.app.data.games.SunMoonPuzzle
import com.yapilacaklar.app.data.games.TrailPuzzle

/**
 * Oyun tahtaları. Her tahta kendi durumunu tutar; üst ekran "ipucu" ve "baştan başla"
 * isteklerini sayaçla iletir ([hintTick], [resetTick]). Çözülünce [onSolved] çağrılır.
 */

private val RegionColors = listOf(
    Color(0xFFF8C8DC), Color(0xFFB5E3F5), Color(0xFFC8E6C9), Color(0xFFFFE0B2), Color(0xFFD1C4E9),
    Color(0xFFFFF59D), Color(0xFFB2DFDB), Color(0xFFFFCCBC), Color(0xFFCFD8DC), Color(0xFFE6EE9C),
)
private val Ink = Color(0xFF263238)
private val Bad = Color(0xFFD32F2F)

private fun cellAt(pos: Offset, width: Int, n: Int): Int {
    val cs = width.toFloat() / n
    val c = (pos.x / cs).toInt()
    val r = (pos.y / cs).toInt()
    return if (r in 0 until n && c in 0 until n) r * n + c else -1
}

private fun DrawScope.centerText(tm: TextMeasurer, text: String, center: Offset, style: TextStyle) {
    val layout = tm.measure(text, style)
    drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f))
}

// =====================================================================
// Taçlar
// =====================================================================

@Composable
fun CrownsBoard(p: CrownsPuzzle, hintTick: Int, resetTick: Int, solved: Boolean, onSolved: () -> Unit) {
    val n = p.n
    // 0 boş, 1 çarpı (burada taç olamaz notu), 2 taç
    val marks = remember(p) { mutableStateListOf(*Array(n * n) { 0 }) }
    val tm = rememberTextMeasurer()

    fun crowns() = marks.indices.filter { marks[it] == 2 }.toSet()
    fun check() { if (p.isSolved(crowns())) onSolved() }

    LaunchedEffect(resetTick) { if (resetTick > 0) for (i in marks.indices) marks[i] = 0 }
    LaunchedEffect(hintTick) {
        if (hintTick == 0) return@LaunchedEffect
        val correct = p.solution.withIndex().map { (r, c) -> r * n + c }.toSet()
        val wrong = crowns().firstOrNull { it !in correct }
        if (wrong != null) marks[wrong] = 1 else correct.firstOrNull { marks[it] != 2 }?.let { marks[it] = 2 }
        check()
    }

    val conflicts = p.conflicts(crowns())
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(p, solved) {
            if (solved) return@pointerInput
            // Dokunma: boş → × → taç → boş. Sürükleme: geçilen boş karelere × konur.
            awaitEachGesture {
                val down = awaitFirstDown()
                val first = cellAt(down.position, size.width, n)
                var last = first
                var dragged = false
                fun cross(cell: Int) { if (cell >= 0 && marks[cell] == 0) marks[cell] = 1 }
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull() ?: break
                    if (!ch.pressed) break
                    val cell = cellAt(ch.position, size.width, n)
                    if (cell >= 0 && cell != last && last >= 0) {
                        if (!dragged) { dragged = true; cross(first) }
                        // Parmak hızlı gidip kare atlarsa aradaki kareleri de doldur (aynı satır/sütunda).
                        val r0 = last / n; val c0 = last % n; val r1 = cell / n; val c1 = cell % n
                        when {
                            r0 == r1 -> (minOf(c0, c1)..maxOf(c0, c1)).forEach { cross(r0 * n + it) }
                            c0 == c1 -> (minOf(r0, r1)..maxOf(r0, r1)).forEach { cross(it * n + c0) }
                            else -> cross(cell)
                        }
                        last = cell
                    } else if (cell >= 0 && last < 0) {
                        last = cell
                    }
                    ch.consume()
                }
                if (!dragged && first >= 0) {
                    marks[first] = (marks[first] + 1) % 3
                    check()
                }
            }
        }
    ) {
        val cs = size.width / n
        for (i in 0 until n * n) {
            val r = i / n; val c = i % n
            val tl = Offset(c * cs, r * cs)
            drawRect(RegionColors[p.regions[i] % RegionColors.size], tl, Size(cs, cs))
            drawRect(Color(0x33000000), tl, Size(cs, cs), style = Stroke(1f))
            val center = Offset(tl.x + cs / 2, tl.y + cs / 2)
            when (marks[i]) {
                1 -> centerText(tm, "×", center, TextStyle(color = Color(0x99000000), fontSize = (cs * 0.32f).toSp()))
                2 -> centerText(
                    tm, "♛", center,
                    TextStyle(color = if (i in conflicts) Bad else Ink, fontSize = (cs * 0.55f).toSp()),
                )
            }
        }
        // Bölge sınırları kalın.
        val thick = 3.dp.toPx()
        for (r in 0 until n) for (c in 0 until n) {
            val i = r * n + c
            if (c < n - 1 && p.regions[i] != p.regions[i + 1]) {
                drawLine(Ink, Offset((c + 1) * cs, r * cs), Offset((c + 1) * cs, (r + 1) * cs), thick)
            }
            if (r < n - 1 && p.regions[i] != p.regions[i + n]) {
                drawLine(Ink, Offset(c * cs, (r + 1) * cs), Offset((c + 1) * cs, (r + 1) * cs), thick)
            }
        }
        drawRect(Ink, style = Stroke(thick))
    }
}

// =====================================================================
// İz
// =====================================================================

@Composable
fun TrailBoard(p: TrailPuzzle, hintTick: Int, resetTick: Int, solved: Boolean, onSolved: () -> Unit) {
    val n = p.n
    val path = remember(p) { mutableStateListOf<Int>() }
    val tm = rememberTextMeasurer()
    val lineColor = MaterialTheme.colorScheme.primary

    fun check() { if (p.isSolved(path)) onSolved() }

    fun touch(cell: Int, start: Boolean) {
        if (cell < 0) return
        val idx = path.indexOf(cell)
        if (start) {
            when {
                idx >= 0 -> while (path.size > idx + 1) path.removeAt(path.size - 1)
                p.canExtend(path, cell) -> path += cell
            }
        } else {
            when {
                path.size >= 2 && cell == path[path.size - 2] -> path.removeAt(path.size - 1)
                cell != path.lastOrNull() && p.canExtend(path, cell) -> path += cell
            }
        }
        check()
    }

    LaunchedEffect(resetTick) { if (resetTick > 0) path.clear() }
    LaunchedEffect(hintTick) {
        if (hintTick == 0) return@LaunchedEffect
        // Çözümle ortak başlangıca dön ve bir adım daha ilerle.
        var k = 0
        while (k < path.size && k < p.solution.size && path[k] == p.solution[k]) k++
        while (path.size > k) path.removeAt(path.size - 1)
        repeat(3) { if (path.size < p.solution.size) path += p.solution[path.size] }
        check()
    }

    Canvas(
        Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(p, solved) {
            if (solved) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown()
                touch(cellAt(down.position, size.width, n), true)
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull() ?: break
                    if (!ch.pressed) break
                    touch(cellAt(ch.position, size.width, n), false)
                    ch.consume()
                }
            }
        }
    ) {
        val cs = size.width / n
        val visited = path.toSet()
        for (i in 0 until n * n) {
            val tl = Offset(i % n * cs, i / n * cs)
            drawRect(if (i in visited) lineColor.copy(alpha = 0.18f) else Color.White, tl, Size(cs, cs))
            drawRect(Color(0x22000000), tl, Size(cs, cs), style = Stroke(1f))
        }
        fun center(i: Int) = Offset(i % n * cs + cs / 2, i / n * cs + cs / 2)
        if (path.isNotEmpty()) {
            val line = Path().apply {
                moveTo(center(path[0]).x, center(path[0]).y)
                path.drop(1).forEach { lineTo(center(it).x, center(it).y) }
            }
            drawPath(line, lineColor, style = Stroke(cs * 0.36f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (path.size == 1) drawCircle(lineColor, cs * 0.18f, center(path[0]))
        }
        p.numbers.forEach { (cell, num) ->
            drawCircle(Ink, cs * 0.3f, center(cell))
            centerText(tm, num.toString(), center(cell), TextStyle(color = Color.White, fontSize = (cs * 0.3f).toSp(), fontWeight = FontWeight.Bold))
        }
        drawRect(Ink, style = Stroke(2.dp.toPx()))
    }
}

// =====================================================================
// Güneş–Ay
// =====================================================================

@Composable
fun SunMoonBoard(p: SunMoonPuzzle, hintTick: Int, resetTick: Int, solved: Boolean, onSolved: () -> Unit) {
    val n = p.n
    val grid = remember(p) { mutableStateListOf(*p.givens.toTypedArray()) }
    val tm = rememberTextMeasurer()

    fun check() { if (p.isSolved(grid.toIntArray())) onSolved() }

    LaunchedEffect(resetTick) { if (resetTick > 0) for (i in grid.indices) grid[i] = p.givens[i] }
    LaunchedEffect(hintTick) {
        if (hintTick == 0) return@LaunchedEffect
        val wrong = grid.indices.firstOrNull { grid[it] != 0 && grid[it] != p.solution[it] }
        if (wrong != null) grid[wrong] = p.solution[wrong]
        else grid.indices.firstOrNull { grid[it] == 0 }?.let { grid[it] = p.solution[it] }
        check()
    }

    val conflicts = p.conflicts(grid.toIntArray())
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(p, solved) {
            if (solved) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown()
                val cell = cellAt(down.position, size.width, n)
                if (cell >= 0 && p.givens[cell] == 0) {
                    grid[cell] = (grid[cell] + 1) % 3
                    check()
                }
            }
        }
    ) {
        val cs = size.width / n
        for (i in 0 until n * n) {
            val tl = Offset(i % n * cs, i / n * cs)
            val bg = when {
                i in conflicts -> Color(0xFFFFCDD2)
                p.givens[i] != 0 -> Color(0xFFECEFF1)
                else -> Color.White
            }
            drawRect(bg, tl, Size(cs, cs))
            drawRect(Color(0x33000000), tl, Size(cs, cs), style = Stroke(1f))
            val center = Offset(tl.x + cs / 2, tl.y + cs / 2)
            when (grid[i]) {
                1 -> {
                    drawCircle(Color(0xFFFFB300), cs * 0.26f, center)
                    drawCircle(Color(0xFFFFE082), cs * 0.17f, center)
                }
                2 -> {
                    drawCircle(Color(0xFF3F51B5), cs * 0.26f, center)
                    drawCircle(bg, cs * 0.22f, center + Offset(cs * 0.11f, -cs * 0.06f))
                }
            }
        }
        // Kenar ipuçları
        p.clues.forEach { cl ->
            val a = Offset(cl.a % n * cs + cs / 2, cl.a / n * cs + cs / 2)
            val b = Offset(cl.b % n * cs + cs / 2, cl.b / n * cs + cs / 2)
            val mid = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
            drawRoundRect(Color.White, mid - Offset(cs * 0.13f, cs * 0.13f), Size(cs * 0.26f, cs * 0.26f), CornerRadius(cs * 0.06f))
            centerText(tm, if (cl.same) "=" else "×", mid, TextStyle(color = Ink, fontSize = (cs * 0.24f).toSp(), fontWeight = FontWeight.Bold))
        }
        drawRect(Ink, style = Stroke(2.dp.toPx()))
    }
}

// =====================================================================
// Sudoku (6×6 ya da 9×9)
// =====================================================================

@Composable
fun SudokuBoard(p: SudokuPuzzle, hintTick: Int, resetTick: Int, solved: Boolean, onSolved: () -> Unit) {
    val n = p.size
    val grid = remember(p) { mutableStateListOf(*p.givens.toTypedArray()) }
    var selected by remember(p) { mutableIntStateOf(-1) }
    val tm = rememberTextMeasurer()
    val accent = MaterialTheme.colorScheme.primary

    fun check() { if (p.isSolved(grid.toIntArray())) onSolved() }

    LaunchedEffect(resetTick) { if (resetTick > 0) for (i in grid.indices) grid[i] = p.givens[i] }
    LaunchedEffect(hintTick) {
        if (hintTick == 0) return@LaunchedEffect
        val target = selected.takeIf { it >= 0 && p.givens[it] == 0 && grid[it] != p.solution[it] }
            ?: grid.indices.firstOrNull { grid[it] != 0 && grid[it] != p.solution[it] }
            ?: grid.indices.firstOrNull { grid[it] == 0 }
        target?.let { grid[it] = p.solution[it]; selected = it }
        check()
    }

    val current = grid.toIntArray()
    val conflicts = p.conflicts(current)
    val selectedValue = if (selected >= 0) grid[selected] else 0
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(p, solved) {
                if (solved) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val cell = cellAt(down.position, size.width, n)
                    if (cell >= 0) selected = cell
                }
            }
        ) {
            val cs = size.width / n
            val sel = selected
            for (i in 0 until n * n) {
                val r = i / n; val c = i % n
                val tl = Offset(c * cs, r * cs)
                val related = sel >= 0 && (sel / n == r || sel % n == c || p.box(sel) == p.box(i))
                val sameValue = selectedValue != 0 && grid[i] == selectedValue
                val bg = when {
                    i == sel -> accent.copy(alpha = 0.3f)
                    sameValue -> accent.copy(alpha = 0.18f)
                    related -> accent.copy(alpha = 0.07f)
                    else -> Color.White
                }
                drawRect(bg, tl, Size(cs, cs))
                drawRect(Color(0x33000000), tl, Size(cs, cs), style = Stroke(1f))
                if (grid[i] != 0) {
                    val color = when {
                        i in conflicts && p.givens[i] == 0 -> Bad
                        p.givens[i] != 0 -> Ink
                        else -> accent
                    }
                    centerText(
                        tm, grid[i].toString(), Offset(tl.x + cs / 2, tl.y + cs / 2),
                        TextStyle(color = color, fontSize = (cs * 0.5f).toSp(), fontWeight = if (p.givens[i] != 0) FontWeight.Bold else FontWeight.Normal),
                    )
                }
            }
            val thick = 2.5.dp.toPx()
            for (k in 1 until n / p.boxRows) drawLine(Ink, Offset(0f, k * p.boxRows * cs), Offset(size.width, k * p.boxRows * cs), thick)
            for (k in 1 until n / p.boxCols) drawLine(Ink, Offset(k * p.boxCols * cs, 0f), Offset(k * p.boxCols * cs, size.height), thick)
            drawRect(Ink, style = Stroke(thick))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(if (n == 9) 3.dp else 6.dp), modifier = Modifier.fillMaxWidth()) {
            (1..n).forEach { v ->
                // Bütün kutulara yerleşmiş rakamın tuşu pasif.
                val complete = p.isComplete(current, v)
                FilledTonalButton(
                    onClick = {
                        if (selected >= 0 && p.givens[selected] == 0 && !solved) {
                            grid[selected] = v
                            check()
                        }
                    },
                    enabled = !complete && !solved,
                    modifier = Modifier.weight(1f).height(52.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                ) { Text(v.toString(), fontSize = if (n == 9) 18.sp else 20.sp) }
            }
        }
        OutlinedButton(
            onClick = { if (selected >= 0 && p.givens[selected] == 0) grid[selected] = 0 },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp),
        ) { Text("Sil") }
    }
}
