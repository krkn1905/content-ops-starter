@file:OptIn(ExperimentalMaterial3Api::class)

package com.yapilacaklar.app.ui.oyun

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yapilacaklar.app.data.games.C4Game
import com.yapilacaklar.app.data.games.ConnectFour
import com.yapilacaklar.app.data.games.c4Record
import com.yapilacaklar.app.ui.AppViewModel

private val BoardBlue = Color(0xFF1565C0)
private val Red = Color(0xFFE53935)
private val Yellow = Color(0xFFFDD835)
private val C4Color = Color(0xFF283593)

/** Bilgisayara karşı sonuçlar (telefonda tutulur). */
private class CpuStats(context: Context) {
    private val sp = context.getSharedPreferences("oyunlar", Context.MODE_PRIVATE)
    fun get(level: ConnectFour.Level): Triple<Int, Int, Int> = Triple(
        sp.getInt("c4_${level.name}_g", 0), sp.getInt("c4_${level.name}_m", 0), sp.getInt("c4_${level.name}_b", 0),
    )
    fun add(level: ConnectFour.Level, result: Int) {
        val key = "c4_${level.name}_" + when (result) { 1 -> "g"; 2 -> "m"; else -> "b" }
        sp.edit().putInt(key, sp.getInt(key, 0) + 1).apply()
    }
}

