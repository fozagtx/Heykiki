package com.heykiki.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.heykiki.brain.CloudBrain
import com.heykiki.brain.GeminiRest
import com.heykiki.brain.NanoBrain
import com.heykiki.data.Telemetry
import com.heykiki.screen.KikiAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class StepLogUi(val action: String, val tier: NanoBrain.Tier, val detail: String, val ms: Long)

data class KikiMessage(
    val text: String,
    val fromUser: Boolean,
    val tier: NanoBrain.Tier? = null,
    val steps: List<StepLogUi> = emptyList(),
    /** App Kiki worked in for this reply (package name), if any. */
    val app: String? = null,
    /** Last screen Kiki saw in that app. In memory only, never saved. */
    val preview: android.graphics.Bitmap? = null,
)

/** What Kiki is doing right now; drives the mascot and its status line. */
enum class Mood { IDLE, THINKING, READING, ACTING, DONE, ERROR }

/**
 * Which brain answers. LOCAL keeps everything on the phone (free, private, works
 * in airplane mode, needs Gemini Nano). CLOUD uses Gemini with tool calling.
 */
enum class BrainMode { LOCAL, CLOUD }

data class KikiStatus(val mood: Mood, val label: String)

@Serializable
private data class StoredStep(val a: String, val t: String, val d: String)

