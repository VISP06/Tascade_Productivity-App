package com.example.tascade.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme

/** Snackbar host that draws neo-brutalist snackbars (black offset shadow, thick border). */
@Composable
fun NeoSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data -> NeoSnackbar(data) }
}

@Composable
fun NeoSnackbar(data: SnackbarData) {
    Box(
        modifier = Modifier
            .padding(16.dp)
            .fillMaxWidth()
            .background(TascadeTheme.colors.softShadow)
            .padding(start = 5.dp, top = 5.dp)
    ) {
        Row(
            modifier = Modifier
                .offset(x = (-4).dp, y = (-4).dp)
                .background(TascadeTheme.colors.header)
                .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = data.visuals.message,
                color = TascadeTheme.colors.onHeader,
                fontSize = 20.sp,
                fontFamily = BebasNeue,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            data.visuals.actionLabel?.let { label ->
                SnackbarButton(label) { data.performAction() }
            }
            (data.visuals as? com.example.tascade.ui.voice.VoiceSnackbarVisuals)?.onEdit?.let { edit ->
                SnackbarButton("EDIT") { data.dismiss(); edit() }
            }
        }
    }
}

@Composable
private fun SnackbarButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(start = 12.dp)
            .background(TascadeTheme.colors.background)
            .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = TascadeTheme.colors.onSurface,
            fontSize = 20.sp,
            fontFamily = BebasNeue,
            fontWeight = FontWeight.Bold
        )
    }
}
