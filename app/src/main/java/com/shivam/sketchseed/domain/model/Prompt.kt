package com.shivam.sketchseed.domain.model

import kotlinx.serialization.Serializable

/**
 * A drawing subject, as authored in the bundled pack.
 *
 * [text] stays short because it doubles as the image-search term, unless [search] says
 * otherwise.
 */
@Serializable
data class Prompt(
    val day: Int,
    val text: String,
    val difficulty: Difficulty,
    val search: String = "",
    /** Little depth to it, so no use for practising form or light. */
    val flat: Boolean = false,
    /** Something to go and find at home rather than a named object. */
    val around: Boolean = false,
    /** For an open one such as "something with a lid": what it might turn out to be. */
    val examples: List<String> = emptyList(),
) {
    /** What to look up for photos of it. "My bike" finds other people's; "bike" finds bikes. */
    val searchTerm: String get() = search.ifBlank { text.replace(OWNER, "") }

    private companion object {
        val OWNER = Regex("^(my|our|your|the|a|an)\\s+", RegexOption.IGNORE_CASE)
    }
}

/** The bundled prompt pack. */
@Serializable
data class PromptPack(
    val packId: String,
    val title: String,
    val prompts: List<Prompt>,
) {
    /** The prompt numbered [day] in the pack, or null when there is none. */
    fun promptFor(day: Int): Prompt? = prompts.getOrNull(day - 1)
}
