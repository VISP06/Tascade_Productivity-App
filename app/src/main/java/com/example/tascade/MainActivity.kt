package com.example.tascade

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.tascade.data.UiPreferences
import com.example.tascade.ui.TascadeApp
import com.example.tascade.ui.theme.TascadeTheme
import com.example.tascade.ui.theme.resolveDark
import com.example.tascade.widget.TascadeWidgetProvider
import com.example.tascade.widget.WidgetCommand
import com.example.tascade.widget.WidgetCommands
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only a fresh launch carries a widget command. After rotation the same intent must not run again.
        if (savedInstanceState == null) handleWidgetIntent(intent)
        val preferences = UiPreferences(applicationContext)
        // One small blocking read so the first frame already has the saved theme (no light flash in dark mode).
        val initialMode = runBlocking { preferences.themeMode.first() }
        setContent {
            val mode by preferences.themeMode.collectAsState(initial = initialMode)
            val dark = resolveDark(mode, isSystemInDarkTheme())
            // Status and navigation bar icons follow the chosen theme, not only the system's.
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                TascadeWidgetProvider.refresh(applicationContext)
                onDispose { }
            }
            TascadeTheme(mode) {
                TascadeApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        val command = when (intent?.action) {
            TascadeWidgetProvider.ACTION_START -> WidgetCommand.START
            TascadeWidgetProvider.ACTION_PAUSE -> WidgetCommand.PAUSE
            TascadeWidgetProvider.ACTION_RESET -> WidgetCommand.RESET
            else -> null
        } ?: return
        // Clear the action so recreating the activity does not replay the command.
        intent?.action = null
        WidgetCommands.flow.tryEmit(command)
    }
}
