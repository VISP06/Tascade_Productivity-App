package com.example.tascade.navigation

object AppRoutes{
    const val TASKS = "task_route"
    const val POMODORO = "timer_route"
    const val NOTES = "notes_route"
    const val PROFILE = "profile_route"
    const val DETAIL_NOTE = "detail_note_route?noteId={noteId}"
    const val HISTORY_NOTE = "history_note_route/{noteId}"
    const val EDIT_NOTE = "edit_note_route?noteId={noteId}"
}