package com.example.tascade.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.tascade.PomodoroViewModel
import com.example.tascade.TodoViewModel
import com.example.tascade.TodoViewModelFactory
import com.example.tascade.NotesViewModel
import com.example.tascade.NotesViewModelFactory
import com.example.tascade.NoteHistoryViewModel
import com.example.tascade.NoteHistoryViewModelFactory
import com.example.tascade.ui.notes.NoteHistoryScreen
import com.example.tascade.alarm.AndroidTaskReminders
import com.example.tascade.data.OfflineTodoRepository
import com.example.tascade.data.TodoDatabase
import com.example.tascade.data.NoteDatabase
import com.example.tascade.data.OfflineNoteRepository
import com.example.tascade.navigation.AppRoutes.POMODORO
import com.example.tascade.navigation.AppRoutes.TASKS
import com.example.tascade.navigation.AppRoutes.NOTES
import com.example.tascade.navigation.AppRoutes.DETAIL_NOTE
import com.example.tascade.navigation.AppRoutes.EDIT_NOTE
import com.example.tascade.ui.pomodoro.PomodoroScreen
import com.example.tascade.ui.todo.TodoScreen
import com.example.tascade.ProfileViewModel
import com.example.tascade.ProfileViewModelFactory
import com.example.tascade.data.OfflineSessionRepository
import com.example.tascade.data.SessionDatabase
import com.example.tascade.ui.profile.ProfileScreen
import com.example.tascade.ui.notes.NotesListScreen
import com.example.tascade.ui.notes.NoteDetailScreen
import com.example.tascade.ui.notes.NoteEditScreen

