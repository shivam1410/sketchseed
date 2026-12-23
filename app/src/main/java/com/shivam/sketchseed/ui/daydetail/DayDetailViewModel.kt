package com.shivam.sketchseed.ui.daydetail

import android.net.Uri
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
import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.ui.extras.ExtraSketchEditor
import com.shivam.sketchseed.ui.journey.bySession
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One sketch, as a page to swipe through. */
data class SketchPage(
    /** Which sketch this was, counting from the first. */
    val number: Int,
    val record: DayRecord,
    /** The session it was drawn in, or null for one from before sessions. */
    val round: Round?,
    /** The one it drew again, if it did. */
    val earlier: DayRecord?,
    val isToday: Boolean,
    /** Recent enough that a sketch may still be waiting for its photo. */
    val canAddExtra: Boolean,
)

/** How many days back another sketch can still be added. */
private const val ADD_EXTRA_DAYS = 2L

/** In the order Journey lays them out, so swiping goes where the grid says it will. */
fun List<DayRecord>.pages(rounds: List<Round>, today: LocalDate): List<SketchPage> =
    bySession(rounds, today).flatMap { session ->
        session.sketches.map { sketch ->
            SketchPage(
                number = sketch.number,
                record = sketch.record,
                round = session.round,
                earlier = firstOrNull { it.day == sketch.record.redrawOf },
                isToday = sketch.record.completedOn == today,
                canAddExtra = !sketch.record.completedOn.plusDays(ADD_EXTRA_DAYS).isBefore(today),
            )
        }
    }

data class DayDetailUiState(
    /** Empty while loading. */
    val pages: List<SketchPage> = emptyList(),
    /** Where in [pages] the sketch on screen is. */
    val index: Int = 0,
    val savingPhoto: Boolean = false,
    @param:StringRes val errorMessage: Int? = null,
)

private data class Transient(
    val savingPhoto: Boolean,
    @param:StringRes val errorMessage: Int?,
)

class DayDetailViewModel(
    private val container: AppContainer,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    /**
     * The sketch on screen. Kept in saved state because the process can die behind the
     * camera, and the photo must come back to the sketch that was swiped to.
     */
    private val shownDay: StateFlow<Int> = savedState.getStateFlow(ARG_DAY, 1)

    private val savingPhoto = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<Int?>(null)

    /** Bonus sketches for this day. Shared with Today, which offers the same. */
    val extras = ExtraSketchEditor(
        container = container,
        scope = viewModelScope,
        day = { shownDay.value },
        today = container.today,
        onError = { errorMessage.value = it },
    )

    private val transient = combine(savingPhoto, errorMessage, ::Transient)

    val uiState: StateFlow<DayDetailUiState> = combine(
        container.journeyRepository.records,
        container.journeyRepository.rounds,
        shownDay,
        transient,
    ) { records, rounds, day, flags ->
        val pages = records.pages(rounds, container.today())
        DayDetailUiState(
            pages = pages,
            index = pages.indexOfFirst { it.record.day == day }.coerceAtLeast(0),
            savingPhoto = flags.savingPhoto,
            errorMessage = flags.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = DayDetailUiState(),
    )

    /** Swiped to another sketch. */
    fun show(day: Int) {
        savedState[ARG_DAY] = day
    }

    fun onSketchCaptured(uri: Uri) {
        val day = shownDay.value
        viewModelScope.launch {
            savingPhoto.value = true
            try {
                val takenAt = container.photoStore.takenAt(uri)
                val fileName = container.photoStore.save(uri, day)
                if (fileName == null) {
                    errorMessage.value = R.string.photo_save_failed
                    return@launch
                }
                deletePhotoOf(day)
                container.journeyRepository.setPhoto(day, fileName, takenAt)
            } finally {
                savingPhoto.value = false
            }
        }
    }

    fun removePhoto() {
        val day = shownDay.value
        viewModelScope.launch {
            deletePhotoOf(day)
            container.journeyRepository.setPhoto(day, null)
        }
    }

    private suspend fun deletePhotoOf(day: Int) {
        container.journeyRepository.records.first()
            .firstOrNull { it.day == day }
            ?.photoFileName
            ?.let { container.photoStore.delete(it) }
    }

    fun dismissError() {
        errorMessage.value = null
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
        const val ARG_DAY = "day"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                        as SketchSeedApplication
                DayDetailViewModel(app.container, createSavedStateHandle())
            }
        }
    }
}
