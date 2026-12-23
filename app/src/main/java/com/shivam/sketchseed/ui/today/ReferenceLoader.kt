package com.shivam.sketchseed.ui.today

import com.shivam.sketchseed.references.ReferencePhoto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Photos for [subject]. Null [photos] means the search failed. */
data class ReferenceState(
    val subject: String,
    val loading: Boolean = false,
    val photos: List<ReferencePhoto>? = null,
)

/** Finds photos, and only ever on request: most days the thing itself is within reach. */
class ReferenceLoader(
    private val scope: CoroutineScope,
    private val search: suspend (String) -> List<ReferencePhoto>?,
) {
    private val _state = MutableStateFlow<ReferenceState?>(null)
    val state: StateFlow<ReferenceState?> = _state.asStateFlow()

    fun load(subject: String) {
        scope.launch {
            _state.value = ReferenceState(subject, loading = true)
            val photos = search(subject)
            // A shuffle may have moved on while this was in flight.
            if (_state.value?.subject == subject) {
                _state.value = ReferenceState(subject, photos = photos)
            }
        }
    }
}
