package com.yapilacaklar.app.ui.insaat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yapilacaklar.app.data.PayMethod
import com.yapilacaklar.app.data.formatMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val monthFmt = SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("tr-TR"))
private val monthKey = SimpleDateFormat("yyyy-MM", Locale.US)

/** İnşaatın genel tablosu: harcanan, ödenen, kalan borç, tahmini kalan, dağılımlar. */
@Composable
internal fun BuildSummary(vm: BuildViewModel) {
    val now = System.currentTimeMillis()
    val statuses = vm.purchases.associate { it.id to vm.statusOf(it) }
    val bought = vm.purchases.sumOf { it.total }
    val paid = statuses.values.sumOf { it.paid }
    val debt = statuses.values.sumOf { it.debtRemaining }
    val unplanned = statuses.values.sumOf { it.unplanned }
    val purchasedItems = vm.purchases.map { it.itemId }.toSet()
    val notBought = vm.items.filter { it.id !in purchasedItems }
    val estimate = notBought.sumOf { vm.bestQuote(it)?.total(it.quantity) ?: 0.0 }
    val noQuote = notBought.count { vm.quotesOf(it.id).isEmpty() }
    val overdue = vm.installments.filter { it.isOverdue(now) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (vm.items.isEmpty()) {
            Text(
                "Henüz kalem yok. Kalem, teklif ve satın almaları girdikçe burada toplam tablo oluşur.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        SummaryCard("Genel durum") {
            SummaryLine("Satın alınan toplam", bought, bold = true)
            SummaryLine("Ödenen", paid, color = GoodGreen)
            SummaryLine("Ödenmemiş toplam", debt + unplanned, color = if (debt + unplanned > 0.005) MaterialTheme.colorScheme.error else null)
            if (unplanned > 0.005) {
                SummaryLine("  vadeli borçlar", debt)
                SummaryLine("  açık hesap (ödemesi girilmemiş)", unplanned, color = Color(0xFFE65100))
            }
            if (bought > 0) {
                Spacer(Modifier.size(6.dp))
                LinearProgressIndicator(
                    progress = { (paid / bought).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = GoodGreen,
                )
                Text(
                    "Ödenen oranı: %${Math.round(paid / bought * 100)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SummaryLine("Alınacak kalemler (en ucuz teklifle)", estimate)
            SummaryLine("Tahmini toplam maliyet", bought + estimate, bold = true)
            Text(
                "${vm.items.size} kalemin ${purchasedItems.size} tanesi satın alındı." +
                    if (noQuote > 0) " $noQuote kalemin teklifi yok, tahmine dahil değil." else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (overdue.isNotEmpty()) {
                Text(
                    "${overdue.size} vadesi geçmiş ödeme var: ${formatMoney(overdue.sumOf { it.amount })}",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        // Kategoriye göre (satın alma + tahmini kalan)
        val itemCat = vm.items.associate { it.id to it.category.ifBlank { "Diğer" } }
        val byCat = (vm.purchases.groupBy { itemCat[it.itemId] ?: "Diğer" }.mapValues { (_, l) -> l.sumOf { it.total } })
        val estByCat = notBought.groupBy { it.category.ifBlank { "Diğer" } }
            .mapValues { (_, l) -> l.sumOf { vm.bestQuote(it)?.total(it.quantity) ?: 0.0 } }
        val cats = (byCat.keys + estByCat.keys).distinct()
            .sortedByDescending { (byCat[it] ?: 0.0) + (estByCat[it] ?: 0.0) }
        val maxCat = cats.maxOfOrNull { (byCat[it] ?: 0.0) + (estByCat[it] ?: 0.0) } ?: 0.0
        if (cats.isNotEmpty() && maxCat > 0) {
            SummaryCard("Kategorilere göre") {
                cats.forEach { c ->
                    val b = byCat[c] ?: 0.0
                    val e = estByCat[c] ?: 0.0
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(c, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Text(formatMoney(b + e), fontWeight = FontWeight.SemiBold)
                    }
                    LinearProgressIndicator(
                        progress = { ((b + e) / maxCat).toFloat() },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        color = BuildBrown,
                    )
                    Text(
                        "Alınan ${formatMoney(b)}" + if (e > 0) " · alınacak ~${formatMoney(e)}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Ödeme yöntemine göre
        if (vm.payments.isNotEmpty()) {
            SummaryCard("Ödeme şekline göre") {
                PayMethod.entries.forEach { m ->
                    val sum = vm.payments.filter { it.method == m }.sumOf { it.amount }
                    if (sum > 0) SummaryLine(m.label, sum)
                }
            }
        }

        // Aylara göre borç ödemeleri
        val unpaid = vm.installments.filter { !it.paid && it.dueDate != null }.sortedBy { it.dueDate }
        if (unpaid.isNotEmpty()) {
            SummaryCard("Aylara göre ödenecek borçlar") {
                unpaid.groupBy { monthKey.format(Date(it.dueDate!!)) }.forEach { (_, list) ->
                    val late = list.any { it.isOverdue(now) }
                    SummaryLine(
                        monthFmt.format(Date(list.first().dueDate!!)) + " (${list.size})",
                        list.sumOf { it.amount },
                        color = if (late) MaterialTheme.colorScheme.error else null,
                    )
                }
                val noDate = vm.installments.filter { !it.paid && it.dueDate == null }
                if (noDate.isNotEmpty()) SummaryLine("Vadesiz (elden)", noDate.sumOf { it.amount })
            }
        }

        // Firmalara göre
        if (vm.purchases.isNotEmpty()) {
            SummaryCard("Firmalara göre alışveriş") {
                vm.purchases.groupBy { it.supplier.ifBlank { "Belirtilmemiş" } }
                    .mapValues { (_, l) -> l.sumOf { it.total } }
                    .entries.sortedByDescending { it.value }
                    .forEach { (supplier, sum) -> SummaryLine(supplier, sum) }
            }
        }
        Spacer(Modifier.size(24.dp))
    }
}

@Composable
private fun SummaryCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.size(6.dp))
            content()
        }
    }
}
