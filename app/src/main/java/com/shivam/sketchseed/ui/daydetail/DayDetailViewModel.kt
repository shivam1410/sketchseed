package com.shivam.sketchseed.ui.daydetail

import android.net.Uri
import androidx.annotation.StringRes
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
import com.shivam.sketchseed.ui.journey.numbered
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DayDetailUiState(
    val loading: Boolean = true,
    /** Which sketch this was, counting from the first. */
    val number: Int = 0,
    val record: DayRecord? = null,
    /** The session it was drawn in, or null for one from before sessions. */
    val round: Round? = null,
    /** The one it drew again, if it did. */
    val earlier: DayRecord? = null,
    val savingPhoto: Boolean = false,
    @param:StringRes val errorMessage: Int? = null,
)

private data class Transient(
    val savingPhoto: Boolean,
    @param:StringRes val errorMessage: Int?,
)

class DayDetailViewModel(
    private val container: AppContainer,
    private val day: Int,
) : ViewModel() {

    private val savingPhoto = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<Int?>(null)

    /** Bonus sketches for this day. Shared with Today, which offers the same. */
    val extras = ExtraSketchEditor(
        container = container,
        scope = viewModelScope,
        day = { day },
        today = container.today,
        onError = { errorMessage.value = it },
    )

    private val transient = combine(savingPhoto, errorMessage, ::Transient)

    val uiState: StateFlow<DayDetailUiState> = combine(
        container.journeyRepository.records,
        container.journeyRepository.rounds,
        transient,
    ) { records, rounds, flags ->
        val sketch = records.numbered().firstOrNull { it.record.day == day }
        DayDetailUiState(
            loading = false,
            number = sketch?.number ?: 0,
            record = sketch?.record,
            round = rounds.firstOrNull { it.id == sketch?.record?.roundId },
            earlier = records.firstOrNull { it.day == sketch?.record?.redrawOf },
            savingPhoto = flags.savingPhoto,
            errorMessage = flags.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = DayDetailUiState(),
    )

    fun onSketchCaptured(uri: Uri) {
        viewModelScope.launch {
            savingPhoto.value = true
            try {
                val takenAt = container.photoStore.takenAt(uri)
                val fileName = container.photoStore.save(uri, day)
                if (fileName == null) {
                    errorMessage.value = R.string.photo_save_failed
                    return@launch
                }
                uiState.value.record?.photoFileName?.let { container.photoStore.delete(it) }
                container.journeyRepository.setPhoto(day, fileName, takenAt)
            } finally {
                savingPhoto.value = false
            }
        }
    }

    fun removePhoto() {
        viewModelScope.launch {
            uiState.value.record?.photoFileName?.let { container.photoStore.delete(it) }
            container.journeyRepository.setPhoto(day, null)
        }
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
                val day = createSavedStateHandle().get<Int>(ARG_DAY) ?: 1
                DayDetailViewModel(app.container, day)
            }
        }
    }
}
