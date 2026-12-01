package com.heykiki.screen

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.util.LruCache
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Kiki's eyes and hands on other apps, via the accessibility tree.
 * Reads elements into numbered refs; taps, types and scrolls them back.
 */
class KikiAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: KikiAccessibilityService? = null
            private set

        /** Reactive connection state so the UI recomposes when the service binds. */
        val connected = MutableStateFlow(false)

        fun isReady(): Boolean = instance != null

        /** Opens system Accessibility settings so the user can enable Kiki. */
        fun openSettings(context: android.content.Context) {
            // Called with the application context, which isn't an Activity, so the
            // task flag is required or this throws AndroidRuntimeException.
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        connected.value = true
        // Routines that came due while the phone was locked run the moment it's unlocked.
        androidx.core.content.ContextCompat.registerReceiver(
            this, unlockReceiver, android.content.IntentFilter(Intent.ACTION_USER_PRESENT),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        com.heykiki.routines.Routines.scheduleAll(this)
    }

    private val unlockReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) {
            com.heykiki.routines.Routines.runDueIfPossible(context)
        }
    }

    private fun stopUnlockWatch() {
        runCatching { unregisterReceiver(unlockReceiver) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        when (event?.eventType) {
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> lastEventUptime = android.os.SystemClock.uptimeMillis()
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        stopUnlockWatch()
        if (instance === this) {
            instance = null
            connected.value = false
        }
        return super.onUnbind(intent)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        stopUnlockWatch()
        if (instance === this) {
            instance = null
            connected.value = false
        }
        super.onDestroy()
    }

    // ---------- Observing ----------

    fun currentSnapshot(): ScreenSnapshot? {
        val root = rootInActiveWindow ?: return null
        val metrics = resources.displayMetrics
        val screenRect = Rect(0, 0, metrics.widthPixels, metrics.heightPixels)
        val cands = mutableListOf<UiElement>()
        val raw = StringBuilder()
        val seen = HashSet<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visitedNodes = 0

        while (queue.isNotEmpty() && visitedNodes < 800 && cands.size < 300) {
            val node = queue.removeFirst()
            visitedNodes++
            runCatching {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (rect.isEmpty || !Rect.intersects(rect, screenRect)) return@runCatching
                if (!node.isVisibleToUser) return@runCatching

                val text = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                val hint = if (android.os.Build.VERSION.SDK_INT >= 26) {
                    node.hintText?.toString()?.trim().orEmpty()
                } else ""
                val rawName = when {
                    text.isNotBlank() -> text
                    desc.isNotBlank() -> desc
                    else -> hint
                }
                val name = rawName.replace('\n', ' ').let {
                    if (it.length > 80) it.take(79) + "\u2026" else it
                }
                val role = node.className?.toString()?.substringAfterLast('.') ?: "View"
                val clickable = node.isClickable
                val editable = node.isEditable
                val scrollable = node.isScrollable

                if (!(name.isNotBlank() || clickable || editable || scrollable)) return@runCatching
                // Unnamed plain containers add noise; keep only if they act.
                if (name.isBlank() && !(clickable || editable || scrollable)) return@runCatching

                val key = "${rect.centerX()}_${rect.centerY()}_${role}_$name"
                if (!seen.add(key)) return@runCatching
                if (name.isNotBlank()) raw.appendLine(name)
                cands.add(
                    UiElement(
                        ref = "",
                        role = role,
                        name = name.ifBlank { role },
                        centerX = rect.centerX().coerceIn(0, metrics.widthPixels),
                        centerY = rect.centerY().coerceIn(0, metrics.heightPixels),
                        clickable = clickable,
                        editable = editable,
                        scrollable = scrollable,
                    ),
                )
            }
            runCatching {
                for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
            }
        }

        // Reading order, then cap; refs are assigned after sorting so they are stable
        // within this snapshot and match the order the model reads.
        val picked = cands
            .sortedWith(compareBy({ it.centerY / 20 }, { it.centerX }))
            .take(60)
            .mapIndexed { i, e -> e.copy(ref = "@e${i + 1}") }

        return ScreenSnapshot(
            packageName = root.packageName?.toString(),
            elements = picked,
            width = metrics.widthPixels,
            height = metrics.heightPixels,
            rawText = raw.toString().take(4000),
        )
    }

    // ---------- Settling ----------

    @Volatile
    private var lastEventUptime: Long = 0L

    /** Waits until the UI has been quiet for ~250ms, or [timeoutMs] passes. Never throws. */
    suspend fun awaitSettled(timeoutMs: Long = 1500) {
        try {
            val start = android.os.SystemClock.uptimeMillis()
            while (true) {
                val now = android.os.SystemClock.uptimeMillis()
                if (now - start >= timeoutMs) return
                if (now - maxOf(lastEventUptime, start - 0L) >= 250L && now - start >= 250L) return
                kotlinx.coroutines.delay(50)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Throwable) {
        }
    }

    // ---------- Acting ----------

    suspend fun tap(element: UiElement): Boolean {
        return try {
            val node = findByRef(rootInActiveWindow, element)
            var ok = false
            if (node != null) {
                // Walk up to the nearest clickable ancestor (Compose often nests the label).
                var n: AccessibilityNodeInfo? = node
                var depth = 0
                while (n != null && depth < 5 && !ok) {
                    if (n.isClickable) ok = n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    n = n.parent
                    depth++
                }
            }
            ok || gestureTap(element.centerX, element.centerY)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun typeText(element: UiElement?, text: String): Boolean {
        return try {
            val target = element ?: findFocused() ?: return false
            var node = findByRef(rootInActiveWindow, target)
            if (node == null || !node.isEditable) {
                // Focus the field with a real tap, then use whatever now has input focus.
                gestureTap(target.centerX, target.centerY)
                kotlinx.coroutines.delay(300)
                node = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: node
            }
            val field: AccessibilityNodeInfo = node ?: return false
            field.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            field.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            if (field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return true
            // Fallback: clipboard paste.
            val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("kiki", text))
            field.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            field.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, field.text?.length ?: 0)
            })
            field.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        }
    }

    /** Presses the IME action (search/send/go) on the focused field. API 30+; false otherwise. */
    fun submit(): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) return false
        return try {
            val focused = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
            focused.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun scroll(down: Boolean): Boolean {
        val region = scrollTarget()
        return gestureSwipe(
            region.first,
            if (down) region.second + 300 else region.second - 300,
            region.first,
            if (down) region.second - 300 else region.second + 300,
        )
    }

    fun back(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    /** Package of the app in front right now, or null if it's Kiki itself. */
    fun currentPackage(): String? =
        rootInActiveWindow?.packageName?.toString()?.takeIf { it != packageName }

    /**
     * Small screenshot of what Kiki is looking at, for the in-app "Kiki's view" card.
     * Stays in memory on the phone only; the agent itself still reads the screen as text.
     * Needs Android 11+ (API 30); returns null on older phones or on failure.
     */
    suspend fun captureScreen(maxWidth: Int = 360): android.graphics.Bitmap? {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) return null
        return suspendCancellableCoroutine { cont ->
            takeScreenshot(
                android.view.Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(result: ScreenshotResult) {
                        val bmp = runCatching {
                            val hw = android.graphics.Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                            val soft = hw?.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                            result.hardwareBuffer.close()
                            soft?.let {
                                val h = (it.height * maxWidth.toFloat() / it.width).toInt()
                                android.graphics.Bitmap.createScaledBitmap(it, maxWidth, h, true)
                            }
                        }.getOrNull()
                        if (cont.isActive) cont.resume(bmp)
                    }

                    override fun onFailure(errorCode: Int) {
                        if (cont.isActive) cont.resume(null)
                    }
                },
            )
        }
    }

    private fun scrollTarget(): Pair<Int, Int> {
        val snap = currentSnapshot()
        val scroller = snap?.elements?.firstOrNull { it.scrollable }
            ?: return resources.displayMetrics.widthPixels / 2 to resources.displayMetrics.heightPixels / 2
        return scroller.centerX to scroller.centerY
    }

    private fun findByRef(root: AccessibilityNodeInfo?, el: UiElement): AccessibilityNodeInfo? {
        root ?: return null
        // Match by position + role; cheap and robust enough for one step.
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst() ?: continue
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.centerX() == el.centerX && rect.centerY() == el.centerY
                && node.className?.toString()?.substringAfterLast('.') == el.role
            ) {
                return node
            }
            if (rect.centerX() == el.centerX && rect.centerY() == el.centerY
                && (node.isClickable || node.isEditable || node.isScrollable)
            ) {
                return node
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
        }
        return null
    }

    private fun findFocused(): UiElement? {
        val focused = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return null
        val rect = Rect()
        focused.getBoundsInScreen(rect)
        return UiElement(
            ref = "@focus",
            role = focused.className?.toString()?.substringAfterLast('.') ?: "EditText",
            name = focused.text?.toString().orEmpty(),
            centerX = rect.centerX(),
            centerY = rect.centerY(),
            clickable = focused.isClickable,
            editable = focused.isEditable,
            scrollable = false,
        )
    }

    // ---------- Gestures ----------

    private suspend fun gestureTap(x: Int, y: Int): Boolean = dispatch { path ->
        path.moveTo(x.toFloat(), y.toFloat())
        path.lineTo(x.toFloat() + 0.1f, y.toFloat() + 0.1f)
        GestureDescription.StrokeDescription(path, 0, 50)
    }

    private suspend fun gestureSwipe(x1: Int, y1: Int, x2: Int, y2: Int): Boolean = dispatch { path ->
        path.moveTo(x1.toFloat(), y1.toFloat())
        path.lineTo(x2.toFloat(), y2.toFloat())
        GestureDescription.StrokeDescription(path, 0, 400)
    }

    private suspend fun dispatch(build: (android.graphics.Path) -> Unit): Boolean {
        val path = android.graphics.Path()
        build(path)
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 300))
            .build()
        return suspendCancellableCoroutine { cont ->
            val ok = dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) = cont.resume(true)
                override fun onCancelled(g: GestureDescription?) = cont.resume(false)
            }, null)
            if (!ok) cont.resume(false)
        }
    }
}
