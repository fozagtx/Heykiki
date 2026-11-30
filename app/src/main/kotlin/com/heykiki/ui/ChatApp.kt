package com.heykiki.ui

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    var input by remember { mutableStateOf("") }
    var showSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, busy) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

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

    KikiTheme {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding(),
            ) {
                Header(onDeviceReady, phoneConnected, vm, onOpenSheet = { showSheet = true })
                Spacer(Modifier.height(2.dp))

                if (messages.isEmpty()) {
                    EmptyState(Modifier.weight(1f)) { input = it }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        items(messages) { msg -> MessageBubble(msg) }
                    }
                }

                AnimatedVisibility(visible = busy) { WorkingIndicator() }
                QuickActions(vm, busy, phoneConnected)
                InputBar(input, { input = it }, vm, busy)
            }
        }
    }
}

// ---------- Header ----------

@Composable
private fun Header(
    onDeviceReady: Boolean,
    phoneConnected: Boolean,
    vm: ChatViewModel,
    onOpenSheet: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .pressScale()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenSheet,
                ),
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .background(Brush.linearGradient(listOf(K.Mint, Color(0xFF2BD9F2))), RoundedCornerShape(K.rSm)),
                contentAlignment = Alignment.Center,
            ) {
                Text("K", color = Color(0xFF06231A), fontSize = 19.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    "heykiki",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp,
                    color = K.TextHi,
                )
                Text(
                    when {
                        onDeviceReady -> "Nano ready · offline capable"
                        phoneConnected -> "agent connected · cloud inference"
                        else -> "cloud-only device"
                    },
                    fontSize = 11.sp,
                    color = K.TextLo,
                    letterSpacing = 0.1.sp,
                )
            }
        }

        TextButton(
            onClick = { vm.enableA11y() },
            shape = K.rFull,
            colors = ButtonDefaults.textButtonColors(
                contentColor = if (phoneConnected) K.Mint else K.Amber,
            ),
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(if (phoneConnected) K.Mint else K.Amber, CircleShape),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (phoneConnected) "phone connected" else "enable phone",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

// ---------- Empty state ----------

@Composable
private fun EmptyState(modifier: Modifier = Modifier, onSuggest: (String) -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "✦",
            color = K.Mint,
            fontSize = 40.sp,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Your phone's\noffline-first agent",
            color = K.TextHi,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 31.sp,
            letterSpacing = (-0.5).sp,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Kiki reads your screen and works your apps.\nSmall steps run on-device; hard thinking in the cloud.",
            color = K.TextLo,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CHIPS.forEach { chip -> SuggestionChip(chip) { onSuggest(chip) } }
        }
        Spacer(Modifier.height(28.dp))
        // Legend: how routing works — real product education, not decoration
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(K.Mint, CircleShape))
                Spacer(Modifier.width(5.dp))
                Text("✦ on-device", color = K.Mint, fontSize = 11.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(K.TextLo, CircleShape))
                Spacer(Modifier.width(5.dp))
                Text("☁ cloud", color = K.TextLo, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SuggestionChip(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .pressScale()
            .background(K.Surface, K.rFull)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(label, color = K.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

// ---------- Messages ----------

@Composable
fun MessageBubble(msg: KikiMessage) {
    // Entrance: fade + 10dp slide, 220ms strong ease-out, from 96% scale
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    androidx.compose.animation.AnimatedVisibility(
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
                    .widthIn(max = 308.dp)
                    .background(
                        when {
                            msg.fromUser -> K.BubbleUser
                            msg.tier == NanoBrain.Tier.ON_DEVICE -> K.BubbleNano
                            else -> K.BubbleKiki
                        },
                        RoundedCornerShape(
                            topStart = if (msg.fromUser) K.rLg else 6.dp,
                            topEnd = if (msg.fromUser) 6.dp else K.rLg,
                            bottomStart = K.rLg,
                            bottomEnd = K.rLg,
                        ),
                    )
                    .padding(horizontal = 14.dp, vertical = 11.dp),
            ) {
                Text(
                    msg.text,
                    color = if (msg.fromUser) K.TextHi else K.Text,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                )
            }
            msg.tier?.let { TierBadge(it, Modifier.padding(top = 5.dp, start = 5.dp, end = 5.dp)) }
            if (msg.steps.isNotEmpty()) StepsTrail(msg.steps)
        }
    }
}

@Composable
private fun StepsTrail(steps: List<StepLogUi>) {
    Row(
        Modifier.padding(top = 5.dp, start = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        steps.take(4).forEachIndexed { i, s ->
            val color = if (s.tier == NanoBrain.Tier.ON_DEVICE) K.Mint else K.TextLo
            Row(
                Modifier
                    .background(K.SurfaceHi, RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.action, color = K.Text, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(4.dp))
                Box(Modifier.size(4.dp).background(color, CircleShape))
            }
            if (i < steps.size - 1) Text("·", color = K.TextLo, fontSize = 10.sp)
        }
    }
}

// ---------- Working indicator ----------

@Composable
private fun WorkingIndicator() {
    val transition = rememberInfiniteTransition(label = "work")
    val alphas = List(3) { i ->
        transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(650, delayMillis = i * 170, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dot$i",
        )
    }
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        alphas.forEach {
            Box(
                Modifier
                    .padding(end = 4.dp)
                    .size(5.dp)
                    .background(K.Mint.copy(alpha = it.value), CircleShape),
            )
        }
        Spacer(Modifier.width(5.dp))
        Text("kiki is working", color = K.TextLo, fontSize = 12.sp)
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
        containerColor = K.Surface,
        shape = RoundedCornerShape(topStart = K.rLg, topEnd = K.rLg),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
            Text("kiki setup", color = K.TextHi, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp)
            Spacer(Modifier.height(14.dp))

            SetupRow(
                "✦ Gemini Nano (offline brain)",
                if (onDeviceReady) "ready · steps run free and private on this phone" else "not available on this device · cloud-only",
                if (onDeviceReady) K.Mint else K.TextLo,
            )
            Spacer(Modifier.height(10.dp))
            SetupRow(
                "⚡ Phone control",
                if (phoneConnected) "connected · kiki can see and operate apps" else "off · tap \"enable phone\" then activate Kiki Phone Control",
                if (phoneConnected) K.Mint else K.Amber,
            )
            Spacer(Modifier.height(10.dp))
            SetupRow("☁ Cloud brain", "Firebase AI Logic · plans multi-step tasks", K.TextLo)

            Spacer(Modifier.height(20.dp))
            TextButton(onClick = onClear, shape = K.rFull) {
                Text("clear chat history", color = K.TextLo, fontSize = 13.sp)
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SetupRow(title: String, body: String, dotColor: Color) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(7.dp)
                .background(dotColor, CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, color = K.TextHi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(body, color = K.TextLo, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

// ---------- Quick actions ----------

@Composable
private fun QuickActions(vm: ChatViewModel, busy: Boolean, phoneConnected: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp),
    ) {
        Button(
            onClick = { vm.summarizeScreen() },
            enabled = !busy && phoneConnected,
            shape = K.rFull,
            interactionSource = remember { MutableInteractionSource() },
            colors = ButtonDefaults.buttonColors(
                containerColor = K.MintDim,
                contentColor = K.Mint,
                disabledContainerColor = K.Surface,
                disabledContentColor = K.TextLo,
            ),
            modifier = Modifier.pressScale(),
        ) {
            Text("✦ Summarize screen", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (!phoneConnected) {
            Spacer(Modifier.width(8.dp))
            Text(
                "enable phone control first",
                color = K.TextLo,
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
    }
}

// ---------- Input ----------

@Composable
private fun InputBar(input: String, onChange: (String) -> Unit, vm: ChatViewModel, busy: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val canSend = input.isNotBlank() && !busy
        OutlinedTextField(
            value = input,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text("tell kiki what to do…", color = K.TextLo, fontSize = 14.sp) },
            shape = RoundedCornerShape(K.rMd),
            textStyle = androidx.compose.ui.text.TextStyle(color = K.TextHi, fontSize = 15.sp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = K.Surface,
                unfocusedContainerColor = K.Surface,
                focusedBorderColor = K.Hairline,
                unfocusedBorderColor = K.HairlineSoft,
                cursorColor = K.Mint,
            ),
            singleLine = true,
        )
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .pressScale()
                .size(46.dp)
                .background(if (canSend) K.Mint else K.SurfaceHi, CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = canSend,
                ) {
                    vm.sendTask(input)
                    onChange("")
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = "send",
                tint = if (canSend) Color(0xFF06231A) else K.TextLo,
            )
        }
    }
}
