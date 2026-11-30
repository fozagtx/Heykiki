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
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.ArrowForward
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.heykiki.brain.NanoBrain
import com.heykiki.screen.KikiAccessibilityService

// Suggestion chips: only capabilities that genuinely run without further setup.
private val CHIPS = listOf("Summarize this screen", "Open the clock app")

@Composable
fun ChatApp(vm: ChatViewModel = viewModel()) {
    val messages by vm.messages.collectAsState()
    val busy by vm.busy.collectAsState()
    val onDeviceReady by vm.onDeviceReady.collectAsState()
    val phoneConnected by KikiAccessibilityService.connected.collectAsState()
    val status by vm.status.collectAsState()
    val peekBitmap by vm.screenPeek.collectAsState()
    var input by remember { mutableStateOf("") }
    var showSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, busy) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    KikiTheme {
        if (showSheet) {
            SetupSheet(
                onDeviceReady = onDeviceReady,
                phoneConnected = phoneConnected,
                onDismiss = { showSheet = false },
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
                Header(status, onDeviceReady, phoneConnected, vm, onOpenSheet = { showSheet = true })
                AnimatedVisibility(visible = peekBitmap != null && status.mood != Mood.IDLE) {
                    peekBitmap?.let { ScreenPeek(it, status) }
                }

                if (messages.isEmpty()) {
                    EmptyState(Modifier.weight(1f)) { input = it }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        items(messages) { msg -> MessageBubble(msg) }
                    }
                }

                AnimatedVisibility(visible = busy) { WorkingIndicator(status.label) }
                Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(1.dp).background(P.Line))
                QuickActions(vm, busy, phoneConnected)
                InputBar(input, { input = it }, vm, busy)
            }
        }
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
        fontSize = 12.sp,
        modifier = modifier.background(color, K.rFull).padding(horizontal = 12.dp, vertical = 6.dp),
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

// ---------- Header ----------

/** Muse-style header: menu left, Kiki avatar + live status centred, phone pill right. */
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
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .size(44.dp)
                .background(K.Surface, CircleShape)
                .border(1.dp, P.Line, CircleShape)
                .tap(onClick = onOpenSheet),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Menu, contentDescription = "Setup", tint = P.Ink)
        }

        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            KikiAvatar(status.mood, 60.dp)
            Column(
                Modifier
                    .offset(y = (-8).dp)
                    .background(K.Surface, RoundedCornerShape(16.dp))
                    .border(1.dp, P.Line, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Kiki", color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    if (status.mood == Mood.IDLE) (if (onDeviceReady) "Ready · cloud + offline" else "Ready") else status.label,
                    color = P.InkSoft,
                    fontFamily = Sans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                )
            }
        }

        PastelPill(
            if (phoneConnected) "Connected" else "Connect",
            if (phoneConnected) P.Sage else P.Peach,
            Modifier.align(Alignment.CenterEnd).tap { vm.enableA11y() },
        )
    }
}

// ---------- Kiki's view ----------

