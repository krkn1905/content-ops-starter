@file:OptIn(ExperimentalMaterial3Api::class)

package com.yapilacaklar.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yapilacaklar.app.R

/** Uygulamanın renkleri: yumuşak gri zemin, beyaz kartlar, çivit mavisi ana renk. */
object AppPalette {
    val Indigo = Color(0xFF4F46E5)
    val Violet = Color(0xFF7C3AED)
    val Teal = Color(0xFF0F766E)
    val Orange = Color(0xFFC2410C)
    val Amber = Color(0xFFB45309)
    val Background = Color(0xFFF4F5FA)
    val Ink = Color(0xFF111827)
    val Muted = Color(0xFF6B7280)

    /** Bugün ekranının üst kartı gibi vurgulu alanlar için geçiş. */
    val HeroGradient = Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFFDB2777)))
}

private val Colors = lightColorScheme(
    primary = AppPalette.Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = Color(0xFFEA580C),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEDD5),
    onTertiaryContainer = Color(0xFF431407),
    background = AppPalette.Background,
    onBackground = AppPalette.Ink,
    surface = Color.White,
    onSurface = AppPalette.Ink,
    surfaceVariant = Color(0xFFEEF0F6),
    onSurfaceVariant = AppPalette.Muted,
    surfaceTint = AppPalette.Indigo,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFD),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
    outline = Color(0xFFCBD0DC),
    outlineVariant = Color(0xFFE6E8F0),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2),
)

private val Jakarta = FontFamily(
    Font(R.font.jakarta_regular, FontWeight.Normal),
    Font(R.font.jakarta_medium, FontWeight.Medium),
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
)

private fun Typography.withFont(): Typography {
    fun TextStyle.f(weight: FontWeight? = null) = copy(fontFamily = Jakarta, fontWeight = weight ?: fontWeight)
    return copy(
        displayLarge = displayLarge.f(FontWeight.Bold),
        displayMedium = displayMedium.f(FontWeight.Bold),
        displaySmall = displaySmall.f(FontWeight.Bold),
        headlineLarge = headlineLarge.f(FontWeight.Bold),
        headlineMedium = headlineMedium.f(FontWeight.Bold),
        headlineSmall = headlineSmall.f(FontWeight.Bold),
        titleLarge = titleLarge.f(FontWeight.Bold).copy(fontSize = 21.sp),
        titleMedium = titleMedium.f(FontWeight.SemiBold),
        titleSmall = titleSmall.f(FontWeight.SemiBold),
        bodyLarge = bodyLarge.f(),
        bodyMedium = bodyMedium.f(),
        bodySmall = bodySmall.f(),
        labelLarge = labelLarge.f(FontWeight.SemiBold),
        labelMedium = labelMedium.f(FontWeight.SemiBold),
        labelSmall = labelSmall.f(FontWeight.Medium),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AjandaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Colors,
        typography = Typography().withFont(),
        shapes = AppShapes,
        content = content,
    )
}

/**
 * Üst çubuk: zemine çok hafif bölüm rengi karışır; başlık koyu, simgeler bölüm renginde.
 * Her bölümün (İnşaat, Altın, Oyunlar…) kendi rengi korunur ama göz yormaz.
 */
@Composable
fun appBarColors(accent: Color = MaterialTheme.colorScheme.primary): TopAppBarColors {
    val bg = accent.copy(alpha = 0.10f).compositeOver(MaterialTheme.colorScheme.background)
    return TopAppBarDefaults.topAppBarColors(
        containerColor = bg,
        scrolledContainerColor = bg,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        navigationIconContentColor = accent,
        actionIconContentColor = accent,
    )
}
