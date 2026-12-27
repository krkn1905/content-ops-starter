package com.yapilacaklar.app.ui

import androidx.compose.foundation.layout.Arrangement
import com.yapilacaklar.app.ui.theme.AppPalette
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yapilacaklar.app.data.DAY_MS
import com.yapilacaklar.app.data.MealSlot
import com.yapilacaklar.app.data.Task
import com.yapilacaklar.app.data.formatMoney
import com.yapilacaklar.app.data.mealId
import com.yapilacaklar.app.data.startOfDay
import com.yapilacaklar.app.ui.oyun.DailyGamesSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val longDay = SimpleDateFormat("d MMMM yyyy, EEEE", Locale.forLanguageTag("tr-TR"))
private val shortDay = SimpleDateFormat("d MMM EEE", Locale.forLanguageTag("tr-TR"))

/** Günün özeti: geciken ve bugünkü işler, yaklaşan ödemeler, bugünün yemekleri, alışveriş. */
@Composable
fun TodayView(vm: AppViewModel, onlyMine: Boolean, onEdit: (Task) -> Unit, onDelete: (Task) -> Unit, onOpenGames: () -> Unit) {
    val now = System.currentTimeMillis()
    val today = startOfDay(now)
    val tomorrow = today + DAY_MS
    val dayAfter = tomorrow + DAY_MS
    val mine = vm.tasks.filter { !onlyMine || it.isFor(vm.memberId) }
    val overdue = mine.filter { !it.done && it.dueAt != null && it.dueAt < today }
    val todays = mine.filter { it.dueAt != null && it.dueAt >= today && it.dueAt < tomorrow }
    val tomorrows = mine.filter { !it.done && it.dueAt != null && it.dueAt >= tomorrow && it.dueAt < dayAfter }
    val undated = mine.count { !it.done && it.dueAt == null }
    val dueSoon = vm.installments.filter { !it.paid && it.dueDate != null && it.dueDate < today + 8 * DAY_MS }
        .sortedBy { it.dueDate }
    val meals = MealSlot.entries.mapNotNull { slot -> vm.meals[mealId(today, slot)]?.let { slot to vm.mealTitle(it) } }
    val toBuy = vm.shopping.count { !it.bought }

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            TodayHero(
                name = vm.memberName(vm.memberId),
                now = now,
                open = todays.count { !it.done },
                overdue = overdue.size,
                tomorrow = tomorrows.size,
                toBuy = toBuy,
                meals = meals.joinToString(" · ") { (slot, t) -> "${slot.label.lowercase()} $t" },
            )
        }

        item { DailyGamesSummary(vm, onOpenGames) }

        if (overdue.isNotEmpty()) {
            item { Section("Gecikenler", MaterialTheme.colorScheme.error) }
            items(overdue, key = { "o" + it.id }) { TaskRow(vm, it, onEdit, onDelete) }
        }
        item { Section("Bugün") }
        if (todays.isEmpty()) {
            item { Hint("Bugüne tarihli iş yok. + ya da mikrofon düğmesiyle ekleyebilirsiniz.") }
        }
        items(todays, key = { "t" + it.id }) { TaskRow(vm, it, onEdit, onDelete) }

        if (tomorrows.isNotEmpty()) {
            item { Section("Yarın") }
            items(tomorrows, key = { "y" + it.id }) { TaskRow(vm, it, onEdit, onDelete) }
        }

        if (dueSoon.isNotEmpty()) {
            item { Section("Yaklaşan borç ödemeleri (7 gün)") }
            items(dueSoon, key = { "i" + it.id }) { inst ->
                val late = inst.isOverdue(now)
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(inst.title.ifBlank { inst.creditor }, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${shortDay.format(Date(inst.dueDate!!))} · ${inst.creditor}" +
                                    if (inst.count > 1) " · ${inst.no}/${inst.count}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            formatMoney(inst.amount),
                            fontWeight = FontWeight.Bold,
                            color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (undated > 0) {
            item { Hint("Tarihsiz $undated iş daha var (Tüm işler sekmesinde).") }
        }
    }
}

@Composable
private fun TaskRow(vm: AppViewModel, task: Task, onEdit: (Task) -> Unit, onDelete: (Task) -> Unit) {
    TaskCard(
        task = task,
        category = vm.categoryOf(task),
        assigneeName = vm.memberName(task.assignee),
        mine = task.assignee == vm.memberId,
        onToggle = { vm.toggleDone(task) },
        onClick = { onEdit(task) },
        onDelete = { onDelete(task) },
    )
}

@Composable
private fun Section(text: String, color: Color? = null) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = color ?: MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp),
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp),
    )
}

/** Bugün ekranının renkli üst kartı: selam, tarih ve günün sayıları. */
@Composable
internal fun TodayHero(name: String, now: Long, open: Int, overdue: Int, tomorrow: Int, toBuy: Int, meals: String) {
    val hour = java.util.Calendar.getInstance().apply { timeInMillis = now }.get(java.util.Calendar.HOUR_OF_DAY)
    val hello = when (hour) {
        in 5..11 -> "Günaydın"
        in 12..17 -> "İyi günler"
        in 18..22 -> "İyi akşamlar"
        else -> "İyi geceler"
    }
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(AppPalette.HeroGradient)
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(longDay.format(Date(now)), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
            Text(
                if (name.isNotBlank()) "$hello, $name" else hello,
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                when {
                    open == 0 && overdue == 0 -> "Bugün için bekleyen iş yok, keyfini çıkarın."
                    open == 0 -> "Bugünlük iş yok ama geciken işler var."
                    else -> "Bugün $open iş sizi bekliyor."
                },
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroStat("Bugün", open, Modifier.weight(1f))
                HeroStat("Geciken", overdue, Modifier.weight(1f))
                HeroStat("Yarın", tomorrow, Modifier.weight(1f))
                HeroStat("Alınacak", toBuy, Modifier.weight(1f))
            }
            if (meals.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text("🍽  $meals", color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: Int, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.18f)).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value.toString(), color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text(label, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
    }
}
