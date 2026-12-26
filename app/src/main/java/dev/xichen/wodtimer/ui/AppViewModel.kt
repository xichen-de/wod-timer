package dev.xichen.wodtimer.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.xichen.wodtimer.WodTimerApplication
import dev.xichen.wodtimer.preset.Preset
import dev.xichen.wodtimer.preset.PresetBackup
import dev.xichen.wodtimer.preset.PresetMode
import dev.xichen.wodtimer.preset.defaultPreset
import dev.xichen.wodtimer.preset.suggestedName
import dev.xichen.wodtimer.timer.TimerSnapshot
import dev.xichen.wodtimer.timer.TimerStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppScreen { HOME, CONFIGURE, TIMER }

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as WodTimerApplication
    private val repository = app.presets
    private val controller = app.timerController

    val presets = repository.presets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val timer: StateFlow<TimerSnapshot?> = controller.state

    /** Status only changes a few times per workout, unlike [timer] which ticks several times a second. */
    val timerStatus: StateFlow<TimerStatus?> = controller.state
        .map { it?.status }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), controller.state.value?.status)

    // Only return to the timer when a workout is still in progress, not after it was finished or abandoned.
    private val _screen = MutableStateFlow(
        if (controller.state.value?.status.isInProgress()) AppScreen.TIMER else AppScreen.HOME,
    )
    val screen = _screen.asStateFlow()
    private val _draft = MutableStateFlow(defaultPreset(PresetMode.AMRAP))
    val draft = _draft.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    /** What is on the timer screen; unknown after the process was restarted during a workout. */
    private var prepared: Preset? = null

    fun lastUsed(mode: PresetMode): Preset = app.lastUsedSettings.load(mode)
    fun lastStarted(): Preset? = app.lastUsedSettings.loadLastStarted()

    fun configure(mode: PresetMode) {
        _draft.value = app.lastUsedSettings.load(mode)
        _screen.value = AppScreen.CONFIGURE
    }

    fun edit(preset: Preset) { _draft.value = preset; _screen.value = AppScreen.CONFIGURE }
    fun updateDraft(transform: (Preset) -> Preset) {
        val old = _draft.value
        val new = transform(old)
        val nameIsSuggested = old.id == 0L && new.name == old.name && old.name == old.suggestedName()
        _draft.value = if (nameIsSuggested) new.copy(name = new.suggestedName()) else new
    }

    fun save(name: String = _draft.value.name) = viewModelScope.launch {
        repository.save(_draft.value.copy(name = name))
        _screen.value = AppScreen.HOME
    }

    fun launch(preset: Preset) {
        _draft.value = preset
        prepare(preset)
        _screen.value = AppScreen.TIMER
    }

    fun startDraft() {
        val draft = _draft.value
        if (draft.id != 0L) viewModelScope.launch { repository.save(draft) }
        else app.lastUsedSettings.save(draft)
        prepare(draft)
        _screen.value = AppScreen.TIMER
    }

    private fun prepare(preset: Preset) {
        prepared = preset
        controller.prepare(preset.toTimerConfig())
    }

    fun duplicate(preset: Preset) = viewModelScope.launch { repository.duplicate(preset) }
    fun delete(preset: Preset) = viewModelScope.launch { repository.delete(preset) }
    fun move(preset: Preset, delta: Int) = viewModelScope.launch { repository.move(preset.id, delta) }

    fun backupPresets(uri: Uri) = viewModelScope.launch {
        runCatching {
            val presetsToBackUp = repository.findAll()
            withContext(Dispatchers.IO) {
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(uri)?.bufferedWriter()?.let { writer ->
                    PresetBackup.write(presetsToBackUp, writer)
                } ?: error("The selected file could not be opened.")
            }
            presetsToBackUp.size
        }.onSuccess { count ->
            _message.value = "Backed up $count preset${if (count == 1) "" else "s"}."
        }.onFailure { error ->
            _message.value = "Backup failed: ${error.message ?: "unknown error"}"
        }
    }

    fun restorePresets(uri: Uri) = viewModelScope.launch {
        runCatching {
            val restored = withContext(Dispatchers.IO) {
                val resolver = getApplication<Application>().contentResolver
                resolver.openInputStream(uri)?.bufferedReader()?.let(PresetBackup::read)
                    ?: error("The selected file could not be opened.")
            }
            repository.restore(restored)
            restored.size
        }.onSuccess { count ->
            _message.value = "Restored $count preset${if (count == 1) "" else "s"}."
        }.onFailure { error ->
            _message.value = "Restore failed: ${error.message ?: "invalid backup"}"
        }
    }

    fun messageShown() { _message.value = null }

    fun startTimer() {
        prepared?.let(app.lastUsedSettings::saveLastStarted)
        controller.start()
    }
    fun pauseTimer() = controller.pause()
    fun resumeTimer() = controller.resume()
    fun stopTimer() = controller.stop()
    fun undoStopTimer() = controller.undoStop()
    fun addRound() = controller.addRound()
    fun removeLastRound() = controller.removeLastRound()
    fun completeSet() = controller.completeSet()
    fun skipRest() = controller.skipRest()
    fun nextBlock() = controller.nextBlock()
    fun undoNextBlock() = controller.undoNextBlock()
    fun resetTimer() = controller.reset()

    fun back() {
        when (_screen.value) {
            AppScreen.HOME -> Unit
            AppScreen.CONFIGURE -> _screen.value = AppScreen.HOME
            AppScreen.TIMER -> {
                if (!timer.value?.status.isInProgress()) _screen.value = AppScreen.HOME
            }
        }
    }
}

internal fun TimerStatus?.isInProgress(): Boolean =
    this == TimerStatus.PREPARING || this == TimerStatus.RUNNING || this == TimerStatus.PAUSED
