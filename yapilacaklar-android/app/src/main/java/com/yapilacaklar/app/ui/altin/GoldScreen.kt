@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.yapilacaklar.app.ui.altin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yapilacaklar.app.data.Asset
import com.yapilacaklar.app.data.Holding
import com.yapilacaklar.app.data.MetalPrice
import com.yapilacaklar.app.data.MetalTxn
import com.yapilacaklar.app.data.Place
import com.yapilacaklar.app.data.PriceAlarm
import com.yapilacaklar.app.data.PriceKeys
import com.yapilacaklar.app.data.TxnKind
import com.yapilacaklar.app.data.availableQuantity
import com.yapilacaklar.app.data.editableNumber
import com.yapilacaklar.app.data.formatMoney
import com.yapilacaklar.app.data.formatNumber
import com.yapilacaklar.app.data.parseNumber
import com.yapilacaklar.app.data.startOfDay
import com.yapilacaklar.app.sync.MetalPrices
import com.yapilacaklar.app.ui.AppViewModel
import com.yapilacaklar.app.ui.insaat.GoodGreen
import com.yapilacaklar.app.ui.insaat.formatDate
import com.yapilacaklar.app.ui.insaat.pickDay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Gold = Color(0xFFB8860B)
private val timeFormat = SimpleDateFormat("d MMM HH:mm", Locale.forLanguageTag("tr-TR"))
private fun formatTime(millis: Long) = timeFormat.format(Date(millis))

@Composable
private fun profitColor(v: Double): Color =
    if (v >= 0) GoodGreen else MaterialTheme.colorScheme.error

private fun signedMoney(v: Double) = (if (v > 0.005) "+" else "") + formatMoney(v)

@Composable
fun GoldScreen(appVm: AppViewModel, modifier: Modifier = Modifier) {
    val vm: GoldViewModel = viewModel()
    LaunchedEffect(appVm.familyCode, appVm.memberId) { vm.attach(appVm.familyCode, appVm.memberId) }

    var section by rememberSaveable { mutableIntStateOf(0) }
    var editingTxn by remember { mutableStateOf<MetalTxn?>(null) }
    var editingAlarm by remember { mutableStateOf<PriceAlarm?>(null) }
    var editingPrice by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Altın & Gümüş") },
                    actions = {
                        if (vm.loadingPrices) {
                            CircularProgressIndicator(
                                Modifier.size(24.dp).padding(end = 4.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            IconButton(onClick = { vm.refreshPrices() }) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Fiyatları yenile")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Gold,
                        titleContentColor = Color.White,
                        actionIconContentColor = Color.White,
                    ),
                )
                TabRow(selectedTabIndex = section) {
                    listOf("Portföy", "Fiyatlar", "Hareket", "Alarm").forEachIndexed { i, t ->
                        Tab(selected = section == i, onClick = { section = i }, text = { Text(t, maxLines = 1) })
                    }
                }
            }
        },
        floatingActionButton = {
            when (section) {
                0, 2 -> ExtendedFloatingActionButton(
                    onClick = { editingTxn = MetalTxn(date = startOfDay(System.currentTimeMillis())) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Alış / satış") },
                )
                3 -> ExtendedFloatingActionButton(
                    onClick = { editingAlarm = PriceAlarm() },
                    icon = { Icon(Icons.Filled.Notifications, contentDescription = null) },
                    text = { Text("Alarm kur") },
                )
                else -> {}
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            vm.error?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
            when (section) {
                0 -> PortfolioTab(vm)
                1 -> PricesTab(vm, appVm, onEditPrice = { editingPrice = it })
                2 -> TxnTab(vm, appVm, onEdit = { editingTxn = it })
                else -> AlarmTab(vm, onEdit = { editingAlarm = it })
            }
        }
    }

    editingTxn?.let { t ->
        TxnDialog(
            initial = t,
            txns = vm.txns,
            prices = vm.prices,
            onDismiss = { editingTxn = null },
            onSave = {
                vm.saveTxn(it)
                editingTxn = null
            },
            onDelete = if (t.id.isEmpty()) null else ({
                vm.deleteTxn(t.id)
                editingTxn = null
            }),
        )
    }
    editingAlarm?.let { a ->
        AlarmDialog(
            initial = a,
            prices = vm.prices,
            onDismiss = { editingAlarm = null },
            onSave = {
                vm.saveAlarm(it)
                editingAlarm = null
            },
        )
    }
    editingPrice?.let { key ->
        BankPriceDialog(
            key = key,
            current = vm.bankPrices[key],
            onDismiss = { editingPrice = null },
            onSave = { buy, sell ->
                vm.saveBankPrice(key, buy, sell)
                editingPrice = null
            },
        )
    }
}

// =====================================================================
// Portföy
// =====================================================================

@Composable
private fun PortfolioTab(vm: GoldViewModel) {
    val holdings = vm.holdings
    if (holdings.isEmpty()) {
        Empty("Henüz kayıt yok.\n\nBankadan ya da kuyumcudan aldığınız altın/gümüşü \"Alış / satış\" ile ekleyin.")
        return
    }
    val open = holdings.filter { it.quantity > 1e-9 }
    val totalCost = open.sumOf { it.cost }
    val valued = open.filter { it.value != null }
    val totalValue = valued.sumOf { it.value!! }
    val unrealized = valued.sumOf { it.unrealized!! }
    val realized = holdings.sumOf { it.realized }
    val missing = open.size - valued.size

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4D6))) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Toplam", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.size(6.dp))
                    MoneyRow("Maliyet", formatMoney(totalCost))
                    MoneyRow("Güncel değer", formatMoney(totalValue), bold = true)
                    MoneyRow("Kâr / zarar", signedMoney(unrealized), color = profitColor(unrealized), bold = true)
                    if (totalCost > 0.005 && missing == 0) {
                        MoneyRow("Getiri", "%" + formatNumber(Math.round(unrealized / totalCost * 1000) / 10.0), color = profitColor(unrealized))
                    }
                    if (realized != 0.0) {
                        MoneyRow("Satışlardan gerçekleşen", signedMoney(realized), color = profitColor(realized))
                    }
                    if (missing > 0) {
                        Spacer(Modifier.size(4.dp))
                        Text(
                            "$missing kalemin güncel fiyatı yok; değer ve kâr/zarara eklenmedi. Fiyatlar sekmesinden banka fiyatını girin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE65100),
                        )
                    }
                    Text(
                        "Değer, karşı tarafın alış fiyatıyla (bugün satsanız eline geçecek tutar) hesaplanır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        Place.entries.forEach { place ->
            val list = holdings.filter { it.place == place }
            if (list.isEmpty()) return@forEach
            item(key = place.name) { PlaceCard(place, list) }
        }
    }
}