@Composable
fun TascadeNavGraph(
    navController: NavHostController,
    innerPadding: PaddingValues,
    modifier: Modifier = Modifier,
    pomodoroViewModel: PomodoroViewModel,
    isFullScreen: Boolean,
    onFullScreenToggle: () -> Unit
){
    val context = LocalContext.current
    val notesDatabase = remember { NoteDatabase.getDatabase(context) }
    val notesRepository = remember { OfflineNoteRepository(notesDatabase.noteDao()) }
    val notesViewModel: NotesViewModel = viewModel(factory = NotesViewModelFactory(notesRepository))
    val uiPreferences = remember { com.example.tascade.data.UiPreferences(context) }
    val themeMode = com.example.tascade.ui.theme.LocalThemeMode.current
    val themeScope = androidx.compose.runtime.rememberCoroutineScope()
    val historyViewModel: NoteHistoryViewModel = viewModel(factory = NoteHistoryViewModelFactory(notesRepository))
    val todoRepository = remember { OfflineTodoRepository(TodoDatabase.getDatabase(context).todoDao()) }
    val todoViewModel: TodoViewModel = viewModel(factory = TodoViewModelFactory(todoRepository, AndroidTaskReminders(context)))
    val widgetTasks by todoViewModel.todos.collectAsState()
    androidx.compose.runtime.LaunchedEffect(widgetTasks) { com.example.tascade.widget.TascadeWidgetProvider.refresh(context) }

    val voiceFolders by notesViewModel.folders.collectAsState()
    val voiceButton: @Composable () -> Unit = {
        com.example.tascade.ui.voice.VoiceAgentButton(
            existingFolders = voiceFolders.map { it.name },
            onTaskConfirmed = { title, deadline, recurrence, description ->
                todoViewModel.addTodo(title, deadline, recurrence, description)
            },
            onNoteConfirmed = notesViewModel::addNoteFromVoice
        )
    }

    val openProfile = { navController.navigate(AppRoutes.PROFILE) { launchSingleTop = true } }

    NavHost(
        navController = navController,
        startDestination = TASKS,
        modifier = modifier
    ){
        composable(route = TASKS){
            val vm = todoViewModel
            val tasks by vm.todos.collectAsState()
            TodoScreen(
                tasks = tasks,
                vm = vm,
                globalPadding = innerPadding,
                onProfileClick = openProfile,
                voiceButton = voiceButton
            )
        }
        composable(route = POMODORO){
            PomodoroScreen(globalPadding = innerPadding, pomodoroViewModel = pomodoroViewModel, isFullScreen = isFullScreen,
                onFullScreenToggle = onFullScreenToggle, onProfileClick = openProfile)
        }
        composable(route = AppRoutes.PROFILE) {
            val profileViewModel: ProfileViewModel = viewModel(
                factory = ProfileViewModelFactory(OfflineSessionRepository(SessionDatabase.getDatabase(context).sessionDao()))
            )
            ProfileScreen(
                globalPadding = innerPadding,
                profileViewModel = profileViewModel,
                historyViewModel = historyViewModel,
                onOpenNoteHistory = { navController.navigate("history_note_route/$it") },
                themeMode = themeMode,
                onBack = { navController.popBackStack() },
                onThemeModeChange = { mode ->
                    themeScope.launch {
                        uiPreferences.setThemeMode(mode)
                        com.example.tascade.widget.TascadeWidgetProvider.refresh(context)
                    }
                }
            )
        }
        composable(route = NOTES){
            val notes by notesViewModel.visibleNotes.collectAsState()
            val folders by notesViewModel.folders.collectAsState()
            val folderFilter by notesViewModel.folderFilter.collectAsState()
            val tags by notesViewModel.tags.collectAsState()
            val tagFilter by notesViewModel.tagFilter.collectAsState()
            val noteTags by notesViewModel.noteTags.collectAsState()
            NotesListScreen(
                notes = notes,
                folders = folders,
                folderFilter = folderFilter,
                onFilterChange = notesViewModel::setFolderFilter,
                onAddFolder = notesViewModel::addFolder,
                onRenameFolder = notesViewModel::renameFolder,
                onDeleteFolder = notesViewModel::deleteFolder,
                onNoteClick = { note ->
                    navController.navigate("detail_note_route?noteId=${note.id}")
                },
                onAddNoteClick = {
                    navController.navigate("edit_note_route")
                },
                tags = tags,
                tagFilter = tagFilter,
                onTagFilterChange = notesViewModel::setTagFilter,
                noteTags = noteTags,
                onDeleteNote = { notesViewModel.deleteNote(it) },
                onUndoDelete = { notesViewModel.restoreNote(it) },
                onProfileClick = openProfile,
                globalPadding = innerPadding,
                voiceButton = voiceButton
            )
        }
        composable(
            route = DETAIL_NOTE,
            arguments = listOf(
                navArgument("noteId") {
                    type = NavType.IntType
                    defaultValue = -1
                }
            )
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getInt("noteId") ?: -1
            val notesList by notesViewModel.notes.collectAsState()
            val note = notesList.find { it.id == noteId }
            val notesLoaded by notesViewModel.isLoaded.collectAsState()

            NoteDetailScreen(
                note = note,
                isLoading = !notesLoaded,
                onNavigateUp = {
                    navController.popBackStack()
                },
                onEditClick = {
                    navController.navigate("edit_note_route?noteId=$noteId")
                },
                onHistoryClick = { navController.navigate("history_note_route/$noteId") },
                onDeleteClick = {
                    if (note != null) {
                        notesViewModel.deleteNote(note)
                    }
                    navController.popBackStack()
                },
                globalPadding = innerPadding
            )
        }
        composable(
            route = AppRoutes.HISTORY_NOTE,
            arguments = listOf(navArgument("noteId") { type = NavType.IntType })
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getInt("noteId") ?: -1
            val notesList by notesViewModel.notes.collectAsState()
            val versions by remember(noteId) { historyViewModel.versions(noteId) }.collectAsState(initial = emptyList())
            NoteHistoryScreen(
                noteTitle = notesList.find { it.id == noteId }?.title.orEmpty(),
                versions = versions,
                onRestore = { id, done -> historyViewModel.restoreVersion(id, done) },
                onNavigateUp = { navController.popBackStack() },
                globalPadding = innerPadding
            )
        }
        composable(
            route = EDIT_NOTE,
            arguments = listOf(
                navArgument("noteId") {
                    type = NavType.IntType
                    defaultValue = -1
                }
            )
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getInt("noteId") ?: -1
            val notesList by notesViewModel.notes.collectAsState()
            val note = notesList.find { it.id == noteId }

            val folders by notesViewModel.folders.collectAsState()
            val tags by notesViewModel.tags.collectAsState()
            val noteTags by notesViewModel.noteTags.collectAsState()
            NoteEditScreen(
                note = note,
                folders = folders,
                tags = tags,
                noteTagIds = noteTags[noteId].orEmpty().map { it.id },
                onCreateTag = { name, onCreated -> notesViewModel.createTag(name, onCreated) },
                onSaveClick = { title, content, folderId, tagIds ->
                    if (note == null) {
                        notesViewModel.addNote(title, content, folderId, tagIds.orEmpty())
                    } else {
                        notesViewModel.updateNote(
                            note.copy(title = title, content = content, timestamp = System.currentTimeMillis(), folderId = folderId),
                            tagIds
                        )
                    }
                },
                onNavigateUp = {
                    navController.popBackStack()
                },
                globalPadding = innerPadding
            )
        }
    }
}