package com.example.tascade.ui.pomodoro.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.tascade.ui.theme.TascadeTheme

/** A hold must last this long before it starts repeating. A shorter press is a single tap. */
internal const val HOLD_REPEAT_DELAY_MS = 400L
internal const val HOLD_REPEAT_INTERVAL_MS = 100L

@Composable
fun IncrementButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) = AdjusterButton(Icons.Filled.Add, modifier, onClick)

@Composable
fun DecrementButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) = AdjusterButton(Icons.Default.Remove, modifier, onClick)

@Composable
private fun AdjusterButton(
    icon: ImageVector,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val scope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }
    val pressAnimationScale by animateDpAsState(
        targetValue = if (isPressed) 0.dp else -4.dp
    )
    Box(
        modifier = modifier
            .height(40.dp)
            .aspectRatio(1f)
            .background(color = TascadeTheme.colors.border)
            .fillMaxWidth(0.9f)
    ) {
        Box(
            modifier
                .height(40.dp)
                .offset(x = pressAnimationScale, y = pressAnimationScale)
                .background(color = TascadeTheme.colors.surface)
                .border(color = TascadeTheme.colors.border, shape = RectangleShape, width = 2.dp)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            isPressed = true
                            var repeating = false
                            val repeatJob = scope.launch {
                                delay(HOLD_REPEAT_DELAY_MS)
                                repeating = true
                                while (true) {
                                    currentOnClick()
                                    delay(HOLD_REPEAT_INTERVAL_MS)
                                }
                            }
                            val released = tryAwaitRelease()
                            repeatJob.cancel()
                            isPressed = false
                            // A quick press and release is exactly one step.
                            if (released && !repeating) currentOnClick()
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(25.dp),
                tint = TascadeTheme.colors.onSurface
            )
        }
    }
}
