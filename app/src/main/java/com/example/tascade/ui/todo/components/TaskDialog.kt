package com.example.tascade.ui.todo.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import com.example.tascade.model.Recurrence
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.util.combineDateAndTime
import com.example.tascade.util.deadlineHour
import com.example.tascade.util.deadlineMinute
import com.example.tascade.util.deadlineToPickerDate
import com.example.tascade.util.formatDeadline
import com.example.tascade.ui.theme.TascadeTheme

private const val STAGE_NONE = 0
private const val STAGE_DATE = 1
private const val STAGE_TIME = 2

/**
 * Add or edit a task: title plus an optional deadline. Text and deadline survive rotation
 * and process death. [onConfirm] gets the trimmed-by-caller title and the deadline in epoch millis.
 */
@Composable
fun TaskDialog(
    heading: String,
    confirmLabel: String,
    initialTitle: String,
    initialDeadline: Long?,
    initialRecurrence: Recurrence = Recurrence.NONE,
    initialDescription: String? = null,
    /** True when [initialDescription] was written by the voice agent. A note says so until the user edits it. */
    descriptionAiWritten: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (title: String, deadline: Long?, recurrence: Recurrence, description: String?) -> Unit
) {
    var description by rememberSaveable { mutableStateOf(initialDescription.orEmpty()) }
    var recurrence by rememberSaveable { mutableStateOf(initialRecurrence) }
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var deadline by rememberSaveable { mutableStateOf(initialDeadline) }
    var stage by rememberSaveable { mutableStateOf(STAGE_NONE) }
    var pickedDate by rememberSaveable { mutableLongStateOf(0L) }
    val isConfirmEnabled = title.isNotBlank()

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    Dialog(onDismissRequest = onDismiss) {
        NeoPanel {
            Text(text = heading, color = TascadeTheme.colors.onSurface, fontSize = 32.sp, fontFamily = BebasNeue)
            Spacer(Modifier.height(12.dp))
            TextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task Description") },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 3.dp, color = TascadeTheme.colors.border)
                    .background(color = TascadeTheme.colors.inputSurface)
                    .focusRequester(focusRequester)
            )
            Spacer(Modifier.height(12.dp))
            TextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 3.dp, color = TascadeTheme.colors.border)
                    .background(color = TascadeTheme.colors.inputSurface)
            )
            if (descriptionAiWritten && description == initialDescription.orEmpty() && description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "AI-WRITTEN SUGGESTION. EDIT OR CLEAR IT.",
                    color = TascadeTheme.colors.accent,
                    fontSize = 16.sp,
                    fontFamily = BebasNeue
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(text = "DEADLINE (OPTIONAL)", color = TascadeTheme.colors.onSurface, fontSize = 20.sp, fontFamily = BebasNeue)
            Spacer(Modifier.height(4.dp))
            NeoButton(
                text = deadline?.let { formatDeadline(it) } ?: "Set deadline",
                container = TascadeTheme.colors.button,
                content = TascadeTheme.colors.onSurface,
                modifier = Modifier.fillMaxWidth(),
                onClick = { stage = STAGE_DATE }
            )
            if (deadline != null) {
                Spacer(Modifier.height(8.dp))
                NeoButton(
                    text = "Clear deadline",
                    container = TascadeTheme.colors.danger,
                    content = TascadeTheme.colors.onPrimary,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { deadline = null }
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(text = "REPEAT", color = TascadeTheme.colors.onSurface, fontSize = 20.sp, fontFamily = BebasNeue)
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Recurrence.entries.forEach { option ->
                    val selected = option == recurrence
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(width = 2.dp, color = TascadeTheme.colors.border)
                            .background(if (selected) TascadeTheme.colors.primary else TascadeTheme.colors.button)
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { recurrence = option })
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.label.uppercase(),
                            color = if (selected) TascadeTheme.colors.onPrimary else TascadeTheme.colors.onSurface,
                            fontSize = 16.sp,
                            fontFamily = BebasNeue
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                NeoButton(text = "Cancel", container = TascadeTheme.colors.button, content = TascadeTheme.colors.onSurface, onClick = onDismiss)
                NeoButton(
                    text = confirmLabel,
                    container = TascadeTheme.colors.primary,
                    content = TascadeTheme.colors.onPrimary,
                    enabled = isConfirmEnabled,
                    onClick = {
                        onConfirm(title.trim(), deadline, recurrence, description.trim().ifEmpty { null })
                        onDismiss()
                    }
                )
            }
        }
    }

    if (stage == STAGE_DATE) {
        DeadlineDatePicker(
            initialDate = deadline?.let { deadlineToPickerDate(it) },
            onDismiss = { stage = STAGE_NONE },
            onPicked = { pickedDate = it; stage = STAGE_TIME }
        )
    } else if (stage == STAGE_TIME) {
        DeadlineTimePicker(
            initialHour = deadline?.let { deadlineHour(it) } ?: 9,
            initialMinute = deadline?.let { deadlineMinute(it) } ?: 0,
            onDismiss = { stage = STAGE_NONE },
            onPicked = { hour, minute ->
                deadline = combineDateAndTime(pickedDate, hour, minute)
                stage = STAGE_NONE
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeadlineDatePicker(initialDate: Long?, onDismiss: () -> Unit, onPicked: (Long) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialDate)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        NeoPanel(width = null) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DatePicker(
                    state = state,
                    modifier = Modifier.fillMaxWidth(),
                    colors = DatePickerDefaults.colors(
                        containerColor = TascadeTheme.colors.surface,
                        titleContentColor = TascadeTheme.colors.onSurface,
                        headlineContentColor = TascadeTheme.colors.accent,
                        weekdayContentColor = TascadeTheme.colors.onSurface,
                        dayContentColor = TascadeTheme.colors.onSurface,
                        selectedDayContainerColor = TascadeTheme.colors.primary,
                        selectedDayContentColor = TascadeTheme.colors.onPrimary,
                        todayContentColor = TascadeTheme.colors.accent,
                        todayDateBorderColor = TascadeTheme.colors.onSurface,
                        selectedYearContainerColor = TascadeTheme.colors.primary,
                        currentYearContentColor = TascadeTheme.colors.accent
                    )
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    NeoButton(text = "Cancel", container = TascadeTheme.colors.button, content = TascadeTheme.colors.onSurface, onClick = onDismiss)
                    NeoButton(
                        text = "Next",
                        container = TascadeTheme.colors.primary,
                        content = TascadeTheme.colors.onPrimary,
                        enabled = state.selectedDateMillis != null,
                        onClick = { state.selectedDateMillis?.let(onPicked) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeadlineTimePicker(initialHour: Int, initialMinute: Int, onDismiss: () -> Unit, onPicked: (Int, Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = initialHour, initialMinute = initialMinute, is24Hour = true)
    Dialog(onDismissRequest = onDismiss) {
        NeoPanel {
            Text(text = "PICK A TIME", color = TascadeTheme.colors.onSurface, fontSize = 28.sp, fontFamily = BebasNeue)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        containerColor = TascadeTheme.colors.surface,
                        clockDialColor = TascadeTheme.colors.dial,
                        clockDialSelectedContentColor = TascadeTheme.colors.onPrimary,
                        clockDialUnselectedContentColor = TascadeTheme.colors.onDial,
                        selectorColor = TascadeTheme.colors.primary,
                        timeSelectorSelectedContainerColor = TascadeTheme.colors.primary,
                        timeSelectorSelectedContentColor = TascadeTheme.colors.onPrimary,
                        timeSelectorUnselectedContainerColor = TascadeTheme.colors.dial,
                        timeSelectorUnselectedContentColor = TascadeTheme.colors.onDial
                    )
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                NeoButton(text = "Cancel", container = TascadeTheme.colors.button, content = TascadeTheme.colors.onSurface, onClick = onDismiss)
                NeoButton(
                    text = "Set",
                    container = TascadeTheme.colors.primary,
                    content = TascadeTheme.colors.onPrimary,
                    onClick = { onPicked(state.hour, state.minute) }
                )
            }
        }
    }
}

/** White panel with a black border and an offset black shadow, like ConfirmDialog. */
@Composable
internal fun NeoPanel(width: Int? = 300, content: @Composable () -> Unit) {
    Box(
        modifier = (if (width != null) Modifier.width(width.dp) else Modifier.fillMaxWidth(0.95f))
            .background(TascadeTheme.colors.shadow)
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
            content()
        }
    }
}

@Composable
internal fun NeoButton(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RectangleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            disabledContainerColor = TascadeTheme.colors.disabled
        ),
        border = BorderStroke(3.dp, TascadeTheme.colors.border)
    ) {
        Text(text = text, color = content, fontWeight = FontWeight.Bold)
    }
}

