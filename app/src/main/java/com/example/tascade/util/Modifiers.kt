package com.example.tascade.util

import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.tascade.ui.theme.TascadeTheme

//extension function which is called in the app composable to make background (apply dots)
fun Modifier.halftoneBackground(
    dotColor: Color? = null, // null: the current theme's dot colour
    dotRadius: Float = 3f, //Size of the dot
    spacing: Float = 30f  //Distance between dots
) = composed {
    val color = dotColor ?: TascadeTheme.colors.halftoneDot
    drawBehind {
        val rows = (size.height / spacing).toInt()
        val cols = (size.width / spacing).toInt()

        for (r in 0..rows) {
            for (c in 0..cols) {
                drawCircle(
                    color = color,
                    radius = dotRadius,
                    center = Offset(c * spacing, r * spacing)
                )
            }
        }
    }
}
