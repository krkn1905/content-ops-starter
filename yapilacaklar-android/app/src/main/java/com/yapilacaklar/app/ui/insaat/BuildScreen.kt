@file:OptIn(ExperimentalMaterial3Api::class)

package com.yapilacaklar.app.ui.insaat

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yapilacaklar.app.data.BuildCategories
import com.yapilacaklar.app.data.BuildItem
import com.yapilacaklar.app.data.BuildUnits
import com.yapilacaklar.app.data.Quote
import com.yapilacaklar.app.data.VatRates
import com.yapilacaklar.app.data.editableNumber
import com.yapilacaklar.app.data.formatMoney
import com.yapilacaklar.app.data.formatNumber
import com.yapilacaklar.app.data.parseNumber
import com.yapilacaklar.app.ui.AppViewModel
import com.yapilacaklar.app.ui.PhotoStrip
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal val GoodGreen = Color(0xFF2E7D32)
private val dateFormat = SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("tr-TR"))
internal fun formatDate(millis: Long): String = dateFormat.format(Date(millis))

@Composable
fun BuildScreen(appVm: AppViewModel, modifier: Modifier = Modifier) {
    val vm: BuildViewModel = viewModel()
    LaunchedEffect(appVm.familyCode, appVm.memberId) { vm.attach(appVm.familyCode, appVm.memberId) }

    var section by rememberSaveable { mutableIntStateOf(0) }
    var openItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var openPurchaseId by rememberSaveable { mutableStateOf<String?>(null) }
    val openItem = vm.items.firstOrNull { it.id == openItemId }
    val openPurchase = vm.purchases.firstOrNull { it.id == openPurchaseId }

    when {
        openPurchaseId != null && openPurchase != null -> {
            BackHandler { openPurchaseId = null }
            PurchaseDetail(vm, appVm, openPurchase, modifier, onBack = { openPurchaseId = null })
        }
        openItemId != null && openItem != null -> {
            BackHandler { openItemId = null }
            ItemDetail(vm, appVm, openItem, modifier, onBack = { openItemId = null }, onOpenPurchase = { openPurchaseId = it })
        }
        else -> BuildHome(
            vm = vm,
            modifier = modifier,
            section = section,
            onSection = { section = it },
            onOpenItem = { openItemId = it },
            onOpenPurchase = { openPurchaseId = it },
        )
    }
}

/** İnşaat ana ekranı: Kalemler / Satın Almalar / Borçlar bölümleri. */
@Composable
private fun BuildHome(
    vm: BuildViewModel,
    modifier: Modifier,
    section: Int,
    onSection: (Int) -> Unit,
    onOpenItem: (String) -> Unit,
    onOpenPurchase: (String) -> Unit,
) {
    Column(modifier) {
        TopAppBar(
            title = {
                Column {
                    Text("İnşaat")
                    Text(
                        "${vm.items.size} kalem · ${vm.purchases.size} satın alma",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = BuildBrown,
                titleContentColor = Color.White,
            ),
        )
        val unpaidCount = vm.installments.count { !it.paid } +
            vm.purchases.count { vm.statusOf(it).unplanned > 0.005 }
        TabRow(selectedTabIndex = section) {
            Tab(selected = section == 0, onClick = { onSection(0) }, text = { Text("Kalemler") })
            Tab(selected = section == 1, onClick = { onSection(1) }, text = { Text("Alımlar") })
            Tab(
                selected = section == 2,
                onClick = { onSection(2) },
                text = { Text(if (unpaidCount > 0) "Borçlar ($unpaidCount)" else "Borçlar", maxLines = 1) },
            )
            Tab(selected = section == 3, onClick = { onSection(3) }, text = { Text("Özet") })
        }
        vm.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
        }
        Box(Modifier.weight(1f)) {
            when (section) {
                0 -> ItemList(vm, Modifier, onOpen = onOpenItem)
                1 -> PurchaseList(vm, onOpen = onOpenPurchase)
                2 -> DebtList(vm, onOpenPurchase = onOpenPurchase)
                else -> BuildSummary(vm)
            }
        }
    }
}

// =====================================================================
// Kalem listesi
// =====================================================================

@Composable
private fun ItemList(vm: BuildViewModel, modifier: Modifier, onOpen: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }

    val usedCategories = vm.items.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    if (filter != null && filter !in usedCategories) filter = null
    val visible = vm.items.filter { filter == null || it.category == filter }
    val bestTotal = visible.sumOf { item -> vm.bestQuote(item)?.total(item.quantity) ?: 0.0 }
    val withoutQuote = visible.count { vm.quotesOf(it.id).isEmpty() }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Kalem ekle") },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (usedCategories.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("Tümü") }) }
                    items(usedCategories) { c ->
                        FilterChip(selected = filter == c, onClick = { filter = c }, label = { Text(c) })
                    }
                }
            }

            if (vm.items.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Henüz kalem yok.\n\nAlacağınız ürünleri ya da yaptıracağınız işleri (ör. \"Hazır beton\", " +
                            "\"Elektrik işçiliği\") \"Kalem ekle\" ile ekleyin; sonra her birine firmalardan gelen teklifleri girin.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("En uygun tekliflerle toplam", style = MaterialTheme.typography.labelLarge)
                            Text(
                                formatMoney(bestTotal),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            if (withoutQuote > 0) {
                                Text(
                                    "$withoutQuote kalem için henüz teklif yok",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
                items(visible, key = { it.id }) { item ->
                    ItemCard(
                        item,
                        vm.quotesOf(item.id).size,
                        vm.bestQuote(item),
                        purchased = vm.purchasesOf(item.id).sumOf { it.total }.takeIf { it > 0 },
                        onClick = { onOpen(item.id) },
                    )
                }
            }
            }
        }
    }

    if (creating) {
        ItemDialog(
            initial = null,
            onDismiss = { creating = false },
            onSave = { item ->
                val id = vm.saveItem(item)
                creating = false
                if (id != null) onOpen(id)
            },
        )
    }
}

