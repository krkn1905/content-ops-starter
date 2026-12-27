@file:OptIn(ExperimentalMaterial3Api::class)

package com.yapilacaklar.app.ui.oyun

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yapilacaklar.app.data.games.CrownsPuzzle
import com.yapilacaklar.app.data.games.GameKind
import com.yapilacaklar.app.data.games.GameResult
import com.yapilacaklar.app.data.games.SudokuPuzzle
import com.yapilacaklar.app.data.games.SunMoonPuzzle
import com.yapilacaklar.app.data.games.TrailPuzzle
import com.yapilacaklar.app.data.games.dailySeed
import com.yapilacaklar.app.data.games.formatSeconds
import com.yapilacaklar.app.ui.AppViewModel
import kotlinx.coroutines.delay

private val GameColor = Color(0xFF00796B)
private const val C4_KEY = "dorttas"

private fun resultLabel(r: GameResult): String = when {
    r.kind != GameKind.WORD -> "✓ ${formatSeconds(r.seconds)}"
    r.failed -> "✗"
    else -> "✓ ${r.moves}/6"
}

private fun resultDetail(r: GameResult): String = when {
    r.kind != GameKind.WORD -> formatSeconds(r.seconds) + if (r.hints > 0) " (${r.hints} ipucu)" else ""
    r.failed -> "bulamadı"
    else -> "${r.moves}/6 deneme · ${formatSeconds(r.seconds)}"
}

private val rules = mapOf(
    GameKind.CROWNS to "Her satıra, her sütuna ve her renkli bölgeye tam bir taç koyun. Taçlar birbirine çapraz da dahil değemez.\n" +
        "Bir kez dokunun: × (taç olamaz notu). İki kez: taç. Üç kez: temizle.\n" +
        "Parmağınızı bir satır ya da sütun boyunca kaydırırsanız geçtiğiniz boş karelerin hepsine × konur.",
    GameKind.TRAIL to "1'den başlayıp parmağınızı kaldırmadan sayıları sırayla birleştirin. Çizgi her kareden bir kez geçmeli ve en büyük sayıda bitmeli.\n" +
        "Geri almak için çizginin üstünde geri gidin ya da çizginin bir noktasına dokunun.",
    GameKind.SUNMOON to "Her kareye güneş ya da ay koyun. Her satır ve sütunda 3 güneş 3 ay olmalı; aynı simgeden üçü yan yana gelemez.\n" +
        "= işaretli kareler aynı, × işaretliler farklı olmalı. Dokundukça güneş → ay → boş.",
    GameKind.SUDOKU to "Her satıra, sütuna ve kalın çizgili 2×3 kutuya 1'den 6'ya kadar rakamları birer kez yazın.\n" +
        "Bir kareye dokunup alttaki rakamlardan seçin. Bütün kutulara yerleşen rakamın tuşu sönük görünür.",
    GameKind.WORD to "",
    GameKind.SUDOKU9 to "Her satıra, sütuna ve kalın çizgili 3×3 kutuya 1'den 9'a kadar rakamları birer kez yazın.\n" +
        "Bir kareye dokunup alttaki rakamlardan seçin. Bütün kutulara yerleşen rakamın tuşu sönük görünür.",
)

