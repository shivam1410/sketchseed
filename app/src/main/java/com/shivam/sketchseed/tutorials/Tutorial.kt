package com.shivam.sketchseed.tutorials

import com.shivam.sketchseed.data.appJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable

@Serializable
enum class TutorialKind { VIDEO, PLAYLIST }

/**
 * A YouTube video or playlist the user chose to keep.
 *
 * [title] is null until YouTube has been asked for it, which may be a while if the
 * link was shared offline.
 */
@Serializable
data class Tutorial(
    val kind: TutorialKind,
    val id: String,
    val title: String? = null,
    val author: String? = null,
    /** The video whose still stands for a playlist, which has no picture of its own. */
    val coverVideoId: String? = null,
) {
    val url: String
        get() = when (kind) {
            TutorialKind.VIDEO -> "https://www.youtube.com/watch?v=$id"
            TutorialKind.PLAYLIST -> "https://www.youtube.com/playlist?list=$id"
        }

    val thumbnailUrl: String?
        get() = (coverVideoId ?: id.takeIf { kind == TutorialKind.VIDEO })
            ?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

    /** False for an ID that could bend [url] elsewhere, as a doctored backup might. */
    val isValid: Boolean
        get() {
            val pattern = when (kind) {
                TutorialKind.VIDEO -> YouTubeLink.VIDEO_ID
                TutorialKind.PLAYLIST -> YouTubeLink.PLAYLIST_ID
            }
            return pattern.matches(id) &&
                (coverVideoId == null || YouTubeLink.VIDEO_ID.matches(coverVideoId))
        }
}

/** The parts of YouTube's oEmbed reply worth showing. */
data class TutorialDetails(
    val title: String,
    val author: String?,
    val coverVideoId: String?,
) {
    companion object {
        private const val MAX_TEXT = 200
        private val THUMBNAIL = Regex("https://i\\.ytimg\\.com/vi/([A-Za-z0-9_-]{11})/.*")

        /** @return null when the reply is not one with a title in it. */
        fun parse(body: String): TutorialDetails? {
            val dto = try {
                appJson.decodeFromString(OEmbedDto.serializer(), body)
            } catch (e: SerializationException) {
                return null
            }
            if (dto.title.isBlank()) return null

            return TutorialDetails(
                title = dto.title.take(MAX_TEXT),
                author = dto.author?.takeIf { it.isNotBlank() }?.take(MAX_TEXT),
                coverVideoId = dto.thumbnail?.let(THUMBNAIL::matchEntire)?.groupValues?.get(1),
            )
        }
    }
}

@Serializable
private data class OEmbedDto(
    val title: String = "",
    @SerialName("author_name") val author: String? = null,
    @SerialName("thumbnail_url") val thumbnail: String? = null,
)
