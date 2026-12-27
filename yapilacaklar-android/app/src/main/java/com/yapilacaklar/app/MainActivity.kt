package com.yapilacaklar.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.yapilacaklar.app.reminder.ReminderScheduler
import com.yapilacaklar.app.ui.YapilacaklarApp
import com.yapilacaklar.app.widget.TodayWidget

class MainActivity : ComponentActivity() {

    private val permissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE),
        )
        super.onCreate(savedInstanceState)
        ReminderScheduler.createChannels(this)

        // Bildirim ve takvim izinleri ilk açılışta bir kez istenir.
        val wanted = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
            add(Manifest.permission.READ_CALENDAR)
            add(Manifest.permission.WRITE_CALENDAR)
        }.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (savedInstanceState == null && wanted.isNotEmpty()) {
            permissions.launch(wanted.toTypedArray())
        }

        if (savedInstanceState == null) handleIntent(intent)
        setContent { YapilacaklarApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Widget'taki "+" düğmesi yeni iş penceresini açar. */
    private fun handleIntent(intent: Intent?) {
        if (intent?.action == TodayWidget.ACTION_NEW_TASK) {
            AppLaunch.newTaskRequest++
        }
    }
}

/** Uygulama dışından gelen istekler (ör. widget) için köprü. */
object AppLaunch {
    /** Her artışta İşler sekmesinde yeni iş penceresi açılır. */
    var newTaskRequest by mutableIntStateOf(0)
}
