package com.example.tascade.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.tascade.ui.theme.TascadeTheme

/** Square neo-brutalist icon button for page headers: outlined face with a hard shadow that flattens on press. */
@Composable
fun HeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 44.dp
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateDpAsState(if (pressed) 0.dp else 3.dp, label = "headerButtonPress")
    Box(modifier = modifier.size(size)) {
        Box(Modifier.fillMaxSize().offset(x = 3.dp, y = 3.dp).background(TascadeTheme.colors.border))
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = 3.dp - lift, y = 3.dp - lift)
                .background(TascadeTheme.colors.surface)
                .border(2.dp, TascadeTheme.colors.border, RectangleShape)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = contentDescription, tint = TascadeTheme.colors.onSurface, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
fun ProfileButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    HeaderIconButton(Icons.Default.Person, "Profile", onClick, modifier)

@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    HeaderIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick, modifier)
