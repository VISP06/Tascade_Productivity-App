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
            .background(Color.Black)
            .padding(start = 5.dp, top = 5.dp)
    ) {
        Row(
            modifier = Modifier
                .offset(x = (-4).dp, y = (-4).dp)
                .background(Color(0xFF1A237E))
                .border(width = 2.dp, color = Color.Black, shape = RectangleShape)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = data.visuals.message,
                color = Color.White,
                fontSize = 20.sp,
                fontFamily = BebasNeue,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            data.visuals.actionLabel?.let { label ->
                Box(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .background(Color(0xFFFACC15))
                        .border(width = 2.dp, color = Color.Black, shape = RectangleShape)
                        .clickable { data.performAction() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label,
                        color = Color.Black,
                        fontSize = 20.sp,
                        fontFamily = BebasNeue,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
