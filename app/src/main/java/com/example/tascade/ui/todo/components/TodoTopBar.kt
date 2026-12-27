package com.example.tascade.ui.todo.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.ui.components.BackButton
import com.example.tascade.ui.components.ProfileButton
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme

/**
 * Page header. Pass [onProfileClick] for a profile button at the top right, or [onBack] for a back
 * button before the title (the profile page).
 */
@Composable
fun TodoTopBar(
    modifier: Modifier = Modifier,
    topBarHeadingId: Int,
    onProfileClick: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .background(TascadeTheme.colors.secondary)
            .border(width = 3.dp, color = TascadeTheme.colors.border)
    ) {
        Row(
            modifier = Modifier.padding(start = if (onBack != null) 16.dp else 36.dp, top = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (onBack != null) BackButton(onBack)
            Text(
                text = stringResource(topBarHeadingId),
                color = TascadeTheme.colors.onSecondary,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 5.sp,
                fontSize = 64.sp,
                fontFamily = BebasNeue,
                modifier = modifier
            )
        }
        if (onProfileClick != null) {
            ProfileButton(onProfileClick, Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 14.dp))
        }
    }
}
