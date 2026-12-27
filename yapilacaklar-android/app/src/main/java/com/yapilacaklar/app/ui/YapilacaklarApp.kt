package com.yapilacaklar.app.ui

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.yapilacaklar.app.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBarItemDefaults
import com.yapilacaklar.app.ui.theme.AjandaTheme
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.activity.compose.BackHandler
import com.yapilacaklar.app.AppLaunch
import com.yapilacaklar.app.ui.altin.GoldScreen
import com.yapilacaklar.app.ui.oyun.GamesScreen
import com.yapilacaklar.app.ui.insaat.BuildScreen


@Composable
fun YapilacaklarApp(vm: AppViewModel = viewModel()) {
    AjandaTheme {
        if (vm.familyCode == null) {
            SetupScreen(vm)
            return@AjandaTheme
        }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.resync() }
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var showCategories by rememberSaveable { mutableStateOf(false) }
        // Widget'tan "yeni iş" istenince İşler sekmesine geç.
        LaunchedEffect(AppLaunch.newTaskRequest) { if (AppLaunch.newTaskRequest > 0) tab = 0 }
        val tabs = listOf(
            "İşler" to rememberVectorPainter(Icons.Filled.Check),
            "Alışveriş" to rememberVectorPainter(Icons.Filled.ShoppingCart),
            "İnşaat" to rememberVectorPainter(Icons.Filled.Home),
            "Altın" to rememberVectorPainter(Icons.Filled.Star),
            "Oyunlar" to painterResource(R.drawable.ic_puzzle),
            "Ayarlar" to rememberVectorPainter(Icons.Filled.Settings),
        )
        Scaffold(
            bottomBar = {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                        tabs.forEachIndexed { i, (label, icon) ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = { Icon(icon, contentDescription = null) },
                                label = {
                                    Text(
                                        label,
                                        maxLines = 1,
                                        softWrap = false,
                                        fontSize = 10.5.sp,
                                        fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            val modifier = Modifier.padding(padding).consumeWindowInsets(padding)
            when (tab) {
                0 -> TasksScreen(vm, modifier, onOpenGames = { tab = 4 })
                1 -> ShoppingScreen(vm, modifier)
                2 -> BuildScreen(vm, modifier)
                3 -> GoldScreen(vm, modifier)
                4 -> GamesScreen(vm, modifier)
                else -> if (showCategories) {
                    BackHandler { showCategories = false }
                    CategoriesScreen(vm, modifier, onBack = { showCategories = false })
                } else {
                    SettingsScreen(vm, modifier, onOpenCategories = { showCategories = true })
                }
            }
        }
        ExactAlarmPrompt()
    }
}

/**
 * Android 12+ cihazlarda hatırlatmaların tam zamanında çalması için
 * "Alarm ve hatırlatıcılar" izni gerekir. Kapalıysa kullanıcıya bir kez sorulur.
 */
@Composable
private fun ExactAlarmPrompt() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val context = LocalContext.current
    val alarmManager = remember { context.getSystemService(AlarmManager::class.java) }
    val prefs = remember { context.getSharedPreferences("ayarlar", android.content.Context.MODE_PRIVATE) }
    var show by remember {
        mutableStateOf(!alarmManager.canScheduleExactAlarms() && !prefs.getBoolean("exact_alarm_asked", false))
    }
    if (!show) return
    fun close() {
        show = false
        prefs.edit().putBoolean("exact_alarm_asked", true).apply()
    }
    AlertDialog(
        onDismissRequest = { close() },
        title = { Text("Tam zamanında hatırlatma") },
        text = {
            Text(
                "Hatırlatmaların tam saatinde gelmesi için \"Alarm ve hatırlatıcılar\" iznini açmanız önerilir. " +
                    "Açmazsanız bildirimler birkaç dakika gecikebilir."
            )
        },
        confirmButton = {
            TextButton(onClick = {
                close()
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                )
            }) { Text("İzni aç") }
        },
        dismissButton = { TextButton(onClick = { close() }) { Text("Şimdi değil") } },
    )
}
