package com.heykiki.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.viewmodel.compose.viewModel
import com.heykiki.brain.NanoBrain
import com.heykiki.screen.KikiAccessibilityService

// Suggestion chips: only capabilities that genuinely run without further setup.
private val CHIPS = listOf("Summarize this screen", "Open the clock app")

/** Spacing scale used across the chat (4-pt grid). */
private object Sp {
    val gutter = 20.dp       // screen side margin
    val gap = 12.dp          // between messages
    val bubbleH = 18.dp      // bubble horizontal padding
    val bubbleV = 13.dp      // bubble vertical padding
    val radius = 26.dp       // bubbles + cards
    val headerH = 178.dp     // space the floating header covers
}

@Composable
fun ChatApp(vm: ChatViewModel = viewModel()) {
    val messages by vm.messages.collectAsState()
    val busy by vm.busy.collectAsState()
    val onDeviceReady by vm.onDeviceReady.collectAsState()
    val brainMode by vm.brainMode.collectAsState()
    val liveSteps by vm.liveSteps.collectAsState()
    val phoneConnected by KikiAccessibilityService.connected.collectAsState()
    val status by vm.status.collectAsState()
    val peekBitmap by vm.screenPeek.collectAsState()
    val activeApp by vm.activeApp.collectAsState()
    var input by remember { mutableStateOf("") }
    var showSheet by remember { mutableStateOf(false) }
    var showRoutines by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, busy, activeApp) {
        val last = messages.size + (if (busy) 1 else 0) - 1
        if (last >= 0) listState.animateScrollToItem(last)
    }

    KikiTheme {
        if (showSheet) {
            SetupSheet(
                onDeviceReady = onDeviceReady,
                phoneConnected = phoneConnected,
                onDismiss = { showSheet = false },
                onRoutines = {
                    showSheet = false
                    showRoutines = true
                },
                onClear = {
                    vm.clearHistory()
                    showSheet = false
                },
            )
        }

        Surface(Modifier.fillMaxSize(), color = P.Paper) {
            Column(
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding(),
            ) {
                // Messages scroll underneath the floating header
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (messages.isEmpty() && !busy) {
                        EmptyState(Modifier.fillMaxSize().padding(top = Sp.headerH)) { input = it }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(Sp.gap),
                            contentPadding = PaddingValues(
                                start = Sp.gutter,
                                end = Sp.gutter,
                                top = Sp.headerH,
                                bottom = 16.dp,
                            ),
                        ) {
                            items(messages) { msg -> MessageBubble(msg, onOpenApp = vm::openApp) }
                            if (busy) {
                                item {
                                    val app = activeApp
                                    if (app != null) {
                                        TaskCard(app, peekBitmap, status.label, live = true, onOpen = { vm.openApp(app) })
                                    }
                                    if (liveSteps.isNotEmpty()) {
                                        LiveSteps(liveSteps, status.label)
                                    } else if (app == null) {
                                        WorkingIndicator(status.label)
                                    }
                                }
                            }
                        }
                    }
                    Header(status, onDeviceReady, phoneConnected, vm, onOpenSheet = { showSheet = true })
                }

                InputBar(input, { input = it }, vm, busy, phoneConnected)
            }
        }
        if (showRoutines) RoutinesScreen(onBack = { showRoutines = false })
    }
}

// ---------- Shared bits ----------

@Composable
private fun PastelPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = P.Ink,
        fontFamily = Sans,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = modifier
            .background(color, K.rFull)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

private fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit) = this
    .pressScale()
    .clickable(
        interactionSource = MutableInteractionSource(),
        indication = null,
        enabled = enabled,
        onClick = onClick,
    )

/** Name + icon of an installed app, for task cards. */
private data class AppInfo(val label: String, val icon: ImageBitmap?)

@Composable
private fun rememberAppInfo(pkg: String): AppInfo {
    val ctx = LocalContext.current
    return remember(pkg) {
        val pm = ctx.packageManager
        runCatching {
            val info = pm.getApplicationInfo(pkg, 0)
            AppInfo(
                pm.getApplicationLabel(info).toString(),
                runCatching { pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull(),
            )
        }.getOrElse { AppInfo(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }, null) }
    }
}

