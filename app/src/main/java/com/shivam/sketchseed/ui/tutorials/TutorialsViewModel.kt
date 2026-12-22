package com.shivam.sketchseed.ui.tutorials

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shivam.sketchseed.SketchSeedApplication
import com.shivam.sketchseed.tutorials.StarterTutorials
import com.shivam.sketchseed.tutorials.Tutorial
import com.shivam.sketchseed.tutorials.TutorialRepository
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TutorialsViewModel(
    private val repository: TutorialRepository,
    private val bundled: StarterTutorials,
) : ViewModel() {

    /** Null until first read, so the empty message never flashes past. */
    val tutorials: StateFlow<List<Tutorial>?> = repository.tutorials.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    private val _starters = MutableStateFlow<List<Tutorial>>(emptyList())
    val starters: StateFlow<List<Tutorial>> = _starters.asStateFlow()

    init {
        viewModelScope.launch { repository.fillMissingDetails() }
        viewModelScope.launch {
            try {
                _starters.value = bundled.load().map { it.tutorial }
            } catch (e: IOException) {
                Log.e("TutorialsViewModel", "Bundled tutorials could not be loaded", e)
            }
        }
    }

    fun remove(tutorial: Tutorial) {
        viewModelScope.launch { repository.remove(tutorial.id) }
    }

    fun undoRemove(tutorial: Tutorial) {
        viewModelScope.launch { repository.add(tutorial) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                        as SketchSeedApplication
                TutorialsViewModel(app.container.tutorialRepository, app.container.starterTutorials)
            }
        }
    }
}