@Serializable
private data class StoredMessage(val text: String, val user: Boolean, val tier: String? = null, val steps: List<StoredStep> = emptyList(), val app: String? = null)

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    /** Shown only when a step actually needs to touch other apps. */
    private val NO_SCREEN_MESSAGE =
        "Phone control is off, so Kiki can't tap your apps. Turn on \"Kiki Phone Control\" in Accessibility settings.\n\n" +
            "Blocked by \"Restricted setting\"? Android does that to apps installed outside the Play Store. " +
            "Open App info → ⋮ → Allow restricted settings, then try again."

    private val _messages = MutableStateFlow<List<KikiMessage>>(emptyList())
    val messages: StateFlow<List<KikiMessage>> = _messages

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    /** Steps of the run in progress, so the UI can show them live (not just at the end). */
    private val _liveSteps = MutableStateFlow<List<StepLogUi>>(emptyList())
    val liveSteps: StateFlow<List<StepLogUi>> = _liveSteps

    private fun doneSteps(steps: List<StepLogUi>) = steps.count { it.action != "route_task" }

    private fun noteStep(steps: MutableList<StepLogUi>, step: StepLogUi) {
        steps += step
        _liveSteps.value = steps.toList()
    }

    private val _status = MutableStateFlow(KikiStatus(Mood.IDLE, "Ready"))
    val status: StateFlow<KikiStatus> = _status

    /** Last screen Kiki looked at (small, in memory only). */
    private val _screenPeek = MutableStateFlow<android.graphics.Bitmap?>(null)
    val screenPeek: StateFlow<android.graphics.Bitmap?> = _screenPeek

    private fun setStatus(mood: Mood, label: String) {
        _status.value = KikiStatus(mood, label)
    }

    /** Show the result mood briefly, then settle back to idle. */
    private suspend fun finish(mood: Mood, label: String) {
        setStatus(mood, label)
        _screenPeek.value = null
        _activeApp.value = null
        kotlinx.coroutines.delay(2500)
        if (!_busy.value) {
            setStatus(Mood.IDLE, "Ready")
            _screenPeek.value = null
            _activeApp.value = null
        }
    }

    /** App Kiki is working in right now (package name). */
    private val _activeApp = MutableStateFlow<String?>(null)
    val activeApp: StateFlow<String?> = _activeApp

    private suspend fun peek(screen: KikiAccessibilityService) {
        runCatching { screen.currentPackage()?.let { _activeApp.value = it } }
        // A failed screenshot must never break the agent; keep the previous preview.
        try {
            screen.captureScreen()?.let { _screenPeek.value = it }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    /** Open the app Kiki was working in. */
    fun openApp(pkg: String) {
        val ctx = getApplication<Application>()
        ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
            it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(it)
        }
    }

    private fun labelFor(action: String): Pair<Mood, String> = when (action) {
        "tap" -> Mood.ACTING to "Tapping"
        "type" -> Mood.ACTING to "Typing"
        "scroll" -> Mood.ACTING to "Scrolling"
        "back" -> Mood.ACTING to "Going back"
        "open_app" -> Mood.ACTING to "Opening an app"
        "done", "reply" -> Mood.THINKING to "Wrapping up"
        else -> Mood.READING to "Reading your screen"
    }

    private val _onDeviceReady = MutableStateFlow(false)
    val onDeviceReady: StateFlow<Boolean> = _onDeviceReady

    private val _brainMode = MutableStateFlow(BrainMode.CLOUD)
    val brainMode: StateFlow<BrainMode> = _brainMode

    private val cloudBrain = CloudBrain()
    private val prefs = app.getSharedPreferences("kiki", android.content.Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    /** Switch brain. Local is refused when this phone can't run Gemini Nano. */
    fun setBrainMode(mode: BrainMode) {
        if (mode == BrainMode.LOCAL && !_onDeviceReady.value) return
        if (_brainMode.value == mode) return
        _brainMode.value = mode
        prefs.edit().putString("brain_mode", mode.name).apply()
    }

    init {
        CloudBrain.appContext = app
        loadHistory()
        _brainMode.value = runCatching {
            BrainMode.valueOf(prefs.getString("brain_mode", BrainMode.CLOUD.name)!!)
        }.getOrDefault(BrainMode.CLOUD)
        viewModelScope.launch {
            Telemetry.ensureSignedIn()
            withContext(Dispatchers.IO) {
                // Gracefully degrade on devices without Gemini Nano (emulators,
                // unsupported hardware): the app stays cloud-only there.
                val status = runCatching { NanoBrain.ensureModel() }
                    .getOrDefault(com.google.firebase.ai.ondevice.OnDeviceModelStatus.UNAVAILABLE)
                _onDeviceReady.value = status == com.google.firebase.ai.ondevice.OnDeviceModelStatus.AVAILABLE
                // Nano vanished since last launch: don't leave the app stuck on Local.
                if (!_onDeviceReady.value && _brainMode.value == BrainMode.LOCAL) {
                    _brainMode.value = BrainMode.CLOUD
                }
                runCatching { NanoBrain.warmUp() }
            }
        }
    }

    // ---------- Local history (real persistence, no cloud needed) ----------

    private fun loadHistory() {
        runCatching {
            val raw = prefs.getString("history", null) ?: return
            val stored = json.decodeFromString<List<StoredMessage>>(raw)
            _messages.value = stored.map {
                KikiMessage(
                    text = it.text,
                    fromUser = it.user,
                    tier = it.tier?.let { t -> NanoBrain.Tier.valueOf(t) },
                    steps = it.steps.map { s -> StepLogUi(s.a, NanoBrain.Tier.valueOf(s.t), s.d, 0) },
                    app = it.app,
                )
            }
        }
    }

    private fun saveHistory() {
        runCatching {
            val stored = _messages.value.takeLast(50).map {
                StoredMessage(
                    text = it.text,
                    user = it.fromUser,
                    tier = it.tier?.name,
                    steps = it.steps.map { s -> StoredStep(s.action, s.tier.name, s.detail) },
                    app = it.app,
                )
            }
            prefs.edit().putString("history", json.encodeToString(stored)).apply()
        }
    }

    fun clearHistory() {
        _messages.value = emptyList()
        prefs.edit().remove("history").apply()
    }

    fun a11yEnabled(): Boolean = KikiAccessibilityService.isReady()

    fun enableA11y() = KikiAccessibilityService.openSettings(getApplication())

    /** The airplane-mode hero: summarize the current screen fully on-device. */
    fun summarizeScreen() {
        val screen = KikiAccessibilityService.instance
        addMessage("Summarize this screen", fromUser = true)
        if (screen == null) {
            addMessage("Kiki can't see your screen yet: enable it in Accessibility settings.", false)
            return
        }
        _busy.value = true
        setStatus(Mood.READING, "Reading your screen")
        viewModelScope.launch(Dispatchers.IO) {
            val t0 = System.currentTimeMillis()
            val runId = Telemetry.newRunId()
            var ok = true
            try {
                peek(screen)
                val snap = screen.currentSnapshot()
                val result = withTimeout(30_000) { NanoBrain.summarizeScreen(snap?.rawText ?: "") }
                Telemetry.logStep(runId, 0, "summarize_screen", "ON_DEVICE", "ok", System.currentTimeMillis() - t0)
                addMessage(
                    result.value,
                    fromUser = false,
                    tier = result.tier,
                    steps = listOf(StepLogUi("summarize_screen", result.tier, "on-device", System.currentTimeMillis() - t0)),
                )
            } catch (e: Exception) {
                ok = false
                addMessage("On-device summarize failed: ${e.message}", false)
            }
            _busy.value = false
            if (ok) finish(Mood.DONE, "Done") else finish(Mood.ERROR, "Hit a snag")
        }
    }

    /** Run a task through whichever brain the user picked in the toggle. */
    fun sendTask(task: String, fromRoutine: Boolean = false) {
        val text = task.trim()
        if (text.isEmpty()) return
        if (_busy.value) return
        addMessage(if (fromRoutine) "Routine: $text" else text, fromUser = true)

        val screen = KikiAccessibilityService.instance
        val local = _brainMode.value == BrainMode.LOCAL
        // No early bail: questions can be answered without phone control. Only the
        // branches that touch other apps need the accessibility service.

        _busy.value = true
        _liveSteps.value = emptyList()
        setStatus(Mood.THINKING, "Thinking")

        // The Firebase SDK can block inside its own token fetch and ignore coroutine
        // cancellation, so the timeout inside the call isn't enough. This watchdog
        // frees the UI no matter what the SDK does.
        val watchdog = viewModelScope.launch {
            kotlinx.coroutines.delay(260_000)
            if (_busy.value) {
                _busy.value = false
                _liveSteps.value = emptyList()
                addMessage(
                    "Kiki gave up waiting: no answer after 4 minutes. The task may be only partly done. " +
                        "Check your connection, or switch to Local.",
                    fromUser = false,
                    tier = if (local) NanoBrain.Tier.ON_DEVICE else NanoBrain.Tier.CLOUD,
                )
                setStatus(Mood.ERROR, "Timed out")
                kotlinx.coroutines.delay(2500)
                if (!_busy.value) setStatus(Mood.IDLE, "Ready")
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val steps = mutableListOf<StepLogUi>()
            val runId = Telemetry.newRunId()
            var ok = true
            try {
                if (local) runLocal(text, screen, steps, runId) else runHybrid(text, screen, steps, runId)
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                ok = false
                addMessage(
                    "Kiki ran out of time after ${doneSteps(steps)} step(s). " +
                        (if (doneSteps(steps) > 0) "The task may be only partly done: check the app, then try again." else "Nothing was changed. Check your connection and try again, or switch to Local."),
                    fromUser = false,
                    tier = if (local) NanoBrain.Tier.ON_DEVICE else NanoBrain.Tier.CLOUD,
                    steps = steps,
                )
            } catch (e: Exception) {
                ok = false
                addMessage(
                    "Kiki stopped after ${doneSteps(steps)} step(s): ${e.message ?: e::class.java.simpleName}." +
                        (if (doneSteps(steps) > 0) " The task may be only partly done." else ""),
                    fromUser = false,
                    tier = if (local) NanoBrain.Tier.ON_DEVICE else NanoBrain.Tier.CLOUD,
                    steps = steps,
                )
            } finally {
                // Never leave the UI stuck on "Thinking", whatever happened above.
                _busy.value = false
                watchdog.cancel()
            }
            if (ok) finish(Mood.DONE, "Done") else finish(Mood.ERROR, "Hit a snag")
        }
    }

    /** Local tier: nothing leaves the phone. Classify, summarize or answer. */
    private suspend fun runLocal(
        text: String,
        screen: KikiAccessibilityService?,
        steps: MutableList<StepLogUi>,
        runId: String,
    ) {
        screen?.let { peek(it) }
        val route = runCatching { NanoBrain.routeTask(text) }.getOrNull()
        val mode = route?.value?.mode ?: "ASK_QUESTION"
        noteStep(steps, StepLogUi("route_task", NanoBrain.Tier.ON_DEVICE, mode, 0))
        Telemetry.logStep(runId, 0, "route_task", "ON_DEVICE", mode, 0)

        when (mode) {
            "SUMMARIZE_SCREEN" -> {
                if (screen == null) {
                    addMessage(
                        "Local mode reads the screen through \"Kiki Phone Control\". Enable it in Accessibility settings.",
                        false,
                        NanoBrain.Tier.ON_DEVICE,
                        steps,
                    )
                    return
                }
                setStatus(Mood.READING, "Reading your screen")
                val snap = screen.currentSnapshot()
                val result = withTimeout(30_000) { NanoBrain.summarizeScreen(snap?.rawText ?: "") }
                noteStep(steps, StepLogUi("summarize_screen", result.tier, "on-device", 0))
                addMessage(result.value, false, result.tier, steps)
            }
            "ACTION_TASK" -> {
                // Nano reads and answers, but the tool-calling agent loop is cloud-side.
                addMessage(
                    "Local mode can't tap other apps yet — it only reads the screen and answers questions. Switch to Cloud for that.",
                    false,
                    NanoBrain.Tier.ON_DEVICE,
                    steps,
                )
            }
            else -> {
                val result = NanoBrain.answerQuestion(text)
                noteStep(steps, StepLogUi("answer", result.tier, "on-device", 0))
                addMessage(result.value, false, result.tier, steps)
            }
        }
    }

    /** Deterministic "open <app>" — the model will not reliably call open_app. */
    private fun tryOpenApp(text: String): String? {
        val wanted = parseOpenRequest(text) ?: return null
        val ctx = getApplication<android.app.Application>()
        val pm = ctx.packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
        val wantedN = norm(wanted)
        if (wantedN.isEmpty()) return null
        val match = runCatching {
            pm.queryIntentActivities(intent, 0).firstOrNull { ri ->
                norm(pm.getApplicationLabel(ri.activityInfo.applicationInfo).toString()) == wantedN
            }
        }.getOrNull() ?: return null
        val launch = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
            .setClassName(match.activityInfo.packageName, match.activityInfo.name)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            ctx.startActivity(launch)
            pm.getApplicationLabel(match.activityInfo.applicationInfo).toString()
        }.getOrNull()
    }

    /** Launchable apps, so the cloud model has real package names to act on. */
    private fun installedApps(): String {
        val pm = getApplication<android.app.Application>().packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        return runCatching {
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { it.activityInfo?.applicationInfo }
                .distinctBy { it.packageName }
                .take(40)
                .joinToString(", ") { "${pm.getApplicationLabel(it)} (${it.packageName})" }
        }.getOrDefault("")
    }

    /** Hybrid tier: Nano classifies on-device, cloud plans and acts. */
    private suspend fun runHybrid(
        text: String,
        screen: KikiAccessibilityService?,
        steps: MutableList<StepLogUi>,
        runId: String,
    ) {
        // Step 1: routing. Nano decides on-device when it exists; without Nano we ask
        // the cloud, so a plain question never falls into the tap-and-type loop.
        val mode = if (_onDeviceReady.value) {
            val route = NanoBrain.routeTask(text)
            noteStep(steps, StepLogUi("route_task", route.tier, route.value.mode, 0))
            Telemetry.logStep(runId, 0, "route_task", "ON_DEVICE", route.value.mode, 0)
            route.value.mode
        } else {
            val routed = withTimeout(20_000) { GeminiRest.classify(text) }
            noteStep(steps, StepLogUi("route_task", NanoBrain.Tier.CLOUD, routed, 0))
            Telemetry.logStep(runId, 0, "route_task", "CLOUD", routed, 0)
            routed
        }

        if (mode == "SUMMARIZE_SCREEN") {
            val sc = screen ?: run { addMessage(NO_SCREEN_MESSAGE, false); return }
            setStatus(Mood.READING, "Reading your screen")
            peek(sc)
            val snap = sc.currentSnapshot()
            val result = withTimeout(30_000) { NanoBrain.summarizeScreen(snap?.rawText ?: "") }
            noteStep(steps, StepLogUi("summarize_screen", result.tier, "ok", 0))
            addMessage(result.value, false, result.tier, steps)
        } else if ((mode == "ASK_QUESTION" || mode == "UNKNOWN") && !looksLikeAction(text)) {
            // Answer in words. No screen action, no tools.
            setStatus(Mood.THINKING, "Thinking")
            val answer = withTimeout(45_000) {
                if (_onDeviceReady.value) NanoBrain.answerQuestion(text).value else GeminiRest.answer(text)
            }
            noteStep(steps, StepLogUi("answer", NanoBrain.Tier.CLOUD, "ok", 0))
            addMessage(answer, false, NanoBrain.Tier.CLOUD, steps)
        } else {
            // Pure "open <app>" requests are launched directly (once); everything else goes to the agent.
            val opened = tryOpenApp(text)
            if (opened != null) {
                addMessage("Opening $opened.", false, NanoBrain.Tier.ON_DEVICE, steps)
                setStatus(Mood.DONE, "Done")
                return
            }
            // Step 2: cloud agent loop with tool calls.
            val sc = screen ?: run { addMessage(NO_SCREEN_MESSAGE, false); return }
            setStatus(Mood.READING, "Reading your screen")
            peek(sc)
            val summary = withTimeout(240_000) {
                cloudBrain.runTask(text, sc, installedApps = installedApps(), onStep = { stepLog ->
                    noteStep(steps, StepLogUi(stepLog.action, stepLog.tier, stepLog.result, 0))
                    val (mood, label) = labelFor(stepLog.action)
                    setStatus(mood, label)
                    peek(sc)
                })
            }
            addMessage(summary, false, NanoBrain.Tier.CLOUD, steps)
        }
    }

    private fun addMessage(
        text: String,
        fromUser: Boolean,
        tier: NanoBrain.Tier? = null,
        steps: List<StepLogUi> = emptyList(),
    ) {
        val withApp = !fromUser && _busy.value
        _messages.value = _messages.value + KikiMessage(
            text, fromUser, tier, steps,
            app = if (withApp) _activeApp.value else null,
            preview = if (withApp) _screenPeek.value else null,
        )
        saveHistory()
    }
}
