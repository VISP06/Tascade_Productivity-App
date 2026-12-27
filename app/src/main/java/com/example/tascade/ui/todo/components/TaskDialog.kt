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

private val Blue = Color(0xFF1A237E)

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
    onDismiss: () -> Unit,
    onConfirm: (title: String, deadline: Long?, recurrence: Recurrence) -> Unit
) {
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
            Text(text = heading, color = Color.Black, fontSize = 32.sp, fontFamily = BebasNeue)
            Spacer(Modifier.height(12.dp))
            TextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task Description") },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 3.dp, color = Color.Black)
                    .background(color = Color.DarkGray)
                    .focusRequester(focusRequester)
            )
            Spacer(Modifier.height(16.dp))
            Text(text = "DEADLINE (OPTIONAL)", color = Color.Black, fontSize = 20.sp, fontFamily = BebasNeue)
            Spacer(Modifier.height(4.dp))
            NeoButton(
                text = deadline?.let { formatDeadline(it) } ?: "Set deadline",
                container = Color.White,
                content = Color.Black,
                modifier = Modifier.fillMaxWidth(),
                onClick = { stage = STAGE_DATE }
            )
            if (deadline != null) {
                Spacer(Modifier.height(8.dp))
                NeoButton(
                    text = "Clear deadline",
                    container = Color(0xFFEF4444),
                    content = Color.White,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { deadline = null }
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(text = "REPEAT", color = Color.Black, fontSize = 20.sp, fontFamily = BebasNeue)
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Recurrence.entries.forEach { option ->
                    val selected = option == recurrence
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(width = 2.dp, color = Color.Black)
                            .background(if (selected) Blue else Color.White)
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { recurrence = option })
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.label.uppercase(),
                            color = if (selected) Color.White else Color.Black,
                            fontSize = 16.sp,
                            fontFamily = BebasNeue
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                NeoButton(text = "Cancel", container = Color.White, content = Color.Black, onClick = onDismiss)
                NeoButton(
                    text = confirmLabel,
                    container = Blue,
                    content = Color.White,
                    enabled = isConfirmEnabled,
                    onClick = {
                        onConfirm(title.trim(), deadline, recurrence)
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
                        containerColor = Color.White,
                        titleContentColor = Color.Black,
                        headlineContentColor = Blue,
                        weekdayContentColor = Color.Black,
                        dayContentColor = Color.Black,
                        selectedDayContainerColor = Blue,
                        selectedDayContentColor = Color.White,
                        todayContentColor = Blue,
                        todayDateBorderColor = Color.Black,
                        selectedYearContainerColor = Blue,
                        currentYearContentColor = Blue
                    )
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    NeoButton(text = "Cancel", container = Color.White, content = Color.Black, onClick = onDismiss)
                    NeoButton(
                        text = "Next",
                        container = Blue,
                        content = Color.White,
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
            Text(text = "PICK A TIME", color = Color.Black, fontSize = 28.sp, fontFamily = BebasNeue)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        containerColor = Color.White,
                        clockDialColor = Color(0xFFFACC15),
                        clockDialSelectedContentColor = Color.White,
                        clockDialUnselectedContentColor = Color.Black,
                        selectorColor = Blue,
                        timeSelectorSelectedContainerColor = Blue,
                        timeSelectorSelectedContentColor = Color.White,
                        timeSelectorUnselectedContainerColor = Color(0xFFFACC15),
                        timeSelectorUnselectedContentColor = Color.Black
                    )
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                NeoButton(text = "Cancel", container = Color.White, content = Color.Black, onClick = onDismiss)
                NeoButton(
                    text = "Set",
                    container = Blue,
                    content = Color.White,
                    onClick = { onPicked(state.hour, state.minute) }
                )
            }
        }
    }
}

/** White panel with a black border and an offset black shadow, like ConfirmDialog. */
@Composable
private fun NeoPanel(width: Int? = 300, content: @Composable () -> Unit) {
    Box(
        modifier = (if (width != null) Modifier.width(width.dp) else Modifier.fillMaxWidth(0.95f))
            .background(Color.Black)
            .padding(start = 5.dp, top = 5.dp)
    ) {
        Column(
            Modifier
                .offset(x = (-4).dp, y = (-4).dp)
                .border(width = 2.dp, color = Color.Black, shape = RectangleShape)
                .background(Color.White)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun NeoButton(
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
            disabledContainerColor = Color(0xFFB39DDB)
        ),
        border = BorderStroke(3.dp, Color.Black)
    ) {
        Text(text = text, color = content, fontWeight = FontWeight.Bold)
    }
}

