package com.heykiki.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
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

// ---------- Design tokens ----------

private val Bg = Color(0xFF0B0C10)
private val Card = Color(0xFF15171E)
private val CardHi = Color(0xFF1B1E27)
private val Line = Color(0xFF262933)
private val TextHi = Color(0xFFEEF1F6)
private val TextLo = Color(0xFF8A90A0)
private val Mint = Color(0xFF5CF2C7)
private val MintDim = Color(0xFF2E6B5B)
private val Amber = Color(0xFFFFB86C)

private val BubbleUser = Color(0xFF1C2440)
private val BubbleKiki = Card
private val BubbleNano = Color(0xFF0F2019)

private fun tierColor(tier: NanoBrain.Tier) = if (tier == NanoBrain.Tier.ON_DEVICE) Mint else TextLo

@Composable
fun ChatApp(vm: ChatViewModel = viewModel()) {
    val messages by vm.messages.collectAsState()
    val busy by vm.busy.collectAsState()
    val onDeviceReady by vm.onDeviceReady.collectAsState()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, busy) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Bg,
            surface = Bg,
            primary = Mint,
            onPrimary = Color.Black,
        ),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding(),
            ) {
                Header(onDeviceReady, vm)
                Spacer(Modifier.height(4.dp))

                if (messages.isEmpty()) {
                    EmptyState(Modifier.weight(1f), onSuggest = { input = it })
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 16.dp, vertical = 8.dp,
                        ),
                    ) {
                        items(messages) { msg -> MessageBubble(msg) }
                    }
                }

                if (busy) WorkingIndicator()
                QuickActions(vm, busy)
                InputBar(input, { input = it }, vm, busy)
            }
        }
    }
}

// ---------- Header ----------

@Composable
private fun Header(onDeviceReady: Boolean, vm: ChatViewModel) {
    val a11y = vm.a11yEnabled()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Logo mark: rounded square with K
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Brush.linearGradient(listOf(Mint, Color(0xFF2BD9F2))), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("K", color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    "heykiki",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = androidx.compose.ui.text.TextStyle(
                        brush = Brush.linearGradient(listOf(Mint, Color(0xFF2BD9F2))),
                    ),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(
                                if (onDeviceReady) Mint else TextLo,
                                CircleShape,
                            ),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (onDeviceReady) "Gemini Nano ready, works offline" else "cloud-only device",
                        fontSize = 11.sp,
                        color = TextLo,
                    )
                }
            }
        }

        // Phone-control status pill
        OutlinedButton(
            onClick = { vm.enableA11y() },
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (a11y) MintDim.copy(alpha = 0.25f) else Color.Transparent,
                contentColor = if (a11y) Mint else Amber,
            ),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier.border(
                width = 1.dp,
                color = if (a11y) MintDim else Amber.copy(alpha = 0.6f),
                shape = RoundedCornerShape(999.dp),
            ),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(if (a11y) Mint else Amber, CircleShape),
            )
            Spacer(Modifier.width(6.dp))
            Text(if (a11y) "phone connected" else "enable phone", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------- Empty state ----------

@Composable
private fun EmptyState(modifier: Modifier = Modifier, onSuggest: (String) -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(Brush.linearGradient(listOf(Mint.copy(alpha = 0.25f), Color.Transparent)), RoundedCornerShape(20.dp))
                .border(1.dp, MintDim, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("✦", color = Mint, fontSize = 28.sp)
        }
        Spacer(Modifier.height(14.dp))
        Text("Your phone's offline-first agent", color = TextHi, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Kiki reads your screen and works your apps.\nSmall steps run on-device: free, private, offline.",
            color = TextLo,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SuggestionChip("Summarize this screen") { onSuggest("Summarize this screen") }
            SuggestionChip("Open the clock app") { onSuggest("Open the clock app") }
        }
        Spacer(Modifier.height(8.dp))
        SuggestionChip("What time is it?") { onSuggest("What time is it?") }
    }
}

@Composable
private fun SuggestionChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .border(1.dp, Line, RoundedCornerShape(999.dp))
            .background(Card, RoundedCornerShape(999.dp))
            .clickableBox(onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, color = TextLo, fontSize = 13.sp)
    }
}

