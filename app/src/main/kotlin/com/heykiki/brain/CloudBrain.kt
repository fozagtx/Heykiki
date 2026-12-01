package com.heykiki.brain

import com.heykiki.screen.KikiAccessibilityService
import com.heykiki.screen.UiElement
import com.heykiki.screen.toTable
import com.google.firebase.Firebase
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.ai.type.content
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * The cloud half of Kiki's brain: multi-step planning + function calling.
 * Agent loop: snapshot screen → cloud model emits one action → execute →
 * observe → repeat until `done`. PREFER_ON_DEVICE routing still lets the SDK
 * route anything Nano supports to the local model.
 */
@OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)
class CloudBrain(private val cloudModelName: String = "gemini-3.5-flash-lite") {

    data class StepLog(val action: String, val result: String, val tier: NanoBrain.Tier)

    private val tools: List<Tool> = listOf(
        Tool.functionDeclarations(
            listOf(
                FunctionDeclaration(
                    "tap",
                    "Tap the screen element with the given ref",
                    mapOf("ref" to Schema.string("element ref like @e3")),
                ),
                FunctionDeclaration(
                    "type",
                    "Type text into an editable element",
                    mapOf(
                        "ref" to Schema.string("element ref of the editable field"),
                        "text" to Schema.string("text to type"),
                    ),
                ),
                FunctionDeclaration(
                    "scroll",
                    "Scroll the screen",
                    mapOf("down" to Schema.boolean("true to scroll down")),
                ),
                FunctionDeclaration("back", "Press the system back button", emptyMap()),
                FunctionDeclaration(
                    "open_app",
                    "Open an app by its package name",
                    mapOf("package" to Schema.string("android package name, e.g. com.spotify.music")),
                ),
                FunctionDeclaration(
                    "done",
                    "Declare the task finished",
                    mapOf("summary" to Schema.string("what was accomplished")),
                ),
                FunctionDeclaration(
                    "reply",
                    "Answer the user in words (no screen action needed)",
                    mapOf("text" to Schema.string("the reply")),
                ),
            ),
        ),
    )
    private fun model() = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = cloudModelName,
        tools = tools,
        onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_ON_DEVICE),
    )

    /** Tools-free model: for plain answers, no screen access, no actions. */
    private fun plainModel() = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = cloudModelName,
        generationConfig = generationConfig { maxOutputTokens = 256 },
    )

    /**
     * Ask the cloud model whether this is a question to answer or a task to perform.
     * Only used when there is no Nano to classify locally, so questions never enter
     * the tap-and-type loop.
     */
    suspend fun classify(task: String): String {
        val response = plainModel().generateContent(
            "Reply with exactly one word. QUESTION if this is something to answer in words " +
                "with no phone interaction. TASK if it needs apps opened, buttons tapped or " +
                "text typed.\n\n$task",
        )
        val word = response.text?.trim()?.uppercase().orEmpty()
        return if (word.startsWith("QUESTION")) "ASK_QUESTION" else "ACTION_TASK"
    }

    /** Answer a question in the cloud, without touching the screen. */
    suspend fun answerQuestion(question: String): String {
        // Uses a chat session rather than generateContent: the agent loop (which is
        // the only path that has ever returned a model response here) uses chat too.
        val chat = plainModel().startChat()
        val response = chat.sendMessage(
            "Answer this briefly and helpfully in plain text:\n\n${question.take(3000)}",
        )
        return response.text?.trim() ?: "(no answer)"
    }

    suspend fun runTask(
        task: String,
        screen: KikiAccessibilityService,
        onStep: suspend (StepLog) -> Unit,
        installedApps: String = "",
        maxSteps: Int = 12,
    ): String {
        val chat = model().startChat()

        chat.sendMessage(
            content {
                text(
                    """
                    You are Kiki, an AI agent operating an Android phone through the accessibility tree.
                    The screen is given as a table of numbered elements (@eN). Use one function call per turn.
                    Be economical. When the task is complete, call done() with a summary.
                    When no screen action is needed, call reply().
                    open_app requires the exact Android package name. Use only these:
                    $installedApps
                    To open an app the user names, pick the matching package above and call open_app.
                    TASK: $task
                    """.trimIndent(),
                )
            },
        )

        repeat(maxSteps) {
            val snap = snapWithRetry(screen)
            val table = snap?.toTable() ?: "Screen not readable (locked or protected)."

            val response = chat.sendMessage(content { text(table) })
            val call = response.functionCalls.firstOrNull()

            if (call == null) {
                val text = response.text ?: "(no response)"
                onStep(StepLog("reply", text, tier(response)))
                return text
            }

            val log = execute(call.name, call.args, screen)
            onStep(log)
            if (call.name == "done") return log.result
        }
        return "Stopped after $maxSteps steps."
    }


    /** A freshly opened app takes a moment to become the active window. Retry instead
     *  of declaring the screen unreadable on the first null. */
    private suspend fun snapWithRetry(screen: KikiAccessibilityService): com.heykiki.screen.ScreenSnapshot? {
        repeat(6) {
            screen.currentSnapshot()?.let { return it }
            kotlinx.coroutines.delay(500)
        }
        return null
    }

    /** The agent loop over REST, for projects where the AI Logic client stalls. */
    suspend fun runTaskRest(
        task: String,
        screen: KikiAccessibilityService,
        installedApps: String,
        onStep: suspend (StepLog) -> Unit,
        maxSteps: Int = 6,
    ): String {
        repeat(maxSteps) {
            val snap = snapWithRetry(screen)
            val table = snap?.toTable() ?: "Screen not readable (locked or protected)."
            val call = GeminiRest.step(task, table, installedApps)
                ?: return "The model did not choose an action."

            if (call.name == "reply") {
                val text = call.args["text"] ?: ""
                onStep(StepLog("reply", text, NanoBrain.Tier.CLOUD))
                return text
            }
            val log = execute(call.name, call.args.mapValues { JsonPrimitive(it.value) }, screen)
            onStep(log)
            // Give a freshly launched app time to become the active window before
            // the next snapshot, otherwise the tree comes back empty.
            if (call.name == "open_app" || call.name == "tap" || call.name == "back") {
                kotlinx.coroutines.delay(1200)
            }
            if (call.name == "done") return log.result
        }
        return "Stopped after $maxSteps steps."
    }

    private suspend fun execute(
        name: String,
        args: Map<String, JsonElement>,
        screen: KikiAccessibilityService,
    ): StepLog {
        fun str(key: String) = (args[key] as? JsonPrimitive)?.content

        val result = when (name) {
            "tap" -> {
                val el = findElement(screen, str("ref"))
                el?.let { screen.tap(it).toString() } ?: "element ${str("ref")} not found"
            }
            "type" -> {
                val el = findElement(screen, str("ref"))
                el?.let { screen.typeText(it, str("text") ?: "").toString() }
                    ?: "element ${str("ref")} not found"
            }
            "scroll" -> screen.scroll(str("down") != "false").toString()
            "back" -> screen.back().toString()
            "open_app" -> openApp(str("package") ?: "").toString()
            "reply" -> str("text") ?: ""
            else -> "unknown action $name"
        }
        return StepLog(name, result, NanoBrain.Tier.CLOUD)
    }

    private fun findElement(screen: KikiAccessibilityService, ref: String?): UiElement? =
        screen.currentSnapshot()?.elements?.firstOrNull { it.ref == ref }

    private fun openApp(pkg: String): Boolean = runCatching {
        val context = appContext ?: return false
        context.packageManager.getLaunchIntentForPackage(pkg)?.let {
            it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(it)
            true
        } ?: false
    }.getOrDefault(false)

    private fun tier(response: com.google.firebase.ai.type.GenerateContentResponse): NanoBrain.Tier =
        if (response.inferenceSource == InferenceSource.ON_DEVICE) NanoBrain.Tier.ON_DEVICE else NanoBrain.Tier.CLOUD

    companion object {
        @Volatile
        var appContext: android.content.Context? = null
    }
}
