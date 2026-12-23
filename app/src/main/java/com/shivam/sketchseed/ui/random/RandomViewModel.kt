package com.shivam.sketchseed.ui.random

import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shivam.sketchseed.AppContainer
import com.shivam.sketchseed.R
import com.shivam.sketchseed.SketchSeedApplication
import com.shivam.sketchseed.domain.Subjects
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.ui.today.ReferenceLoader
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RandomUiState(
    /** Null until it is picked. */
    val prompt: Prompt? = null,
    val skipsLeft: Int = Round.MAX_SHUFFLES,
    val savingPhoto: Boolean = false,
    /** Set once a sketch is saved, to go and look at it. */
    val savedDay: Int? = null,
    @param:StringRes val error: Int? = null,
)

/**
 * One thing to draw, for no reason.
 *
 * Nothing is written until there is a photo, so looking and leaving costs nothing.
 */
class RandomViewModel(
    private val container: AppContainer,
    private val saved: SavedStateHandle,
) : ViewModel() {

    private val _state = MutableStateFlow(RandomUiState())
    val state: StateFlow<RandomUiState> = _state.asStateFlow()

    val references = ReferenceLoader(viewModelScope, container.references::search)

    val mine: StateFlow<List<String>> = container.subjectRepository.mine
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    init {
        viewModelScope.launch { pick() }
    }

    /**
     * Read once rather than watched, so adding to the list below never swaps the
     * subject out from under a pencil.
     */
    private suspend fun pick() {
        val pack = try {
            container.promptRepository.pack().prompts
        } catch (e: IOException) {
            Log.e(TAG, "Prompts could not be loaded", e)
            return
        }
        val skipped = saved[SKIPPED] ?: 0
        val shown = saved.get<String>(SHOWN)
        // Already picked before the process died, and by now perhaps on paper.
        val prompt = pack.firstOrNull { it.text == shown } ?: shown?.let(Subjects::own) ?: Subjects(pack, container.subjectRepository.mine.first())
            .random(container.journeyRepository.records.first(), container.today(), skipped)
        saved[SHOWN] = prompt.text
        _state.update { it.copy(prompt = prompt, skipsLeft = Round.MAX_SHUFFLES - skipped) }
    }

    fun another() {
        if (_state.value.skipsLeft <= 0) return
        saved.remove<String>(SHOWN)
        saved[SKIPPED] = (saved[SKIPPED] ?: 0) + 1
        viewModelScope.launch { pick() }
    }

    fun addSubjects(text: String) {
        viewModelScope.launch { container.subjectRepository.add(Subjects.parse(text)) }
    }

    fun removeSubject(subject: String) {
        viewModelScope.launch { container.subjectRepository.remove(subject) }
    }

    fun onSketchCaptured(uri: Uri) {
        if (_state.value.savingPhoto) return
        _state.update { it.copy(savingPhoto = true) }
        viewModelScope.launch {
            // The process may have died behind the camera, so wait for the subject again.
            val prompt = checkNotNull(state.first { it.prompt != null }.prompt)
            val next = (container.journeyRepository.records.first().maxOfOrNull { it.day } ?: 0) + 1
            val takenAt = container.photoStore.takenAt(uri)
            val fileName = container.photoStore.save(uri, next)
            if (fileName == null) {
                _state.update { it.copy(savingPhoto = false, error = R.string.random_photo_failed) }
                return@launch
            }
            val day = container.journeyRepository.complete(
                prompt = prompt,
                completedAt = container.now(),
                photoFileName = fileName,
                photoTakenAt = takenAt,
                random = true,
            )
            container.reminders.clear()
            _state.update { it.copy(savingPhoto = false, savedDay = day) }
        }
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    companion object {
        private const val TAG = "RandomViewModel"
        private const val SKIPPED = "skipped"
        private const val SHOWN = "shown"
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                        as SketchSeedApplication
                RandomViewModel(app.container, createSavedStateHandle())
            }
        }
    }
}
