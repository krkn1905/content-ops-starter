package com.yapilacaklar.app.ui

import androidx.compose.foundation.layout.Arrangement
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
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(longDay.format(Date(now)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val open = todays.count { !it.done }
                    Text(
                        buildString {
                            append(if (open == 0) "Bugün için bekleyen iş yok" else "Bugün $open iş var")
                            if (overdue.isNotEmpty()) append(" · ${overdue.size} geciken")
                            if (tomorrows.isNotEmpty()) append(" · yarın ${tomorrows.size}")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (meals.isNotEmpty()) {
                        Text(
                            "Yemek: " + meals.joinToString(" · ") { (slot, t) -> "${slot.label.lowercase()} $t" },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (toBuy > 0) Text("Alışveriş listesinde $toBuy ürün var", style = MaterialTheme.typography.bodyMedium)
                }
            }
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
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = color ?: MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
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
