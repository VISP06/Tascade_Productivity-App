package com.example.tascade.ui.todo

import com.example.tascade.sound.Sound
import com.example.tascade.sound.SoundManager
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import com.example.tascade.ui.todo.components.AllDoneArt
import com.example.tascade.ui.todo.components.TaskDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.tascade.R
import com.example.tascade.TodoViewModel
import com.example.tascade.model.Recurrence
import com.example.tascade.model.Todo
import com.example.tascade.ui.todo.components.TodoCard
import com.example.tascade.ui.todo.components.TodoFAB
import com.example.tascade.ui.todo.components.TodoTopBar
import com.example.tascade.util.halftoneBackground
import com.example.tascade.ui.theme.TascadeTheme

@Composable
fun TodoScreen(
    globalPadding: PaddingValues,
    vm: TodoViewModel,
    tasks: List<Todo>,
    onProfileClick: () -> Unit,
    voiceSnackbar: androidx.compose.material3.SnackbarHostState? = null,
    voiceButton: @Composable () -> Unit = {}
){
    //Sound effects for clicking
    val context = LocalContext.current

    val sounds = remember { SoundManager.get(context) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    // Deadline reminders need the notification permission on Android 13+. Denial only means no reminder is shown.
    val askForNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    var editingId by rememberSaveable { mutableStateOf<Int?>(null) }
    // Ticks so an uncompleted task turns overdue while the screen is open.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            now = System.currentTimeMillis()
        }
    }
    // The voice assistant asks to edit a task it just saved.
    val requestedEdit by vm.editRequest.collectAsState()
    LaunchedEffect(requestedEdit, tasks) {
        val id = requestedEdit ?: return@LaunchedEffect
        if (tasks.any { it.id == id }) { editingId = id; vm.consumeEditRequest() }
    }
    val editing = tasks.firstOrNull { it.id == editingId }
    if (editing != null) {
        key(editing.id) {
            TaskDialog(
                heading = "EDIT TASK",
                confirmLabel = "Save",
                initialTitle = editing.title,
                initialDeadline = editing.deadline,
                initialRecurrence = editing.recurrence,
                onDismiss = { editingId = null },
                initialDescription = editing.description,
                onConfirm = { title, deadline, recurrence, description ->
                    if (deadline != null) askForNotifications()
                    vm.editTask(editing, title, deadline, recurrence, description)
                }
            )
        }
    }
    Scaffold(
        topBar = { TodoTopBar(topBarHeadingId = R.string.top_bar_title1, onProfileClick = onProfileClick) },
        snackbarHost = { if (voiceSnackbar != null) com.example.tascade.ui.components.NeoSnackbarHost(voiceSnackbar, Modifier.padding(globalPadding)) },
        floatingActionButton = {
            val addTask = { incomingTitle: String, deadline: Long?, recurrence: Recurrence, description: String? ->
                if (deadline != null) askForNotifications()
                vm.addTodo(titleInput = incomingTitle, deadline = deadline, recurrence = recurrence, description = description)
            }
            Column(
                modifier = Modifier.padding(globalPadding),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                voiceButton()
                TodoFAB(onAddClicked = addTask)
            }
        }
    ) { innerPadding ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TascadeTheme.colors.background)
                .halftoneBackground()
                .padding(innerPadding),
            contentAlignment = Alignment.Center

        ) {
            val lazyListState = rememberLazyListState()

            TodoList(
                tasks = tasks,
                contentPaddingValues = globalPadding,
                onTaskChecked = { task ->
                    if (!task.isCompleted) {
                        sounds.play(Sound.TODO_SCRATCH)
                    }
                    vm.updateTask(task)
                },
                onTaskDeleted = { task -> vm.deleteTodo(task) },
                onTaskEdit = { task -> editingId = task.id },
                now = now,
                lazyListState = lazyListState,
                )

        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoList(
    tasks: List<Todo>,
    modifier: Modifier = Modifier,
    contentPaddingValues: PaddingValues,
    onTaskChecked:(task:Todo)->Unit,
    onTaskDeleted: (task: Todo) -> Unit,
    onTaskEdit: (task: Todo) -> Unit,
    now: Long,
    lazyListState: LazyListState,

) {
    if (tasks.isEmpty()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (TascadeTheme.colors.isDark) {
                AllDoneArt(color = TascadeTheme.colors.primary)
            } else {
                Image(
                    painter = painterResource(R.drawable.part_1_illustration),
                    contentDescription = null
                )
                Image(
                    painter = painterResource(R.drawable.part_2_illustration),
                    contentDescription = null
                )
            }
        }
    } else {
        LazyColumn(
            state = lazyListState,
            modifier = modifier.fillMaxSize(),
            contentPadding = contentPaddingValues,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            itemsIndexed(items = tasks, key = { _, task -> task.id }) { _, task ->
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = {
                        if (it == SwipeToDismissBoxValue.EndToStart || it == SwipeToDismissBoxValue.StartToEnd) {
                            onTaskDeleted(task)
                            true
                        } else {
                            false
                        }
                    }
                )

                Spacer(Modifier.height(8.dp))

                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    backgroundContent = {
                        val color = when (dismissState.dismissDirection) {
                            SwipeToDismissBoxValue.EndToStart -> TascadeTheme.colors.highlight.copy(alpha = 0.8f)
                            else -> Color.Transparent
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(color)
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = TascadeTheme.colors.onSurface
                            )
                        }
                    },
                    modifier = Modifier.animateItem()
                ) {
                    TodoCard(
                        task = task,
                        onCheckedChange = { onTaskChecked(task) },
                        isCurrentlyChecked = task.isCompleted,
                        onEditClick = { onTaskEdit(task) },
                        now = now,
                    )
                }
            }
        }
    }
}

