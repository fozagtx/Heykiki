package com.heykiki.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.heykiki.brain.NanoBrain

@Composable
fun ChatApp(vm: ChatViewModel = viewModel()) {
    val messages by vm.messages.collectAsState()
    val busy by vm.busy.collectAsState()
    val onDeviceReady by vm.onDeviceReady.collectAsState()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("heykiki", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFF5CF2C7))
                        Text(
                            if (onDeviceReady) "✦ Gemini Nano ready — works offline" else "☁ cloud-only device",
                            fontSize = 12.sp,
                            color = Color(0xFF9BA1AD),
                        )
                    }
                    Button(
                        onClick = { vm.enableA11y() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (vm.a11yEnabled()) Color(0xFF1E5631) else Color(0xFFB86C2F),
                        ),
                    ) {
                        Text(if (vm.a11yEnabled()) "phone ✓" else "enable phone")
                    }
                }

                // Messages
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(messages) { msg -> MessageBubble(msg) }
                }

                if (busy) {
                    Text("kiki is working…", fontSize = 12.sp, color = Color(0xFF9BA1AD), modifier = Modifier.padding(4.dp))
                }

                // Quick actions
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    Button(
                        onClick = { vm.summarizeScreen() },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF123528)),
                    ) { Text("✦ Summarize screen", color = Color(0xFF5CF2C7)) }
                }

                // Input
                Row(modifier = Modifier.fillMaxWidth().imePadding(), verticalAlignment = Alignment.Bottom) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("tell kiki what to do…") },
                    )
                    Button(
                        onClick = {
                            vm.sendTask(input)
                            input = ""
                        },
                        enabled = !busy && input.isNotBlank(),
                        modifier = Modifier.padding(start = 8.dp),
                    ) { Text("go") }
                }
            }
        }
    }
}

@Composable
fun MessageBubble(msg: KikiMessage) {
    Column(horizontalAlignment = if (msg.fromUser) Alignment.End else Alignment.Start) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(
                    when {
                        msg.fromUser -> Color(0xFF1B2440)
                        msg.tier == NanoBrain.Tier.ON_DEVICE -> Color(0xFF123528)
                        else -> Color(0xFF191B21)
                    },
                    RoundedCornerShape(14.dp),
                )
                .padding(12.dp),
        ) {
            Text(msg.text, color = Color(0xFFE8EAED), fontSize = 15.sp)
        }
        msg.tier?.let {
            Text(
                if (it == NanoBrain.Tier.ON_DEVICE) "✦ ran on-device · free · private" else "☁ ran in cloud",
                fontSize = 10.sp,
                color = if (it == NanoBrain.Tier.ON_DEVICE) Color(0xFF5CF2C7) else Color(0xFF9BA1AD),
                modifier = Modifier.padding(start = 6.dp, top = 2.dp),
            )
        }
        if (msg.steps.isNotEmpty()) {
            Text(
                "steps: " + msg.steps.joinToString(" → ") { s ->
                    s.action + (if (s.tier == NanoBrain.Tier.ON_DEVICE) " ✦" else " ☁")
                },
                fontSize = 10.sp,
                color = Color(0xFF6B7280),
                modifier = Modifier.padding(start = 6.dp, top = 2.dp),
            )
        }
    }
}