private fun Modifier.clickableBox(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

// ---------- Messages ----------

@Composable
fun MessageBubble(msg: KikiMessage) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (msg.fromUser) Alignment.End else Alignment.Start,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .background(
                    when {
                        msg.fromUser -> BubbleUser
                        msg.tier == NanoBrain.Tier.ON_DEVICE -> BubbleNano
                        else -> BubbleKiki
                    },
                    RoundedCornerShape(
                        topStart = if (msg.fromUser) 18.dp else 6.dp,
                        topEnd = if (msg.fromUser) 6.dp else 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 18.dp,
                    ),
                )
                .border(
                    1.dp,
                    when {
                        msg.fromUser -> Color(0xFF2B3860)
                        msg.tier == NanoBrain.Tier.ON_DEVICE -> MintDim
                        else -> Line
                    },
                    RoundedCornerShape(
                        topStart = if (msg.fromUser) 18.dp else 6.dp,
                        topEnd = if (msg.fromUser) 6.dp else 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 18.dp,
                    ),
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(msg.text, color = TextHi, fontSize = 15.sp, lineHeight = 21.sp)
        }

        msg.tier?.let {
            TierBadge(it, Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp))
        }
        if (msg.steps.isNotEmpty()) {
            StepsTrail(msg.steps)
        }
    }
}

@Composable
private fun TierBadge(tier: NanoBrain.Tier, modifier: Modifier = Modifier) {
    val color = tierColor(tier)
    Row(
        modifier = modifier
            .background(color.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (tier == NanoBrain.Tier.ON_DEVICE) "✦" else "☁", color = color, fontSize = 10.sp)
        Spacer(Modifier.width(4.dp))
        Text(
            if (tier == NanoBrain.Tier.ON_DEVICE) "on-device · free · private" else "in cloud",
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun StepsTrail(steps: List<StepLogUi>) {
    Row(
        modifier = Modifier.padding(top = 4.dp, start = 6.dp, end = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        steps.take(5).forEachIndexed { i, s ->
            val color = tierColor(s.tier)
            Row(
                modifier = Modifier
                    .background(CardHi, RoundedCornerShape(6.dp))
                    .border(0.5.dp, Line, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.action, color = TextHi, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(3.dp))
                Text(if (s.tier == NanoBrain.Tier.ON_DEVICE) "✦" else "☁", color = color, fontSize = 9.sp)
            }
            if (i < steps.size - 1) Text("→", color = Line, fontSize = 9.sp)
        }
    }
}

// ---------- Working indicator ----------

@Composable
private fun WorkingIndicator() {
    val transition = rememberInfiniteTransition(label = "dots")
    val alphas = List(3) { i ->
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(700, delayMillis = i * 180, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dot$i",
        )
    }
    Row(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        alphas.forEach {
            Box(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(6.dp)
                    .background(Mint.copy(alpha = it.value), CircleShape),
            )
        }
        Spacer(Modifier.width(4.dp))
        Text("kiki is working", color = TextLo, fontSize = 12.sp)
    }
}

// ---------- Quick actions ----------

@Composable
private fun QuickActions(vm: ChatViewModel, busy: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = { vm.summarizeScreen() },
            enabled = !busy,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = BubbleNano,
                contentColor = Mint,
                disabledContainerColor = BubbleNano.copy(alpha = 0.5f),
                disabledContentColor = Mint.copy(alpha = 0.5f),
            ),
            modifier = Modifier.border(1.dp, MintDim, RoundedCornerShape(999.dp)),
        ) { Text("✦ Summarize screen", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
    }
}

// ---------- Input ----------

@Composable
private fun InputBar(input: String, onChange: (String) -> Unit, vm: ChatViewModel, busy: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Card)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextField(
            value = input,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text("tell kiki what to do…", color = TextLo, fontSize = 14.sp) },
            textStyle = androidx.compose.ui.text.TextStyle(color = TextHi, fontSize = 15.sp),
            shape = RoundedCornerShape(16.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = CardHi,
                unfocusedContainerColor = CardHi,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = Mint,
            ),
            singleLine = true,
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(46.dp)
                .background(
                    if (input.isNotBlank() && !busy) Mint else Line,
                    CircleShape,
                )
                .clickableBox {
                    if (input.isNotBlank() && !busy) {
                        vm.sendTask(input)
                        onChange("")
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("↑", color = if (input.isNotBlank() && !busy) Color.Black else TextLo, fontSize = 22.sp, fontWeight = FontWeight.Black)
        }
    }
}
