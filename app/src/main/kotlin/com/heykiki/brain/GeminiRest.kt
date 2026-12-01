package com.heykiki.brain

import com.heykiki.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/**
 * Direct Gemini call, used for the cloud tier.
 *
 * Firebase AI Logic's client path stalls on this project (the request never
 * returns and never reaches Google), while the same model answers instantly over
 * plain HTTP. This keeps the cloud tier working; AI Logic still powers the
 * on-device hybrid path.
 */
object GeminiRest {

    private const val MODEL = "gemini-3.5-flash-lite"
    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun call(prompt: String): String? = withContext(Dispatchers.IO) {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent?key=${BuildConfig.GEMINI_API_KEY}")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            val escaped = kotlinx.serialization.json.JsonPrimitive(prompt).toString()
            val body = """{"contents":[{"parts":[{"text":$escaped}]}]}"""
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Gemini HTTP $code: ${text.take(180)}")
            }
            val root = json.parseToJsonElement(text).jsonObject
            root["candidates"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")?.jsonObject
                ?.get("parts")?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("text")?.jsonPrimitive?.content
        } finally {
            conn.disconnect()
        }
    }

    suspend fun answer(question: String): String =
        call("Answer this briefly and helpfully in plain text:\n\n${question.take(3000)}")
            ?.trim()
            ?: "(no answer)"

    /** QUESTION if it is something to answer in words, otherwise TASK. */
    suspend fun classify(task: String): String {
        val out = call(
            "Reply with exactly one word. QUESTION if this is something to answer in words " +
                "with no phone interaction. TASK if it needs apps opened, buttons tapped or " +
                "text typed.\n\n$task",
        ).orEmpty().uppercase()
        return if (out.contains("QUESTION")) "ASK_QUESTION" else "ACTION_TASK"
    }
}
