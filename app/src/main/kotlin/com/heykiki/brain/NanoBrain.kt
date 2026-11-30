package com.heykiki.brain

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.ondevice.DownloadStatus
import com.google.firebase.ai.ondevice.FirebaseAIOnDevice
import com.google.firebase.ai.ondevice.OnDeviceModelStatus
import kotlinx.serialization.Serializable

/**
 * The on-device half of Kiki's brain: Gemini Nano via Firebase AI Logic hybrid
 * inference (ML Kit Prompt API under the hood). Everything here runs free,
 * offline and private: the airplane-mode tier.
 */
@OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)
object NanoBrain {

    private const val TAG = "KikiNano"
    private const val MODEL = "gemini-3.1-flash-lite"

    /** How the app presents which tier answered a step. */
    enum class Tier { ON_DEVICE, CLOUD }

    data class NanoResult<T>(val value: T, val tier: Tier)

    /** Checks / downloads the on-device model early in app lifecycle. */
    suspend fun ensureModel(): OnDeviceModelStatus {
        val status = FirebaseAIOnDevice.checkStatus()
        Log.i(TAG, "on-device model status: $status")
        if (status == OnDeviceModelStatus.DOWNLOADABLE) {
            FirebaseAIOnDevice.download().collect { s ->
                when (s) {
                    is DownloadStatus.DownloadCompleted -> Log.i(TAG, "on-device model download complete")
                    is DownloadStatus.DownloadFailed -> Log.w(TAG, "on-device model download failed: $s")
                    else -> Log.i(TAG, "on-device download: $s")
                }
            }
        }
        return status
    }

    /** Warm up the runtime so the first inference is fast. */
    suspend fun warmUp() {
        runCatching {
            Firebase.ai(backend = GenerativeBackend.googleAI())
                .generativeModel(MODEL, onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_ON_DEVICE))
                .onDeviceExtension?.warmUp()
        }
    }

    private fun nanoModel() = Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(
            modelName = MODEL,
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_ON_DEVICE),
        )

    private fun structuredNanoModel(schema: Schema) = Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(
            modelName = MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            },
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_ON_DEVICE),
        )

    /** Summarize the visible screen: the airplane-mode hero feature. */
    suspend fun summarizeScreen(rawScreenText: String): NanoResult<String> {
        val prompt = "Summarize what is currently on this phone screen in at most 4 short sentences, plain text:\n\n${rawScreenText.take(3000)}"
        val response = nanoModel().generateContent(prompt)
        return NanoResult(
            response.text ?: "(no summary)",
            tier(response),
        )
    }

    /** Answer a general question fully on-device: the private, offline tier. */
    suspend fun answerQuestion(question: String): NanoResult<String> {
        val prompt = "Answer this briefly and helpfully in plain text:\n\n${question.take(3000)}"
        val response = nanoModel().generateContent(prompt)
        return NanoResult(
            response.text ?: "(no answer)",
            tier(response),
        )
    }

    /** Pick which screen element matches the user's goal, as structured JSON. */
    @Serializable
    data class ElementPick(val ref: String, val why: String)

    suspend fun pickElement(goal: String, elementTable: String): NanoResult<ElementPick> {
        val schema = Schema.obj(
            properties = mapOf(
                "ref" to Schema.string("the element ref like @e7 that best matches the goal"),
                "why" to Schema.string("one short sentence why"),
            ),
        )
        val response = structuredNanoModel(schema).generateContent(
            "Goal: $goal\nScreen elements:\n${elementTable.take(3000)}\nReturn the single best matching element.",
        )
        val pick = kotlinx.serialization.json.Json.decodeFromString<ElementPick>(response.text ?: "{}")
        return NanoResult(pick, tier(response))
    }

    /** Decide if a task needs the internet (planning, search) or is local-only. */
    @Serializable
    data class TaskRoute(val mode: String, val reason: String)

    suspend fun routeTask(task: String): NanoResult<TaskRoute> {
        val schema = Schema.obj(
            properties = mapOf(
                "mode" to Schema.enumeration(
                    values = listOf("SUMMARIZE_SCREEN", "ACTION_TASK", "ASK_QUESTION", "UNKNOWN"),
                    description = "SUMMARIZE_SCREEN = read and summarize the current screen; ACTION_TASK = operate other apps; ASK_QUESTION = answer a general knowledge question",
                ),
                "reason" to Schema.string("one short sentence"),
            ),
        )
        val response = structuredNanoModel(schema).generateContent(
            "Classify this request for an on-device phone assistant:\n$task",
        )
        val route = kotlinx.serialization.json.Json.decodeFromString<TaskRoute>(response.text ?: "{}")
        return NanoResult(route, tier(response))
    }

    private fun tier(response: com.google.firebase.ai.type.GenerateContentResponse): Tier =
        if (response.inferenceSource == InferenceSource.ON_DEVICE) Tier.ON_DEVICE else Tier.CLOUD
}
