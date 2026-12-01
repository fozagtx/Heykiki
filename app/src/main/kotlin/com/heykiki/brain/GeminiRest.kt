package com.heykiki.brain

import com.heykiki.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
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


    // ---- Function calling, for the agent loop ----

    data class FunctionCall(val name: String, val args: Map<String, String>)

    private val toolsJson = """
    [{"functionDeclarations":[
      {"name":"tap","description":"Tap the screen element with the given ref","parameters":{"type":"OBJECT","properties":{"ref":{"type":"STRING"}},"required":["ref"]}},
      {"name":"type","description":"Type text into an editable element","parameters":{"type":"OBJECT","properties":{"ref":{"type":"STRING"},"text":{"type":"STRING"}},"required":["ref","text"]}},
      {"name":"scroll","description":"Scroll the screen","parameters":{"type":"OBJECT","properties":{"down":{"type":"BOOLEAN"}}}},
      {"name":"back","description":"Press the system back button","parameters":{"type":"OBJECT","properties":{}}},
      {"name":"open_app","description":"Open an app by package name","parameters":{"type":"OBJECT","properties":{"package":{"type":"STRING"}},"required":["package"]}},
      {"name":"done","description":"The task is finished","parameters":{"type":"OBJECT","properties":{"summary":{"type":"STRING"}},"required":["summary"]}},
      {"name":"reply","description":"Answer in words without touching the screen","parameters":{"type":"OBJECT","properties":{"text":{"type":"STRING"}},"required":["text"]}}
    ]}]
    """.trimIndent()

    /** One agent step: given the task and the current screen table, what next? */
    suspend fun step(task: String, table: String, apps: String): FunctionCall? = withContext(Dispatchers.IO) {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent?key=${BuildConfig.GEMINI_API_KEY}")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Connection", "close")
        }
        try {
            val prompt = JsonPrimitive(
                "You operate an Android phone through an accessibility tree.\n" +
                    "Choose exactly one function to call for the next step.\n" +
                    "Apps you can open: $apps\n" +
                    "TASK: $task\n" +
                    "CURRENT SCREEN:\n$table",
            ).toString()
            val body = """{"contents":[{"parts":[{"text":$prompt}]}],"tools":$toolsJson}"""
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) throw IllegalStateException("Gemini HTTP $code: ${text.take(160)}")
            val parts = json.parseToJsonElement(text).jsonObject["candidates"]?.jsonArray
                ?.firstOrNull()?.jsonObject?.get("content")?.jsonObject
                ?.get("parts")?.jsonArray ?: return@withContext null
            parts.firstNotNullOfOrNull { part ->
                val fc = part.jsonObject["functionCall"]?.jsonObject ?: return@firstNotNullOfOrNull null
                val args = fc["args"]?.jsonObject?.mapValues { (_, v) ->
                    v.jsonPrimitive.contentOrNull ?: v.toString()
                }.orEmpty()
                FunctionCall(fc["name"]?.jsonPrimitive?.content ?: return@firstNotNullOfOrNull null, args)
            }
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
