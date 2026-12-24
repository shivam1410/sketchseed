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
    /** How far into the results these are, counting from one. */
    val page: Int = 1,
)

/** Finds photos of a subject, a few at a time. */
class ReferenceLoader(
    private val scope: CoroutineScope,
    private val search: suspend (subject: String, page: Int) -> List<ReferencePhoto>?,
) {
    private val _state = MutableStateFlow<ReferenceState?>(null)
    val state: StateFlow<ReferenceState?> = _state.asStateFlow()

    fun load(subject: String) = fetch(subject, page = 1)

    /** The next few photos, since asking again would find the same ones. A failed search is retried. */
    fun refetch() {
        val shown = _state.value ?: return
        fetch(shown.subject, if (shown.photos.isNullOrEmpty()) shown.page else shown.page + 1)
    }

    private fun fetch(subject: String, page: Int) {
        val loading = ReferenceState(subject, loading = true, page = page)
        if (_state.value == loading) return
        _state.value = loading
        scope.launch {
            val photos = search(subject, page)
            // A shuffle may have moved on while this was in flight.
            if (_state.value != loading) return@launch
            if (page > 1 && photos?.isEmpty() == true) {
                // Past the last of them, so round to the first again.
                fetch(subject, page = 1)
            } else {
                _state.value = ReferenceState(subject, photos = photos, page = page)
            }
        }
    }
}
