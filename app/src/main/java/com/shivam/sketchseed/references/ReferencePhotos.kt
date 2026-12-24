package com.shivam.sketchseed.references

import android.util.Log
import com.shivam.sketchseed.BuildConfig
import com.shivam.sketchseed.data.appJson
import com.shivam.sketchseed.update.updateHttpClient
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** An openly licensed photo, with what its licence asks to be shown beside it. */
data class ReferencePhoto(
    val imageUrl: String,
    val title: String,
    val creator: String,
    val license: String,
    /** Where the photo lives, for the credit to link to. */
    val pageUrl: String?,
) {
    /** The same photo, sharp enough to fill a screen. */
    val fullUrl: String get() = "$imageUrl?full_size=true"

    companion object {
        private val ID = Regex("[0-9a-fA-F-]{36}")
        private const val MAX_TEXT = 80

        /** @return null when the reply is not a search result at all. */
        fun parse(body: String): List<ReferencePhoto>? {
            val results = try {
                appJson.decodeFromString(SearchDto.serializer(), body).results
            } catch (e: SerializationException) {
                return null
            }
            return results.filter { ID.matches(it.id) }.map {
                ReferencePhoto(
                    // Built from the ID, so a reply cannot point the app elsewhere.
                    imageUrl = "$API/${it.id}/thumb/",
                    title = it.title.orEmpty().ifBlank { "Untitled" }.take(MAX_TEXT),
                    creator = it.creator.orEmpty().ifBlank { "Unknown" }.take(MAX_TEXT),
                    license = licenseName(it.license, it.licenseVersion),
                    pageUrl = it.page?.takeIf { page -> page.startsWith("https://") },
                )
            }
        }

        private fun licenseName(code: String, version: String?): String = when (code.lowercase()) {
            "pdm" -> "Public domain"
            "cc0" -> "CC0"
            else -> listOfNotNull("CC", code.uppercase(), version).joinToString(" ")
        }

        internal const val API = "https://api.openverse.org/v1/images"
    }
}

@Serializable
private data class SearchDto(val results: List<PhotoDto>)

@Serializable
private data class PhotoDto(
    val id: String,
    val title: String? = null,
    val creator: String? = null,
    val license: String,
    @SerialName("license_version") val licenseVersion: String? = null,
    @SerialName("foreign_landing_url") val page: String? = null,
)

/** Searches Openverse. No key and no account; only the subject is sent. */
class ReferenceClient(private val http: OkHttpClient = updateHttpClient()) {

    /** @return null when the search did not complete, empty when it found nothing. */
    suspend fun search(subject: String, page: Int): List<ReferencePhoto>? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(searchUrl(subject, page))
            .header("User-Agent", "SketchSeed/${BuildConfig.VERSION_NAME}")
            .build()

        try {
            http.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    response.body?.string()?.let(ReferencePhoto::parse)
                } else {
                    Log.i(TAG, "Openverse answered ${response.code}")
                    null
                }
            }
        } catch (e: IOException) {
            Log.i(TAG, "Could not reach Openverse", e)
            null
        }
    }

    internal companion object {
        private const val TAG = "ReferenceClient"
        private const val PHOTOS = 3

        /**
         * Not narrowed to the "photograph" category: most photos have none, so asking for it
         * drops the best matches. "A bottle" found a bottling house, a fly and a train.
         */
        fun searchUrl(subject: String, page: Int): HttpUrl = ReferencePhoto.API.toHttpUrl().newBuilder()
            .addPathSegment("")
            .addQueryParameter("q", subject)
            .addQueryParameter("page_size", PHOTOS.toString())
            .addQueryParameter("page", page.toString())
            .build()
    }
}
