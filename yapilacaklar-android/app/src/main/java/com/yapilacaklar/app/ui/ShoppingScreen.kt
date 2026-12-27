@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.yapilacaklar.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import com.yapilacaklar.app.ui.theme.appBarColors
import com.yapilacaklar.app.data.ShoppingItem
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.res.painterResource
import com.yapilacaklar.app.R
import com.yapilacaklar.app.data.splitShoppingSpeech

@Composable
fun ShoppingScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf("") }
    var quantity by rememberSaveable { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ShoppingItem?>(null) }
    val nameFocus = remember { FocusRequester() }

    val remaining = vm.shopping.count { !it.bought }
    var section by rememberSaveable { mutableIntStateOf(0) }
    val voice = rememberVoiceInput("Ne alınacak? Örn. \"2 kilo domates, ekmek ve süt\"") { text ->
        val n = vm.addShoppingItems(splitShoppingSpeech(text))
        Toast.makeText(context, if (n > 0) "$n ürün eklendi" else "Yeni ürün yok (listede zaten var)", Toast.LENGTH_SHORT).show()
    }

    fun add() {
        if (name.isBlank()) return
        vm.addShoppingItem(name, quantity)
        name = ""
        quantity = ""
        nameFocus.requestFocus()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
          Column {
            TopAppBar(
                title = {
                    Column {
                        Text(listOf("Alışveriş Listesi", "Yemek Planı", "Tarifler")[section])
                        Text(
                            when (section) {
                                0 -> "$remaining ürün alınacak"
                                1 -> "Haftalık öğle ve akşam yemekleri"
                                else -> "${vm.recipes.size} tarif"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                },
                colors = appBarColors(MaterialTheme.colorScheme.secondary),
                actions = {
                  if (section == 0) {
                    IconButton(
                        onClick = { shareShoppingList(context, vm.shopping) },
                        enabled = remaining > 0,
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Listeyi paylaş")
                    }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Menü")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Alınanları sil") },
                            onClick = { vm.deleteBoughtItems(); menuOpen = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Listeyi temizle") },
                            onClick = { confirmClearAll = true; menuOpen = false },
                        )
                    }
                  }
                },
            )
            TabRow(selectedTabIndex = section) {
                Tab(unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, selected = section == 0, onClick = { section = 0 }, text = { Text("Liste") })
                Tab(unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, selected = section == 1, onClick = { section = 1 }, text = { Text("Yemek planı") })
                Tab(unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, selected = section == 2, onClick = { section = 2 }, text = { Text("Tarifler") })
            }
          }
        },
    ) { padding ->
        if (section == 1) {
            MealPlanView(vm, Modifier.padding(padding).fillMaxSize())
            return@Scaffold
        }
        if (section == 2) {
            RecipesView(vm, Modifier.padding(padding).fillMaxSize())
            return@Scaffold
        }
        Column(Modifier.padding(padding).fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ürün") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                    modifier = Modifier.weight(1f).focusRequester(nameFocus),
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("Miktar") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                    modifier = Modifier.width(96.dp),
                )
                Spacer(Modifier.width(4.dp))
                if (name.isBlank()) {
                    FilledIconButton(onClick = voice) {
                        Icon(painterResource(R.drawable.ic_mic), contentDescription = "Sesle ekle")
                    }
                } else {
                    FilledIconButton(onClick = { add() }) {
                        Icon(Icons.Filled.Add, contentDescription = "Ekle")
                    }
                }
            }

            if (vm.shopping.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Alışveriş listeniz boş.\nYukarıdan ürün ekleyebilirsiniz.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(vm.shopping, key = { it.id }) { item ->
                        ShoppingItemRow(
                            item = item,
                            onToggle = { vm.toggleBought(item) },
                            onEdit = { editing = item },
                            onDelete = { vm.deleteShoppingItem(item) },
                        )
                    }
                }
            }
        }
    }

    editing?.let { item ->
        EditShoppingItemDialog(
            item = item,
            onDismiss = { editing = null },
            onSave = { n, q -> vm.updateShoppingItem(item, n, q); editing = null },
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("Liste temizlensin mi?") },
            text = { Text("Alışveriş listesindeki tüm ürünler silinecek.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteAllShoppingItems(); confirmClearAll = false }) { Text("Temizle") }
            },
            dismissButton = { TextButton(onClick = { confirmClearAll = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun EditShoppingItemDialog(item: ShoppingItem, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember(item.id) { mutableStateOf(item.name) }
    var quantity by remember(item.id) { mutableStateOf(item.quantity) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ürünü düzenle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ürün") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("Miktar") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onSave(name, quantity) }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(name, quantity) }) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
internal fun ShoppingItemRow(item: ShoppingItem, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onToggle, onLongClick = onEdit),
        colors = CardDefaults.cardColors(
            containerColor = if (item.bought) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = item.bought, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (item.bought) TextDecoration.LineThrough else null,
                    color = if (item.bought) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                if (item.quantity.isNotBlank()) {
                    Text(item.quantity, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "Düzenle", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
