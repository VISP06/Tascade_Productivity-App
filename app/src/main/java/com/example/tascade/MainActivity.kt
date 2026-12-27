package com.example.tascade

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.tascade.ui.TascadeApp
import com.example.tascade.ui.theme.TascadeTheme
import com.example.tascade.widget.TascadeWidgetProvider
import com.example.tascade.widget.WidgetCommand
import com.example.tascade.widget.WidgetCommands

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only a fresh launch carries a widget command. After rotation the same intent must not run again.
        if (savedInstanceState == null) handleWidgetIntent(intent)
        setContent {
            TascadeTheme {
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
