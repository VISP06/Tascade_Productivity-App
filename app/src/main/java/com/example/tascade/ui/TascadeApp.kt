package com.example.tascade.ui

import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
    val showBottomBar = currentRoute in listOf(AppRoutes.TASKS, AppRoutes.POMODORO, AppRoutes.NOTES)
    var isFullScreen by rememberSaveable { mutableStateOf(false) }
    
    Scaffold(
        bottomBar = { if (showBottomBar && !isFullScreen) MainBottomBar(navController = navController) }
    ) { innerPadding ->
        val context = LocalContext.current
        val dataStore = remember(context) { TimerDataStore(context) }
        val alarms = remember(context) { AndroidPomodoroAlarms(context) }
        val pvm: PomodoroViewModel = viewModel(factory = PomodoroViewModelFactory(dataStore, alarms))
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