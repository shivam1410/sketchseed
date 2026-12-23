package com.shivam.sketchseed.ui.today

import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shivam.sketchseed.AppContainer
import com.shivam.sketchseed.R
import com.shivam.sketchseed.SketchSeedApplication
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.references.ReferencePhoto
import com.shivam.sketchseed.ui.extras.ExtraSketchEditor
import com.shivam.sketchseed.ui.round.RoundChoice
import com.shivam.sketchseed.ui.round.twists
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Photos for [subject]. Null [photos] means the search failed. */
data class ReferenceState(
    val subject: String,
    val loading: Boolean = false,
    val photos: List<ReferencePhoto>? = null,
)

data class TodayUiState(
    val mode: TodayMode = TodayMode.Loading,
    val references: ReferenceState? = null,
    /** What a new round starts with: the same times as the last one. */
    val reminderTimes: List<Int> = emptyList(),
    val savingPhoto: Boolean = false,
    @param:StringRes val errorMessage: Int? = null,
)

private data class Transient(
    val references: ReferenceState? = null,
    val savingPhoto: Boolean = false,
    @param:StringRes val errorMessage: Int? = null,
)

class TodayViewModel(private val container: AppContainer) : ViewModel() {

    private val prompts = MutableStateFlow(emptyList<Prompt>())
    private val today = MutableStateFlow(container.today())
    private val transient = MutableStateFlow(Transient())

    /**
     * Bonus sketches for the day just finished.
     *
     * The day is read live rather than captured, so an app left open overnight
     * attaches extras to the right one.
     */
    val extras = ExtraSketchEditor(
        container = container,
        scope = viewModelScope,
        day = { (uiState.value.mode as? TodayMode.Rest)?.finished?.day },
        today = { today.value },
        onError = ::showError,
    )

    init {
        viewModelScope.launch {
            try {
                prompts.value = container.promptRepository.pack().prompts
            } catch (e: IOException) {
                // Only thrown when the bundled pack is broken, which is a packaging
                // fault rather than something the user can act on.
                Log.e(TAG, "Prompts could not be loaded", e)
            }
        }
    }

    private val mode = combine(
        container.journeyRepository.records,
        container.journeyRepository.rounds,
        prompts,
        today,
    ) { records, rounds, prompts, now ->
        TodayMode.of(records, rounds.lastOrNull(), prompts, now)
    }

    val uiState: StateFlow<TodayUiState> = combine(
        mode,
        container.settingsRepository.settings,
        transient,
    ) { mode, settings, flags ->
        TodayUiState(
            mode = mode,
            references = flags.references
                ?.takeIf { it.subject == (mode as? TodayMode.Draw)?.daily?.prompt?.text },
            reminderTimes = settings.remindersFor((mode as? TodayMode.Choose)?.previous),
            savingPhoto = flags.savingPhoto,
            errorMessage = flags.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = TodayUiState(),
    )

    /** Called on resume, so an app left open overnight rolls over to the new day. */
    fun refreshDate() {
        today.value = container.today()
    }

    // ── The round ────────────────────────────────────────────────────────────

    fun startRound(choice: RoundChoice) {
        viewModelScope.launch {
            val now = today.value
            val drawnToday = container.journeyRepository.records.first().any { it.completedOn == now }
            container.journeyRepository.startRound(
                lengthDays = choice.days,
                skill = choice.skill,
                // Today is already spent, so it should not come out of the new round.
                startsOn = if (drawnToday) now.plusDays(1) else now,
                title = choice.title,
                reminders = choice.reminders,
            )
            // One suggesting a session has been answered.
            container.reminders.clear()
        }
    }

    fun stopRound() {
        viewModelScope.launch { container.journeyRepository.stopRound() }
    }

    fun shuffle() {
        viewModelScope.launch { container.journeyRepository.shuffle(today.value) }
    }

    // ── References ───────────────────────────────────────────────────────────

    /** Only ever on request: most days the thing itself is within reach. */
    fun loadReferences() {
        val subject = (uiState.value.mode as? TodayMode.Draw)?.daily?.prompt?.text ?: return
        viewModelScope.launch {
            update { it.copy(references = ReferenceState(subject, loading = true)) }
            val photos = container.references.search(subject)
            update {
                // A shuffle may have moved on while this was in flight.
                if (it.references?.subject == subject) {
                    it.copy(references = ReferenceState(subject, photos = photos))
                } else {
                    it
                }
            }
        }
    }

    // ── Finishing ────────────────────────────────────────────────────────────

    fun markDone() {
        val draw = uiState.value.mode as? TodayMode.Draw ?: return
        viewModelScope.launch { complete(draw, photoFileName = null) }
    }

    /**
     * Stores a photographed sketch.
     *
     * Turning up with the drawing is the completion, so this finishes the day too. A
     * failed save still records it, but says so rather than quietly dropping the photo.
     */
    fun onSketchCaptured(uri: Uri) {
        viewModelScope.launch {
            update { it.copy(savingPhoto = true) }
            try {
                // The process may have died behind the camera, so wait for the round to
                // load again rather than drop the photo that finishes the day.
                when (val mode = mode.first { it !is TodayMode.Loading }) {
                    is TodayMode.Draw -> {
                        val takenAt = container.photoStore.takenAt(uri)
                        val fileName = container.photoStore.save(uri, mode.number)
                        complete(mode, fileName, takenAt.takeIf { fileName != null })
                        if (fileName == null) showError(R.string.photo_save_failed)
                    }

                    is TodayMode.Rest -> replacePhoto(mode, uri)

                    else -> Unit
                }
            } finally {
                update { it.copy(savingPhoto = false) }
            }
        }
    }

    private suspend fun complete(
        draw: TodayMode.Draw,
        photoFileName: String?,
        photoTakenAt: Long? = null,
    ) {
        container.journeyRepository.complete(
            prompt = draw.daily.prompt,
            completedAt = container.now(),
            photoFileName = photoFileName,
            roundId = draw.round.id,
            twist = container.appContext.resources
                .getStringArray(draw.daily.skill.twists)
                .let { it[draw.daily.twistSeed % it.size] },
            redrawOf = draw.daily.redrawOf?.day,
            photoTakenAt = photoTakenAt,
        )
        container.reminders.clear()
    }

    private suspend fun replacePhoto(rest: TodayMode.Rest, uri: Uri) {
        val takenAt = container.photoStore.takenAt(uri)
        val fileName = container.photoStore.save(uri, rest.finished.day)
        if (fileName == null) {
            showError(R.string.photo_save_failed)
            return
        }
        // Replace, so an old photo does not linger on disk.
        rest.finished.photoFileName?.let { container.photoStore.delete(it) }
        container.journeyRepository.setPhoto(rest.finished.day, fileName, takenAt)
    }

    private fun showError(@StringRes message: Int) = update { it.copy(errorMessage = message) }

    fun dismissError() = update { it.copy(errorMessage = null) }

    private fun update(block: (Transient) -> Transient) {
        transient.value = block(transient.value)
    }

    companion object {
        private const val TAG = "TodayViewModel"
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                        as SketchSeedApplication
                TodayViewModel(app.container)
            }
        }
    }
}