/** Dört Taş: bilgisayara karşı ya da eşle (Firebase üzerinden, sırayla). */
@Composable
fun ConnectFourHome(vm: GamesViewModel, appVm: AppViewModel, modifier: Modifier, onBack: () -> Unit) {
    var screen by rememberSaveable { mutableStateOf("home") } // home, cpu, online
    var gameId by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val stats = remember { CpuStats(context) }
    var statsTick by remember { mutableIntStateOf(0) }

    when (screen) {
        "cpu" -> {
            BackHandler { screen = "home" }
            CpuGame(vm, stats, modifier, onBack = { screen = "home"; statsTick++ })
            return
        }
        "online" -> {
            val id = gameId
            BackHandler { screen = "home" }
            if (id != null) {
                OnlineGame(vm, appVm, id, modifier, onBack = { screen = "home" }, onOpen = { gameId = it })
                return
            }
        }
    }
    BackHandler(onBack = onBack)

    Scaffold(
        modifier = modifier,
        topBar = { C4TopBar("Dört Taş", onBack) },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Sırayla bir sütuna taş bırakın; taş en alttaki boş yere düşer. Yatay, dikey ya da çapraz dört taşı ilk dizen kazanır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // ---- Bilgisayara karşı ----
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("🤖 Bilgisayara karşı", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConnectFour.Level.entries.forEach { l ->
                            FilterChip(selected = vm.cpuLevel == l, onClick = { if (!vm.cpuActive) vm.cpuLevel = l }, label = { Text(l.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("İlk hamle:", style = MaterialTheme.typography.bodySmall)
                        FilterChip(selected = vm.cpuHumanFirst, onClick = { if (!vm.cpuActive) vm.cpuHumanFirst = true }, label = { Text("Ben") })
                        FilterChip(selected = !vm.cpuHumanFirst, onClick = { if (!vm.cpuActive) vm.cpuHumanFirst = false }, label = { Text("Bilgisayar") })
                    }
                    val (w, l, d) = remember(statsTick, vm.cpuLevel, vm.cpuActive) { stats.get(vm.cpuLevel) }
                    Text(
                        "${vm.cpuLevel.label} seviyede: $w galibiyet · $l mağlubiyet · $d berabere",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (vm.cpuActive && !vm.cpuOver) {
                            Button(onClick = { screen = "cpu" }) { Text("Devam et") }
                            OutlinedButton(onClick = { vm.cpuQuit() }) { Text("Oyunu bırak") }
                        } else {
                            Button(onClick = { vm.cpuStart(); screen = "cpu" }) { Text("Başla") }
                        }
                    }
                }
            }

            // ---- Eşle ----
            val others = appVm.members.filter { it.id != appVm.memberId }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("👫 Eşimle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    vm.c4Error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    if (others.isEmpty()) {
                        Text(
                            "Eşiniz ortak listeye katılınca burada birlikte oynayabilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    others.forEach { m ->
                        val rec = c4Record(vm.c4Games, appVm.memberId, m.id)
                        val active = vm.c4Active(m.id)
                        Text(
                            "Siz ${rec.wins} – ${rec.losses} ${m.name}" + if (rec.draws > 0) " (${rec.draws} berabere)" else "",
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (active != null) {
                            val mine = active.turn == appVm.memberId
                            Card(
                                Modifier.fillMaxWidth().clickable { gameId = active.id; screen = "online" },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (mine) Color(0xFFFFF3E0) else MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (mine) "Sıra sizde! (${active.moves}. hamle)" else "Sıra ${m.name}'de · ${active.moves} hamle",
                                        modifier = Modifier.weight(1f),
                                        fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal,
                                    )
                                    Text("Aç ›", color = C4Color, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.c4NewGame(m.id, true)?.let { gameId = it; screen = "online" } }) {
                                    Text("Yeni oyun (ben başlarım)")
                                }
                                OutlinedButton(onClick = { vm.c4NewGame(m.id, false)?.let { gameId = it; screen = "online" } }) {
                                    Text("O başlasın")
                                }
                            }
                        }
                    }
                    val finished = vm.c4Games.filter { it.finished && it.involves(appVm.memberId) }.take(10)
                    if (finished.isNotEmpty()) {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Text("Son oyunlar", style = MaterialTheme.typography.labelLarge)
                        finished.forEach { g ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    resultText(g, appVm) + " · ${g.moves} hamle",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f).clickable { gameId = g.id; screen = "online" },
                                )
                                IconButton(onClick = { vm.c4Delete(g.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Sil", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Text(
                        "Hamlenizi yapınca sıra eşinize geçer. Uygulama açıkken tahta anında güncellenir; kapalıyken sıra size gelince " +
                            "birkaç dakika içinde (en geç ~15 dk) bildirim gelir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun resultText(g: C4Game, appVm: AppViewModel): String {
    val opp = appVm.memberName(g.opponentOf(appVm.memberId))
    return when {
        g.winner.isEmpty() -> "Berabere ($opp)"
        g.winner == appVm.memberId -> "Kazandınız ($opp" + (if (g.resigned) " pes etti" else "") + ")"
        else -> "$opp kazandı" + if (g.resigned) " (pes ettiniz)" else ""
    }
}

@Composable
private fun C4TopBar(title: String, onBack: () -> Unit, subtitle: String? = null, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = {
            Column {
                Text(title)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri") }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = C4Color,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
        ),
    )
}

@Composable
private fun CpuGame(vm: GamesViewModel, stats: CpuStats, modifier: Modifier, onBack: () -> Unit) {
    var result by remember { mutableStateOf<Int?>(null) }
    DisposableEffect(vm) {
        vm.onCpuFinished = { r ->
            stats.add(vm.cpuLevel, r)
            result = r
        }
        onDispose { vm.onCpuFinished = { r -> stats.add(vm.cpuLevel, r) } }
    }
    if (!vm.cpuActive) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val winLine = ConnectFour.winLine(vm.cpuBoard)?.toSet() ?: emptySet()
    Scaffold(
        modifier = modifier,
        topBar = { C4TopBar("Dört Taş", onBack, "Bilgisayara karşı · ${vm.cpuLevel.label}") },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Legend("Siz", "Bilgisayar")
            Text(
                when {
                    vm.cpuWinner == 1 -> "Kazandınız! 🎉"
                    vm.cpuWinner == 2 -> "Bilgisayar kazandı"
                    vm.cpuOver -> "Berabere"
                    vm.cpuThinking -> "Bilgisayar düşünüyor…"
                    else -> "Sıra sizde: bir sütuna dokunun"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            C4Board(
                board = vm.cpuBoard,
                lastIdx = vm.cpuLastIdx,
                winLine = winLine,
                enabled = !vm.cpuThinking && !vm.cpuOver,
                onColumn = { vm.cpuPlay(it) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { result = null; vm.cpuStart() }) { Text(if (vm.cpuOver) "Yeniden oyna" else "Baştan başla") }
                OutlinedButton(onClick = { vm.cpuQuit(); onBack() }) { Text("Çık") }
            }
        }
    }
    result?.let { r ->
        AlertDialog(
            onDismissRequest = { result = null },
            title = { Text(when (r) { 1 -> "Kazandınız! 🎉"; 2 -> "Bilgisayar kazandı"; else -> "Berabere" }) },
            text = {
                Text(
                    if (r == 1 && vm.cpuLevel != ConnectFour.Level.HARD) "Bir üst seviyeyi denemeye ne dersiniz?"
                    else if (r == 2) "Bir dahaki sefere! Orta sütunu tutmak işe yarar."
                    else "İyi oyundu.",
                )
            },
            confirmButton = { TextButton(onClick = { result = null; vm.cpuStart() }) { Text("Yeniden oyna") } },
            dismissButton = { TextButton(onClick = { result = null }) { Text("Kapat") } },
        )
    }
}

@Composable
private fun OnlineGame(
    vm: GamesViewModel,
    appVm: AppViewModel,
    id: String,
    modifier: Modifier,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val g = vm.c4Game(id)
    val me = appVm.memberId
    var confirmResign by remember { mutableStateOf(false) }
    Scaffold(
        modifier = modifier,
        topBar = {
            C4TopBar(
                "Dört Taş",
                onBack,
                g?.let { "Eşle · " + appVm.memberName(it.opponentOf(me)) },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (g == null) {
                Text("Oyun yükleniyor…")
                vm.c4Error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                return@Column
            }
            val opp = appVm.memberName(g.opponentOf(me))
            val myColorRed = g.playerOf(me) == 1
            if (myColorRed) Legend("Siz", opp) else Legend(opp, "Siz")
            val mine = !g.finished && g.turn == me
            Text(
                when {
                    g.finished -> resultText(g, appVm)
                    mine -> "Sıra sizde: bir sütuna dokunun"
                    else -> "Sıra $opp'de. Hamlesini yapınca tahta güncellenir."
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            vm.c4Error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            C4Board(
                board = g.board,
                lastIdx = g.lastIdx,
                winLine = if (g.finished) ConnectFour.winLine(g.board)?.toSet() ?: emptySet() else emptySet(),
                enabled = mine,
                onColumn = { vm.c4Error = null; vm.c4Move(g.id, it) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!g.finished) {
                    OutlinedButton(onClick = { confirmResign = true }) { Text("Pes et") }
                } else {
                    // Rövanş: kaybeden (berabere ise ikinci oynayan) başlar.
                    val iStart = g.winner != me && (g.winner.isNotEmpty() || g.p2 == me)
                    Button(onClick = { vm.c4NewGame(g.opponentOf(me), iStart)?.let(onOpen) }) { Text("Rövanş") }
                }
                OutlinedButton(onClick = onBack) { Text("Oyunlar") }
            }
        }
    }
    if (confirmResign) {
        AlertDialog(
            onDismissRequest = { confirmResign = false },
            title = { Text("Pes etmek istiyor musunuz?") },
            text = { Text("Oyun eşinizin galibiyetiyle biter.") },
            confirmButton = { TextButton(onClick = { confirmResign = false; vm.c4Resign(id) }) { Text("Pes et") } },
            dismissButton = { TextButton(onClick = { confirmResign = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun Legend(red: String, yellow: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Disc(Red); Text(red)
        Spacer(Modifier.size(12.dp))
        Disc(Yellow); Text(yellow)
    }
}

@Composable
private fun Disc(color: Color) {
    Canvas(Modifier.size(16.dp)) { drawCircle(color) }
}

/** Tahta: sütuna dokununca taş bırakılır; son taş yukarıdan düşerek gelir. */
@Composable
private fun C4Board(board: IntArray, lastIdx: Int, winLine: Set<Int>, enabled: Boolean, onColumn: (Int) -> Unit) {
    val cols = ConnectFour.COLS
    val rows = ConnectFour.ROWS
    val drop = remember { Animatable(1f) }
    LaunchedEffect(lastIdx, board.count { it != 0 }) {
        if (lastIdx >= 0) {
            drop.snapTo(0f)
            drop.animateTo(1f, tween(durationMillis = 120 + 45 * (lastIdx / cols)))
        }
    }
    val emptyHole = MaterialTheme.colorScheme.surface
    Canvas(
        Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(cols / rows.toFloat())
            .pointerInput(enabled, board.contentHashCode()) {
                detectTapGestures { pos ->
                    if (!enabled) return@detectTapGestures
                    val c = (pos.x / (size.width / cols.toFloat())).toInt().coerceIn(0, cols - 1)
                    if (ConnectFour.dropRow(board, c) >= 0) onColumn(c)
                }
            },
    ) {
        val cw = size.width / cols
        val ch = size.height / rows
        val rad = minOf(cw, ch) * 0.40f
        drawRoundRect(BoardBlue, size = Size(size.width, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(cw * 0.25f))
        for (r in 0 until rows) for (c in 0 until cols) {
            val i = r * cols + c
            val center = Offset(c * cw + cw / 2, r * ch + ch / 2)
            drawCircle(emptyHole, rad, center)
            val p = board[i]
            if (p == 0) continue
            val color = if (p == 1) Red else Yellow
            // Son taş tahtanın üstünden kendi yerine düşer.
            val at = if (i == lastIdx) Offset(center.x, -ch / 2 + (center.y + ch / 2) * drop.value) else center
            drawCircle(color, rad, at)
            if (i in winLine) drawCircle(Color.White, rad * 0.45f, center, style = Stroke(width = rad * 0.22f))
            else if (i == lastIdx && drop.value >= 1f) drawCircle(Color.White.copy(alpha = 0.6f), rad * 0.25f, center)
        }
    }
}
