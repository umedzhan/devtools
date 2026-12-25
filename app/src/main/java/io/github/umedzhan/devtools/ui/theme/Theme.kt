package io.github.umedzhan.devtools.ui.theme

import android.os.Build
import android.provider.Settings.Global
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.Settings
import io.github.umedzhan.devtools.ThemeMode
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.DynamicScheme
import com.materialkolor.scheme.SchemeVibrant

val Mono = FontFamily(Font(R.font.jetbrains_mono_regular), Font(R.font.jetbrains_mono_medium, FontWeight.Medium))

private const val SEED = 0xFF4A4FD0.toInt()

private fun brandScheme(dark: Boolean): ColorScheme {
    val s = SchemeVibrant(Hct.fromInt(SEED), dark, 0.0, ColorSpec.SpecVersion.SPEC_2025, DynamicScheme.Platform.PHONE)
    return lightColorScheme(
        primary = Color(s.primary), onPrimary = Color(s.onPrimary), primaryContainer = Color(s.primaryContainer), onPrimaryContainer = Color(s.onPrimaryContainer),
        inversePrimary = Color(s.inversePrimary), secondary = Color(s.secondary), onSecondary = Color(s.onSecondary),
        secondaryContainer = Color(s.secondaryContainer), onSecondaryContainer = Color(s.onSecondaryContainer),
        tertiary = Color(s.tertiary), onTertiary = Color(s.onTertiary), tertiaryContainer = Color(s.tertiaryContainer), onTertiaryContainer = Color(s.onTertiaryContainer),
        background = Color(s.background), onBackground = Color(s.onBackground), surface = Color(s.surface), onSurface = Color(s.onSurface),
        surfaceVariant = Color(s.surfaceVariant), onSurfaceVariant = Color(s.onSurfaceVariant), surfaceTint = Color(s.surfaceTint),
        inverseSurface = Color(s.inverseSurface), inverseOnSurface = Color(s.inverseOnSurface), error = Color(s.error), onError = Color(s.onError),
        errorContainer = Color(s.errorContainer), onErrorContainer = Color(s.onErrorContainer), outline = Color(s.outline), outlineVariant = Color(s.outlineVariant),
        scrim = Color(s.scrim), surfaceBright = Color(s.surfaceBright), surfaceDim = Color(s.surfaceDim), surfaceContainer = Color(s.surfaceContainer),
        surfaceContainerHigh = Color(s.surfaceContainerHigh), surfaceContainerHighest = Color(s.surfaceContainerHighest),
        surfaceContainerLow = Color(s.surfaceContainerLow), surfaceContainerLowest = Color(s.surfaceContainerLowest),
    )
}

/** Sarlavhalar uchun kuchliroq vazn: ekran nomi va javob holati bir qarashda topilsin. */
private val type = Typography().run {
    fun TextStyle.bold(w: Int = 700) = copy(fontWeight = FontWeight(w))
    copy(
        displayMediumEmphasized = displayMediumEmphasized.bold(800), displaySmallEmphasized = displaySmallEmphasized.bold(800),
        headlineMediumEmphasized = headlineMediumEmphasized.bold(), headlineSmallEmphasized = headlineSmallEmphasized.bold(),
        titleLargeEmphasized = titleLargeEmphasized.bold(), titleMediumEmphasized = titleMediumEmphasized.bold(), titleSmallEmphasized = titleSmallEmphasized.bold(),
    )
}

@Composable
fun Settings.isDark(): Boolean = when (theme) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.DARK -> true; ThemeMode.LIGHT -> false }

@Composable
fun DevToolsTheme(settings: Settings, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = settings.isDark()
    val colors = remember(settings.dynamic, dark, context) {
        if (settings.dynamic && Build.VERSION.SDK_INT >= 31) { if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context) } else brandScheme(dark)
    }
    // Tizimda animatsiya o'chirilgan bo'lsa, prujinali harakat ham kerak emas
    val calm = remember(context) { Global.getFloat(context.contentResolver, Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    MaterialExpressiveTheme(colorScheme = colors, motionScheme = if (calm) MotionScheme.standard() else MotionScheme.expressive(), typography = type, content = content)
}
