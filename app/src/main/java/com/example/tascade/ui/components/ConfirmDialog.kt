package com.example.tascade.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme

/** Neo-brutalist yes/no dialog with a black offset shadow. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .width(300.dp)
                .background(TascadeTheme.colors.border)
                .padding(start = 5.dp, top = 5.dp)
        ) {
            Column(
                Modifier
                    .offset(x = (-4).dp, y = (-4).dp)
                    .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                    .background(TascadeTheme.colors.surface)
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(text = title, color = TascadeTheme.colors.onSurface, fontSize = 32.sp, fontFamily = BebasNeue, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(text = message, color = TascadeTheme.colors.onSurface, fontSize = 16.sp)
                Spacer(Modifier.height(20.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RectangleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = TascadeTheme.colors.surface),
                        border = BorderStroke(3.dp, TascadeTheme.colors.border)
                    ) { Text("Cancel", color = TascadeTheme.colors.onSurface, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = onConfirm,
                        shape = RectangleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = TascadeTheme.colors.danger),
                        border = BorderStroke(3.dp, TascadeTheme.colors.border)
                    ) { Text(confirmLabel, color = TascadeTheme.colors.onPrimary, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
