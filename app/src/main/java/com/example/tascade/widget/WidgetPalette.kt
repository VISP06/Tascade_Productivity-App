package com.example.tascade.widget

import android.content.Context
import android.content.res.Configuration
import com.example.tascade.R
import com.example.tascade.ui.theme.ThemeMode
import com.example.tascade.ui.theme.resolveDark

/** Colours for the home screen widget. RemoteViews cannot read the Compose theme, so the two palettes are listed here. */
internal data class WidgetPalette(
    val backgroundRes: Int,
    val buttonRes: Int,
    val titleColor: Int,
    val textColor: Int,
    val buttonTextColor: Int
)

private val LightWidgetPalette = WidgetPalette(
    backgroundRes = R.drawable.widget_bg,
    buttonRes = R.drawable.widget_button_bg,
    titleColor = 0xFF1A237E.toInt(),
    textColor = 0xFF000000.toInt(),
    buttonTextColor = 0xFFFFFFFF.toInt()
)

private val DarkWidgetPalette = WidgetPalette(
    backgroundRes = R.drawable.widget_bg_dark,
    buttonRes = R.drawable.widget_button_bg_dark,
    titleColor = 0xFFAEB7F0.toInt(),
    textColor = 0xFFF4F1E8.toInt(),
    buttonTextColor = 0xFFFFFFFF.toInt()
)

internal fun widgetPalette(mode: ThemeMode, systemDark: Boolean): WidgetPalette =
    if (resolveDark(mode, systemDark)) DarkWidgetPalette else LightWidgetPalette

internal fun isSystemDark(context: Context): Boolean =
    (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
