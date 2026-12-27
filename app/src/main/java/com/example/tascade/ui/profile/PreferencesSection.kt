package com.example.tascade.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.ui.notes.BrutalCard
import com.example.tascade.ui.notes.NeoChip
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme
import com.example.tascade.ui.theme.ThemeMode

/** Profile section where the user picks Light, Dark or System. The choice is saved by [onModeChange]. */
@Composable
fun PreferencesSection(
    mode: ThemeMode,
    onModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    BrutalCard(modifier) {
        Text(
            "PREFERENCES",
            color = TascadeTheme.colors.onSurface,
            fontFamily = BebasNeue, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
        )
        Text("THEME", color = TascadeTheme.colors.accent, fontFamily = BebasNeue, fontSize = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NeoChip("LIGHT", mode == ThemeMode.LIGHT, { onModeChange(ThemeMode.LIGHT) })
            NeoChip("DARK", mode == ThemeMode.DARK, { onModeChange(ThemeMode.DARK) })
            NeoChip("SYSTEM", mode == ThemeMode.SYSTEM, { onModeChange(ThemeMode.SYSTEM) })
        }
        Text(
            if (mode == ThemeMode.SYSTEM) "FOLLOWS YOUR PHONE'S DARK MODE SETTING" else "USED EVEN IF YOUR PHONE SAYS OTHERWISE",
            color = TascadeTheme.colors.muted, fontSize = 12.sp
        )
    }
}
