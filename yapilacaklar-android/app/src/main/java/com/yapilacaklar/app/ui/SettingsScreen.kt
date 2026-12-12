@file:OptIn(ExperimentalMaterial3Api::class)

package com.yapilacaklar.app.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.data.Prefs
import com.yapilacaklar.app.sync.CalendarSync

@Composable
fun SettingsScreen(vm: AppViewModel, modifier: Modifier = Modifier, onOpenCategories: () -> Unit = {}, onOpenGames: () -> Unit = {}) {
    val context = LocalContext.current
    val code = FamilyStore.formatCode(vm.familyCode ?: "")
    var renaming by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    // İzin verildikten sonra takvim listesini yeniden okumak için.
    var refresh by remember { mutableIntStateOf(0) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh++
        vm.resync()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Ayarlar") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---- Ortak liste kodu ----
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Ortak liste kodu", style = MaterialTheme.typography.titleMedium)
                    Text(
                        code,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    Text(
                        "Eşiniz uygulamayı kurup bu kodu girerse aynı listeyi kullanırsınız. Kodu sadece aile üyeleriyle paylaşın.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(8.dp))
                    OutlinedButton(onClick = {
                        shareText(context, "Ajanda+ uygulamasında ortak listemize katılmak için kod: $code")
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Kodu paylaş")
                    }
                }
            }

            // ---- Üyeler ----
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Listeyi kullananlar", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.size(4.dp))
                    vm.members.forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            Icon(Icons.Filled.Person, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (m.id == vm.memberId) "${m.name} (ben)" else m.name, modifier = Modifier.weight(1f))
                            if (m.id == vm.memberId) {
                                TextButton(onClick = { renaming = true }) { Text("Adımı değiştir") }
                            }
                        }
                    }
                }
            }

            // ---- Google Sheets yedeği ----
            SheetsBackupCard(vm)

            // ---- Bulmacalar ----
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Bulmacalar", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Taçlar, İz, Güneş–Ay ve Mini Sudoku. Her gün yeni bulmaca; eşinizle süreleri karşılaştırın.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(8.dp))
                    OutlinedButton(onClick = onOpenGames) { Text("Bulmacaları aç") }
                }
            }

            // ---- Kategoriler ----
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("İş kategorileri", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "İşleri gruplamak için kullanılan kategorileri ekleyin, düzenleyin ya da silin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(8.dp))
                    OutlinedButton(onClick = onOpenCategories) { Text("Kategorileri düzenle") }
                }
            }

            // ---- Takvim ----
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Telefon takvimi", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Size verilen ve \"takvime ekle\" işaretli işler bu telefondaki takviminize otomatik eklenir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(8.dp))
                    key(refresh) {
                        if (!CalendarSync.hasPermission(context)) {
                            Button(onClick = {
                                permission.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                            }) { Text("Takvim iznini ver") }
                        } else {
                            CalendarPicker(onChanged = { vm.resync() })
                        }
                    }
                }
            }

            OutlinedButton(onClick = { confirmLeave = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Bu telefonu ortak listeden çıkar")
            }
        }
    }

    if (renaming) {
        var name by remember { mutableStateOf(vm.myName) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Adınız") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { vm.rename(name); renaming = false }) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Vazgeç") } },
        )
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Listeden çıkılsın mı?") },
            text = {
                Text(
                    "Bu telefon ortak listeden ayrılır. Listedeki işler silinmez; aynı kod ve aynı adla tekrar katılabilirsiniz. " +
                        "Kodu bir yere not ettiğinizden emin olun: $code"
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.leaveFamily(); confirmLeave = false }) { Text("Çık") }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun CalendarPicker(onChanged: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val calendars = remember { CalendarSync.calendars(context) }
    var selected by remember { mutableStateOf(CalendarSync.targetCalendar(context)) }
    var open by remember { mutableStateOf(false) }

    if (calendars.isEmpty()) {
        Text("Telefonda yazılabilir bir takvim bulunamadı.", color = MaterialTheme.colorScheme.error)
        return
    }
    Text("Eklenecek takvim:", style = MaterialTheme.typography.labelLarge)
    Box {
        OutlinedButton(onClick = { open = true }) {
            Text(selected?.let { if (it.account.isNotBlank()) "${it.name} (${it.account})" else it.name } ?: "Seçin")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            calendars.forEach { cal ->
                DropdownMenuItem(
                    text = { Text(if (cal.account.isNotBlank()) "${cal.name} (${cal.account})" else cal.name) },
                    onClick = {
                        prefs.calendarId = cal.id
                        selected = cal
                        open = false
                        onChanged()
                    },
                )
            }
        }
    }
    Text(
        "Not: Takvim değiştirilirse yalnızca bundan sonra eklenecek işler yeni takvime gider.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}


@Composable
private fun SheetsBackupCard(vm: AppViewModel) {
    var url by remember(vm.sheetsUrl) { mutableStateOf(vm.sheetsUrl) }
    var showHelp by remember { mutableStateOf(false) }
    val validUrl = url.trim().startsWith("https://script.google.com/")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Google Sheets yedeği", style = MaterialTheme.typography.titleMedium)
            Text(
                "İşler, alışveriş, inşaat, altın ve yemek planı kayıtlarınız Google E-Tablonuza kopyalanır. " +
                    "Adres girildikten sonra günde bir kez kendiliğinden yedeklenir. Ayar ortaktır; bir kişinin girmesi yeterli.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(8.dp))
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Apps Script web uygulaması adresi") },
                placeholder = { Text("https://script.google.com/macros/s/…/exec") },
                isError = url.isNotBlank() && !validUrl,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (url.trim() != vm.sheetsUrl) {
                    TextButton(enabled = url.isBlank() || validUrl, onClick = { vm.saveSheetsUrl(url) }) { Text("Kaydet") }
                }
                Button(
                    enabled = vm.sheetsUrl.isNotBlank() && !vm.backupBusy,
                    onClick = { vm.backupNow() },
                ) { Text(if (vm.backupBusy) "Yedekleniyor…" else "Şimdi yedekle") }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { showHelp = !showHelp }) { Text(if (showHelp) "Gizle" else "Nasıl kurulur?") }
            }
            if (vm.lastBackupAt > 0) {
                Text(
                    "Son yedek: ${formatDateTime(vm.lastBackupAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            vm.backupMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            if (showHelp) {
                Text(
                    "1) Google Drive'da \"Ajanda+ Yedek\" adlı e-tabloyu açın (yoksa boş bir e-tablo oluşturun).\n" +
                        "2) Uzantılar → Apps Script'i açın, içindekini silip size verilen yedek kodunu yapıştırın, kaydedin.\n" +
                        "3) Dağıt → Yeni dağıtım → tür: Web uygulaması. \"Erişimi olanlar: Herkes\" seçip Dağıt'a basın, izin verin.\n" +
                        "4) Verilen \"/exec\" ile biten adresi buraya yapıştırıp Kaydet'e, sonra Şimdi yedekle'ye basın.\n\n" +
                        "E-tablo ilk yedekte bu ortak listeye bağlanır; adresi bilen başka biri oraya yazamaz.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
