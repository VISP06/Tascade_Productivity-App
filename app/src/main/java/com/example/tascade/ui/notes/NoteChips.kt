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

/** Small selectable neo-brutalist chip with a black offset shadow and a press animation. */
@Composable
fun NeoChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = Color(0xFF1A237E)
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val offset by animateDpAsState(targetValue = if (isPressed) 0.dp else (-3).dp, label = "ChipPress")
    Box(
        modifier = modifier
            .background(Color.Black)
            .padding(start = 3.dp, top = 3.dp)
            .clickable(onClick = onClick, interactionSource = interactionSource, indication = null)
    ) {
        Box(
            modifier = Modifier
                .offset(x = offset, y = offset)
                .background(if (selected) selectedColor else Color.White)
                .border(width = 2.dp, color = Color.Black, shape = RectangleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                color = if (selected) Color.White else Color.Black,
                fontSize = 18.sp,
                fontFamily = BebasNeue,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
