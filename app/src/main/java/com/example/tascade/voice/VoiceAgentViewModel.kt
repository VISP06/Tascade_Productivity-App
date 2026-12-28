package com.example.tascade.voice

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.tascade.alarm.TaskReminders
import com.example.tascade.data.NoteRepository
import com.example.tascade.data.TodoRepository
import com.example.tascade.data.UiPreferences
import com.example.tascade.model.Note
import com.example.tascade.model.Todo
import com.example.tascade.speech.AndroidSpeechToText
import com.example.tascade.speech.ContinuousSpeechToText
import com.example.tascade.speech.SpeechError
import com.example.tascade.speech.SpeechEvent
import com.example.tascade.speech.SpeechToText
import com.example.tascade.syncReminder
import com.example.tascade.util.formatDeadline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the mic is doing, for the button and the live transcript. */
data class VoiceUiState(val listening: Boolean = false, val liveText: String = "", val working: Boolean = false)

/** Something saved by voice, so it can be undone or opened for editing. */
data class SavedVoiceItem(val kind: VoiceKind, val id: Int)

/** Messages for the snackbar. [item] is set when something was saved (offer Undo and Edit). */
data class VoiceMessage(val text: String, val item: SavedVoiceItem? = null, val askNotifications: Boolean = false)

/**
 * The voice assistant for the whole activity: listens until Stop, reads the request in the background and saves the
 * task or note straight away, then reports what it did. Nothing heavy runs on the main thread: parsing and saving
 * run on [Dispatchers.Default]/IO, the model on its own thread. One request at a time.
 */
class VoiceAgentViewModel(
    app: Application,
    private val todos: TodoRepository,
    private val notes: NoteRepository,
    private val reminders: TaskReminders,
    private val prefs: UiPreferences,
    speechFactory: (() -> SpeechToText)? = null
) : AndroidViewModel(app) {
    private val engines = VoiceEngineProvider(app)
    private val speech = ContinuousSpeechToText(speechFactory?.invoke() ?: AndroidSpeechToText(app, preferOfflineEnglish = true), viewModelScope)

    private val _state = MutableStateFlow(VoiceUiState())
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<VoiceMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<VoiceMessage> = _messages

    private val useModel: StateFlow<Boolean> = prefs.voiceUseModel.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** What an unclear request becomes: the type of the screen the mic was tapped on. */
    private var defaultKind = VoiceKind.TASK

    init {
        viewModelScope.launch {
            speech.events.collect { event ->
                when (event) {
                    SpeechEvent.Listening -> _state.value = _state.value.copy(listening = true, liveText = "")
                    is SpeechEvent.Partial -> _state.value = _state.value.copy(liveText = event.text)
                    is SpeechEvent.Result -> {
                        _state.value = _state.value.copy(listening = false, liveText = "")
                        process(event.text)
                    }
                    is SpeechEvent.Error -> {
                        _state.value = _state.value.copy(listening = false, liveText = "")
                        _messages.tryEmit(VoiceMessage(
                            if (event.error == SpeechError.NO_MATCH || event.error == SpeechError.SPEECH_TIMEOUT) "NOTHING HEARD. NOTHING SAVED"
                            else speechErrorText(event.error)
                        ))
                    }
                }
            }
        }
    }

    /** Mic tapped on a screen whose type is [screenKind]. Starts or stops listening. Permission is checked by the UI. */
    fun onMic(screenKind: VoiceKind) {
        val s = _state.value
        when {
            s.listening -> speech.stop()
            s.working -> _messages.tryEmit(VoiceMessage("STILL SAVING THE LAST ONE. TRY AGAIN IN A MOMENT"))
            else -> {
                defaultKind = screenKind
                speech.start()
                // Load the model while the user speaks, so it is ready when they stop.
                if (useModel.value) engines.warm()
            }
        }
    }

    fun cancelListening() {
        speech.cancel()
        _state.value = _state.value.copy(listening = false, liveText = "")
    }

    private fun process(transcript: String) {
        _state.value = _state.value.copy(working = true)
        viewModelScope.launch {
            try {
                val message = withContext(Dispatchers.Default) { handle(transcript) }
                _messages.emit(message)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.e(TAG, "voice request failed", e)
                _messages.emit(VoiceMessage("COULD NOT SAVE: ${(e.message ?: e.javaClass.simpleName).uppercase()}"))
            } finally {
                _state.value = _state.value.copy(working = false)
            }
        }
    }

    private suspend fun handle(transcript: String): VoiceMessage {
        val started = System.nanoTime()
        val request = readSpokenRequest(transcript, System.currentTimeMillis())
        val kind = if (request.kind == VoiceKind.UNCLEAR) defaultKind else request.kind
        // Nothing to name the item by: save nothing and say so.
        if (request.residual.isBlank()) return VoiceMessage("NOTHING USABLE HEARD IN \"${transcript.take(60).uppercase()}\". NOTHING SAVED")

        val engine = engines.choose(useModel.value)
        val outcome = buildDraft(request, kind, engine)
        Log.i(TAG, "draft in ${(System.nanoTime() - started) / 1_000_000} ms: kind=$kind engine=${engine.llm?.label ?: "rules"} " +
            "model=${outcome.modelMillis} ms attempts=${outcome.rawModelOutputs.size} error=${outcome.modelError}")
        outcome.rawModelOutputs.forEachIndexed { i, raw -> Log.d(TAG, "raw[$i]: ${raw.take(300)}") }

        return when (val d = outcome.draft) {
            is VoiceDraft.Task -> {
                if (d.title.isBlank()) return VoiceMessage("NOTHING USABLE HEARD. NOTHING SAVED")
                val todo = Todo(title = d.title, isCompleted = false, deadline = d.deadline, recurrence = d.recurrence, description = d.description)
                val id = withContext(Dispatchers.IO) { todos.insertTodo(todo).toInt() }
                syncReminder(reminders, todo.copy(id = id))
                VoiceMessage(taskMessage(d), SavedVoiceItem(VoiceKind.TASK, id), askNotifications = d.deadline != null)
            }
            is VoiceDraft.Note -> {
                if (d.title.isBlank() || d.content.isBlank()) return VoiceMessage("NOTHING USABLE HEARD. NOTHING SAVED")
                val id = withContext(Dispatchers.IO) { saveVoiceNote(notes, d.title, d.content, d.folderName, d.tags) }
                VoiceMessage(noteMessage(d), SavedVoiceItem(VoiceKind.NOTE, id))
            }
        }
    }

    /** Removes what voice just saved. */
    fun undo(item: SavedVoiceItem) {
        viewModelScope.launch(Dispatchers.IO) {
            when (item.kind) {
                VoiceKind.TASK -> todos.getTodo(item.id)?.let { todos.deleteTodo(it); reminders.cancel(it.id) }
                else -> notes.getAllNotes().first().firstOrNull { it.id == item.id }?.let { notes.deleteNote(it) }
            }
        }
    }

    override fun onCleared() {
        speech.release()
    }

    class Factory(
        private val app: Application,
        private val todos: TodoRepository,
        private val notes: NoteRepository,
        private val reminders: TaskReminders,
        private val prefs: UiPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = VoiceAgentViewModel(app, todos, notes, reminders, prefs) as T
    }
}