/** Oyunlar: günün bulmacaları, eşle karşılaştırma ve serbest oyun. */
@Composable
fun GamesScreen(appVm: AppViewModel, modifier: Modifier) {
    val vm: GamesViewModel = viewModel()
    LaunchedEffect(appVm.familyCode, appVm.memberId) { vm.attach(appVm.familyCode, appVm.memberId) }
    var playing by rememberSaveable { mutableStateOf<String?>(null) }
    var freeSeed by rememberSaveable { mutableLongStateOf(0L) }

    if (playing == C4_KEY) {
        ConnectFourHome(vm, appVm, modifier, onBack = { playing = null })
        return
    }
    val kind = GameKind.of(playing)
    if (kind == GameKind.WORD) {
        BackHandler { playing = null }
        WordPlay(
            vm = vm,
            appVm = appVm,
            daily = freeSeed == 0L,
            seed = freeSeed,
            modifier = modifier,
            onBack = { playing = null },
            onNewFree = { freeSeed = System.nanoTime() },
        )
        return
    }
    if (kind != null) {
        val daily = freeSeed == 0L
        BackHandler { playing = null }
        GamePlay(
            kind = kind,
            seed = if (daily) dailySeed(vm.today(), kind) else freeSeed,
            daily = daily,
            vm = vm,
            appVm = appVm,
            modifier = modifier,
            onBack = { playing = null },
            onNewFree = { freeSeed = System.nanoTime() xor kind.ordinal.toLong() },
        )
        return
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Oyunlar") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GameColor,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val others = appVm.members.filter { it.id != appVm.memberId }
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F2F1))) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Günün bulmacaları", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Her gün yeni; eşinizle aynı bulmacayı çözersiniz. Süreler karşılaştırılır, ipucu başına +30 sn sayılır.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("🔥 Seriniz: ${vm.myStreak()} gün", fontWeight = FontWeight.SemiBold)
                    others.forEach { m -> Text("${m.name}: ${vm.streakOf(m.id)} gün", style = MaterialTheme.typography.bodySmall) }
                }
            }
            GameKind.entries.forEach { k ->
                val todays = vm.todaysResults(k)
                val mine = todays.firstOrNull { it.memberId == appVm.memberId }
                Card(Modifier.fillMaxWidth().clickable { freeSeed = 0L; playing = k.key }) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(k.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(k.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                if (mine != null) resultLabel(mine) else "Oyna",
                                color = if (mine != null) GameColor else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (todays.isNotEmpty()) {
                            HorizontalDivider(Modifier.padding(vertical = 6.dp))
                            todays.forEachIndexed { i, r ->
                                Text(
                                    (if (i == 0 && todays.size > 1) "🏆 " else "") +
                                        "${if (r.memberId == appVm.memberId) "Siz" else appVm.memberName(r.memberId)}: " +
                                        resultDetail(r),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        TextButton(onClick = { freeSeed = System.nanoTime(); playing = k.key }) {
                            Text(if (k == GameKind.WORD) "Serbest oyna (yeni kelime)" else "Serbest oyna (yeni bulmaca)")
                        }
                    }
                }
            }
            Text("Karşılıklı oyunlar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp))
            val turns = vm.c4MyTurnCount()
            Card(
                Modifier.fillMaxWidth().clickable { playing = C4_KEY },
                colors = CardDefaults.cardColors(containerColor = if (turns > 0) Color(0xFFFFF3E0) else MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Dört Taş", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Dört taşı yan yana diz · eşinle ya da bilgisayara karşı",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        if (turns > 0) "Sıra sizde ($turns)" else "Oyna",
                        color = if (turns > 0) Color(0xFFE65100) else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun GamePlay(
    kind: GameKind,
    seed: Long,
    daily: Boolean,
    vm: GamesViewModel,
    appVm: AppViewModel,
    modifier: Modifier,
    onBack: () -> Unit,
    onNewFree: () -> Unit,
) {
    val already = if (daily) vm.resultOf(kind, vm.today(), appVm.memberId) else null
    // Bulmaca tohumdan üretilir (birkaç milisaniye).
    val puzzle: Any = remember(kind, seed) {
        when (kind) {
            GameKind.CROWNS -> CrownsPuzzle.generate(seed)
            GameKind.TRAIL -> TrailPuzzle.generate(seed)
            GameKind.SUNMOON -> SunMoonPuzzle.generate(seed)
            GameKind.SUDOKU -> SudokuPuzzle.generate(seed)
            GameKind.SUDOKU9 -> SudokuPuzzle.generate(seed, 9)
            GameKind.WORD -> Unit // Kelime oyunu kendi ekranında (WordPlay) oynanır.
        }
    }
    var seconds by remember(seed) { mutableIntStateOf(0) }
    var hints by remember(seed) { mutableIntStateOf(0) }
    var hintTick by remember(seed) { mutableIntStateOf(0) }
    var resetTick by remember(seed) { mutableIntStateOf(0) }
    var solved by remember(seed) { mutableStateOf(false) }
    var showWin by remember(seed) { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { resumed = false }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumed = true }

    LaunchedEffect(seed, solved, resumed) {
        while (!solved && resumed) {
            delay(1000)
            seconds++
        }
    }

    fun onSolved() {
        if (solved) return
        solved = true
        showWin = true
        if (daily && already == null) vm.saveDaily(kind, seconds, hints)
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(kind.title)
                        Text(if (daily) "Günün bulmacası" else "Serbest oyun", style = MaterialTheme.typography.bodySmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri") }
                },
                actions = {
                    IconButton(onClick = { if (!solved) resetTick++ }) { Icon(Icons.Filled.Refresh, contentDescription = "Baştan başla") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GameColor,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⏱ ${formatSeconds(seconds)}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (hints > 0) Text("$hints ipucu  ", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(enabled = !solved, onClick = { hints++; hintTick++ }) { Text("İpucu") }
            }
            if (already != null) {
                Text(
                    "Bugünkü bulmacayı ${formatSeconds(already.seconds)} sürede çözdünüz. Yeniden oynayabilirsiniz ama süre kaydedilmez.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when (puzzle) {
                is CrownsPuzzle -> CrownsBoard(puzzle, hintTick, resetTick, solved, ::onSolved)
                is TrailPuzzle -> TrailBoard(puzzle, hintTick, resetTick, solved, ::onSolved)
                is SunMoonPuzzle -> SunMoonBoard(puzzle, hintTick, resetTick, solved, ::onSolved)
                is SudokuPuzzle -> SudokuBoard(puzzle, hintTick, resetTick, solved, ::onSolved)
            }
            if (solved) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onNewFree) { Text("Yeni bulmaca") }
                    OutlinedButton(onClick = onBack) { Text("Bulmacalar") }
                }
            }
            Text(rules.getValue(kind), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (showWin) {
        val others = if (daily) vm.todaysResults(kind).filter { it.memberId != appVm.memberId } else emptyList()
        AlertDialog(
            onDismissRequest = { showWin = false },
            title = { Text("Tebrikler! 🎉") },
            text = {
                Column {
                    Text("Süre: ${formatSeconds(seconds)}" + if (hints > 0) " · $hints ipucu" else "", fontWeight = FontWeight.SemiBold)
                    if (daily && already == null) {
                        Text("Seri: ${maxOf(vm.myStreak(), 1)} gün", style = MaterialTheme.typography.bodyMedium)
                    }
                    others.forEach { r ->
                        val myScore = seconds + hints * 30
                        val theirs = r.seconds + r.hints * 30
                        Text(
                            "${appVm.memberName(r.memberId)}: ${formatSeconds(r.seconds)}" +
                                (if (r.hints > 0) " (${r.hints} ipucu)" else "") +
                                if (myScore < theirs) " – onu geçtiniz!" else if (myScore > theirs) " – bu sefer o önde" else " – berabere",
                        )
                    }
                    if (daily && others.isEmpty() && appVm.members.size > 1) {
                        Text("Eşiniz henüz çözmedi; çözünce süresi burada görünür.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showWin = false }) { Text("Tamam") } },
        )
    }
}

/** Bugün ekranındaki "Günün bulmacaları" satırı için kısa özet. */
@Composable
fun DailyGamesSummary(appVm: AppViewModel, onOpen: () -> Unit) {
    val vm: GamesViewModel = viewModel()
    LaunchedEffect(appVm.familyCode, appVm.memberId) { vm.attach(appVm.familyCode, appVm.memberId) }
    val today = vm.today()
    val done = GameKind.entries.count { vm.resultOf(it, today, appVm.memberId) != null }
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F2F1)),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🧩 Günün bulmacaları", fontWeight = FontWeight.Bold)
                Text(
                    GameKind.entries.joinToString("  ") { k ->
                        (if (vm.resultOf(k, today, appVm.memberId) != null) "✓ " else "") + k.title
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                val turns = vm.c4MyTurnCount()
                if (turns > 0) {
                    Text("🔴 Dört Taş: sıra sizde ($turns)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Color(0xFFE65100))
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                if (done == GameKind.entries.size) "Bitti 🔥${vm.myStreak()}" else "$done/${GameKind.entries.size}",
                color = GameColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
