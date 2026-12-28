package com.example.tascade.ui.todo.components


import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.layout.Column
import com.example.tascade.util.formatDeadline
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.R
import com.example.tascade.model.Recurrence
import com.example.tascade.model.Todo
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme


@Composable
fun TodoCard(
    task: Todo,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrentlyChecked: Boolean,
    onEditClick: () -> Unit = {},
    now: Long = System.currentTimeMillis(),
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateDpAsState(
        targetValue = if(isPressed) 0.dp else -4.dp
    )
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(TascadeTheme.colors.softShadow)
            .padding(start = 5.dp, top = 5.dp)
            .fillMaxWidth(0.9f)
    ) {
        Box(

            Modifier
                .offset(x = scale, y = scale)
                .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RoundedCornerShape(8.dp))
                .background(
                    color = if(isCurrentlyChecked) TascadeTheme.colors.surfaceMuted else TascadeTheme.colors.surface,
                    shape = RoundedCornerShape(8.dp)
                )
                .fillMaxWidth()
                .padding(vertical = 32.dp, horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TodoCheckBox(onCheckedChange = onCheckedChange, isCurrentlyChecked = isCurrentlyChecked, interactionSource = interactionSource)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        color = TascadeTheme.colors.accent,
                        fontSize = 32.sp,
                        fontFamily = BebasNeue,
                        textDecoration = if(isCurrentlyChecked) TextDecoration.LineThrough else null
                    )
                    task.description?.let { description ->
                        Text(
                            text = description,
                            color = TascadeTheme.colors.muted,
                            fontSize = 16.sp,
                            maxLines = 3
                        )
                    }
                    if (task.recurrence != Recurrence.NONE) {
                        Text(
                            text = "REPEATS " + task.recurrence.label.uppercase(),
                            color = TascadeTheme.colors.onSurface,
                            fontSize = 18.sp,
                            fontFamily = BebasNeue
                        )
                    }
                    task.deadline?.let { deadline ->
                        val overdue = task.isOverdue(now)
                        Text(
                            text = (if (overdue) "OVERDUE Ãƒâ€šÃ‚Â· " else "DUE Ãƒâ€šÃ‚Â· ") + formatDeadline(deadline),
                            color = if (overdue) TascadeTheme.colors.overdue else TascadeTheme.colors.onSurface,
                            fontSize = 18.sp,
                            fontFamily = BebasNeue
                        )
                    }
                }
                IconButton(onClick = onEditClick) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit task", tint = TascadeTheme.colors.onSurface)
                }
            }
        }
    }
}

@Composable
fun TodoCheckBox(modifier:Modifier = Modifier, onCheckedChange: () -> Unit, isCurrentlyChecked:Boolean, interactionSource: MutableInteractionSource){

    Box(
        modifier = Modifier
            .size(28.dp)
            .border(width = 3.dp, color = TascadeTheme.colors.border)
            .background(
                color = if (isCurrentlyChecked) {
                    TascadeTheme.colors.checkFill

                } else {
                    TascadeTheme.colors.surface
                }
            )
            .clickable(
                onClick = {
                    onCheckedChange()
                },
                interactionSource = interactionSource,
                indication = null
            ),
        contentAlignment = Alignment.Center
    ){
        if(isCurrentlyChecked) {
            Icon(
                painter = painterResource(id = R.drawable.check),
                contentDescription = null,
                tint = TascadeTheme.colors.onHighlight,
                modifier = Modifier.size(18.dp)
            )

        }
    }
}

/*
Arrangement.spacedBy(dp)	When you want a uniform gap between every item in a list/column.
Spacer(Modifier.height(dp))	When you need a specific, one-off gap between two specific elements.
Modifier.weight(1f)	        When you want an element (or a Spacer) to expand and push everything else to the edges of the screen.
Padding	                    Use this for internal breathing room (e.g., space between the edge of the dialog and the content).
 */
