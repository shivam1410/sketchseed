package com.shivam.sketchseed.domain.model

import kotlinx.serialization.Serializable

/**
 * A drawing subject, as authored in the bundled pack.
 *
 * [text] stays short because it doubles as the image-search term.
 */
@Serializable
data class Prompt(
    val day: Int,
    val text: String,
    val difficulty: Difficulty,
)

/** The bundled 100-prompt pack. */
@Serializable
data class PromptPack(
    val packId: String,
    val title: String,
    val prompts: List<Prompt>,
) {
    /** The prompt numbered [day] in the pack, or null when there is none. */
    fun promptFor(day: Int): Prompt? = prompts.getOrNull(day - 1)
}