@Composable
private fun PlaceCard(place: Place, list: List<Holding>) {
    val open = list.filter { it.quantity > 1e-9 }
    val cost = open.sumOf { it.cost }
    val valued = open.filter { it.value != null }
    val pl = valued.sumOf { it.unrealized!! }
    val realized = list.sumOf { it.realized }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(place.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (valued.isNotEmpty()) {
                    Text(signedMoney(pl), color = profitColor(pl), fontWeight = FontWeight.Bold)
                }
            }
            list.forEach { h ->
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row {
                    Text(h.asset.label, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("${formatNumber(h.quantity)} ${h.asset.unit}", fontWeight = FontWeight.SemiBold)
                }
                if (h.quantity > 1e-9) {
                    MoneyRow("Maliyet (ort. ${formatMoney(h.avgCost)}/${h.asset.unit})", formatMoney(h.cost))
                    if (h.value != null) {
                        MoneyRow("Güncel değer" + if (h.estimated) " (tahmini)" else "", formatMoney(h.value))
                        MoneyRow("Kâr / zarar", signedMoney(h.unrealized!!), color = profitColor(h.unrealized!!))
                    } else {
                        Text("Güncel fiyat yok", style = MaterialTheme.typography.bodySmall, color = Color(0xFFE65100))
                    }
                } else {
                    Text("Tamamı satıldı", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (h.realized != 0.0) {
                    MoneyRow("Gerçekleşen (satış)", signedMoney(h.realized), color = profitColor(h.realized))
                }
                if (h.estimated) {
                    Text(
                        "Banka fiyatı girilmediği için has altın fiyatıyla tahmin edildi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (list.size > 1) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                MoneyRow("Toplam maliyet", formatMoney(cost), bold = true)
                if (realized != 0.0) MoneyRow("Toplam gerçekleşen", signedMoney(realized), color = profitColor(realized))
            }
        }
    }
}

@Composable
private fun MoneyRow(label: String, value: String, bold: Boolean = false, color: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = color ?: MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun Empty(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// =====================================================================
// Fiyatlar
// =====================================================================

@Composable
private fun PricesTab(vm: GoldViewModel, appVm: AppViewModel, onEditPrice: (String) -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Malatya Kuyumcular", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val at = vm.jewelerPrices.values.maxOfOrNull { it.updatedAt }
                Text(
                    if (at != null && at > 0) "Son güncelleme: ${formatTime(at)} · otomatik" else "Henüz fiyat alınamadı",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                vm.priceError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                PriceHeader()
                listOf(
                    PriceKeys.KUY_24 to "Gram / 24 ayar (gr)",
                    PriceKeys.KUY_22 to "22 ayar bilezik (gr)",
                    PriceKeys.KUY_CEYREK to "Çeyrek (adet)",
                    PriceKeys.KUY_HAS to "Has altın (gr)",
                ).forEach { (k, label) -> PriceRow(label, vm.jewelerPrices[k]) }
                TextButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(MetalPrices.JEWELER_URL)))
                }) { Text("Sitede aç") }
            }
        }
        Place.entries.filter { it.isBank }.forEach { place ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(place.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    PriceHeader()
                    Asset.forPlace(place).forEach { asset ->
                        val key = PriceKeys.bank(place, asset)
                        val p = vm.bankPrices[key]
                        PriceRow("${asset.label} (gr)", p, onClick = { onEditPrice(key) })
                        if (p != null) {
                            Text(
                                "${formatTime(p.updatedAt)} · ${appVm.memberName(p.updatedBy)} girdi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.size(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Asset.forPlace(place).forEach { asset ->
                            OutlinedButton(onClick = { onEditPrice(PriceKeys.bank(place, asset)) }) {
                                Text("${asset.label} fiyatını gir")
                            }
                        }
                    }
                }
            }
        }
        Text(
            "Banka fiyatları bankanın uygulamasından bakılıp elle girilir; eşinizin telefonunda da görünür. " +
                "Kuyumcu fiyatları sekme açıldığında ve arka planda yaklaşık 15 dakikada bir otomatik alınır.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PriceHeader() {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)) {
        Spacer(Modifier.weight(1f))
        Text("Alış", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(100.dp), textAlign = TextAlign.End)
        Text("Satış", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(100.dp), textAlign = TextAlign.End)
    }
}

