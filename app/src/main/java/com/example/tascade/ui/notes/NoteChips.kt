package com.example.tascade.ui.notes

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme

/** Small selectable neo-brutalist chip with a black offset shadow and a press animation. */
@Composable
fun NeoChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = TascadeTheme.colors.primary
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val offset by animateDpAsState(targetValue = if (isPressed) 0.dp else (-3).dp, label = "ChipPress")
    Box(
        modifier = modifier
            .background(TascadeTheme.colors.border)
            .padding(start = 3.dp, top = 3.dp)
            .clickable(onClick = onClick, interactionSource = interactionSource, indication = null)
    ) {
        Box(
            modifier = Modifier
                .offset(x = offset, y = offset)
                .background(if (selected) selectedColor else TascadeTheme.colors.surface)
                .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                color = if (selected) TascadeTheme.colors.onPrimary else TascadeTheme.colors.onSurface,
                fontSize = 18.sp,
                fontFamily = BebasNeue,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
