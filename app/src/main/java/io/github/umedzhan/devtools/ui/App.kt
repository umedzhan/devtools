package io.github.umedzhan.devtools.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVerticalCircle
import androidx.compose.material.icons.outlined.SwapVerticalCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.Settings
import io.github.umedzhan.devtools.ui.api.ApiScreen
import io.github.umedzhan.devtools.ui.home.ToolsScreen
import io.github.umedzhan.devtools.ui.settings.SettingsScreen

private enum class Tab(val label: Int, val icon: ImageVector, val selected: ImageVector) {
    TOOLS(R.string.nav_tools, Icons.Outlined.Build, Icons.Rounded.Build),
    API(R.string.nav_api, Icons.Outlined.SwapVerticalCircle, Icons.Rounded.SwapVerticalCircle),
    SETTINGS(R.string.nav_settings, Icons.Outlined.Settings, Icons.Rounded.Settings),
}

/** Ro'yxat va tafsilot yonma-yon turadigan kenglik (Android "expanded" oynasi). */
private val WIDE = 840.dp

@Composable
fun App(settings: Settings) {
    var tab by rememberSaveable { mutableStateOf(Tab.TOOLS) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= WIDE
        NavigationSuiteScaffold(navigationItems = {
            Tab.entries.forEach { t ->
                NavigationSuiteItem(t == tab, { tab = t }, { Icon(if (t == tab) t.selected else t.icon, null) }, { Text(stringResource(t.label)) })
            }
        }) {
            BackHandler(tab != Tab.TOOLS) { tab = Tab.TOOLS }
            rememberSaveableStateHolder().SaveableStateProvider(tab) {
                when (tab) {
                    Tab.TOOLS -> ToolsScreen(settings, wide)
                    Tab.API -> ApiScreen(wide)
                    Tab.SETTINGS -> SettingsScreen(settings)
                }
            }
        }
    }
}
