@file:OptIn(ExperimentalMaterial3Api::class)

package com.yapilacaklar.app.ui.oyun

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.yapilacaklar.app.data.games.GameKind
import com.yapilacaklar.app.data.games.Words
import com.yapilacaklar.app.data.games.formatSeconds
import com.yapilacaklar.app.ui.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val Green = Color(0xFF43A047)
private val Yellow = Color(0xFFF9A825)
private val Gray = Color(0xFF8D8D8D)
private val WordColor = Color(0xFF00796B)

/** Geçerli kelimeler (uygulama içindeki listeden bir kez okunur). */
object WordDict {
    @Volatile
    private var words: Set<String>? = null

    fun load(context: Context): Set<String> = words ?: synchronized(this) {
        words ?: context.assets.open("kelimeler5.txt").bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.map { it.trim() }.filter { it.isNotEmpty() }.toHashSet()
        }.also { words = it }
    }
}

/** Günlük oyunun denemeleri telefonda saklanır; sekme değişse de kaybolmaz. */
private class WordSave(context: Context, private val day: String) {
    private val sp = context.getSharedPreferences("oyunlar", Context.MODE_PRIVATE)
    fun guesses(): List<String> = sp.getString("kelime_$day", "")!!.split(',').filter { it.length == Words.LENGTH }
    fun seconds(): Int = sp.getInt("kelime_${day}_sn", 0)
    fun save(guesses: List<String>, seconds: Int) {
        sp.edit().putString("kelime_$day", guesses.joinToString(",")).putInt("kelime_${day}_sn", seconds).apply()
    }
}