// ---------- Header (floats over the chat, like Muse) ----------

@Composable
private fun Header(
    status: KikiStatus,
    onDeviceReady: Boolean,
    phoneConnected: Boolean,
    vm: ChatViewModel,
    onOpenSheet: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(Sp.headerH)
            // Paper fade so messages slide softly under the header
            .background(Brush.verticalGradient(0.6f to P.Paper, 1f to P.Paper.copy(alpha = 0f)))
            .padding(horizontal = Sp.gutter),
    ) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(top = 14.dp)
                .size(48.dp)
                .background(K.Surface, CircleShape)
                .border(1.dp, P.Line, CircleShape)
                .tap(onClick = onOpenSheet),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Menu, contentDescription = "Setup", tint = P.Ink)
        }

        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            KikiAvatar(status.mood, 64.dp)
            Column(
                Modifier
                    .offset(y = (-10).dp)
                    .widthIn(min = 148.dp)
                    .background(K.Surface, RoundedCornerShape(18.dp))
                    .border(1.dp, P.Line, RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Kiki", color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (status.mood != Mood.IDLE) {
                    Text(
                        status.label,
                        color = P.InkSoft,
                        fontFamily = Sans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            BrainToggle(
                mode = vm.brainMode.collectAsState().value,
                onDeviceReady = onDeviceReady,
                onPick = vm::setBrainMode,
            )
        }

        Row(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 14.dp)
                .height(48.dp)
                .background(if (phoneConnected) P.Sage else P.Peach, K.rFull)
                .tap { vm.enableA11y() }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (phoneConnected) Icons.Outlined.CheckCircle else Icons.Outlined.Link,
                contentDescription = null,
                tint = P.Ink,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (phoneConnected) "Connected" else "Connect",
                color = P.Ink,
                fontFamily = Sans,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
        }
    }
}

// ---------- Empty state ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyState(modifier: Modifier = Modifier, onSuggest: (String) -> Unit) {
    Column(
        modifier = modifier.padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("What should Kiki do?", color = P.Ink, fontFamily = Serif, fontSize = 40.sp, lineHeight = 44.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "Ask a question or give it a task. Kiki reads your screen and works your apps.",
            color = P.InkSoft,
            fontFamily = Sans,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 24.sp,
        )
        Spacer(Modifier.height(24.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CHIPS.forEach { chip ->
                Text(
                    chip,
                    color = P.Ink,
                    fontFamily = Sans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .tap { onSuggest(chip) }
                        .border(1.dp, P.Line, K.rFull)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                )
            }
        }
    }
}

// ---------- Messages ----------

