@file:OptIn(ExperimentalMaterial3Api::class)

package com.yapilacaklar.app.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.painterResource
import com.yapilacaklar.app.AppLaunch
import com.yapilacaklar.app.R
import com.yapilacaklar.app.data.VoiceParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.yapilacaklar.app.data.Category
import com.yapilacaklar.app.data.Member
import com.yapilacaklar.app.sync.CalendarSync
import com.yapilacaklar.app.data.Task
import java.util.Calendar

/** Kategori filtresi: null = tümü, NO_CATEGORY = kategorisiz, diğerleri kategori id. */
private const val NO_CATEGORY = "__kategorisiz__"

@Composable
fun TasksScreen(vm: AppViewModel, modifier: Modifier = Modifier, onOpenGames: () -> Unit = {}) {
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var showDone by rememberSaveable { mutableStateOf(true) }
    var onlyMine by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var creating by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Task?>(null) }
    var view by rememberSaveable { mutableIntStateOf(0) }
    var prefill by remember { mutableStateOf<Task?>(null) }
    var handledLaunch by rememberSaveable { mutableIntStateOf(0) }
    val voice = rememberVoiceInput("Ne yapılacak? Örn. \"yarın saat 3'te annemi ara\"") { text ->
        val v = VoiceParser.parse(text)
        prefill = Task(title = v.title, dueAt = v.dueAt)
        creating = true
    }
    // Widget'taki "+" düğmesi
    LaunchedEffect(AppLaunch.newTaskRequest) {
        if (AppLaunch.newTaskRequest > handledLaunch) {
            handledLaunch = AppLaunch.newTaskRequest
            prefill = null
            creating = true
        }
    }

    if (filter != null && filter != NO_CATEGORY && vm.categories.none { it.id == filter }) filter = null

    val visible = vm.tasks.filter { task ->
        (showDone || !task.done) && (!onlyMine || task.isFor(vm.memberId)) && when (filter) {
            null -> true
            NO_CATEGORY -> task.categoryId == null
            else -> task.categoryId == filter
        }
    }
    val openCount = vm.tasks.count { !it.done }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Yapılacaklar")
                        Text(
                            "$openCount iş bekliyor",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Menü")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (showDone) "Tamamlananları gizle" else "Tamamlananları göster") },
                            onClick = { showDone = !showDone; menuOpen = false },
                        )
                        DropdownMenuItem(
                            text = { Text(if (onlyMine) "Tüm işleri göster" else "Sadece benim işlerim") },
                            onClick = { onlyMine = !onlyMine; menuOpen = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Tamamlananları sil") },
                            onClick = { vm.deleteDoneTasks(); menuOpen = false },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SmallFloatingActionButton(onClick = voice) {
                    Icon(painterResource(R.drawable.ic_mic), contentDescription = "Sesle iş ekle")
                }
                Spacer(Modifier.size(12.dp))
                FloatingActionButton(onClick = { prefill = null; creating = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "Yeni iş ekle")
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = view) {
                Tab(selected = view == 0, onClick = { view = 0 }, text = { Text("Bugün") })
                Tab(selected = view == 1, onClick = { view = 1 }, text = { Text("Tüm işler") })
            }
            if (view == 0) {
                TodayView(
                    vm = vm,
                    onlyMine = onlyMine,
                    onEdit = { editing = it },
                    onDelete = { toDelete = it },
                    onOpenGames = onOpenGames,
                )
                return@Column
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("Tümü") })
                }
                items(vm.categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = filter == cat.id,
                        onClick = { filter = cat.id },
                        label = { Text(cat.name) },
                        leadingIcon = { ColorDot(cat.color) },
                    )
                }
                item {
                    FilterChip(
                        selected = filter == NO_CATEGORY,
                        onClick = { filter = NO_CATEGORY },
                        label = { Text("Kategorisiz") },
                    )
                }
            }

            if (visible.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Henüz bir iş yok.\nEklemek için sağ alttaki + düğmesine dokunun.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(visible, key = { it.id }) { task ->
                        TaskCard(
                            task = task,
                            category = vm.categoryOf(task),
                            assigneeName = vm.memberName(task.assignee),
                            mine = task.assignee == vm.memberId,
                            onToggle = { vm.toggleDone(task) },
                            onClick = { editing = task },
                            onDelete = { toDelete = task },
                        )
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        TaskDialog(
            initial = editing,
            prefill = prefill,
            familyCode = vm.familyCode,
            categories = vm.categories,
            members = vm.members,
            myId = vm.memberId,
            defaultCategoryId = filter?.takeIf { it != NO_CATEGORY },
            onDismiss = { creating = false; editing = null; prefill = null },
            onSave = { task ->
                vm.saveTask(task)
                creating = false
                editing = null
                prefill = null
            },
        )
    }

    toDelete?.let { task ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Silinsin mi?") },
            text = { Text("\"${task.title}\" silinecek.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteTask(task); toDelete = null }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Vazgeç") } },
        )
    }
}

@Composable
fun ColorDot(color: Long, size: Int = 12) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Color(color))
    )
}

