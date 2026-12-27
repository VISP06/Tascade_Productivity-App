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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.model.Note
import com.example.tascade.model.Folder
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.tascade.speech.AndroidSpeechToText
import com.example.tascade.speech.SpeechError
import com.example.tascade.speech.SpeechEvent
import com.example.tascade.speech.SpeechToText
import com.example.tascade.speech.appendDictation
import com.example.tascade.ui.components.NeoSnackbarHost
import com.example.tascade.model.Tag
import com.example.tascade.ui.components.NameInputDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.util.halftoneBackground
import com.example.tascade.ui.theme.TascadeTheme

@Composable
fun NoteEditScreen(
    note: Note?,
    folders: List<Folder> = emptyList(),
    tags: List<Tag> = emptyList(),
    noteTagIds: List<Int> = emptyList(),
    onCreateTag: (name: String, onCreated: (Int) -> Unit) -> Unit = { _, _ -> },
    onSaveClick: (title: String, content: String, folderId: Int?, tagIds: List<Int>?) -> Unit,
    onNavigateUp: () -> Unit,
    globalPadding: PaddingValues,
    speechOverride: SpeechToText? = null
) {
    val context = LocalContext.current
    val speechToText = speechOverride ?: remember(context) { AndroidSpeechToText(context) }
    val sounds = remember { SoundManager.get(context) }
    // Saveable so the draft survives rotation and process death.
    var title by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    var folderId by rememberSaveable { mutableStateOf<Int?>(null) }
    // Tag links load separately from the note, so they only replace the stored ones once the user edits them.
    var editedTagIds by rememberSaveable { mutableStateOf(ArrayList<Int>()) }
    var tagsEdited by rememberSaveable { mutableStateOf(false) }
    val selectedTagIds: List<Int> = if (tagsEdited) editedTagIds else noteTagIds
    var showNewTag by rememberSaveable { mutableStateOf(false) }
    // The stored note is copied into the draft once. Later emissions (or a restored draft) never overwrite it.
    var draftSeeded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(note) {
        if (note != null && !draftSeeded) {
            title = note.title
            content = note.content
            folderId = note.folderId
            draftSeeded = true
        }
    }

    // Speech to text: dictated text is appended to the content, never replacing it.
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var listening by remember { mutableStateOf(false) }
    var partial by remember { mutableStateOf("") }
    fun showMessage(message: String) {
        snackbarHostState.currentSnackbarData?.dismiss()
        scope.launch { snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Long) }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) speechToText.start() else showMessage(speechErrorMessage(SpeechError.PERMISSION_DENIED))
    }
    LaunchedEffect(speechToText) {
        speechToText.events.collect { event ->
            when (event) {
                SpeechEvent.Listening -> listening = true
                is SpeechEvent.Partial -> partial = event.text
                is SpeechEvent.Result -> {
                    listening = false
                    partial = ""
                    content = appendDictation(content, event.text)
                }
                is SpeechEvent.Error -> {
                    listening = false
                    partial = ""
                    showMessage(speechErrorMessage(event.error))
                }
            }
        }
    }
    DisposableEffect(speechToText) { onDispose { speechToText.release() } }
    val onMicClick = {
        if (listening) {
            speechToText.stop()
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            speechToText.start()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    if (showNewTag) {
        NameInputDialog(
            title = "NEW TAG",
            confirmLabel = "Add",
            onConfirm = { name ->
                showNewTag = false
                onCreateTag(name) { id -> if (id !in selectedTagIds) { editedTagIds = ArrayList(selectedTagIds + id); tagsEdited = true } }
            },
            onDismiss = { showNewTag = false }
        )
    }

    Scaffold(
        snackbarHost = { NeoSnackbarHost(snackbarHostState) },
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(TascadeTheme.colors.primary) // Deep Blue
                    .border(width = 3.dp, color = TascadeTheme.colors.border)
                    .padding(start = 16.dp, top = 40.dp),
                contentAlignment = Alignment.CenterStart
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
                            .background(TascadeTheme.colors.border)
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
                        text = if (note == null) "NEW NOTE" else "EDIT NOTE",
                        color = TascadeTheme.colors.onPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 5.sp,
                        fontSize = 44.sp,
                        fontFamily = BebasNeue
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TascadeTheme.colors.background) // Vibrant yellow background
                .halftoneBackground()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Title Input
                NeoBrutalistTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Title",
                    placeholder = "Enter note title...",
                    singleLine = true
                )

                // Folder picker (one folder per note)
                Column {
                    Text(
                        text = "Folder",
                        color = TascadeTheme.colors.onSurface,
                        fontSize = 18.sp,
                        fontFamily = BebasNeue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeoChip("NO FOLDER", folderId == null, { folderId = null })
                        folders.forEach { f ->
                            NeoChip(f.name.uppercase(), folderId == f.id, { folderId = f.id })
                        }
                    }
                }

                // Tags (many per note, created inline)
                Column {
                    Text(text = "Tags", color = TascadeTheme.colors.onSurface, fontSize = 18.sp, fontFamily = BebasNeue, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        tags.forEach { tag ->
                            val on = tag.id in selectedTagIds
                            NeoChip("#" + tag.name.uppercase(), on, { editedTagIds = ArrayList(if (on) selectedTagIds - tag.id else selectedTagIds + tag.id); tagsEdited = true })
                        }
                        NeoChip("+ TAG", false, { showNewTag = true })
                    }
                }

                // Content Input (expanded height)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (listening) "Content - listening..." else "Content",
                            color = TascadeTheme.colors.onSurface,
                            fontSize = 18.sp,
                            fontFamily = BebasNeue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        NeoChip(
                            label = if (listening) "STOP" else "MIC",
                            selected = listening,
                            onClick = { sounds.play(Sound.BUTTON_PRESS); onMicClick() },
                            selectedColor = TascadeTheme.colors.danger
                        )
                    }
                    if (partial.isNotEmpty()) {
                        Text(text = partial, color = TascadeTheme.colors.accent, fontSize = 14.sp, maxLines = 2, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(TascadeTheme.colors.border)
                    ) {
                        TextField(
                            value = content,
                            onValueChange = { content = it },
                            placeholder = { Text("Write your thoughts here...", color = TascadeTheme.colors.muted, fontSize = 16.sp) },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = TascadeTheme.colors.surface,
                                unfocusedContainerColor = TascadeTheme.colors.surface,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = TascadeTheme.colors.onSurface,
                                unfocusedTextColor = TascadeTheme.colors.onSurface
                            ),
                            modifier = Modifier
                                .offset(x = (-4).dp, y = (-4).dp)
                                .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                                .fillMaxSize()
                        )
                    }
                }

                // Save Button
                val saveInteractionSource = remember { MutableInteractionSource() }
                val saveIsPressed by saveInteractionSource.collectIsPressedAsState()
                val saveOffset by animateDpAsState(
                    targetValue = if (saveIsPressed) 0.dp else (-4).dp,
                    label = "SaveBtn"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TascadeTheme.colors.border)
                        .clickable(
                            onClick = {
                                if (title.isNotBlank() || content.isNotBlank()) {
                                    sounds.play(Sound.PAGE_TURN)
                                    onSaveClick(title, content, folderId, if (tagsEdited) editedTagIds.toList() else null)
                                    onNavigateUp()
                                }
                            },
                            interactionSource = saveInteractionSource,
                            indication = null
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .offset(x = saveOffset, y = saveOffset)
                            .background(TascadeTheme.colors.primary) // Deep Blue
                            .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "SAVE",
                            color = TascadeTheme.colors.onPrimary,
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

@Composable
fun NeoBrutalistTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    singleLine: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            color = TascadeTheme.colors.onSurface,
            fontSize = 18.sp,
            fontFamily = BebasNeue,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(TascadeTheme.colors.border)
        ) {
            TextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                placeholder = { Text(placeholder, color = TascadeTheme.colors.muted, fontSize = 16.sp) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = TascadeTheme.colors.surface,
                    unfocusedContainerColor = TascadeTheme.colors.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = TascadeTheme.colors.onSurface,
                    unfocusedTextColor = TascadeTheme.colors.onSurface
                ),
                modifier = Modifier
                    .offset(x = (-4).dp, y = (-4).dp)
                    .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                    .fillMaxWidth()
            )
        }
    }
}

internal fun speechErrorMessage(error: SpeechError): String = when (error) {
    SpeechError.NOT_AVAILABLE -> "SPEECH RECOGNITION IS NOT AVAILABLE ON THIS DEVICE"
    SpeechError.PERMISSION_DENIED -> "MICROPHONE PERMISSION DENIED. ALLOW IT IN SETTINGS TO DICTATE"
    SpeechError.NO_MATCH -> "COULD NOT UNDERSTAND. TRY AGAIN"
    SpeechError.SPEECH_TIMEOUT -> "NO SPEECH HEARD"
    SpeechError.NETWORK -> "SPEECH RECOGNITION NEEDS A NETWORK CONNECTION"
    SpeechError.BUSY -> "RECOGNIZER IS BUSY. TRY AGAIN"
    SpeechError.AUDIO -> "MICROPHONE ERROR"
    SpeechError.OTHER -> "SPEECH RECOGNITION FAILED"
}
