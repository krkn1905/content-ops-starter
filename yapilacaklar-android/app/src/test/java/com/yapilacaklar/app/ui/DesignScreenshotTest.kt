@file:OptIn(ExperimentalMaterial3Api::class)

package com.yapilacaklar.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yapilacaklar.app.data.Category
import com.yapilacaklar.app.data.ShoppingItem
import com.yapilacaklar.app.data.Task
import com.yapilacaklar.app.ui.theme.AjandaTheme
import com.yapilacaklar.app.ui.theme.appBarColors
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Tasarımı görmek için ekran görüntüsü üretir (uygulamaya girmez).
 * Çalıştırma: ./gradlew testDebugUnitTest --tests '*DesignScreenshotTest*' -Pscreenshots
 * Görüntüler build/ekranlar klasörüne yazılır.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h851dp-xxhdpi")
class DesignScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @org.junit.Before
    fun onlyWhenAsked() {
        org.junit.Assume.assumeTrue(System.getProperty("screenshots") != null)
    }

    private fun save(name: String) {
        rule.waitForIdle()
        val v = rule.activity.window.decorView.rootView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        val dir = File("build/ekranlar").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val now = System.currentTimeMillis()
    private val cats = listOf(Category("1", "Ev", 0xFF4F46E5), Category("2", "Sağlık", 0xFFDB2777), Category("3", "İş", 0xFF0D9488))

    @Composable
    private fun BottomBar(selected: Int) {
        val tabs = listOf(
            "İşler" to Icons.Filled.Check, "Alışveriş" to Icons.Filled.ShoppingCart, "İnşaat" to Icons.Filled.Home,
            "Altın" to Icons.Filled.Star, "Oyunlar" to Icons.Filled.Star, "Ayarlar" to Icons.Filled.Settings,
        )
        Column {
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                tabs.forEachIndexed { i, (l, ic) ->
                    NavigationBarItem(
                        selected = i == selected, onClick = {},
                        icon = { Icon(ic, null) },
                        label = { Text(l, maxLines = 1, softWrap = false, fontSize = 10.5.sp, fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Medium) },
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
    }

    @Test
    fun today() {
        rule.setContent {
            AjandaTheme {
                Scaffold(
                    topBar = {
                        Column {
                            TopAppBar(title = { Text("Yapılacaklar") }, colors = appBarColors())
                            TabRow(selectedTabIndex = 0) {
                                Tab(unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, selected = true, onClick = {}, text = { Text("Bugün") })
                                Tab(unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, selected = false, onClick = {}, text = { Text("Tüm işler") })
                            }
                        }
                    },
                    bottomBar = { BottomBar(0) },
                    floatingActionButton = { FloatingActionButton(onClick = {}) { Icon(Icons.Filled.Add, null) } },
                ) { p ->
                    Column(Modifier.padding(p).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TodayHero("Ahmet", now, 3, 1, 2, 5, "öğle mercimek çorbası · akşam karnıyarık")
                        Text("Bugün", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 10.dp))
                        TaskCard(Task(title = "Faturaları öde", note = "Elektrik ve doğalgaz", dueAt = now + 3_600_000, categoryId = "1"), cats[0], "Siz", true, {}, {}, {})
                        TaskCard(Task(title = "Doktor randevusu", dueAt = now + 7_200_000), cats[1], "Şeyma", false, {}, {}, {})
                        TaskCard(Task(title = "Ustayla görüş", done = true, dueAt = now - 3_600_000), cats[2], "Siz", true, {}, {}, {})
                    }
                }
            }
        }
        save("bugun")
    }

    @Test
    fun shopping() {
        rule.setContent {
            AjandaTheme {
                Scaffold(
                    topBar = {
                        Column {
                            TopAppBar(
                                title = {
                                    Column {
                                        Text("Alışveriş Listesi")
                                        Text("4 ürün alınacak", style = MaterialTheme.typography.bodySmall)
                                    }
                                },
                                actions = { IconButton(onClick = {}) { Icon(Icons.Filled.Share, null) } },
                                colors = appBarColors(MaterialTheme.colorScheme.secondary),
                            )
                            TabRow(selectedTabIndex = 0) {
                                Tab(unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, selected = true, onClick = {}, text = { Text("Liste") })
                                Tab(unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, selected = false, onClick = {}, text = { Text("Yemek planı") })
                                Tab(unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, selected = false, onClick = {}, text = { Text("Tarifler") })
                            }
                        }
                    },
                    bottomBar = { BottomBar(1) },
                ) { p ->
                    Column(Modifier.padding(p).padding(12.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            ShoppingItem(id = "1", name = "Domates", quantity = "2 kg"),
                            ShoppingItem(id = "2", name = "Ekmek"),
                            ShoppingItem(id = "3", name = "Süt", quantity = "1 lt"),
                            ShoppingItem(id = "4", name = "Zeytinyağı", quantity = "1 şişe"),
                            ShoppingItem(id = "5", name = "Yumurta", quantity = "30'lu", bought = true),
                        ).forEach { ShoppingItemRow(it, {}, {}, {}) }
                    }
                }
            }
        }
        save("alisveris")
    }
}
