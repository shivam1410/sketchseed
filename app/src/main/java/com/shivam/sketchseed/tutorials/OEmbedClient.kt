package com.shivam.sketchseed.tutorials

import android.util.Log
import com.shivam.sketchseed.update.updateHttpClient
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** Asks YouTube's public oEmbed endpoint for a title. No key, no account. */
class OEmbedClient(private val http: OkHttpClient = updateHttpClient()) {

    /** @return null when offline, or when the video is private or gone. */
    suspend fun fetch(tutorial: Tutorial): TutorialDetails? = withContext(Dispatchers.IO) {
        val url = ENDPOINT.toHttpUrl().newBuilder()
            .addQueryParameter("url", tutorial.url)
            .addQueryParameter("format", "json")
            .build()

        try {
            http.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (response.isSuccessful) {
                    response.body?.string()?.let(TutorialDetails::parse)
                } else {
                    Log.i(TAG, "YouTube answered ${response.code}")
                    null
                }
            }
        } catch (e: IOException) {
            Log.i(TAG, "Could not reach YouTube", e)
            null
        }
    }

    private companion object {
        const val TAG = "OEmbedClient"
        const val ENDPOINT = "https://www.youtube.com/oembed"
    }
}
