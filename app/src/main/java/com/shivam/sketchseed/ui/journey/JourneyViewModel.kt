package com.shivam.sketchseed.ui.journey

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shivam.sketchseed.SketchSeedApplication
import com.shivam.sketchseed.data.JourneyRepository
import com.shivam.sketchseed.domain.model.DayRecord
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** A sketch and which one it was, counting from the first ever drawn. */
data class NumberedSketch(val number: Int, val record: DayRecord)

/** In the order they were drawn, whatever numbers an older version filed them under. */
fun List<DayRecord>.numbered(): List<NumberedSketch> =
    sortedWith(compareBy({ it.completedAt }, { it.day }))
        .mapIndexed { index, record -> NumberedSketch(index + 1, record) }

data class JourneyUiState(
    val loading: Boolean = true,
    /** Newest first. */
    val sketches: List<NumberedSketch> = emptyList(),
    val rounds: Int = 0,
)

class JourneyViewModel(journey: JourneyRepository) : ViewModel() {

    val uiState: StateFlow<JourneyUiState> =
        combine(journey.records, journey.rounds) { records, rounds ->
            JourneyUiState(
                loading = false,
                sketches = records.numbered().reversed(),
                rounds = rounds.size,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = JourneyUiState(),
        )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                        as SketchSeedApplication
                JourneyViewModel(app.container.journeyRepository)
            }
        }
    }
}
