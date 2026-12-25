package io.github.umedzhan.devtools.ui.settings

import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import io.github.umedzhan.devtools.BuildConfig
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.Settings
import io.github.umedzhan.devtools.ThemeMode
import io.github.umedzhan.devtools.ui.components.*

@Composable
fun SettingsScreen(settings: Settings) {
    val model = LocalAppModel.current
    Box(Modifier.statusBarsPadding()) {
        ToolPage {
            Text(stringResource(R.string.nav_settings), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.displaySmallEmphasized)
            SectionTitle(stringResource(R.string.set_language))
            val tag = AppCompatDelegate.getApplicationLocales()[0]?.language.orEmpty()
            // Til nomlari o'z tilida yoziladi, tarjima qilinmaydi
            Modes(listOf("", "en", "tg"), tag, { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(it)) }) {
                when (it) { "en" -> "English"; "tg" -> "Тоҷикӣ"; else -> stringResource(R.string.set_language_system) }
            }
            SectionTitle(stringResource(R.string.set_theme))
            Modes(ThemeMode.entries, settings.theme, model::setTheme) {
                stringResource(when (it) { ThemeMode.SYSTEM -> R.string.set_language_system; ThemeMode.LIGHT -> R.string.set_theme_light; ThemeMode.DARK -> R.string.set_theme_dark })
            }
            if (Build.VERSION.SDK_INT >= 31) SegmentedListItem(
                checked = settings.dynamic, onCheckedChange = model::setDynamic, shapes = ListItemDefaults.segmentedShapes(0, 1), colors = listColors(),
                supportingContent = { Text(stringResource(R.string.set_dynamic_hint)) }, trailingContent = { Switch(settings.dynamic, null) },
            ) { Text(stringResource(R.string.set_dynamic)) }
            SectionTitle(stringResource(R.string.set_privacy))
            Text(stringResource(R.string.set_privacy_text), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.set_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
