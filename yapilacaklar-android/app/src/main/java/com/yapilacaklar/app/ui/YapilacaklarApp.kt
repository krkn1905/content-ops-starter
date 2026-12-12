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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.activity.compose.BackHandler
import com.yapilacaklar.app.AppLaunch
import com.yapilacaklar.app.ui.altin.GoldScreen
import com.yapilacaklar.app.ui.oyun.GamesScreen
import com.yapilacaklar.app.ui.insaat.BuildScreen

private val AppColors = lightColorScheme(
    primary = Color(0xFF3949AB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF001257),
    secondary = Color(0xFF00897B),
    secondaryContainer = Color(0xFFB2DFDB),
    error = Color(0xFFD32F2F),
)

@Composable
fun YapilacaklarApp(vm: AppViewModel = viewModel()) {
    MaterialTheme(colorScheme = AppColors) {
        if (vm.familyCode == null) {
            SetupScreen(vm)
            return@MaterialTheme
        }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.resync() }
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var showCategories by rememberSaveable { mutableStateOf(false) }
        var showGames by rememberSaveable { mutableStateOf(false) }
        // Widget'tan "yeni iş" istenince İşler sekmesine geç.
        LaunchedEffect(AppLaunch.newTaskRequest) { if (AppLaunch.newTaskRequest > 0) tab = 0 }
        Scaffold(
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = !showGames && tab == 0,
                        onClick = { tab = 0; showGames = false },
                        icon = { Icon(Icons.Filled.Check, contentDescription = null) },
                        label = { Text("İşler", maxLines = 1) },
                    )
                    NavigationBarItem(
                        selected = !showGames && tab == 1,
                        onClick = { tab = 1; showGames = false },
                        icon = { Icon(Icons.Filled.ShoppingCart, contentDescription = null) },
                        label = { Text("Alışveriş", maxLines = 1) },
                    )
                    NavigationBarItem(
                        selected = !showGames && tab == 2,
                        onClick = { tab = 2; showGames = false },
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        label = { Text("İnşaat", maxLines = 1) },
                    )
                    NavigationBarItem(
                        selected = !showGames && tab == 3,
                        onClick = { tab = 3; showGames = false },
                        icon = { Icon(Icons.Filled.Star, contentDescription = null) },
                        label = { Text("Altın", maxLines = 1) },
                    )
                    NavigationBarItem(
                        selected = !showGames && tab == 4,
                        onClick = { tab = 4; showGames = false },
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        label = { Text("Ayarlar", maxLines = 1) },
                    )
                }
            },
        ) { padding ->
            val modifier = Modifier.padding(padding).consumeWindowInsets(padding)
            if (showGames) {
                GamesScreen(vm, modifier, onBack = { showGames = false })
                return@Scaffold
            }
            when (tab) {
                0 -> TasksScreen(vm, modifier, onOpenGames = { showGames = true })
                1 -> ShoppingScreen(vm, modifier)
                2 -> BuildScreen(vm, modifier)
                3 -> GoldScreen(vm, modifier)
                else -> if (showCategories) {
                    BackHandler { showCategories = false }
                    CategoriesScreen(vm, modifier, onBack = { showCategories = false })
                } else {
                    SettingsScreen(vm, modifier, onOpenCategories = { showCategories = true }, onOpenGames = { showGames = true })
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
