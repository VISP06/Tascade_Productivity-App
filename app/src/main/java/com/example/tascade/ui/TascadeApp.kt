package com.example.tascade.ui

import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import com.example.tascade.widget.TascadeWidgetProvider
import com.example.tascade.widget.WidgetCommand
import com.example.tascade.widget.WidgetCommands
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.tascade.PomodoroViewModel
import com.example.tascade.PomodoroViewModelFactory
import com.example.tascade.alarm.AndroidPomodoroAlarms
import com.example.tascade.data.TimerDataStore
import com.example.tascade.data.OfflineSessionRepository
import com.example.tascade.data.SessionDatabase
import com.example.tascade.model.FocusSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.example.tascade.navigation.AppRoutes
import com.example.tascade.navigation.TascadeNavGraph
import com.example.tascade.ui.components.MainBottomBar
import com.example.tascade.ui.theme.TascadeTheme

@Composable
fun TascadeApp() {
    //Navigation Instantiation
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in listOf(AppRoutes.TASKS, AppRoutes.POMODORO, AppRoutes.NOTES, AppRoutes.PROFILE)
    var isFullScreen by rememberSaveable { mutableStateOf(false) }
    
    Scaffold(
        bottomBar = { if (showBottomBar && !isFullScreen) MainBottomBar(navController = navController) }
    ) { innerPadding ->
        val context = LocalContext.current
        val dataStore = remember(context) { TimerDataStore(context) }
        val alarms = remember(context) { AndroidPomodoroAlarms(context) }
        // Process-wide scope so a session finishing as the screen closes is still saved.
        val sessionScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
        val sessionRepository = remember(context) { OfflineSessionRepository(SessionDatabase.getDatabase(context).sessionDao()) }
        val pvm: PomodoroViewModel = viewModel(
            factory = PomodoroViewModelFactory(dataStore, alarms) { startedAt, endedAt, seconds ->
                sessionScope.launch { sessionRepository.insertSession(FocusSession(startedAt = startedAt, endedAt = endedAt, durationSeconds = seconds)) }
            }
        )
        LaunchedEffect(pvm) {
            WidgetCommands.flow.collect { command ->
                pvm.awaitRestore()
                when (command) {
                    WidgetCommand.START -> pvm.startTimer()
                    WidgetCommand.PAUSE -> if (pvm.isRunning.value) pvm.pauseTimer()
                    WidgetCommand.RESET -> pvm.resetTimer()
                }
                WidgetCommands.consumed()
            }
        }
        // Keep the home screen widget in step with the timer. The short delay lets the new state reach DataStore first.
        val timerRunning by pvm.isRunning.collectAsState()
        val timerIsWork by pvm.isWorkSession.collectAsState()
        LaunchedEffect(timerRunning, timerIsWork) {
            delay(500)
            TascadeWidgetProvider.refresh(context)
        }
        TascadeNavGraph(
            navController = navController,
            innerPadding = innerPadding,
            pomodoroViewModel = pvm,
            isFullScreen = isFullScreen,
            onFullScreenToggle = { isFullScreen = !isFullScreen }
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TascadeAppPreview() {
    TascadeTheme {
        TascadeApp()
    }
}