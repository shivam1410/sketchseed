package com.shivam.sketchseed.ui.journey

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shivam.sketchseed.SketchSeedApplication
import com.shivam.sketchseed.data.JourneyRepository
import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Round
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A sketch and which one it was, counting from the first ever drawn. */
data class NumberedSketch(val number: Int, val record: DayRecord)

/** In the order they were drawn, whatever numbers an older version filed them under. */
fun List<DayRecord>.numbered(): List<NumberedSketch> =
    sortedWith(compareBy({ it.completedAt }, { it.day }))
        .mapIndexed { index, record -> NumberedSketch(index + 1, record) }

/**
 * Everything drawn in one session. A null [round] is what came before sessions existed,
 * or when [random] the sketches made outside any.
 */
data class SessionSketches(
    val round: Round?,
    val sketches: List<NumberedSketch>,
    val random: Boolean = false,
)

/** Newest first, both the sessions and the sketches in them. */
fun List<DayRecord>.bySession(rounds: List<Round>): List<SessionSketches> =
    numbered().reversed()
        .groupBy { sketch -> rounds.firstOrNull { it.id == sketch.record.roundId } to sketch.record.random }
        .map { (group, sketches) -> SessionSketches(group.first, sketches, random = group.second) }

data class JourneyUiState(
    val loading: Boolean = true,
    val sessions: List<SessionSketches> = emptyList(),
) {
    val sketchCount: Int get() = sessions.sumOf { it.sketches.size }
    val sessionCount: Int get() = sessions.count { !it.random }
}

class JourneyViewModel(private val journey: JourneyRepository) : ViewModel() {

    val uiState: StateFlow<JourneyUiState> =
        combine(journey.records, journey.rounds) { records, rounds ->
            JourneyUiState(
                loading = false,
                sessions = records.bySession(rounds),
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = JourneyUiState(),
        )

    fun rename(roundId: Int, title: String) {
        viewModelScope.launch { journey.renameRound(roundId, title) }
    }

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