/** Live thumbnail of the screen Kiki is reading or acting on. Kept on the phone. */
@Composable
private fun ScreenPeek(bitmap: android.graphics.Bitmap, status: KikiStatus) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    Row(
        Modifier
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .fillMaxWidth()
            .background(K.Surface, RoundedCornerShape(20.dp))
            .border(1.dp, P.Line, RoundedCornerShape(20.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            image,
            contentDescription = "Kiki's view of your screen",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(64.dp)
                .height(128.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(2.dp, P.Ink, RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.width(14.dp))
        Column {
            PastelPill("Kiki's view", P.Lavender)
            Spacer(Modifier.height(8.dp))
            Text(status.label, color = P.Ink, fontFamily = Serif, fontSize = 22.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                "This preview stays on your phone.",
                color = P.InkSoft,
                fontFamily = Sans,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
            )
        }
    }
}

// ---------- Empty state ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyState(modifier: Modifier = Modifier, onSuggest: (String) -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        KikiAvatar(Mood.IDLE, 96.dp, background = P.Butter)
        Spacer(Modifier.height(20.dp))
        Text("What should Kiki do?", color = P.Ink, fontFamily = Serif, fontSize = 40.sp, lineHeight = 44.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "Ask a question or give it a task. Kiki reads your screen and works your apps.",
            color = P.InkSoft,
            fontFamily = Sans,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            lineHeight = 22.sp,
        )
        Spacer(Modifier.height(24.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CHIPS.forEach { chip -> SuggestionChip(chip) { onSuggest(chip) } }
        }
    }
}

@Composable
private fun SuggestionChip(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = P.Ink,
        fontFamily = Sans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        modifier = Modifier
            .tap(onClick = onClick)
            .border(1.dp, P.Line, K.rFull)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

// ---------- Messages ----------

@Composable
fun MessageBubble(msg: KikiMessage) {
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
                    .widthIn(max = 300.dp)
                    .background(
                        when {
                            msg.fromUser -> K.BubbleUser
                            msg.tier == NanoBrain.Tier.ON_DEVICE -> K.BubbleNano
                            else -> K.BubbleKiki
                        },
                        RoundedCornerShape(
                            topStart = 22.dp,
                            topEnd = 22.dp,
                            bottomStart = if (msg.fromUser) 22.dp else 6.dp,
                            bottomEnd = if (msg.fromUser) 6.dp else 22.dp,
                        ),
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    msg.text,
                    color = if (msg.fromUser) P.Paper else P.Ink,
                    fontFamily = Sans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                )
            }
            msg.tier?.let { TierBadge(it, Modifier.padding(top = 6.dp)) }
            if (msg.steps.isNotEmpty()) StepsTrail(msg.steps)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepsTrail(steps: List<StepLogUi>) {
    FlowRow(
        Modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        steps.take(4).forEach { s ->
            Row(
                Modifier
                    .border(1.dp, P.Line, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).background(tierColor(s.tier), CircleShape))
                Spacer(Modifier.width(5.dp))
                Text(s.action, color = P.Ink, fontFamily = Sans, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

// ---------- Working indicator ----------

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
        Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        alphas.forEach {
            Box(
                Modifier
                    .padding(end = 4.dp)
                    .size(6.dp)
                    .background(P.Ink.copy(alpha = it.value), CircleShape),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(label, color = K.TextLo, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp)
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
                "Offline (Gemini Nano)",
                if (onDeviceReady) "Ready. Some steps run free and private on this phone." else "Not available on this phone. Kiki uses the cloud.",
                if (onDeviceReady) P.Lavender else P.Line,
            )
            SetupRow(
                "Phone control",
                if (phoneConnected) "On. Kiki can see and use your apps." else "Off. Tap \"Connect phone\", then turn on Kiki Phone Control.",
                if (phoneConnected) P.Sage else P.Peach,
            )
            SetupRow("Cloud (Gemini Flash)", "Plans bigger, multi-step tasks.", P.Sage)

            Spacer(Modifier.height(20.dp))
            Text(
                "Clear chat history",
                color = P.Ink,
                fontFamily = Sans,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                modifier = Modifier.tap(onClick = onClear).padding(vertical = 12.dp),
            )
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SetupRow(title: String, body: String, dotColor: Color) {
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(P.Line))
        Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.padding(top = 4.dp).size(12.dp).background(dotColor, CircleShape))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, color = P.Ink, fontFamily = Sans, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(body, color = P.InkSoft, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}

// ---------- Quick actions ----------

@Composable
private fun QuickActions(vm: ChatViewModel, busy: Boolean, phoneConnected: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val enabled = !busy && phoneConnected
        PastelPill(
            "Summarize screen",
            if (enabled) P.Lavender else P.Line,
            Modifier.tap(enabled = enabled) { vm.summarizeScreen() },
        )
        if (!phoneConnected) {
            Spacer(Modifier.width(10.dp))
            Text("Connect phone first", color = K.TextLo, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp)
        }
    }
}

// ---------- Input ----------

@Composable
private fun InputBar(input: String, onChange: (String) -> Unit, vm: ChatViewModel, busy: Boolean) {
    val canSend = input.isNotBlank() && !busy
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(52.dp)
                .background(K.Surface, K.rFull)
                .border(1.dp, P.Line, K.rFull)
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (input.isEmpty()) {
                Text("Tell Kiki what to do", color = K.TextLo, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            }
            BasicTextField(
                value = input,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 15.sp),
                cursorBrush = SolidColor(P.Ink),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .size(52.dp)
                .background(if (canSend) P.Ink else P.Line, CircleShape)
                .tap(enabled = canSend) {
                    vm.sendTask(input)
                    onChange("")
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.ArrowForward, contentDescription = "Send", tint = P.Paper)
        }
    }
}