@Composable
fun MessageBubble(msg: KikiMessage, onOpenApp: (String) -> Unit = {}) {
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn(tween(220, easing = EaseOutStrong)) +
            slideInVertically(tween(220, easing = EaseOutStrong)) { it / 12 },
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = if (msg.fromUser) Alignment.End else Alignment.Start,
        ) {
            Box(
                Modifier
                    .widthIn(max = 320.dp)
                    .background(
                        when {
                            msg.fromUser -> K.BubbleUser
                            msg.tier == NanoBrain.Tier.ON_DEVICE -> K.BubbleNano
                            else -> K.BubbleKiki
                        },
                        RoundedCornerShape(Sp.radius),
                    )
                    .padding(horizontal = Sp.bubbleH, vertical = Sp.bubbleV),
            ) {
                Text(
                    msg.text,
                    color = if (msg.fromUser) P.Paper else P.Ink,
                    fontFamily = Sans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 17.sp,
                    lineHeight = 25.sp,
                )
            }
            if (msg.app != null) {
                Spacer(Modifier.height(Sp.gap))
                TaskCard(msg.app, msg.preview, "Done", live = false, onOpen = { onOpenApp(msg.app) })
            }
            if (msg.tier != null || msg.steps.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    msg.tier?.let { TierBadge(it) }
                    if (msg.steps.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${msg.steps.size} step${if (msg.steps.size == 1) "" else "s"}",
                            color = K.TextLo,
                            fontFamily = Sans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Inline card for the app Kiki is working in, like Muse's "Browser · Browsing":
 * app icon + name + what Kiki is doing, a live preview of that screen, and a button to jump there.
 */
@Composable
private fun TaskCard(
    pkg: String,
    preview: android.graphics.Bitmap?,
    label: String,
    live: Boolean,
    onOpen: () -> Unit,
) {
    val app = rememberAppInfo(pkg)
    Column(
        Modifier
            .fillMaxWidth(0.9f)
            .background(K.Surface, RoundedCornerShape(Sp.radius))
            .border(1.dp, P.HairlineInk, RoundedCornerShape(Sp.radius))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(P.Lavender, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (app.icon != null) {
                    Image(app.icon, contentDescription = null, modifier = Modifier.size(30.dp))
                } else {
                    Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = P.Ink)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(app.label, color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(label, color = K.TextLo, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            }
            if (live) LiveDot()
        }

        if (preview != null) {
            val image = remember(preview) { preview.asImageBitmap() }
            Spacer(Modifier.height(14.dp))
            Image(
                image,
                contentDescription = "What Kiki sees in ${app.label}",
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (live) 300.dp else 180.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, P.HairlineInk, RoundedCornerShape(14.dp)),
            )
        }

        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(P.Ink, K.rFull)
                .tap(onClick = onOpen),
            contentAlignment = Alignment.Center,
        ) {
            Text("Open ${app.label}", color = P.Paper, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

/** Small pulsing "live" pill: Kiki is in this app right now. */
@Composable
private fun LiveDot() {
    val t = rememberInfiniteTransition(label = "live")
    val a by t.animateFloat(
        0.35f, 1f,
        infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse),
        label = "a",
    )
    Row(
        Modifier
            .background(P.Lavender, K.rFull)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Visibility, contentDescription = null, tint = P.Ink.copy(alpha = a), modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text("Live", color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

// ---------- Working indicator ----------

/** The run's steps as they happen, so you can watch Kiki work instead of guessing. */
@Composable
private fun LiveSteps(steps: List<StepLogUi>, label: String) {
    Column(
        Modifier
            .fillMaxWidth(0.9f)
            .background(K.Surface, RoundedCornerShape(Sp.radius))
            .border(1.dp, P.HairlineInk, RoundedCornerShape(Sp.radius))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiveDot()
            Spacer(Modifier.width(8.dp))
            Text(label, color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.weight(1f))
            Text("${steps.size} ${if (steps.size == 1) "step" else "steps"}", color = K.TextLo, fontFamily = Sans, fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
        steps.takeLast(6).forEach { s ->
            Row(
                Modifier.padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .background(if (s.tier == NanoBrain.Tier.ON_DEVICE) P.Lavender else P.Sage, CircleShape),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    s.action.replace('_', ' '),
                    color = P.Ink,
                    fontFamily = Sans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (s.detail.isBlank()) s.tier.name.lowercase().replace('_', ' ') else s.detail.take(24),
                    color = K.TextLo,
                    fontFamily = Sans,
                    fontSize = 12.sp,
                )
            }
        }
    }
}


@Composable
private fun WorkingIndicator(label: String) {
    val transition = rememberInfiniteTransition(label = "work")
    val alphas = List(3) { i ->
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(650, delayMillis = i * 170, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dot$i",
        )
    }
    Row(
        Modifier
            .background(K.Surface, RoundedCornerShape(Sp.radius))
            .padding(horizontal = Sp.bubbleH, vertical = Sp.bubbleV),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        alphas.forEach {
            Box(
                Modifier
                    .padding(end = 5.dp)
                    .size(7.dp)
                    .background(P.Ink.copy(alpha = it.value), CircleShape),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(label, color = K.TextLo, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 15.sp)
    }
}

// ---------- Setup / about sheet ----------

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SetupSheet(
    onDeviceReady: Boolean,
    phoneConnected: Boolean,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onRoutines: () -> Unit = {},
) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = P.Paper,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text("Setup", color = P.Ink, fontFamily = Serif, fontSize = 32.sp)
            Spacer(Modifier.height(18.dp))

            SetupRow(
                "Offline",
                if (onDeviceReady) "Works without internet on this phone." else "Not supported on this phone.",
                Icons.Outlined.AirplanemodeActive,
                if (onDeviceReady) P.Lavender else P.Line,
            )
            SetupRow(
                "Phone control",
                if (phoneConnected) "On. Kiki can use your apps." else "Off. Tap Connect to turn it on.",
                Icons.Outlined.TouchApp,
                if (phoneConnected) P.Sage else P.Peach,
            )
            SetupRow("Cloud", "Handles bigger tasks.", Icons.Outlined.Cloud, P.Sage)
            Box(Modifier.tap(onClick = onRoutines)) {
                SetupRow("Routines", "Tasks Kiki runs on a schedule.", Icons.Outlined.Schedule, P.Butter)
            }

            Spacer(Modifier.height(20.dp))
            Text(
                "Clear chat history",
                color = P.Ink,
                fontFamily = Sans,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                modifier = Modifier.tap(onClick = onClear).padding(vertical = 12.dp),
            )
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SetupRow(title: String, body: String, icon: ImageVector, tint: Color) {
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(P.Line))
        Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(36.dp).background(tint, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = P.Ink, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, color = P.Ink, fontFamily = Sans, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(body, color = P.InkSoft, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
    }
}

// ---------- Brain toggle: on-device Nano vs cloud Gemini ----------

@Composable
private fun BrainToggle(
    mode: BrainMode,
    onDeviceReady: Boolean,
    onPick: (BrainMode) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Sp.gutter, vertical = 2.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .background(K.Surface, K.rFull)
                .border(1.dp, P.Line, K.rFull)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrainSegment(
                label = "Local",
                selected = mode == BrainMode.LOCAL,
                enabled = onDeviceReady,
                tint = P.Lavender,
                onClick = { onPick(BrainMode.LOCAL) },
            )
            BrainSegment(
                label = "Cloud",
                selected = mode == BrainMode.CLOUD,
                enabled = true,
                tint = P.Sage,
                onClick = { onPick(BrainMode.CLOUD) },
            )
        }
    }
    if (!onDeviceReady) {
        Row(
            Modifier.fillMaxWidth().padding(top = 3.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                "No on-device model on this phone",
                color = K.TextLo,
                fontFamily = Sans,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun BrainSegment(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
) {
    Text(
        label,
        color = if (enabled) P.Ink else K.TextLo,
        fontFamily = Sans,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = Modifier
            .background(if (selected) tint else Color.Transparent, K.rFull)
            .tap(enabled = enabled && !selected, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    )
}

// ---------- Input: one pill, like Muse ----------

@Composable
private fun InputBar(
    input: String,
    onChange: (String) -> Unit,
    vm: ChatViewModel,
    busy: Boolean,
    phoneConnected: Boolean,
) {
    val canSend = input.isNotBlank() && !busy
    Row(
        Modifier
            .padding(start = Sp.gutter, end = Sp.gutter, top = 8.dp, bottom = 14.dp)
            .fillMaxWidth()
            .height(56.dp)
            .background(K.Surface, K.rFull)
            .border(1.dp, P.Line, K.rFull)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: summarize the current screen
        Box(
            Modifier
                .size(44.dp)
                .tap(enabled = !busy && phoneConnected) { vm.summarizeScreen() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Visibility,
                contentDescription = "Summarize screen",
                tint = if (!busy && phoneConnected) P.Ink else K.TextLo,
            )
        }
        Box(Modifier.weight(1f).padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
            if (input.isEmpty()) {
                Text("Message Kiki", color = K.TextLo, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 17.sp)
            }
            BasicTextField(
                value = input,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 17.sp),
                cursorBrush = SolidColor(P.Ink),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Box(
            Modifier
                .size(44.dp)
                .background(if (canSend) P.Ink else Color.Transparent, CircleShape)
                .tap(enabled = canSend) {
                    vm.sendTask(input)
                    onChange("")
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.ArrowUpward,
                contentDescription = "Send",
                tint = if (canSend) P.Paper else K.TextLo,
            )
        }
    }
}
