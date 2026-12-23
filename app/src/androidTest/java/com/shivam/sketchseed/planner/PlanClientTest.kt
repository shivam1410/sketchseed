package com.shivam.sketchseed.planner

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The client against made-up answers. Nothing here leaves the device. */
@RunWith(AndroidJUnit4::class)
class PlanClientTest {

    private var sent: Request? = null

    private fun client(key: String? = "test-key", answer: Interceptor) =
        PlanClient(readKey = { key }, http = OkHttpClient.Builder().addInterceptor(answer).build())

    private fun answering(code: Int, body: String) = Interceptor { chain ->
        sent = chain.request()
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_2)
            .code(code)
            .message("")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }

    private fun ask(client: PlanClient) = runBlocking { client.plan(PlanRequest("Cats", 2), emptyList()) }

    @Test
    fun aGoodAnswerBecomesAPlan() {
        val text = """{\"title\":\"Cats\",\"steps\":[{\"text\":\"Slowly\",\"sketches\":1}],\"subjects\":[],\"named\":[],\"avoid\":[]}"""
        val body = """{"choices":[{"message":{"content":"$text","refusal":null},"finish_reason":"stop"}]}"""

        val reply = ask(client(answer = answering(200, body))) as PlanReply.Planned

        assertEquals(2, reply.idea.steps.single().sketches)
        assertEquals("Bearer test-key", sent?.header("Authorization"))
        assertEquals("api.openai.com", sent?.url?.host)
        assertTrue(sent!!.isHttps)
    }

    @Test
    fun failuresAreToldApart() {
        assertEquals(PlanReply.Failed(PlanFailure.BAD_KEY), ask(client(answer = answering(401, "{}"))))
        assertEquals(PlanReply.Failed(PlanFailure.BUSY), ask(client(answer = answering(503, "{}"))))
        assertEquals(PlanReply.Failed(PlanFailure.OFFLINE), ask(client { throw IOException("no network") }))
        assertEquals(PlanReply.Failed(PlanFailure.NO_KEY), ask(client(key = null) { error("must not be called") }))
    }

    @Test
    fun givingUpDoesNotWaitForTheAnswer() = runBlocking {
        val asked = CountDownLatch(1)
        val release = CountDownLatch(1)
        val slow = client {
            asked.countDown()
            release.await(30, TimeUnit.SECONDS)
            throw IOException("cancelled")
        }

        val job = launch(Dispatchers.Default) { slow.plan(PlanRequest("Cats", 2), emptyList()) }
        assertTrue(asked.await(10, TimeUnit.SECONDS))
        val began = System.nanoTime()
        job.cancelAndJoin()

        assertTrue(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - began) < 5)
        release.countDown()
    }
}
