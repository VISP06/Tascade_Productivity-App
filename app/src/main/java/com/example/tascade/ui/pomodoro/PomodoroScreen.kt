package com.example.tascade.ui.pomodoro

import android.app.Activity
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.tascade.alarm.AndroidPomodoroAlarms
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Expand
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.tascade.PomodoroViewModel
import com.example.tascade.R
import com.example.tascade.data.UiPreferences
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.tascade.ui.pomodoro.components.DecrementButton
import com.example.tascade.ui.pomodoro.components.FullScreenMode
import com.example.tascade.ui.pomodoro.components.IncrementButton
import com.example.tascade.ui.pomodoro.components.PauseButton
import com.example.tascade.ui.pomodoro.components.PomodoroBoard
import com.example.tascade.ui.pomodoro.components.ResetButton
import com.example.tascade.ui.pomodoro.components.StartButton
import com.example.tascade.ui.pomodoro.components.TimeAdjusterBlock
import com.example.tascade.ui.todo.components.TodoTopBar
import com.example.tascade.util.formatTimeString
import com.example.tascade.util.halftoneBackground
import com.example.tascade.ui.theme.TascadeTheme

@Composable
fun PomodoroScreen(
    globalPadding: PaddingValues,
    modifier:Modifier = Modifier,
    pomodoroViewModel: PomodoroViewModel,
    isFullScreen: Boolean,
    onFullScreenToggle: () -> Unit,
    onProfileClick: () -> Unit
) {
    //if user pressed physical back button when in full screen, it has to go back to timer screen and not make bottom bar disappear
    BackHandler(enabled = isFullScreen) {
        onFullScreenToggle()
    } //basically what this means is, if we are in full screen mode then we just call that toggle method to take us out of it. that is what the back method will do for that case
    val time by pomodoroViewModel.timerValue.collectAsState()
    val workTime by pomodoroViewModel.workDuration.collectAsState()
    val breakTime by pomodoroViewModel.breakDuration.collectAsState()

    val timeString = formatTimeString(time)

    val context = LocalContext.current
    val isRunning by pomodoroViewModel.isRunning.collectAsState()

    // The alarm receiver is the only thing that plays the end-of-session sound.
    // Ask for notification and exact-alarm access once, the first time a timer runs.
    val askExactAlarm = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !AndroidPomodoroAlarms.canScheduleExact(context)) {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // Granted or denied, the alarm still sounds. Continue to the exact-alarm request.
        askExactAlarm()
    }
    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        // The first SharedPreferences read loads the file, so do it off the main thread.
        val alreadyAsked = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val prefs = context.getSharedPreferences("tascade_prefs", android.content.Context.MODE_PRIVATE)
            prefs.getBoolean("alarm_permissions_asked", false).also { asked ->
                if (!asked) prefs.edit().putBoolean("alarm_permissions_asked", true).apply()
            }
        }
        if (alreadyAsked) return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            askExactAlarm()
        }
    }

    // Returning from the exact-alarm settings screen: register the alarms again with the new access.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) pomodoroViewModel.refreshAlarms()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val view = LocalView.current
    val window = (view.context as Activity).window

    // 2. The Effect that watches your isFullScreen variable
    DisposableEffect(isFullScreen) {
        val insetsController = WindowCompat.getInsetsController(window, view)
        if (isFullScreen) {
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val uiPrefs = remember(context) { UiPreferences(context.applicationContext) }
    val isDark by uiPrefs.fullScreenDark.collectAsState(initial = false)
    val prefScope = rememberCoroutineScope()

    if(isFullScreen){
        FullScreenMode(
            timeString = timeString,
            pomodoroViewModel = pomodoroViewModel,
            isDark = isDark,
            onToggleDark = { prefScope.launch { uiPrefs.setFullScreenDark(!isDark) } },
            onExpand = onFullScreenToggle
        )
    }else {
        Scaffold(
            topBar = { TodoTopBar(topBarHeadingId = R.string.top_bar_title2, onProfileClick = onProfileClick) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(TascadeTheme.colors.background)
                    .halftoneBackground(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = modifier.align(Alignment.TopCenter).padding(24.dp)
                ) {
                    PomodoroBoard(
                        timeString = timeString,
                        pomodoroViewModel = pomodoroViewModel,
                        onExpand = onFullScreenToggle
                    )
                    Spacer(
                        modifier = modifier.padding(12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        TimeAdjusterBlock(
                            boxName = "WORK",
                            timeValue = workTime,
                            decrementButton = { DecrementButton(onClick = { pomodoroViewModel.decreaseWorkTime() }) },
                            incrementButton = { IncrementButton(onClick = { pomodoroViewModel.increaseWorkTime() }) }
                        )

                        TimeAdjusterBlock(
                            boxName = "BREAK",
                            timeValue = breakTime,
                            decrementButton = { DecrementButton(onClick = { pomodoroViewModel.decreaseBreakTime() }) },
                            incrementButton = { IncrementButton(onClick = { pomodoroViewModel.increaseBreakTime() }) }
                        )
                    }
                    Spacer(
                        modifier = modifier.padding(12.dp)
                    )
                    AnimatedContent(
                        targetState = pomodoroViewModel.isRunning.collectAsState().value
                    ) { isActive -> //"extremely smart" solution of just adding ! to the isActive in if condition helps my app to work as intended
                        if (!isActive) {
                            StartButton(pomodoroViewModel = pomodoroViewModel)
                        } else {
                            PauseButton(pomodoroViewModel = pomodoroViewModel)
                        }
                    }

                    Spacer(
                        modifier = modifier.padding(12.dp)
                    )
                    ResetButton(pomodoroViewModel = pomodoroViewModel)
                }
            }
        }
    }
}
