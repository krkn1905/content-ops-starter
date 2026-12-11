@file:OptIn(ExperimentalMaterial3Api::class)

package com.yapilacaklar.app.ui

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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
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
                Tab(selected = section == 0, onClick = { section = 0 }, text = { Text("Liste") })
                Tab(selected = section == 1, onClick = { section = 1 }, text = { Text("Yemek planı") })
                Tab(selected = section == 2, onClick = { section = 2 }, text = { Text("Tarifler") })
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
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { vm.toggleBought(item) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (item.bought) MaterialTheme.colorScheme.surfaceVariant
                                else MaterialTheme.colorScheme.surface,
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        ) {
                            Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = item.bought, onCheckedChange = { vm.toggleBought(item) })
                                Text(
                                    item.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    textDecoration = if (item.bought) TextDecoration.LineThrough else null,
                                    modifier = Modifier.weight(1f),
                                )
                                if (item.quantity.isNotBlank()) {
                                    Text(
                                        item.quantity,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { vm.deleteShoppingItem(item) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Sil")
                                }
                            }
                        }
                    }
                }
            }
        }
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
