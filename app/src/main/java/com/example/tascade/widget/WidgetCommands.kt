package com.example.tascade.widget

import kotlinx.coroutines.flow.MutableSharedFlow

enum class WidgetCommand { START, PAUSE, RESET }

/** Commands sent from the home screen widget to the running app. */
object WidgetCommands {
    // Replay 1 so a command sent while the app is still starting is not lost.
    val flow = MutableSharedFlow<WidgetCommand>(replay = 1, extraBufferCapacity = 4)

    fun consumed() = flow.resetReplayCache()
}
