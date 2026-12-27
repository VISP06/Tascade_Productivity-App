package com.example.tascade.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme

private val EdgePadding = 36.dp

/**
 * The page header shared by Tasks, Timer, Notes and Profile. The title and the optional profile icon share one row
 * below the status bar. The icon is 32dp inside a 48dp touch target, so its visible edge lines up with the title's
 * start padding. Pass [onBack] for a back button before the title (the profile page).
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    containerColor: Color = TascadeTheme.colors.secondary,
    contentColor: Color = TascadeTheme.colors.onSecondary,
    onProfileClick: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null
) {
    // Long titles shrink until they fit on one line instead of running under the icon.
    var titleSize by remember(title) { mutableFloatStateOf(64f) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)
            .border(width = 3.dp, color = TascadeTheme.colors.border)
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .height(100.dp)
                .padding(start = if (onBack != null) 16.dp else EdgePadding, end = EdgePadding - 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (onBack != null) BackButton(onBack)
            Text(
                text = title,
                color = contentColor,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 5.sp,
                fontSize = titleSize.sp,
                fontFamily = BebasNeue,
                maxLines = 1,
                softWrap = false,
                onTextLayout = { if (it.hasVisualOverflow && titleSize > 28f) titleSize -= 2f },
                modifier = Modifier.weight(1f)
            )
            if (onProfileClick != null) ProfileIcon(onProfileClick, contentColor)
        }
    }
}

@Composable
private fun ProfileIcon(onClick: () -> Unit, tint: Color) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, label = "profileIconPress")
    Box(
        modifier = Modifier
            .size(48.dp)
            .scale(scale)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.Person, contentDescription = "Profile", tint = tint, modifier = Modifier.size(32.dp))
    }
}