@Composable
private fun ItemCard(item: BuildItem, quoteCount: Int, best: Quote?, purchased: Double?, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    buildString {
                        append(formatNumber(item.quantity)).append(' ').append(item.unit)
                        if (item.category.isNotBlank()) append(" · ").append(item.category)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                if (purchased != null) {
                    Text(
                        "Satın alındı",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(BuildBrown)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                    Text(formatMoney(purchased), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                } else if (best == null) {
                    Text("Teklif yok", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                } else {
                    Text(
                        formatMoney(best.total(item.quantity)),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoodGreen,
                    )
                    Text(
                        best.supplier,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "$quoteCount teklif",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// =====================================================================
// Kalem ayrıntısı ve teklif karşılaştırması
// =====================================================================

@Composable
private fun ItemDetail(
    vm: BuildViewModel,
    appVm: AppViewModel,
    item: BuildItem,
    modifier: Modifier,
    onBack: () -> Unit,
    onOpenPurchase: (String) -> Unit,
) {
    val context = LocalContext.current
    var buying by remember { mutableStateOf<Quote?>(null) }
    var buyingWithoutQuote by remember { mutableStateOf(false) }
    val purchases = vm.purchasesOf(item.id)
    var editingItem by remember { mutableStateOf(false) }
    var confirmDeleteItem by remember { mutableStateOf(false) }
    var addingQuote by remember { mutableStateOf(false) }
    var editingQuote by remember { mutableStateOf<Quote?>(null) }
    var deletingQuote by remember { mutableStateOf<Quote?>(null) }

    val quotes = vm.quotesOf(item.id)
    val best = vm.bestQuote(item)
    val bestTotal = best?.total(item.quantity)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    IconButton(onClick = { editingItem = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Kalemi düzenle")
                    }
                    IconButton(onClick = { confirmDeleteItem = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Kalemi sil")
                    }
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
            ExtendedFloatingActionButton(
                onClick = { addingQuote = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Teklif ekle") },
            )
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
                        Text(
                            "${formatNumber(item.quantity)} ${item.unit}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        if (item.category.isNotBlank()) Text(item.category, style = MaterialTheme.typography.bodyMedium)
                        if (item.note.isNotBlank()) {
                            Spacer(Modifier.size(4.dp))
                            Text(item.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.size(4.dp))
                        Text(
                            "Ekleyen: ${appVm.memberName(item.createdBy)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.size(8.dp))
                        PhotoStrip(appVm.familyCode, appVm.memberId, item.id, "Fotoğraflar (ölçü, malzeme, teklif kâğıdı…)")
                    }
                }
            }

            if (purchases.isNotEmpty()) {
                item {
                    Text(
                        "Satın almalar",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                    )
                }
                items(purchases, key = { "p" + it.id }) { p ->
                    PurchaseCard(p, item.name, vm.statusOf(p), onClick = { onOpenPurchase(p.id) })
                }
            }

            item {
                Text(
                    if (quotes.isEmpty()) "Henüz teklif yok. Firmalardan aldığınız fiyatları \"Teklif ekle\" ile girin."
                    else "Teklifler (ucuzdan pahalıya)",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                )
            }

            items(quotes, key = { it.id }) { q ->
                QuoteCard(
                    quote = q,
                    quantity = item.quantity,
                    unit = item.unit,
                    isBest = q.id == best?.id,
                    bestTotal = bestTotal,
                    addedBy = appVm.memberName(q.createdBy),
                    onClick = { editingQuote = q },
                    onCall = {
                        context.startActivity(
                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + q.phone.filter { it.isDigit() || it == '+' }))
                        )
                    },
                    onDelete = { deletingQuote = q },
                    onBuy = { buying = q },
                )
            }

            item {
                TextButton(onClick = { buyingWithoutQuote = true }) {
                    Text("Teklif girmeden satın alma ekle")
                }
            }
        }
    }

    if (buying != null || buyingWithoutQuote) {
        PurchaseDialog(
            initial = null,
            item = item,
            quote = buying,
            onDismiss = { buying = null; buyingWithoutQuote = false },
            onSave = { p ->
                val id = vm.savePurchase(p)
                buying = null
                buyingWithoutQuote = false
                if (id != null) onOpenPurchase(id)
            },
        )
    }

    if (editingItem) {
        ItemDialog(
            initial = item,
            onDismiss = { editingItem = false },
            onSave = { vm.saveItem(it); editingItem = false },
        )
    }

    if (addingQuote || editingQuote != null) {
        QuoteDialog(
            initial = editingQuote,
            item = item,
            onDismiss = { addingQuote = false; editingQuote = null },
            onSave = { vm.saveQuote(it); addingQuote = false; editingQuote = null },
        )
    }

    if (confirmDeleteItem) {
        AlertDialog(
            onDismissRequest = { confirmDeleteItem = false },
            title = { Text("Kalem silinsin mi?") },
            text = {
                Text(
                    "\"${item.name}\" ve ona ait ${quotes.size} teklif" +
                        (if (purchases.isNotEmpty()) ", ${purchases.size} satın alma ve tüm ödeme/borç kayıtları" else "") +
                        " silinecek. Bu işlem eşinizin telefonundan da silinir."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDeleteItem = false; onBack(); vm.deleteItem(item) }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteItem = false }) { Text("Vazgeç") } },
        )
    }

    deletingQuote?.let { q ->
        AlertDialog(
            onDismissRequest = { deletingQuote = null },
            title = { Text("Teklif silinsin mi?") },
            text = { Text("${q.supplier} firmasının teklifi silinecek.") },
            confirmButton = { TextButton(onClick = { vm.deleteQuote(q); deletingQuote = null }) { Text("Sil") } },
            dismissButton = { TextButton(onClick = { deletingQuote = null }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun QuoteCard(
    quote: Quote,
    quantity: Double,
    unit: String,
    isBest: Boolean,
    bestTotal: Double?,
    addedBy: String,
    onClick: () -> Unit,
    onCall: () -> Unit,
    onDelete: () -> Unit,
    onBuy: () -> Unit,
) {
    val total = quote.total(quantity)
    val expired = quote.isExpired()
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isBest) 4.dp else 1.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isBest) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            quote.supplier,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isBest) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "En uygun",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(GoodGreen)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (quote.phone.isNotBlank()) {
                    IconButton(onClick = onCall) { Icon(Icons.Filled.Call, contentDescription = "Ara") }
                }
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Teklifi sil") }
            }

            Text(
                formatMoney(total),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (isBest) GoodGreen else MaterialTheme.colorScheme.onSurface,
            )
            if (!isBest && bestTotal != null && bestTotal > 0 && total > bestTotal) {
                val diff = total - bestTotal
                Text(
                    "En uygundan ${formatMoney(diff)} (%${formatNumber(diff / bestTotal * 100)}) pahalı",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                "Birim: ${formatMoney(quote.unitPrice)} / $unit · KDV %${quote.vatRate} " +
                    (if (quote.vatIncluded) "dahil" else "hariç"),
                style = MaterialTheme.typography.bodySmall,
            )
            if (quote.vatRate > 0) {
                Text(
                    "KDV hariç toplam: ${formatMoney(quote.totalExVat(quantity))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (quote.delivery.isNotBlank()) {
                Text("Teslim: ${quote.delivery}", style = MaterialTheme.typography.bodySmall)
            }
            quote.validUntil?.let {
                Text(
                    if (expired) "Teklifin süresi geçti (${formatDate(it)})" else "Geçerlilik: ${formatDate(it)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (expired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (quote.note.isNotBlank()) {
                Text(quote.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Ekleyen: $addedBy",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = onBuy, modifier = Modifier.padding(end = 8.dp)) {
                    Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Satın aldım")
                }
            }
        }
    }
}

// =====================================================================
// Pencereler
// =====================================================================

@Composable
private fun ItemDialog(initial: BuildItem?, onDismiss: () -> Unit, onSave: (BuildItem) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var category by rememberSaveable { mutableStateOf(initial?.category ?: "") }
    var quantityText by rememberSaveable { mutableStateOf(initial?.quantity?.let { editableNumber(it) } ?: "1") }
    var unit by rememberSaveable { mutableStateOf(initial?.unit ?: "adet") }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    val quantity = parseNumber(quantityText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Yeni kalem" else "Kalemi düzenle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ürün ya da iş (ör. Hazır beton C30)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.size(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text("Miktar") },
                        singleLine = true,
                        isError = quantity == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(120.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(unit, style = MaterialTheme.typography.titleMedium)
                }
                Text("Birim", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BuildUnits) { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                    }
                }
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BuildCategories) { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Not (isteğe bağlı)") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && quantity != null && quantity > 0,
                onClick = {
                    val base = initial ?: BuildItem(name = "")
                    onSave(
                        base.copy(
                            name = name.trim(),
                            category = category.trim(),
                            quantity = quantity ?: 1.0,
                            unit = unit,
                            note = note.trim(),
                        )
                    )
                },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
private fun QuoteDialog(initial: Quote?, item: BuildItem, onDismiss: () -> Unit, onSave: (Quote) -> Unit) {
    val context = LocalContext.current
    var supplier by rememberSaveable { mutableStateOf(initial?.supplier ?: "") }
    var phone by rememberSaveable { mutableStateOf(initial?.phone ?: "") }
    var priceText by rememberSaveable { mutableStateOf(initial?.unitPrice?.let { editableNumber(it) } ?: "") }
    var vatRate by rememberSaveable { mutableStateOf(initial?.vatRate ?: 20) }
    var vatIncluded by rememberSaveable { mutableStateOf(initial?.vatIncluded ?: true) }
    var delivery by rememberSaveable { mutableStateOf(initial?.delivery ?: "") }
    var validUntil by rememberSaveable { mutableStateOf(initial?.validUntil) }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    val price = parseNumber(priceText)

    fun preview(): Quote? = price?.let {
        Quote(itemId = item.id, supplier = supplier, unitPrice = it, vatRate = vatRate, vatIncluded = vatIncluded)
    }

    fun pickDate() {
        val cal = Calendar.getInstance()
        validUntil?.let { cal.timeInMillis = it } ?: cal.add(Calendar.DAY_OF_MONTH, 15)
        DatePickerDialog(context, { _, y, m, d ->
            validUntil = Calendar.getInstance().apply {
                set(y, m, d, 23, 59, 59)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Yeni teklif" else "Teklifi düzenle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "${item.name} · ${formatNumber(item.quantity)} ${item.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = { Text("Firma / usta") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Telefon (isteğe bağlı)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Birim fiyat (TL / ${item.unit})") },
                    singleLine = true,
                    isError = priceText.isNotBlank() && price == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("KDV oranı", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VatRates.forEach { r ->
                        FilterChip(selected = vatRate == r, onClick = { vatRate = r }, label = { Text("%$r") })
                    }
                }
                if (vatRate > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = vatIncluded, onClick = { vatIncluded = true }, label = { Text("Fiyata KDV dahil") })
                        FilterChip(selected = !vatIncluded, onClick = { vatIncluded = false }, label = { Text("KDV hariç") })
                    }
                }

                preview()?.let { q ->
                    Card(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Ödenecek toplam (KDV dahil)", style = MaterialTheme.typography.labelMedium)
                            Text(
                                formatMoney(q.total(item.quantity)),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            if (vatRate > 0) {
                                Text(
                                    "KDV hariç: ${formatMoney(q.totalExVat(item.quantity))} · " +
                                        "KDV: ${formatMoney(q.total(item.quantity) - q.totalExVat(item.quantity))}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = delivery,
                    onValueChange = { delivery = it },
                    label = { Text("Teslim süresi (ör. 3 gün, hemen)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.size(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { pickDate() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(validUntil?.let { "Geçerli: ${formatDate(it)}" } ?: "Geçerlilik tarihi (isteğe bağlı)")
                    }
                    if (validUntil != null) {
                        IconButton(onClick = { validUntil = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Tarihi kaldır")
                        }
                    }
                }
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Not (ör. nakliye dahil, peşin indirimli)") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = supplier.isNotBlank() && price != null,
                onClick = {
                    val base = initial ?: Quote(itemId = item.id, supplier = "", unitPrice = 0.0)
                    onSave(
                        base.copy(
                            supplier = supplier.trim(),
                            phone = phone.trim(),
                            unitPrice = price ?: 0.0,
                            vatRate = vatRate,
                            vatIncluded = if (vatRate == 0) true else vatIncluded,
                            delivery = delivery.trim(),
                            validUntil = validUntil,
                            note = note.trim(),
                        )
                    )
                },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
