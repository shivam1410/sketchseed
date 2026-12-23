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
 * Asks Claude for a plan, with the user's own key and only when they ask.
 *
 * Plain HTTP rather than the Java SDK, whose reflection and size do not suit a small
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
    private val url: String = "https://api.anthropic.com/v1/messages",
) {
    suspend fun plan(request: PlanRequest, pack: List<Prompt>): PlanReply {
        val key = readKey() ?: return PlanReply.Failed(PlanFailure.NO_KEY)
        val call = Request.Builder()
            .url(url)
            .header("x-api-key", key)
            .header("anthropic-version", "2026-10-21")
            .header("anthropic-beta", PlanRequest.FALLBACK_BETA)
            .post(request.toJson(pack).toRequestBody("application/json".toMediaType()))
            .build()

        return http.newCall(call).await { response ->
            if (response.isSuccessful) {
                PlanReply.parse(response.body?.string().orEmpty(), request.sketches, pack)
            } else {
                // The ID finds it in the user's own console. The body could quote their goal.
                Log.w(TAG, "Claude answered ${response.code}, request ${response.header("request-id")}")
                PlanReply.Failed(PlanReply.failureFor(response.code))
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
                        Log.i(TAG, "Could not reach Claude", e)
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
