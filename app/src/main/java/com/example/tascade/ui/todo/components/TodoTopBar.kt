package com.example.tascade.ui.todo.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.tascade.ui.components.ScreenHeader

/** Header for Tasks, Timer and Profile. See [ScreenHeader]. */
@Composable
fun TodoTopBar(
    modifier: Modifier = Modifier,
    topBarHeadingId: Int,
    onProfileClick: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null
) = ScreenHeader(stringResource(topBarHeadingId), modifier, onProfileClick = onProfileClick, onBack = onBack)
