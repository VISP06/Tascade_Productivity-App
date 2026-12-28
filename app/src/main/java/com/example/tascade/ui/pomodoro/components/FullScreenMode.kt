package com.example.tascade.ui.pomodoro.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.PomodoroViewModel
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.DarkTascadeColors

@Composable
fun FullScreenMode(
    timeString: String,
    pomodoroViewModel: PomodoroViewModel,
    modifier: Modifier = Modifier,
    isDark: Boolean = false,
    onToggleDark: () -> Unit = {},
    onExpand: () -> Unit
) {
    val isWorkSession by pomodoroViewModel.isWorkSession.collectAsState()
    val fg = if (isDark) DarkTascadeColors.primary else Color.Black
    val shadow = if (isDark) DarkTascadeColors.shadow else fg

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDark) Color.Black else Color.White)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(color = shadow)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = (-8).dp, y = (-8).dp)
                .background(color = if (isDark) Color.Black else if (isWorkSession) Color.White else Color.Cyan)
                .border(width = 4.dp, color = if (isDark) DarkTascadeColors.border else shadow),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Compress,
                contentDescription = "Exit Fullscreen",
                tint = fg,
                modifier = Modifier
                    .padding(16.dp)
                    .size(32.dp)
                    .align(Alignment.TopEnd)
                    .clickable { onExpand() }
            )
            DarkModeToggle(isDark = isDark, onClick = onToggleDark, modifier = Modifier.padding(16.dp).align(Alignment.TopStart))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (isWorkSession) "WORK SESSION" else "BREAK TIME",
                    color = if (isDark) { if (isWorkSession) DarkTascadeColors.primary else DarkTascadeColors.breakSurface } else Color(0xFF7B1FA2),
                    style = TextStyle(
                        fontSize = 32.sp,
                        fontFamily = BebasNeue,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp
                    )
                )

                Text(
                    text = timeString,
                    color = fg,
                    style = TextStyle(
                        fontSize = 120.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = BebasNeue
                    )
                )
            }
        }
    }
}
@Composable
private fun DarkModeToggle(isDark: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = if (isDark) DarkTascadeColors.border else Color.Black
    val shadowColor = if (isDark) DarkTascadeColors.shadow else Color.Black
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val offset by animateDpAsState(if (pressed) 0.dp else 4.dp, label = "darkTogglePress")
    Box(modifier = modifier.size(44.dp)) {
        Box(modifier = Modifier.matchParentSize().offset(x = 4.dp, y = 4.dp).background(shadowColor))
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp - offset, y = 4.dp - offset)
                .background(if (isDark) DarkTascadeColors.button else Color(0xFF1A237E))
                .border(2.dp, ink)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                contentDescription = if (isDark) "Switch to light mode" else "Switch to dark mode",
                tint = if (isDark) DarkTascadeColors.primary else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