/** Snackbar text for a saved task: what was saved and where each field came from. */
internal fun taskMessage(d: VoiceDraft.Task): String = buildString {
    append("TASK ADDED: ").append(d.title.uppercase())
    d.deadline?.let {
        append(". DUE ").append(formatDeadline(it).uppercase())
        d.deadlineSuggestedFrom?.let { p -> append(" (GUESSED FROM \"").append(p.uppercase()).append("\")") }
    }
    if (d.descriptionAiWritten) append(". DESCRIPTION WRITTEN BY AI")
    if (d.source != "QUICK PARSE") append(". ").append(d.source)
}

internal fun noteMessage(d: VoiceDraft.Note): String = buildString {
    append("NOTE SAVED: ").append(d.title.uppercase())
    d.folderName?.let { append(" IN ").append(it.uppercase()) }
    if (d.tags.isNotEmpty()) append(", TAGS ").append(d.tags.joinToString(", ").uppercase())
    if (d.contentAiWritten) append(". CONTENT SUGGESTED, TAP EDIT TO CHANGE")
    if (d.source != "QUICK PARSE") append(". ").append(d.source)
}

private fun speechErrorText(error: SpeechError): String = when (error) {
    SpeechError.NOT_AVAILABLE -> "SPEECH RECOGNITION IS NOT AVAILABLE ON THIS PHONE"
    SpeechError.PERMISSION_DENIED -> "MICROPHONE PERMISSION DENIED. ALLOW IT IN SETTINGS"
    SpeechError.NETWORK -> "SPEECH RECOGNITION NEEDS A NETWORK CONNECTION"
    SpeechError.BUSY -> "RECOGNIZER IS BUSY. TRY AGAIN"
    SpeechError.AUDIO -> "MICROPHONE ERROR"
    else -> "SPEECH RECOGNITION FAILED. NOTHING SAVED"
}

/**
 * Saves a voice note. A folder is reused when one with that name exists (ignoring case), otherwise created.
 * Tags are reused or created the same way. Returns the note id.
 */
internal suspend fun saveVoiceNote(repo: NoteRepository, title: String, content: String, folderName: String?, tagNames: List<String>): Int {
    val folderId = folderName?.trim()?.takeIf { it.isNotEmpty() }?.let { name ->
        suspend fun find() = repo.getAllFolders().first().firstOrNull { it.name.equals(name, ignoreCase = true) }?.id
        find() ?: run { repo.addFolder(name); find() }
    }
    val tagIds = tagNames.map { repo.createTag(it) }
    val id = repo.insertNote(Note(title = title, content = content, timestamp = System.currentTimeMillis(), folderId = folderId)).toInt()
    repo.setNoteTags(id, tagIds)
    return id
}
