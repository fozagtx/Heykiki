package com.heykiki.brain

import com.heykiki.screen.KikiAccessibilityService
import com.heykiki.screen.UiElement
import com.heykiki.screen.toTable
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * The cloud half of Kiki's brain: multi-step planning + function calling over
 * the Gemini REST path (GeminiRest). Loop: snapshot screen -> model emits one
 * action -> execute -> report outcome -> repeat until done/reply.
 */
class CloudBrain {

    data class StepLog(val action: String, val result: String, val tier: NanoBrain.Tier)

    private fun decl(
        name: String,
        description: String,
        props: Map<String, Pair<String, String>> = emptyMap(),
        required: List<String> = props.keys.toList(),
    ): JsonObject = buildJsonObject {
        put("name", name)
        put("description", description)
        if (props.isNotEmpty()) {
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    props.forEach { (k, v) ->
                        putJsonObject(k) {
                            put("type", v.first)
                            put("description", v.second)
                        }
                    }
                }
                putJsonArray("required") { required.forEach { add(JsonPrimitive(it)) } }
            }
        }
    }

    private val tools: JsonArray = buildJsonArray {
        add(
            buildJsonObject {
                putJsonArray("functionDeclarations") {
                    add(decl("tap", "Tap the screen element with the given ref", mapOf("ref" to ("STRING" to "element ref like @e3"))))
                    add(
                        decl(
                            "type", "Type text into an editable element",
                            mapOf(
                                "ref" to ("STRING" to "element ref of the editable field"),
                                "text" to ("STRING" to "text to type"),
                            ),
                        ),
                    )
                    add(decl("scroll", "Scroll the screen", mapOf("down" to ("BOOLEAN" to "true to scroll down"))))
                    add(decl("back", "Press the system back button"))
                    add(decl("submit", "Press Enter/Search on the keyboard to submit the focused field"))
                    add(decl("open_app", "Open an app by its package name", mapOf("package" to ("STRING" to "android package name, e.g. com.spotify.music"))))
                    add(decl("wait", "Wait for the screen to load (max 5 seconds)", mapOf("seconds" to ("NUMBER" to "seconds to wait, 1-5"))))
                    add(decl("done", "Declare the task finished", mapOf("summary" to ("STRING" to "what was accomplished"))))
                    add(decl("reply", "Answer the user in words (no screen action needed)", mapOf("text" to ("STRING" to "the reply"))))
                }
            },
        )
    }

    suspend fun runTask(
        task: String,
        screen: KikiAccessibilityService,
        onStep: suspend (StepLog) -> Unit,
        installedApps: String = "",
        maxSteps: Int = 12,
    ): String {
        val system = """
            You are Kiki, an AI agent operating an Android phone through the accessibility tree.
            The screen is given as a table of numbered elements (@eN). Use exactly one function call per turn.
            Be economical. When the task is complete, call done() with a summary.
            When no screen action is needed, call reply() with your words.
            open_app requires the exact Android package name. Use only these:
            $installedApps
            To open an app the user names, pick the matching package above and call open_app.
        """.trimIndent()

        val history = mutableListOf<JsonObject>()
        var lastSig: String? = null
        var repeats = 0

        for (step in 0 until maxSteps) {
            val table = screen.currentSnapshot()?.toTable()
                ?: "Screen not readable (locked or protected)."
            val screenText = if (step == 0) "TASK: $task\n\nSCREEN:\n$table" else "SCREEN:\n$table"
            val nudge = if (repeats >= 2) {
                "\n\nYou have repeated the same action ${repeats + 1} times with no progress. Try something different."
            } else ""
            history.add(GeminiProtocol.userText(screenText + nudge))

            val turn = try {
                GeminiRest.generateWithTools(system, history, tools)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = "Cloud request failed: ${e.message ?: e.javaClass.simpleName}"
                onStep(StepLog("error", msg, NanoBrain.Tier.CLOUD))
                return msg
            }
            history.add(turn.modelContent)

            val call = turn.calls.firstOrNull()
            if (call == null) {
                val text = turn.text.ifBlank { "(no response)" }
                onStep(StepLog("reply", text, NanoBrain.Tier.CLOUD))
                return text
            }

            val sig = call.name + call.args.toString()
            repeats = if (sig == lastSig) repeats + 1 else 0
            lastSig = sig
            if (repeats >= 4) {
                val msg = "I got stuck repeating '${call.name}' without progress, so I stopped."
                onStep(StepLog("stuck", msg, NanoBrain.Tier.CLOUD))
                return msg
            }

            val log = execute(call.name, call.args, screen)
            onStep(log)
            if (call.name == "done" || call.name == "reply") return log.result

            history.add(GeminiProtocol.functionResponse(call.name, outcome(call, log.result)))
            pruneScreens(history)
            screen.awaitSettled()
        }
        return "Stopped after $maxSteps steps."
    }

    private fun outcome(call: GeminiCall, result: String): String {
        fun arg(k: String) = (call.args[k] as? JsonPrimitive)?.content
        return when {
            result.contains("not found") -> "$result; element not found, re-read the screen"
            result == "true" -> when (call.name) {
                "tap" -> "tapped ${arg("ref")} ok"
                "type" -> "typed into ${arg("ref")} ok"
                "scroll" -> "scrolled ok"
                "back" -> "went back ok"
                "open_app" -> "opened ${arg("package")} ok"
                else -> "ok"
            }
            result == "false" -> "${call.name} failed; re-read the screen and try something else"
            else -> result
        }
    }

    /** Keep only the latest SCREEN table in full; older ones are replaced by a stub. */
    private fun pruneScreens(history: MutableList<JsonObject>) {
        val stub = GeminiProtocol.userText("(earlier screen omitted)")
        var seenLatest = false
        for (i in history.indices.reversed()) {
            val text = screenTextOf(history[i]) ?: continue
            if (!seenLatest) { seenLatest = true; continue }
            if (text != "(earlier screen omitted)") history[i] = stub
        }
    }

    private fun screenTextOf(content: JsonObject): String? {
        if ((content["role"] as? JsonPrimitive)?.content != "user") return null
        val parts = content["parts"] as? JsonArray ?: return null
        val text = ((parts.firstOrNull() as? JsonObject)?.get("text") as? JsonPrimitive)?.content ?: return null
        return text.takeIf { it.contains("SCREEN:") || it == "(earlier screen omitted)" }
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
            "submit" -> screen.submit().toString()
            "open_app" -> openApp(str("package") ?: "").toString()
            "wait" -> {
                val s = (str("seconds")?.toDoubleOrNull() ?: 2.0).coerceIn(0.0, 5.0)
                delay((s * 1000).toLong())
                "true"
            }
            "done" -> str("summary") ?: "Done."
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

    companion object {
        @Volatile
        var appContext: android.content.Context? = null
    }
}