@Composable
private fun PriceRow(label: String, p: MetalPrice?, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(p?.buy?.let { formatMoney(it) } ?: "–", modifier = Modifier.width(100.dp), textAlign = TextAlign.End, fontWeight = FontWeight.SemiBold)
        Text(p?.sell?.let { formatMoney(it) } ?: "–", modifier = Modifier.width(100.dp), textAlign = TextAlign.End, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BankPriceDialog(key: String, current: MetalPrice?, onDismiss: () -> Unit, onSave: (Double?, Double?) -> Unit) {
    var buy by remember { mutableStateOf(current?.buy?.let { editableNumber(it) } ?: "") }
    var sell by remember { mutableStateOf(current?.sell?.let { editableNumber(it) } ?: "") }
    val buyN = parseNumber(buy)
    val sellN = parseNumber(sell)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(PriceKeys.label(key)) },
        text = {
            Column {
                Text(
                    "Bankanın gram fiyatlarını girin. Alış: banka sizden alırken (siz satarken) verdiği fiyat. Satış: siz alırken ödediğiniz fiyat.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.size(8.dp))
                NumberField(buy, { buy = it }, "Banka alış (₺/gr)")
                Spacer(Modifier.size(8.dp))
                NumberField(sell, { sell = it }, "Banka satış (₺/gr)")
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(buyN, sellN) }, enabled = buyN != null || sellN != null) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = value.isNotBlank() && parseNumber(value) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

// =====================================================================
// Hareketler
// =====================================================================

@Composable
private fun TxnTab(vm: GoldViewModel, appVm: AppViewModel, onEdit: (MetalTxn) -> Unit) {
    if (vm.txns.isEmpty()) {
        Empty("Henüz alış ya da satış kaydı yok.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(vm.txns, key = { it.id }) { t ->
            val sell = t.kind == TxnKind.SELL
            Card(Modifier.fillMaxWidth().clickable { onEdit(t) }) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            t.kind.label,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .background(if (sell) Color(0xFF6D4C41) else Gold, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                        Text("${t.place.label} · ${t.asset.label}", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.size(4.dp))
                    Row {
                        Text(
                            "${formatNumber(t.quantity)} ${t.asset.unit} × ${formatMoney(t.unitPrice)}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(formatMoney(t.total), fontWeight = FontWeight.Bold)
                    }
                    Text(
                        formatDate(t.date) + (if (t.createdBy.isNotEmpty()) " · ${appVm.memberName(t.createdBy)}" else "") +
                            if (t.note.isNotBlank()) " · ${t.note}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TxnDialog(
    initial: MetalTxn,
    txns: List<MetalTxn>,
    prices: Map<String, MetalPrice>,
    onDismiss: () -> Unit,
    onSave: (MetalTxn) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(initial.kind) }
    var place by remember { mutableStateOf(initial.place) }
    var asset by remember { mutableStateOf(initial.asset) }
    var date by remember { mutableStateOf(initial.date) }
    var qty by remember { mutableStateOf(if (initial.quantity > 0) editableNumber(initial.quantity) else "") }
    // Fiyat birim olarak ya da toplam tutar olarak girilebilir.
    var byTotal by remember { mutableStateOf(false) }
    var price by remember { mutableStateOf(if (initial.unitPrice > 0) editableNumber(initial.unitPrice) else "") }
    var note by remember { mutableStateOf(initial.note) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (asset.bank != place.isBank) asset = Asset.forPlace(place).first()
    val q = parseNumber(qty)
    val p = parseNumber(price)
    val unit = if (q != null && p != null && q > 0) (if (byTotal) p / q else p) else null
    val available = availableQuantity(txns, place, asset, exceptId = initial.id.ifEmpty { null })
    val tooMuch = kind == TxnKind.SELL && q != null && q > available + 1e-9
    val suggested = prices[PriceKeys.forHolding(place, asset)]?.let { if (kind == TxnKind.BUY) it.sell else it.buy }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isEmpty()) "Alış / satış ekle" else "Kaydı düzenle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TxnKind.entries.forEach { k ->
                        FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.label) })
                    }
                }
                Text("Nerede?", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Place.entries.forEach { pl ->
                        FilterChip(selected = place == pl, onClick = { place = pl }, label = { Text(pl.label) })
                    }
                }
                Text("Ne?", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Asset.forPlace(place).forEach { a ->
                        FilterChip(selected = asset == a, onClick = { asset = a }, label = { Text(a.label) })
                    }
                }
                OutlinedButton(onClick = { pickDay(context, date) { date = it } }, modifier = Modifier.padding(top = 6.dp)) {
                    Icon(Icons.Filled.DateRange, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(formatDate(date))
                }
                Spacer(Modifier.size(6.dp))
                NumberField(qty, { qty = it }, "Miktar (${asset.unit})")
                if (kind == TxnKind.SELL) {
                    Text(
                        "Elinizde: ${formatNumber(available)} ${asset.unit}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (tooMuch) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    FilterChip(selected = !byTotal, onClick = {
                        if (byTotal && unit != null) price = editableNumber(Math.round(unit * 100) / 100.0)
                        byTotal = false
                    }, label = { Text("Birim fiyat") })
                    FilterChip(selected = byTotal, onClick = {
                        if (!byTotal && q != null && p != null) price = editableNumber(Math.round(q * p * 100) / 100.0)
                        byTotal = true
                    }, label = { Text("Toplam tutar") })
                }
                NumberField(price, { price = it }, if (byTotal) "Toplam tutar (₺)" else "Birim fiyat (₺/${asset.unit})")
                if (suggested != null && !byTotal && price.isBlank()) {
                    TextButton(onClick = { price = editableNumber(suggested) }) {
                        Text("Güncel fiyatı kullan: ${formatMoney(suggested)}")
                    }
                }
                if (unit != null && q != null) {
                    Text(
                        if (byTotal) "Birim: ${formatMoney(unit)}/${asset.unit}" else "Toplam: ${formatMoney(unit * q)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.size(6.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Not (isteğe bağlı)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(6.dp))
                        Text("Kaydı sil", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = q != null && q > 0 && unit != null && unit > 0 && !tooMuch,
                onClick = {
                    onSave(
                        initial.copy(
                            kind = kind,
                            place = place,
                            asset = asset,
                            date = date,
                            quantity = q!!,
                            unitPrice = unit!!,
                            note = note.trim(),
                        )
                    )
                },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Kayıt silinsin mi?") },
            text = { Text("Bu ${initial.kind.label.lowercase()} kaydı eşinizin telefonundan da silinir.") },
            confirmButton = { TextButton(onClick = onDelete) { Text("Sil", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Vazgeç") } },
        )
    }
}

// =====================================================================
// Alarmlar
// =====================================================================

@Composable
private fun AlarmTab(vm: GoldViewModel, onEdit: (PriceAlarm) -> Unit) {
    if (vm.alarms.isEmpty()) {
        Empty("Fiyat alarmı yok.\n\nÖrneğin \"gram altın satış fiyatı 6.000 ₺ altına inince\" haber almak için alarm kurun.")
        return
    }
    val prices = vm.prices
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                "Alarmlar ortak; koşul sağlanınca iki telefona da bildirim gider. Arka planda kontrol yaklaşık 15 dakikada bir yapılır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(vm.alarms, key = { it.id }) { a ->
            val p = prices[a.key]
            val now = if (a.side == "buy") p?.buy else p?.sell
            Card(Modifier.fillMaxWidth().clickable { onEdit(a) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.describe(), fontWeight = FontWeight.SemiBold)
                        Text(
                            "Şu an: " + (now?.let { formatMoney(it) } ?: "fiyat yok"),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (a.active) {
                            Text("Aktif", style = MaterialTheme.typography.bodySmall, color = GoodGreen)
                        } else {
                            Text(
                                "Tetiklendi" + (a.triggeredAt?.let { " · ${formatTime(it)}" } ?: "") +
                                    (a.triggeredPrice?.let { " · ${formatMoney(it)}" } ?: "") + " – yeniden kurmak için dokunun",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE65100),
                            )
                        }
                    }
                    IconButton(onClick = { vm.deleteAlarm(a.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Alarmı sil")
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmDialog(initial: PriceAlarm, prices: Map<String, MetalPrice>, onDismiss: () -> Unit, onSave: (PriceAlarm) -> Unit) {
    var key by remember { mutableStateOf(initial.key) }
    var side by remember { mutableStateOf(initial.side) }
    var above by remember { mutableStateOf(initial.above) }
    var level by remember { mutableStateOf(if (initial.level > 0) editableNumber(initial.level) else "") }
    val lv = parseNumber(level)
    val p = prices[key]
    val now = if (side == "buy") p?.buy else p?.sell

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isEmpty()) "Fiyat alarmı kur" else "Alarmı düzenle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Hangi fiyat?", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PriceKeys.all.forEach { k ->
                        FilterChip(selected = key == k, onClick = { key = k }, label = { Text(PriceKeys.label(k)) })
                    }
                }
                Text("Alış mı satış mı?", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = side == "sell", onClick = { side = "sell" }, label = { Text("Satış (alırken ödenen)") })
                    FilterChip(selected = side == "buy", onClick = { side = "buy" }, label = { Text("Alış (satarken alınan)") })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    FilterChip(selected = above, onClick = { above = true }, label = { Text("Üstüne çıkınca") })
                    FilterChip(selected = !above, onClick = { above = false }, label = { Text("Altına inince") })
                }
                Spacer(Modifier.size(6.dp))
                NumberField(level, { level = it }, "Seviye (₺)")
                Text(
                    "Şu anki fiyat: " + (now?.let { formatMoney(it) } ?: "bilinmiyor"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (key in PriceKeys.bankKeys) {
                    Text(
                        "Banka fiyatları elle girildiği için bu alarm, siz ya da eşiniz yeni fiyat girdiğinde kontrol edilir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE65100),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = lv != null && lv > 0,
                onClick = { onSave(initial.copy(key = key, side = side, above = above, level = lv!!)) },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
