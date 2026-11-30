package com.heykiki.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.heykiki.brain.CloudBrain
import com.heykiki.brain.NanoBrain
import com.heykiki.data.Telemetry
import com.heykiki.screen.KikiAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StepLogUi(val action: String, val tier: NanoBrain.Tier, val detail: String, val ms: Long)

data class KikiMessage(
    val text: String,
    val fromUser: Boolean,
    val tier: NanoBrain.Tier? = null,
    val steps: List<StepLogUi> = emptyList(),
)

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val _messages = MutableStateFlow<List<KikiMessage>>(emptyList())
    val messages: StateFlow<List<KikiMessage>> = _messages

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private val _onDeviceReady = MutableStateFlow(false)
    val onDeviceReady: StateFlow<Boolean> = _onDeviceReady

    private val cloudBrain = CloudBrain()

    init {
        CloudBrain.appContext = app
        viewModelScope.launch {
            Telemetry.ensureSignedIn()
            withContext(Dispatchers.IO) {
                // Gracefully degrade on devices without Gemini Nano (emulators,
                // unsupported hardware): the app stays cloud-only there.
                val status = runCatching { NanoBrain.ensureModel() }
                    .getOrDefault(com.google.firebase.ai.ondevice.OnDeviceModelStatus.UNAVAILABLE)
                _onDeviceReady.value = status == com.google.firebase.ai.ondevice.OnDeviceModelStatus.AVAILABLE
                runCatching { NanoBrain.warmUp() }
            }
        }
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
        viewModelScope.launch(Dispatchers.IO) {
            val t0 = System.currentTimeMillis()
            val runId = Telemetry.newRunId()
            try {
                val snap = screen.currentSnapshot()
                val result = NanoBrain.summarizeScreen(snap?.rawText ?: "")
                Telemetry.logStep(runId, 0, "summarize_screen", "ON_DEVICE", "ok", System.currentTimeMillis() - t0)
                addMessage(
                    result.value,
                    fromUser = false,
                    tier = result.tier,
                    steps = listOf(StepLogUi("summarize_screen", result.tier, "on-device", System.currentTimeMillis() - t0)),
                )
            } catch (e: Exception) {
                addMessage("On-device summarize failed: ${e.message}", false)
            }
            _busy.value = false
        }
    }

    /** Run a task through the hybrid agent: Nano classifies, cloud plans + acts. */
    fun sendTask(task: String) {
        val text = task.trim()
        if (text.isEmpty()) return
        addMessage(text, fromUser = true)

        val screen = KikiAccessibilityService.instance
        if (screen == null) {
            addMessage("Kiki can't operate apps yet: enable \"Kiki Phone Control\" in Accessibility settings.", false)
            return
        }

        _busy.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val steps = mutableListOf<StepLogUi>()
            val runId = Telemetry.newRunId()
            try {
                // Step 1: on-device routing decision (free, offline).
                val route = NanoBrain.routeTask(text)
                steps += StepLogUi("route_task", route.tier, route.value.mode, 0)
                Telemetry.logStep(runId, 0, "route_task", "ON_DEVICE", route.value.mode, 0)

                if (route.value.mode == "SUMMARIZE_SCREEN") {
                    val snap = screen.currentSnapshot()
                    val result = NanoBrain.summarizeScreen(snap?.rawText ?: "")
                    steps += StepLogUi("summarize_screen", result.tier, "ok", 0)
                    addMessage(result.value, false, result.tier, steps)
                } else {
                    // Step 2: cloud agent loop with tool calls.
                    val summary = cloudBrain.runTask(text, screen, onStep = { stepLog ->
                        steps += StepLogUi(stepLog.action, stepLog.tier, stepLog.result, 0)
                    })
                    addMessage(summary, false, NanoBrain.Tier.CLOUD, steps)
                }
            } catch (e: Exception) {
                addMessage("Task failed: ${e.message}", false, NanoBrain.Tier.CLOUD, steps)
            }
            _busy.value = false
        }
    }

    private fun addMessage(
        text: String,
        fromUser: Boolean,
        tier: NanoBrain.Tier? = null,
        steps: List<StepLogUi> = emptyList(),
    ) {
        _messages.value = _messages.value + KikiMessage(text, fromUser, tier, steps)
    }
}
