package com.heykiki.brain

import com.heykiki.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/**
 * Direct Gemini access for the cloud tier.
 *
 * Firebase AI Logic's client path never returns on this project, so cloud calls go
 * straight to the Gemini API. Answers stream, and partial text is returned rather
 * than thrown away, so a connection that stalls mid-response still produces an
 * answer instead of nothing.
 */
object GeminiRest {

    private const val MODEL = "gemini-3.5-flash-lite"
    private val json = Json { ignoreUnknownKeys = true }

    private fun body(prompt: String): String {
        val escaped = JsonPrimitive(prompt).toString()
        return """{"contents":[{"parts":[{"text":$escaped}]}]}"""
    }

    private fun parseChunk(line: String): String {
        val payload = line.removePrefix("data:").trim()
        if (payload.isEmpty() || payload == "[DONE]") return ""
        return runCatching {
            json.parseToJsonElement(payload).jsonObject["candidates"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")?.jsonObject
                ?.get("parts")?.jsonArray
                ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                ?.joinToString("")
                .orEmpty()
        }.getOrDefault("")
    }

    /**
     * Streams the answer. Returns whatever text arrived; throws only if nothing
     * arrived at all, so the caller can show a real error instead of hanging.
     */
    private suspend fun stream(prompt: String): String = withContext(Dispatchers.IO) {
        val url = URL(
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL" +
                ":streamGenerateContent?alt=sse&key=${BuildConfig.GEMINI_API_KEY}",
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "text/event-stream")
            // Do not reuse pooled connections: a stale keep-alive connection made the
            // second request in a run hang forever.
            setRequestProperty("Connection", "close")
        }
        System.setProperty("http.keepAlive", "false")
        android.util.Log.i("KikiRest", "stream start model=$MODEL")
        val sb = StringBuilder()
        try {
            conn.outputStream.use { it.write(body(prompt).toByteArray()) }
            android.util.Log.i("KikiRest", "request written, awaiting responseCode")
            val code = conn.responseCode
            android.util.Log.i("KikiRest", "responseCode=$code")
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                throw IllegalStateException("Gemini HTTP $code: ${err.take(160)}")
            }
            conn.inputStream.bufferedReader().use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    sb.append(parseChunk(line))
                    // Enough for a short answer; stop early instead of waiting for close.
                    if (sb.length > 0 && sb.endsWith(".")) break
                }
            }
            android.util.Log.i("KikiRest", "stream end len=${sb.length}")
            sb.toString()
        } catch (e: Exception) {
            android.util.Log.w("KikiRest", "stream failed: ${e.javaClass.simpleName} ${e.message}")
            // A stall after partial text is still an answer.
            if (sb.isNotEmpty()) sb.toString() else throw e
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    /** Non-streaming function-calling turn. One retry on transient failures. */
    suspend fun generateWithTools(
        system: String,
        contents: List<kotlinx.serialization.json.JsonObject>,
        tools: kotlinx.serialization.json.JsonArray,
    ): ToolTurn = withContext(Dispatchers.IO) {
        val payload = GeminiProtocol.buildRequest(system, contents, tools)
        System.setProperty("http.keepAlive", "false")
        var attempt = 0
        while (true) {
            attempt++
            try {
                return@withContext GeminiProtocol.parseResponse(postOnce(payload))
            } catch (e: TransientHttp) {
                android.util.Log.w("KikiRest", "tools attempt $attempt transient: ${e.message}")
                if (attempt >= 2) throw IllegalStateException(e.message, e)
            } catch (e: java.io.IOException) {
                android.util.Log.w("KikiRest", "tools attempt $attempt io: ${e.javaClass.simpleName} ${e.message}")
                if (attempt >= 2) throw e
            }
            kotlinx.coroutines.delay(800)
        }
        @Suppress("UNREACHABLE_CODE")
        error("unreachable")
    }

    private class TransientHttp(message: String) : Exception(message)

    private fun postOnce(payload: String): String {
        val url = URL(
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL" +
                ":generateContent?key=${BuildConfig.GEMINI_API_KEY}",
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Connection", "close")
        }
        try {
            conn.outputStream.use { it.write(payload.toByteArray()) }
            val code = conn.responseCode
            android.util.Log.i("KikiRest", "generateContent responseCode=$code")
            if (code in 200..299) return conn.inputStream.bufferedReader().use { it.readText() }
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val msg = "Gemini HTTP $code: ${err.take(300)}"
            if (code == 429 || code >= 500) throw TransientHttp(msg)
            throw IllegalStateException(msg)
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    suspend fun answer(question: String): String {
        val text = stream("Answer this briefly and helpfully in plain text:\n\n${question.take(3000)}").trim()
        return text.ifEmpty { "(no answer)" }
    }

    /** One word: QUESTION when it needs no phone interaction, otherwise TASK. */
    suspend fun classify(task: String): String {
        val out = stream(
            "Reply with exactly one word: QUESTION if this is something to answer in words " +
                "with no phone interaction, TASK if it needs apps opened, buttons tapped or " +
                "text typed. Task: $task",
        ).uppercase()
        return if (out.contains("QUESTION")) "ASK_QUESTION" else "ACTION_TASK"
    }
}
