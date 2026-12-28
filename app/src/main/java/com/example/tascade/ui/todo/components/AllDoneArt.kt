package com.example.tascade.ui.todo.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.ui.theme.BebasNeue

private val OutlineSteps = listOf(14.dp, 7.dp)

/**
 * The "ALL DONE!" artwork for dark mode: solid green slanted letters with green outline copies stacked above and
 * below. Light mode keeps the original PNGs.
 */
@Composable
fun AllDoneArt(color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .padding(vertical = 16.dp)
            .semantics { contentDescription = "All done!" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        StackedWord("ALL", color)
        StackedWord("DONE !", color)
    }
}

@Composable
private fun StackedWord(text: String, color: Color) {
    val base = TextStyle(
        fontFamily = BebasNeue,
        fontWeight = FontWeight.Bold,
        fontSize = 112.sp,
        letterSpacing = 4.sp,
        textGeometricTransform = TextGeometricTransform(skewX = -0.25f)
    )
    Box(contentAlignment = Alignment.Center) {
        for (step in OutlineSteps) {
            OutlineCopy(text, base, color, -step)
            OutlineCopy(text, base, color, step)
        }
        androidx.compose.material3.Text(text = text, style = base.copy(color = color))
    }
}

@Composable
private fun OutlineCopy(text: String, base: TextStyle, color: Color, dy: Dp) {
    androidx.compose.material3.Text(
        text = text,
        style = base.copy(color = color, drawStyle = Stroke(width = 4f)),
        modifier = Modifier.offset(y = dy)
    )
}