@Composable
fun WordPlay(
    vm: GamesViewModel,
    appVm: AppViewModel,
    daily: Boolean,
    seed: Long,
    modifier: Modifier,
    onBack: () -> Unit,
    onNewFree: () -> Unit,
) {
    val context = LocalContext.current
    val day = vm.today()
    val answer = remember(daily, seed, day) { if (daily) Words.dailyAnswer(day) else Words.randomAnswer(seed) }
    val save = remember(daily, day) { if (daily) WordSave(context, day) else null }
    val guesses = remember(answer) { mutableStateListOf<String>().apply { save?.let { addAll(it.guesses()) } } }
    var current by remember(answer) { mutableStateOf("") }
    var message by remember(answer) { mutableStateOf<String?>(null) }
    var seconds by remember(answer) { mutableIntStateOf(save?.seconds() ?: 0) }
    var showEnd by remember(answer) { mutableStateOf(false) }
    var dict by remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(Unit) { dict = withContext(Dispatchers.IO) { WordDict.load(context) } }

    val won = guesses.lastOrNull() == answer
    val over = won || guesses.size >= Words.TRIES
    val already = if (daily) vm.resultOf(GameKind.WORD, day, appVm.memberId) else null

    var resumed by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { resumed = false }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumed = true }
    LaunchedEffect(answer, over, resumed) {
        while (!over && resumed) {
            delay(1000)
            seconds++
            if (seconds % 5 == 0) save?.save(guesses, seconds)
        }
    }

    fun submit() {
        if (over) return
        val d = dict ?: return
        when {
            current.length < Words.LENGTH -> message = "Kelime 5 harfli olmalı"
            current !in d -> message = "\"${Words.upper(current)}\" listede yok"
            current in guesses -> message = "Bu kelimeyi zaten denediniz"
            else -> {
                guesses += current
                current = ""
                message = null
                save?.save(guesses, seconds)
                val finished = guesses.last() == answer || guesses.size >= Words.TRIES
                if (finished) {
                    showEnd = true
                    if (daily && already == null) {
                        val ok = guesses.last() == answer
                        vm.saveDaily(GameKind.WORD, seconds, 0, moves = guesses.size, failed = !ok)
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Kelime")
                        Text(if (daily) "Günün kelimesi" else "Serbest oyun", style = MaterialTheme.typography.bodySmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = WordColor,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("⏱ ${formatSeconds(seconds)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${guesses.size}/${Words.TRIES}", style = MaterialTheme.typography.titleMedium)
            }
            if (already != null && guesses.isEmpty()) {
                Text(
                    if (already.failed) "Bugünün kelimesini bulamamıştınız." else "Bugünün kelimesini ${already.moves}. denemede buldunuz.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            // Izgara
            Column(Modifier.widthIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until Words.TRIES) {
                    val word = guesses.getOrNull(row) ?: if (row == guesses.size && !over) current else ""
                    val scored = row < guesses.size
                    val s = if (scored) Words.score(word, answer) else null
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (i in 0 until Words.LENGTH) {
                            val ch = word.getOrNull(i)
                            val bg = when (s?.get(i)) {
                                Words.CORRECT -> Green
                                Words.PRESENT -> Yellow
                                Words.ABSENT -> Gray
                                else -> Color.Transparent
                            }
                            Box(
                                Modifier.weight(1f).aspectRatio(1f)
                                    .background(bg, RoundedCornerShape(6.dp))
                                    .border(
                                        2.dp,
                                        if (s != null) bg else if (ch != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(6.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (ch != null) {
                                    Text(
                                        Words.upper(ch.toString()),
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (s != null) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Text(
                message ?: when {
                    won -> "Tebrikler, buldunuz! 🎉"
                    over -> "Kelime: ${Words.upper(answer)}"
                    dict == null -> "Kelimeler yükleniyor…"
                    else -> " "
                },
                fontWeight = FontWeight.SemiBold,
                color = if (message != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Keyboard(
                states = Words.keyStates(guesses, answer),
                enabled = !over && dict != null,
                onKey = { k ->
                    message = null
                    if (current.length < Words.LENGTH) current += k
                },
                onDelete = { message = null; current = current.dropLast(1) },
                onEnter = ::submit,
            )
            if (over) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { shareWord(context, daily, day, guesses, answer, won) }) { Text("Paylaş") }
                    OutlinedButton(onClick = onNewFree) { Text("Yeni kelime") }
                }
            }
            Text(
                "5 harfli kelimeyi 6 denemede bulun. Her denemeden sonra harfler renklenir: " +
                    "yeşil doğru yerde, sarı kelimede var ama başka yerde, gri kelimede yok. " +
                    "Denemeler sözlükteki kelimelerden olmalı (çekim eki almamış hâlleri).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showEnd) {
        val others = if (daily) vm.todaysResults(GameKind.WORD).filter { it.memberId != appVm.memberId } else emptyList()
        AlertDialog(
            onDismissRequest = { showEnd = false },
            title = { Text(if (won) "Buldunuz! 🎉" else "Bu sefer olmadı") },
            text = {
                Column {
                    Text(
                        if (won) "${guesses.size}/${Words.TRIES} deneme · ${formatSeconds(seconds)}" else "Kelime: ${Words.upper(answer)}",
                        fontWeight = FontWeight.SemiBold,
                    )
                    others.forEach { r ->
                        Text(
                            "${appVm.memberName(r.memberId)}: " +
                                if (r.failed) "bulamadı" else "${r.moves}/${Words.TRIES} deneme · ${formatSeconds(r.seconds)}",
                        )
                    }
                    if (daily && others.isEmpty() && appVm.members.size > 1) {
                        Text("Eşiniz henüz oynamadı; oynayınca sonucu burada görünür.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showEnd = false }) { Text("Tamam") } },
        )
    }
}

@Composable
private fun Keyboard(
    states: Map<Char, Int>,
    enabled: Boolean,
    onKey: (Char) -> Unit,
    onDelete: () -> Unit,
    onEnter: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Words.KEY_ROWS.forEachIndexed { i, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (i == 2) Key("GİR", 1.6f, null, enabled, onEnter)
                row.forEach { ch -> Key(Words.upper(ch.toString()), 1f, states[ch], enabled) { onKey(ch) } }
                if (i == 2) Key("SİL", 1.6f, null, enabled, onDelete)
            }
        }
    }
}

@Composable
private fun RowScope.Key(label: String, weight: Float, state: Int?, enabled: Boolean, onClick: () -> Unit) {
    val bg = when (state) {
        Words.CORRECT -> Green
        Words.PRESENT -> Yellow
        Words.ABSENT -> Gray
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Box(
        Modifier.weight(weight).height(48.dp)
            .background(bg, RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = if (label.length > 1) 12.sp else 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = if (state != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun shareWord(context: Context, daily: Boolean, day: String, guesses: List<String>, answer: String, won: Boolean) {
    val head = "Ajanda+ Kelime " + (if (daily) day.substring(8, 10) + "." + day.substring(5, 7) + " " else "") +
        (if (won) "${guesses.size}/${Words.TRIES}" else "X/${Words.TRIES}")
    val text = head + "\n" + Words.shareGrid(guesses, answer)
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Sonucu paylaş"))
}
