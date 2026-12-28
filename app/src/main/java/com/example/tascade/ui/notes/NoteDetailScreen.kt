package com.example.tascade.ui.notes

import com.example.tascade.sound.Sound
import com.example.tascade.sound.SoundManager
import androidx.compose.ui.platform.LocalContext
import com.example.tascade.R
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.tascade.ui.components.ConfirmDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.model.Note
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.util.halftoneBackground
import com.example.tascade.ui.theme.TascadeTheme

@Composable
fun NoteDetailScreen(
    note: Note?,
    isLoading: Boolean,
    onNavigateUp: () -> Unit,
    onEditClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onDeleteClick: () -> Unit,
    globalPadding: PaddingValues
) {
    val context = LocalContext.current
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    // Set when the delete is confirmed, so the screen shows nothing while it navigates away.
    var isDeleting by remember { mutableStateOf(false) }
    val sounds = remember { SoundManager.get(context) }
    Scaffold(
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(TascadeTheme.colors.header) // Deep Blue
                    .border(width = 3.dp, color = TascadeTheme.colors.border)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val backInteractionSource = remember { MutableInteractionSource() }
                        val backIsPressed by backInteractionSource.collectIsPressedAsState()
                        val backOffset by animateDpAsState(
                            targetValue = if (backIsPressed) 0.dp else (-3).dp,
                            label = "BackBtn"
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(TascadeTheme.colors.shadow)
                                .clickable(
                                    onClick = {
                                        sounds.play(Sound.PAGE_TURN)
                                        onNavigateUp()
                                    },
                                    interactionSource = backInteractionSource,
                                    indication = null
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset(x = backOffset, y = backOffset)
                                    .background(TascadeTheme.colors.surface)
                                    .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                                    .fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowBack,
                                    contentDescription = "Back",
                                    tint = TascadeTheme.colors.onSurface
                                )
                            }
                        }

                        Text(
                            text = "VIEW NOTE",
                            color = TascadeTheme.colors.onHeader,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 5.sp,
                            fontSize = 44.sp,
                            fontFamily = BebasNeue
                        )
                    }

                    // Delete button in top bar actions
                    if (note != null) {
                        val deleteInteractionSource = remember { MutableInteractionSource() }
                        val deleteIsPressed by deleteInteractionSource.collectIsPressedAsState()
                        val deleteOffset by animateDpAsState(
                            targetValue = if (deleteIsPressed) 0.dp else (-3).dp,
                            label = "DeleteBtn"
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(TascadeTheme.colors.shadow)
                                .clickable(
                                    onClick = { showDeleteConfirm = true },
                                    interactionSource = deleteInteractionSource,
                                    indication = null
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset(x = deleteOffset, y = deleteOffset)
                                    .background(TascadeTheme.colors.danger) // Red
                                    .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                                    .fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = TascadeTheme.colors.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (showDeleteConfirm) {
            ConfirmDialog(
                title = "DELETE NOTE?",
                message = "This note will be gone for good.",
                confirmLabel = "Delete",
                onConfirm = {
                    showDeleteConfirm = false
                    isDeleting = true
                    onDeleteClick()
                },
                onDismiss = { showDeleteConfirm = false }
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TascadeTheme.colors.background) // Yellow
                .halftoneBackground()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            if (note == null && (isLoading || isDeleting)) {
                // Still loading or just deleted: draw nothing instead of flashing an error.
            } else if (note == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "NOTE NOT FOUND",
                        fontFamily = BebasNeue,
                        fontSize = 24.sp,
                        color = TascadeTheme.colors.onSurface
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Scrollable note title and content
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Title Card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(TascadeTheme.colors.softShadow)
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset(x = (-4).dp, y = (-4).dp)
                                    .background(TascadeTheme.colors.surface)
                                    .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Column {
                                    Text(
                                        text = note.title.ifEmpty { "Untitled" },
                                        color = TascadeTheme.colors.accent, // Deep Blue
                                        fontSize = 32.sp,
                                        fontFamily = BebasNeue,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    val dateStr = remember(note.timestamp) {
                                        java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(note.timestamp))
                                    }
                                    Text(
                                        text = "Last updated: $dateStr",
                                        color = TascadeTheme.colors.muted,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Content Card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(TascadeTheme.colors.softShadow)
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset(x = (-4).dp, y = (-4).dp)
                                    .background(TascadeTheme.colors.surface)
                                    .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = note.content.ifEmpty { "No content" },
                                    color = TascadeTheme.colors.onSurface,
                                    fontSize = 16.sp,
                                    lineHeight = 24.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))
                    }

                    BrutalButton("HISTORY", TascadeTheme.colors.button, TascadeTheme.colors.onSurface, Modifier.fillMaxWidth(), onHistoryClick)
                    Spacer(modifier = Modifier.height(16.dp))
                    // Edit Action Button at the bottom
                    val editInteractionSource = remember { MutableInteractionSource() }
                    val editIsPressed by editInteractionSource.collectIsPressedAsState()
                    val editOffset by animateDpAsState(
                        targetValue = if (editIsPressed) 0.dp else (-4).dp,
                        label = "EditBtn"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TascadeTheme.colors.shadow)
                            .clickable(
                                onClick = onEditClick,
                                interactionSource = editInteractionSource,
                                indication = null
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(x = editOffset, y = editOffset)
                                .background(TascadeTheme.colors.header) // Deep Blue
                                .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "EDIT",
                                color = TascadeTheme.colors.onHeader,
                                fontSize = 24.sp,
                                fontFamily = BebasNeue,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
