@file:OptIn(ExperimentalLayoutApi::class)

package com.yapilacaklar.app.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yapilacaklar.app.data.DAY_MS
import com.yapilacaklar.app.data.MealSlot
import com.yapilacaklar.app.data.Recipe
import com.yapilacaklar.app.data.SampleRecipes
import com.yapilacaklar.app.data.mealId
import com.yapilacaklar.app.data.splitQuantity
import com.yapilacaklar.app.data.startOfDay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dayLabel = SimpleDateFormat("d MMMM EEEE", Locale.forLanguageTag("tr-TR"))

// =====================================================================
// Yemek planı
// =====================================================================

@Composable
fun MealPlanView(vm: AppViewModel, modifier: Modifier) {
    val context = LocalContext.current
    var week by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Pair<Long, MealSlot>?>(null) }
    val today = startOfDay(System.currentTimeMillis())
    // Gün başlangıçları: yaz saati değişse de doğru gün için öğlen üzerinden hesaplanır.
    val days = (0 until 7).map { startOfDay(today + 12 * 3600_000L + (week * 7 + it) * DAY_MS) }
    val plannedRecipes = days.flatMap { d -> MealSlot.entries.mapNotNull { vm.meals[mealId(d, it)]?.recipeId } }
        .mapNotNull { vm.recipe(it) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { week-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Önceki hafta") }
                Text(
                    when (week) {
                        0 -> "Bu hafta (bugünden itibaren)"
                        1 -> "Gelecek hafta"
                        -1 -> "Geçen hafta"
                        else -> "${dayLabel.format(Date(days.first()))} haftası"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { week++ }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Sonraki hafta") }
            }
        }
        items(days, key = { it }) { day ->
            Card(
                Modifier.fillMaxWidth(),
                colors = if (day == today) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                else CardDefaults.cardColors(),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        dayLabel.format(Date(day)) + if (day == today) " · bugün" else "",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    MealSlot.entries.forEach { slot ->
                        val m = vm.meals[mealId(day, slot)]
                        Row(
                            Modifier.fillMaxWidth().clickable { editing = day to slot }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(slot.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(64.dp))
                            Text(
                                m?.let { vm.mealTitle(it) }?.ifBlank { null } ?: "— eklemek için dokunun",
                                color = if (m == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        item {
            Button(
                onClick = {
                    val n = vm.addMealIngredientsToShopping(days)
                    Toast.makeText(
                        context,
                        if (n > 0) "$n malzeme alışveriş listesine eklendi" else "Eklenecek yeni malzeme yok",
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                enabled = plannedRecipes.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.ShoppingCart, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Bu haftanın malzemelerini listeye ekle")
            }
            Text(
                "Yalnızca tarif seçilen öğünlerin malzemeleri eklenir; listede zaten olanlar ve tuz, su gibi temel malzemeler atlanır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }

    editing?.let { (day, slot) ->
        MealDialog(vm, day, slot, onDismiss = { editing = null })
    }
}

@Composable
private fun MealDialog(vm: AppViewModel, day: Long, slot: MealSlot, onDismiss: () -> Unit) {
    val current = vm.meals[mealId(day, slot)]
    var recipeId by remember { mutableStateOf(current?.recipeId) }
    var text by remember { mutableStateOf(current?.text ?: "") }
    var search by remember { mutableStateOf("") }
    val shown = vm.recipes.filter { search.isBlank() || it.name.contains(search.trim(), ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${dayLabel.format(Date(day))} · ${slot.label.lowercase()}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (vm.recipes.isEmpty()) {
                    Text(
                        "Henüz tarif yok. Tarifler sekmesinden ekleyebilir ya da aşağıya yemeğin adını yazabilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    if (vm.recipes.size > 8) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            label = { Text("Tarif ara") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text("Tariflerden seç", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        shown.forEach { r ->
                            FilterChip(
                                selected = recipeId == r.id,
                                onClick = {
                                    recipeId = if (recipeId == r.id) null else r.id
                                    if (recipeId != null) text = ""
                                },
                                label = { Text(r.name) },
                            )
                        }
                    }
                }
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        if (it.isNotBlank()) recipeId = null
                    },
                    label = { Text("Ya da yemeği yazın") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.setMeal(day, slot, recipeId, text)
                onDismiss()
            }) { Text("Kaydet") }
        },
        dismissButton = {
            Row {
                if (current != null) {
                    TextButton(onClick = {
                        vm.setMeal(day, slot, null, "")
                        onDismiss()
                    }) { Text("Kaldır") }
                }
                TextButton(onClick = onDismiss) { Text("Vazgeç") }
            }
        },
    )
}

// =====================================================================
// Tarifler
// =====================================================================

@Composable
fun RecipesView(vm: AppViewModel, modifier: Modifier) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf<Recipe?>(null) }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = Recipe(name = "") },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Tarif ekle") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val missingSamples = SampleRecipes.count { s -> vm.recipes.none { it.name.equals(s.name, ignoreCase = true) } }
            if (vm.recipes.isEmpty() || missingSamples > 0) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                if (vm.recipes.isEmpty()) "Tarifleriniz burada durur; eşinizle ortaktır."
                                else "Hazır örnek tarifler",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "Kendi tariflerinizi ekleyebilir ya da mercimek çorbası, kuru fasulye, karnıyarık gibi " +
                                    "$missingSamples hazır tarifi ekleyip istediğiniz gibi değiştirebilirsiniz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (missingSamples > 0) {
                                OutlinedButton(
                                    onClick = {
                                        val n = vm.addSampleRecipes()
                                        Toast.makeText(context, "$n tarif eklendi", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.padding(top = 8.dp),
                                ) { Text("Örnek tarifleri ekle") }
                            }
                        }
                    }
                }
            }
            items(vm.recipes, key = { it.id }) { r ->
                Card(Modifier.fillMaxWidth().clickable { editing = r }) {
                    Column(Modifier.padding(14.dp)) {
                        Text(r.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (r.ingredients.isNotEmpty()) {
                            Text(
                                r.ingredients.joinToString(", ") { splitQuantity(it).first },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }

    editing?.let { r ->
        RecipeDialog(
            initial = r,
            onDismiss = { editing = null },
            onSave = {
                vm.saveRecipe(it)
                editing = null
            },
            onDelete = if (r.id.isEmpty()) null else ({
                vm.deleteRecipe(r)
                editing = null
            }),
            onAddToShopping = if (r.id.isEmpty()) null else ({
                val n = vm.addShoppingItems(r.ingredients.map { splitQuantity(it) })
                Toast.makeText(context, if (n > 0) "$n malzeme listeye eklendi" else "Hepsi listede zaten var", Toast.LENGTH_SHORT).show()
            }),
        )
    }
}

@Composable
private fun RecipeDialog(
    initial: Recipe,
    onDismiss: () -> Unit,
    onSave: (Recipe) -> Unit,
    onDelete: (() -> Unit)?,
    onAddToShopping: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial.name) }
    var ingredients by remember { mutableStateOf(initial.ingredients.joinToString("\n")) }
    var instructions by remember { mutableStateOf(initial.instructions) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isEmpty()) "Yeni tarif" else "Tarif") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Yemeğin adı") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = ingredients,
                    onValueChange = { ingredients = it },
                    label = { Text("Malzemeler (her satıra bir tane)") },
                    placeholder = { Text("2 su bardağı pirinç\n1 adet soğan") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Yapılışı (isteğe bağlı)") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (onAddToShopping != null || onDelete != null) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Row {
                        if (onAddToShopping != null) {
                            TextButton(onClick = onAddToShopping) {
                                Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Malzemeleri listeye ekle")
                            }
                        }
                        if (onDelete != null) {
                            TextButton(onClick = { if (confirmDelete) onDelete() else confirmDelete = true }) {
                                Text(if (confirmDelete) "Emin misiniz?" else "Sil", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            ingredients = ingredients.lines().map { it.trim().trimStart('-', '•', '*').trim() }.filter { it.isNotEmpty() },
                            instructions = instructions.trim(),
                        )
                    )
                },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
