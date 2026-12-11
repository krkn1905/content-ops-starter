@file:OptIn(ExperimentalMaterial3Api::class)

package com.yapilacaklar.app.ui.insaat

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yapilacaklar.app.data.BuildItem
import com.yapilacaklar.app.data.DebtType
import com.yapilacaklar.app.data.Installment
import com.yapilacaklar.app.data.PayMethod
import com.yapilacaklar.app.data.Payment
import com.yapilacaklar.app.data.Purchase
import com.yapilacaklar.app.data.PurchaseStatus
import com.yapilacaklar.app.data.Quote
import com.yapilacaklar.app.data.editableNumber
import com.yapilacaklar.app.data.formatMoney
import com.yapilacaklar.app.data.formatNumber
import com.yapilacaklar.app.data.parseNumber
import com.yapilacaklar.app.data.splitInstallments
import com.yapilacaklar.app.data.startOfDay
import com.yapilacaklar.app.ui.AppViewModel
import com.yapilacaklar.app.ui.PhotoStrip
import java.util.Calendar

internal val BuildBrown = Color(0xFF6D4C41)

/** Tarih seçici açar; seçilen günün başlangıcını (00:00) döndürür. */
internal fun pickDay(context: android.content.Context, initial: Long?, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance()
    if (initial != null) cal.timeInMillis = initial
    DatePickerDialog(context, { _, y, m, d ->
        onPicked(Calendar.getInstance().apply {
            set(y, m, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis)
    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
}

// =====================================================================
// Satın almalar listesi
// =====================================================================

@Composable
internal fun PurchaseList(vm: BuildViewModel, onOpen: (String) -> Unit) {
    if (vm.purchases.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                "Henüz satın alma yok.\n\nKalemler bölümünde bir kalemi açıp beğendiğiniz teklifte \"Satın aldım\" düğmesine dokunun.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    val statuses = vm.purchases.associate { it.id to vm.statusOf(it) }
    val total = statuses.values.sumOf { it.total }
    val paid = statuses.values.sumOf { it.paid }
    val debt = statuses.values.sumOf { it.debtRemaining }
    val unplanned = statuses.values.sumOf { it.unplanned }

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(Modifier.padding(16.dp)) {
                    SummaryLine("Toplam satın alma", total, bold = true)
                    SummaryLine("Ödenen", paid, color = GoodGreen)
                    SummaryLine("Kalan borç", debt, color = if (debt > 0) MaterialTheme.colorScheme.error else null)
                    if (unplanned > 0.005) SummaryLine("Ödenmemiş (açık hesap)", unplanned, color = Color(0xFFE65100))
                }
            }
        }
        items(vm.purchases, key = { it.id }) { p ->
            PurchaseCard(p, vm.itemName(p.itemId), statuses.getValue(p.id), onClick = { onOpen(p.id) })
        }
    }
}

@Composable
internal fun SummaryLine(label: String, amount: Double, bold: Boolean = false, color: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(
            formatMoney(amount),
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = color ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun PurchaseCard(p: Purchase, itemName: String, st: PurchaseStatus, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(itemName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${p.supplier} · ${formatDate(p.date)}" + if (p.delivered) " · teslim alındı" else " · teslim bekleniyor",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(formatMoney(p.total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.size(6.dp))
            LinearProgressIndicator(
                progress = { if (st.total > 0) (st.paid / st.total).toFloat().coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth(),
                color = GoodGreen,
            )
            Spacer(Modifier.size(4.dp))
            Text(
                when {
                    st.fullyPaid -> "Tamamı ödendi"
                    else -> buildString {
                        append("Ödenen ").append(formatMoney(st.paid))
                        if (st.debtRemaining > 0) append(" · Borç ").append(formatMoney(st.debtRemaining))
                        if (st.unplanned > 0.005) append(" · Ödenmemiş ").append(formatMoney(st.unplanned))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (st.fullyPaid) GoodGreen
                else if (st.unplanned > 0.005) Color(0xFFE65100)
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// =====================================================================
// Borçlar listesi (ödenmemiş vadeler)
// =====================================================================

@Composable
internal fun DebtList(vm: BuildViewModel, onOpenPurchase: (String) -> Unit) {
    var showPaid by rememberSaveable { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val unpaid = vm.installments.filter { !it.paid }
    val list = if (showPaid) vm.installments.sortedByDescending { it.paidDate ?: 0L }.filter { it.paid } else unpaid
    val overdue = unpaid.filter { it.isOverdue(now) }
    val monthEnd = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
    }.timeInMillis
    val thisMonth = unpaid.filter { it.dueDate != null && it.dueDate <= monthEnd }
    // Ödemesi (nakit ya da borç olarak) henüz girilmemiş kalan tutarlar: açık hesap.
    val open = vm.purchases.map { it to vm.statusOf(it) }.filter { it.second.unplanned > 0.005 }
    val openTotal = open.sumOf { it.second.unplanned }

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(Modifier.padding(16.dp)) {
                    SummaryLine("Toplam ödenmemiş", unpaid.sumOf { it.amount } + openTotal, bold = true)
                    if (openTotal > 0.005) {
                        SummaryLine("Vadesi belli borçlar", unpaid.sumOf { it.amount })
                        SummaryLine("Açık hesap (ödemesi girilmemiş)", openTotal, color = Color(0xFFE65100))
                    }
                    SummaryLine("Bu ay ödenecek (gecikenler dahil)", thisMonth.sumOf { it.amount })
                    if (overdue.isNotEmpty()) {
                        SummaryLine("Geciken (${overdue.size} ödeme)", overdue.sumOf { it.amount }, color = MaterialTheme.colorScheme.error)
                    }
                    Text(
                        "Vadeden 3 gün önce ve vade günü saat 10:00'da bildirim gelir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        if (open.isNotEmpty() && !showPaid) {
            item {
                Text(
                    "Açık hesap",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
                Text(
                    "Satın alma tutarının ödenmemiş kısmı. Ödedikçe ya da vadesini öğrendikçe satın almaya girip " +
                        "\"Ödeme ekle\" ile nakit veya borç (taksit, çek, vadeli…) olarak girin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            items(open, key = { "acik" + it.first.id }) { (p, st) ->
                Card(Modifier.fillMaxWidth().clickable { onOpenPurchase(p.id) }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(vm.itemName(p.itemId), fontWeight = FontWeight.SemiBold)
                            Text(
                                "${p.supplier} · ${formatDate(p.date)} · toplam ${formatMoney(p.total)}, ödenen ${formatMoney(st.paid)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(formatMoney(st.unplanned), fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                    }
                }
            }
            item {
                Text(
                    "Vadeli borçlar",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !showPaid, onClick = { showPaid = false }, label = { Text("Ödenecekler (${unpaid.size})") })
                FilterChip(selected = showPaid, onClick = { showPaid = true }, label = { Text("Ödenmişler") })
            }
        }
        if (list.isEmpty()) {
            item {
                Text(
                    if (showPaid) "Henüz ödenmiş borç yok." else "Vadesi girilmiş borç yok.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
        items(list, key = { it.id }) { inst ->
            InstallmentRow(
                inst = inst,
                subtitle = inst.title,
                onToggle = { vm.setInstallmentPaid(inst, !inst.paid) },
                onClick = { onOpenPurchase(inst.purchaseId) },
                card = true,
            )
        }
    }
}

@Composable
internal fun InstallmentRow(
    inst: Installment,
    subtitle: String,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    card: Boolean,
) {
    val overdue = inst.isOverdue()
    val content: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = inst.paid, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f)) {
                Text(
                    buildString {
                        append(inst.creditor.ifBlank { inst.debtType.label })
                        if (inst.count > 1) append(" · ${inst.no}/${inst.count}")
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (inst.paid) TextDecoration.LineThrough else null,
                )
                Text(
                    buildString {
                        append(inst.dueDate?.let { "Vade: " + formatDate(it) } ?: "Vade tarihi yok")
                        if (overdue) append(" (gecikti)")
                        if (inst.paid && inst.paidDate != null) append(" · Ödendi: ").append(formatDate(inst.paidDate))
                        if (subtitle.isNotBlank()) append(" · ").append(subtitle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                formatMoney(inst.amount),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (inst.paid) GoodGreen else if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
    if (card) Card(Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(1.dp)) { content() } else content()
}

// =====================================================================
// Satın alma ayrıntısı
// =====================================================================

@Composable
internal fun PurchaseDetail(
    vm: BuildViewModel,
    appVm: AppViewModel,
    purchase: Purchase,
    modifier: Modifier,
    onBack: () -> Unit,
) {
    val st = vm.statusOf(purchase)
    val payments = vm.paymentsOf(purchase.id)
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var addingPayment by remember { mutableStateOf(false) }
    var deletingPayment by remember { mutableStateOf<Payment?>(null) }
    var editingInst by remember { mutableStateOf<Installment?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(vm.itemName(purchase.itemId), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Satın alma · ${purchase.supplier}", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri") }
                },
                actions = {
                    IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, contentDescription = "Düzenle") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Sil") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BuildBrown,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
            )
        },
        floatingActionButton = {
            if (st.unplanned > 0.005) {
                ExtendedFloatingActionButton(
                    onClick = { addingPayment = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Ödeme ekle") },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(formatMoney(purchase.total), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${formatNumber(purchase.quantity)} ${purchase.unit} · ${formatDate(purchase.date)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (purchase.note.isNotBlank()) {
                            Text(purchase.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Teslim alındı", modifier = Modifier.weight(1f))
                            Switch(checked = purchase.delivered, onCheckedChange = { vm.setDelivered(purchase, it) })
                        }
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        SummaryLine("Ödenen", st.paid, color = GoodGreen)
                        SummaryLine("Kalan borç", st.debtRemaining, color = if (st.debtRemaining > 0) MaterialTheme.colorScheme.error else null)
                        if (st.unplanned > 0.005) {
                            SummaryLine("Ödenmemiş (açık hesap)", st.unplanned, color = Color(0xFFE65100))
                            Text(
                                "Bu tutarın nasıl ödendiğini (nakit, borç…) \"Ödeme ekle\" ile girin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else if (st.fullyPaid) {
                            Text("Tamamı ödendi ✓", color = GoodGreen, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            "Ekleyen: ${appVm.memberName(purchase.createdBy)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                        PhotoStrip(appVm.familyCode, appVm.memberId, purchase.id, "Fatura / irsaliye fotoğrafları")
                    }
                }
            }

            if (payments.isNotEmpty()) {
                item { Text("Ödemeler", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp, top = 8.dp)) }
            }
            items(payments, key = { it.id }) { pay ->
                Card(Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(1.dp)) {
                    Column(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (pay.method == PayMethod.DEBT) "Borç · ${pay.debtType?.label ?: ""}" else pay.method.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    buildString {
                                        if (pay.method == PayMethod.DEBT) {
                                            if (pay.creditor.isNotBlank()) append(pay.creditor).append(" · ")
                                            append("Kayıt: ").append(formatDate(pay.date))
                                        } else {
                                            append(formatDate(pay.date))
                                        }
                                        if (pay.note.isNotBlank()) append(" · ").append(pay.note)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(formatMoney(pay.amount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { deletingPayment = pay }) { Icon(Icons.Filled.Delete, contentDescription = "Ödemeyi sil") }
                        }
                        if (pay.method == PayMethod.DEBT) {
                            vm.installmentsOf(pay.id).forEach { inst ->
                                InstallmentRow(
                                    inst = inst,
                                    subtitle = "",
                                    onToggle = { vm.setInstallmentPaid(inst, !inst.paid) },
                                    onClick = { editingInst = inst },
                                    card = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (editing) {
        PurchaseDialog(
            initial = purchase,
            item = null,
            quote = null,
            onDismiss = { editing = false },
            onSave = { vm.savePurchase(it); editing = false },
        )
    }
    if (addingPayment) {
        PaymentDialog(
            purchase = purchase,
            suggested = st.unplanned,
            onDismiss = { addingPayment = false },
            onSave = { pay, plan -> vm.addPayment(pay, plan); addingPayment = false },
        )
    }
    editingInst?.let { inst ->
        InstallmentDialog(
            inst = inst,
            onDismiss = { editingInst = null },
            onSave = { vm.saveInstallment(it); editingInst = null },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Satın alma silinsin mi?") },
            text = { Text("Bu satın alma ve ona ait tüm ödeme ve borç kayıtları silinecek.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onBack(); vm.deletePurchase(purchase) }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Vazgeç") } },
        )
    }
    deletingPayment?.let { pay ->
        AlertDialog(
            onDismissRequest = { deletingPayment = null },
            title = { Text("Ödeme silinsin mi?") },
            text = {
                Text(
                    "${pay.method.label} · ${formatMoney(pay.amount)} silinecek." +
                        if (pay.method == PayMethod.DEBT) " Borcun tüm vadeleri de silinir." else ""
                )
            },
            confirmButton = { TextButton(onClick = { vm.deletePayment(pay); deletingPayment = null }) { Text("Sil") } },
            dismissButton = { TextButton(onClick = { deletingPayment = null }) { Text("Vazgeç") } },
        )
    }
}

// =====================================================================
// Pencereler
// =====================================================================

/** Yeni satın alma (tekliften ya da teklifsiz) veya mevcut satın almayı düzenleme. */
@Composable
internal fun PurchaseDialog(
    initial: Purchase?,
    item: BuildItem?,
    quote: Quote?,
    onDismiss: () -> Unit,
    onSave: (Purchase) -> Unit,
) {
    val context = LocalContext.current
    val qty0 = initial?.quantity ?: item?.quantity ?: 1.0
    var supplier by rememberSaveable { mutableStateOf(initial?.supplier ?: quote?.supplier ?: "") }
    var totalText by rememberSaveable {
        mutableStateOf(
            initial?.total?.let { editableNumber(it) }
                ?: quote?.let { editableNumber(Math.round(it.total(qty0) * 100) / 100.0) } ?: ""
        )
    }
    var qtyText by rememberSaveable { mutableStateOf(editableNumber(qty0)) }
    var date by rememberSaveable { mutableStateOf(initial?.date ?: startOfDay(System.currentTimeMillis())) }
    var delivered by rememberSaveable { mutableStateOf(initial?.delivered ?: false) }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    val total = parseNumber(totalText)
    val qty = parseNumber(qtyText)
    val unit = initial?.unit ?: item?.unit ?: ""

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Satın aldım" else "Satın almayı düzenle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (quote != null) {
                    Text(
                        "Teklif: ${quote.supplier} · ${formatMoney(quote.total(qty0))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(8.dp))
                }
                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = { Text("Firma / usta") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.size(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Miktar") },
                        singleLine = true,
                        isError = qty == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(120.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(unit, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = totalText,
                    onValueChange = { totalText = it },
                    label = { Text("Ödenecek toplam tutar (TL, KDV dahil)") },
                    singleLine = true,
                    isError = totalText.isNotBlank() && total == null,
                    supportingText = { Text("Pazarlık yaptıysanız son tutarı yazın") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                total?.let { Text("= ${formatMoney(it)}", style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = { pickDay(context, date) { date = it } }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Alış tarihi: ${formatDate(date)}")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Teslim alındı", modifier = Modifier.weight(1f))
                    Switch(checked = delivered, onCheckedChange = { delivered = it })
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Not (isteğe bağlı)") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = supplier.isNotBlank() && total != null && total > 0 && qty != null && qty > 0,
                onClick = {
                    val base = initial ?: Purchase(
                        itemId = item?.id ?: "",
                        quoteId = quote?.id,
                        supplier = "",
                        quantity = qty0,
                        unit = unit,
                        total = 0.0,
                    )
                    onSave(
                        base.copy(
                            supplier = supplier.trim(),
                            quantity = qty ?: qty0,
                            total = total ?: 0.0,
                            date = date,
                            delivered = delivered,
                            note = note.trim(),
                        )
                    )
                },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

/** Ödeme ekleme: peşin (nakit/havale/kart) ya da borç (taksitli, çek/senet, elden, vadeli). */
@Composable
internal fun PaymentDialog(
    purchase: Purchase,
    suggested: Double,
    onDismiss: () -> Unit,
    onSave: (Payment, List<Pair<Double, Long?>>) -> Unit,
) {
    val context = LocalContext.current
    val today = startOfDay(System.currentTimeMillis())
    var method by rememberSaveable { mutableStateOf(PayMethod.CASH) }
    var amountText by rememberSaveable { mutableStateOf(editableNumber(Math.round(suggested * 100) / 100.0)) }
    var date by rememberSaveable { mutableStateOf(today) }
    var debtType by rememberSaveable { mutableStateOf(DebtType.INSTALLMENT) }
    var creditor by rememberSaveable { mutableStateOf(if (method == PayMethod.DEBT) purchase.supplier else "") }
    var countText by rememberSaveable { mutableStateOf("6") }
    var firstDue by rememberSaveable {
        mutableStateOf<Long?>(Calendar.getInstance().apply { timeInMillis = today; add(Calendar.MONTH, 1) }.timeInMillis)
    }
    var note by rememberSaveable { mutableStateOf("") }

    val amount = parseNumber(amountText)
    val multi = debtType == DebtType.INSTALLMENT || debtType == DebtType.CHEQUE
    val count = if (method == PayMethod.DEBT && multi) countText.toIntOrNull()?.takeIf { it in 1..120 } else 1
    val plan = if (amount != null && count != null) splitInstallments(amount, count, firstDue) else emptyList()
    val tooMuch = amount != null && amount > suggested + 0.005

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ödeme ekle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Ödenmemiş tutar: ${formatMoney(suggested)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Nasıl ödendi?", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PayMethod.entries) { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = {
                                method = m
                                if (m == PayMethod.DEBT && creditor.isBlank()) creditor = purchase.supplier
                            },
                            label = { Text(m.label) },
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(if (method == PayMethod.DEBT) "Borç tutarı (TL)" else "Ödenen tutar (TL)") },
                    singleLine = true,
                    isError = amount == null || tooMuch,
                    supportingText = {
                        Text(
                            when {
                                tooMuch -> "Ödenmemiş tutardan fazla"
                                amount != null -> "= ${formatMoney(amount)}"
                                else -> ""
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (method != PayMethod.DEBT) {
                    OutlinedButton(onClick = { pickDay(context, date) { date = it } }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ödeme tarihi: ${formatDate(date)}")
                    }
                    if (method == PayMethod.CARD) {
                        Text(
                            "Kartla taksitli ödediyseniz ve takibini istiyorsanız \"Borç → Taksitli\" seçip alacaklıya bankayı yazın.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text("Borç türü", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DebtType.entries) { t ->
                            FilterChip(selected = debtType == t, onClick = { debtType = t }, label = { Text(t.label) })
                        }
                    }
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(
                        value = creditor,
                        onValueChange = { creditor = it },
                        label = { Text(if (debtType == DebtType.PERSONAL) "Kimden borç alındı?" else "Kime borçlusunuz? (firma, banka, kişi)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (multi) {
                        Spacer(Modifier.size(8.dp))
                        OutlinedTextField(
                            value = countText,
                            onValueChange = { countText = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text(if (debtType == DebtType.CHEQUE) "Kaç çek/senet? (ayda bir)" else "Taksit sayısı (aylık)") },
                            singleLine = true,
                            isError = count == null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(220.dp),
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { pickDay(context, firstDue ?: today) { firstDue = it } }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                (if (multi) "İlk vade: " else "Vade: ") + (firstDue?.let { formatDate(it) } ?: "belirsiz")
                            )
                        }
                        if (debtType == DebtType.PERSONAL && firstDue != null) {
                            TextButton(onClick = { firstDue = null }) { Text("Vadesiz") }
                        }
                    }
                    if (plan.isNotEmpty() && amount != null) {
                        Card(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                if (plan.size > 1) {
                                    Text(
                                        "${plan.size} × ${formatMoney(plan.first().first)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    val last = plan.last()
                                    if (last.first != plan.first().first) {
                                        Text("(son ödeme ${formatMoney(last.first)})", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        "İlk: ${plan.first().second?.let { formatDate(it) } ?: "-"} · Son: ${last.second?.let { formatDate(it) } ?: "-"}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                } else {
                                    Text(
                                        "${formatMoney(amount)} · " + (plan.first().second?.let { "vade ${formatDate(it)}" } ?: "vadesiz"),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                                Text(
                                    "Tutarları ve tarihleri sonradan tek tek düzenleyebilirsiniz.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (debtType == DebtType.CHEQUE && method == PayMethod.DEBT) "Not (ör. çek numaraları)" else "Not (isteğe bağlı)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = amount != null && amount > 0 && !tooMuch && count != null &&
                    (method != PayMethod.DEBT || creditor.isNotBlank()),
                onClick = {
                    onSave(
                        Payment(
                            purchaseId = purchase.id,
                            method = method,
                            amount = amount ?: 0.0,
                            date = if (method == PayMethod.DEBT) today else date,
                            debtType = if (method == PayMethod.DEBT) debtType else null,
                            creditor = if (method == PayMethod.DEBT) creditor.trim() else "",
                            note = note.trim(),
                        ),
                        plan,
                    )
                },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

/** Tek bir vadeyi düzenleme: tutar, vade tarihi, ödendi. */
@Composable
internal fun InstallmentDialog(inst: Installment, onDismiss: () -> Unit, onSave: (Installment) -> Unit) {
    val context = LocalContext.current
    var amountText by rememberSaveable { mutableStateOf(editableNumber(inst.amount)) }
    var due by rememberSaveable { mutableStateOf(inst.dueDate) }
    var paid by rememberSaveable { mutableStateOf(inst.paid) }
    var paidDate by rememberSaveable { mutableStateOf(inst.paidDate ?: startOfDay(System.currentTimeMillis())) }
    val amount = parseNumber(amountText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (inst.count > 1) "${inst.no}/${inst.count}. ödeme" else "Borç ödemesi") },
        text = {
            Column {
                Text(inst.creditor, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Tutar (TL)") },
                    singleLine = true,
                    isError = amount == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = { pickDay(context, due) { due = it } }, modifier = Modifier.fillMaxWidth()) {
                    Text("Vade: " + (due?.let { formatDate(it) } ?: "belirsiz"))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ödendi", modifier = Modifier.weight(1f))
                    Switch(checked = paid, onCheckedChange = { paid = it })
                }
                if (paid) {
                    OutlinedButton(onClick = { pickDay(context, paidDate) { paidDate = it } }, modifier = Modifier.fillMaxWidth()) {
                        Text("Ödeme tarihi: ${formatDate(paidDate)}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = amount != null && amount > 0,
                onClick = {
                    onSave(inst.copy(amount = amount ?: inst.amount, dueDate = due, paid = paid, paidDate = if (paid) paidDate else null))
                },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