@Composable
internal fun TaskCard(
    task: Task,
    category: Category?,
    assigneeName: String,
    mine: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val overdue = !task.done && task.dueAt != null && task.dueAt < System.currentTimeMillis()
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (task.done) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = task.done, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                    color = if (task.done) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                )
                if (task.note.isNotBlank()) {
                    Text(
                        task.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (mine) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.secondaryContainer
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = "Yapacak kişi", modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(2.dp))
                        Text(assigneeName, style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.width(6.dp))
                    if (category != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(category.color).copy(alpha = 0.15f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            ColorDot(category.color, 8)
                            Spacer(Modifier.width(4.dp))
                            Text(category.name, style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                }
                if (task.dueAt != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        if (task.addToCalendar) {
                            Icon(
                                Icons.Filled.DateRange,
                                contentDescription = "Takvime eklendi",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(Modifier.width(2.dp))
                        }
                        if (task.remind && !task.done) {
                            Icon(
                                Icons.Filled.Notifications,
                                contentDescription = "Hatırlatma açık",
                                modifier = Modifier.size(14.dp),
                                tint = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(2.dp))
                        }
                        Text(
                            formatDateTime(task.dueAt) + if (overdue) " (gecikti)" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Sil")
            }
        }
    }
}

@Composable
private fun TaskDialog(
    initial: Task?,
    prefill: Task?,
    familyCode: String?,
    categories: List<Category>,
    members: List<Member>,
    myId: String,
    defaultCategoryId: String?,
    onDismiss: () -> Unit,
    onSave: (Task) -> Unit,
) {
    val context = LocalContext.current
    val calendarPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }
    var title by rememberSaveable { mutableStateOf(initial?.title ?: prefill?.title ?: "") }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    var dueAt by rememberSaveable { mutableStateOf(initial?.dueAt ?: prefill?.dueAt) }
    var categoryId by rememberSaveable { mutableStateOf(initial?.categoryId ?: defaultCategoryId) }
    var remind by rememberSaveable { mutableStateOf(initial?.remind ?: true) }
    var addToCalendar by rememberSaveable { mutableStateOf(initial?.addToCalendar ?: false) }
    var assignee by rememberSaveable { mutableStateOf(initial?.assignee ?: myId) }

    fun pickDateTime() {
        val cal = Calendar.getInstance()
        val start = dueAt
        if (start != null) {
            cal.timeInMillis = start
        } else {
            cal.add(Calendar.HOUR_OF_DAY, 1)
            cal.set(Calendar.MINUTE, 0)
        }
        DatePickerDialog(context, { _, y, m, d ->
            TimePickerDialog(context, { _, h, min ->
                val chosen = Calendar.getInstance().apply {
                    set(y, m, d, h, min, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                dueAt = chosen.timeInMillis
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Yeni iş" else "İşi düzenle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Ne yapılacak?") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Not (isteğe bağlı)") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )

                Spacer(Modifier.size(12.dp))
                Text("Tarih ve saat", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { pickDateTime() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(dueAt?.let { formatDateTime(it) } ?: "Tarih/saat seç")
                    }
                    if (dueAt != null) {
                        IconButton(onClick = { dueAt = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Tarihi kaldır")
                        }
                    }
                }

                Spacer(Modifier.size(12.dp))
                Text("Kim yapacak?", style = MaterialTheme.typography.labelLarge)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(members, key = { it.id }) { m ->
                        FilterChip(
                            selected = assignee == m.id,
                            onClick = { assignee = m.id },
                            label = { Text(if (m.id == myId) "${m.name} (ben)" else m.name) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = assignee.isEmpty(),
                            onClick = { assignee = "" },
                            label = { Text("Herkes") },
                        )
                    }
                }

                if (dueAt != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Yapacak kişiye bildirimle hatırlat", modifier = Modifier.weight(1f))
                        Switch(checked = remind, onCheckedChange = { remind = it })
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { addToCalendar = !addToCalendar },
                    ) {
                        Checkbox(checked = addToCalendar, onCheckedChange = { addToCalendar = it })
                        Text(
                            when {
                                assignee.isEmpty() -> "Herkesin telefon takvimine ekle"
                                assignee == myId -> "Benim telefon takvimime ekle"
                                else -> "Yapacak kişinin telefon takvimine ekle"
                            }
                        )
                    }
                }

                Spacer(Modifier.size(12.dp))
                Text("Kategori", style = MaterialTheme.typography.labelLarge)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    item {
                        FilterChip(
                            selected = categoryId == null,
                            onClick = { categoryId = null },
                            label = { Text("Yok") },
                        )
                    }
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = categoryId == cat.id,
                            onClick = { categoryId = cat.id },
                            label = { Text(cat.name) },
                            leadingIcon = { ColorDot(cat.color) },
                        )
                    }
                }

                Spacer(Modifier.size(12.dp))
                if (initial != null && initial.id.isNotEmpty()) {
                    PhotoStrip(familyCode, myId, initial.id)
                } else {
                    Text(
                        "Fotoğraf eklemek için işi kaydedip yeniden açın.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val base = initial ?: Task(title = "")
                    val calendar = addToCalendar && dueAt != null
                    if (calendar && (assignee.isEmpty() || assignee == myId) && !CalendarSync.hasPermission(context)) {
                        calendarPermission.launch(
                            arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                        )
                    }
                    onSave(
                        base.copy(
                            title = title.trim(),
                            note = note.trim(),
                            dueAt = dueAt,
                            categoryId = categoryId,
                            remind = remind,
                            assignee = assignee,
                            addToCalendar = calendar,
                        )
                    )
                },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
