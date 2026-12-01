package com.heykiki.brain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

data class GeminiCall(val name: String, val args: Map<String, JsonElement>)

/** modelContent is the candidate's content object, to append verbatim to history. */
data class ToolTurn(val text: String, val calls: List<GeminiCall>, val modelContent: JsonObject)

/** Pure request building / response parsing for Gemini REST function calling. */
object GeminiProtocol {

    private val json = Json { ignoreUnknownKeys = true }

    fun userText(text: String): JsonObject = buildJsonObject {
        put("role", "user")
        putJsonArray("parts") { add(buildJsonObject { put("text", text) }) }
    }

    fun functionResponse(name: String, result: String): JsonObject = buildJsonObject {
        put("role", "user")
        putJsonArray("parts") {
            add(
                buildJsonObject {
                    putJsonObject("functionResponse") {
                        put("name", name)
                        putJsonObject("response") { put("result", result) }
                    }
                },
            )
        }
    }

    fun buildRequest(system: String, contents: List<JsonObject>, tools: JsonArray): String =
        buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") { add(buildJsonObject { put("text", system) }) }
            }
            put("contents", JsonArray(contents))
            put("tools", tools)
            putJsonObject("toolConfig") {
                putJsonObject("functionCallingConfig") { put("mode", "AUTO") }
            }
            putJsonObject("generationConfig") { put("temperature", 0.2) }
        }.toString()

    fun parseResponse(body: String): ToolTurn {
        val root = try {
            json.parseToJsonElement(body).jsonObject
        } catch (e: Exception) {
            throw IllegalStateException("Gemini returned unreadable response: ${body.take(160)}")
        }
        root["error"]?.let { err ->
            val msg = (err as? JsonObject)?.get("message")?.jsonPrimitive?.contentOrNull ?: err.toString()
            throw IllegalStateException("Gemini error: ${msg.take(200)}")
        }
        val candidate = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
        if (candidate == null) {
            val reason = root["promptFeedback"]?.jsonObject?.get("blockReason")?.jsonPrimitive?.contentOrNull
            throw IllegalStateException(
                if (reason != null) "Gemini blocked the prompt: $reason" else "Gemini returned no candidates",
            )
        }
        val content = candidate["content"] as? JsonObject
        val parts = content?.get("parts")?.jsonArray ?: JsonArray(emptyList())
        val text = StringBuilder()
        val calls = mutableListOf<GeminiCall>()
        for (p in parts) {
            val o = p.jsonObject
            // Skip thought summaries; they are not answer text.
            if (o["thought"]?.jsonPrimitive?.contentOrNull == "true") continue
            o["text"]?.jsonPrimitive?.contentOrNull?.let { text.append(it) }
            o["functionCall"]?.jsonObject?.let { fc ->
                val name = fc["name"]?.jsonPrimitive?.contentOrNull ?: return@let
                val args = (fc["args"] as? JsonObject)?.toMap() ?: emptyMap()
                calls.add(GeminiCall(name, args))
            }
        }
        if (text.isEmpty() && calls.isEmpty()) {
            val finish = candidate["finishReason"]?.jsonPrimitive?.contentOrNull
            throw IllegalStateException("Gemini returned an empty reply" + (finish?.let { " (finishReason=$it)" } ?: ""))
        }
        val modelContent = content ?: buildJsonObject {
            put("role", "model")
            put("parts", buildJsonArray { })
        }
        return ToolTurn(text.toString(), calls, modelContent)
    }
}
