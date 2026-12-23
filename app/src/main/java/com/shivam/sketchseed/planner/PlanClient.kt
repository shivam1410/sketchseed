package com.shivam.sketchseed.planner

import android.util.Log
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.update.updateHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/**
 * Asks OpenAI for a plan, with the user's own key and only when they ask.
 *
 * Plain HTTP rather than an SDK, whose reflection and size do not suit a small
 * minified app that makes one kind of request.
 */
class PlanClient(
    private val readKey: suspend () -> String?,
    private val http: OkHttpClient = updateHttpClient().newBuilder()
        // It thinks before it writes, and nothing arrives until it has finished.
        .readTimeout(3, TimeUnit.MINUTES)
        .callTimeout(4, TimeUnit.MINUTES)
        // Each attempt is billed.
        .retryOnConnectionFailure(false)
        .build(),
    private val url: String = "https://api.openai.com/v1/chat/completions",
) {
    suspend fun plan(request: PlanRequest, pack: List<Prompt>): PlanReply {
        val key = readKey() ?: return PlanReply.Failed(PlanFailure.NO_KEY)
        val call = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $key")
            .post(request.toJson(pack).toRequestBody("application/json".toMediaType()))
            .build()

        return http.newCall(call).await { response ->
            val body = response.body?.string().orEmpty()
            if (response.isSuccessful) {
                PlanReply.parse(body, request.sketches, pack)
            } else {
                // Not the body, which could quote their goal.
                Log.w(TAG, "OpenAI answered ${response.code}, request ${response.header("x-request-id")}")
                PlanReply.Failed(PlanReply.failureFor(response.code, body))
            }
        }
    }

    /** Enqueued rather than run, so giving up closes the connection instead of waiting it out. */
    private suspend fun Call.await(read: (Response) -> PlanReply): PlanReply =
        suspendCancellableCoroutine { waiting ->
            waiting.invokeOnCancellation { cancel() }
            enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        Log.i(TAG, "Could not reach OpenAI", e)
                        waiting.resume(PlanReply.Failed(PlanFailure.OFFLINE))
                    }

                    override fun onResponse(call: Call, response: Response) {
                        val reply = try {
                            response.use(read)
                        } catch (e: IOException) {
                            Log.i(TAG, "The answer was cut off", e)
                            PlanReply.Failed(PlanFailure.OFFLINE)
                        }
                        waiting.resume(reply)
                    }
                },
            )
        }

    private companion object {
        const val TAG = "PlanClient"
    }
}
