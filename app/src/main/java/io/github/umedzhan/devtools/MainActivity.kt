package io.github.umedzhan.devtools

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.umedzhan.devtools.ui.App
import io.github.umedzhan.devtools.ui.components.LocalAppModel
import io.github.umedzhan.devtools.ui.theme.DevToolsTheme
import io.github.umedzhan.devtools.ui.theme.isDark

// AppCompatActivity: ilova ichida til almashtirish Android 12 va pastda ham ishlashi uchun
class MainActivity : AppCompatActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val loaded by model.settings.collectAsStateWithLifecycle()
            val settings = loaded ?: return@setContent
            val dark = settings.isDark()
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(style, style)
            }
            DevToolsTheme(settings) { CompositionLocalProvider(LocalAppModel provides model) { App(settings) } }
        }
    }
}
