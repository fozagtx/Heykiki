package com.heykiki.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Shared palette (kept in sync with ChatApp.kt tokens)
private val SplashBg = Color(0xFF0B0C10)
private val Mint = Color(0xFF5CF2C7)
private val Aqua = Color(0xFF2BD9F2)
private val TextHi = Color(0xFFEEF1F6)
private val TextLo = Color(0xFF8A90A0)

/** Routes: splash -> onboarding (first run only) -> chat. */
@Composable
fun KikiFlow(onDone: () -> Unit, prefs: android.content.SharedPreferences) {
    var stage by remember { mutableStateOf("splash") }
    when (stage) {
        "splash" -> Splash(onFinish = {
            stage = if (prefs.getBoolean("onboarded", false)) "done" else "onboarding"
        })
        "onboarding" -> Onboarding(onFinish = {
            prefs.edit().putBoolean("onboarded", true).apply()
            stage = "done"
        })
        "done" -> {
            LaunchedEffect(Unit) { onDone() }
            Box(Modifier.fillMaxSize().background(SplashBg))
        }
    }
}

// ---------- Splash ----------

@Composable
private fun Splash(onFinish: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(900),
        label = "splashAlpha",
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.75f,
        animationSpec = tween(900),
        label = "splashScale",
    )

    LaunchedEffect(Unit) {
        visible = true
        delay(1900)
        onFinish()
    }

    Box(
        modifier = Modifier.fillMaxSize().background(SplashBg),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(alpha)) {
            // K mark with glow ring
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .scale(scale)
                    .background(Brush.linearGradient(listOf(Mint, Aqua)), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("K", color = Color.Black, fontSize = 52.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "heykiki",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = androidx.compose.ui.text.TextStyle(
                        brush = Brush.linearGradient(listOf(Mint, Aqua)),
                    ),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text("the agent you actually own", color = TextLo, fontSize = 14.sp)
        }
        // bottom dot
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 44.dp)
                .alpha(alpha)
                .size(8.dp)
                .background(Mint, CircleShape),
        )
    }
}

// ---------- Onboarding ----------

private data class Page(
    val badge: String,
    val title: String,
    val body: String,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Onboarding(onFinish: () -> Unit) {
    val pages = listOf(
        Page(
            badge = "✦",
            title = "Your Kiki.\nNot theirs.",
            body = "Not a DeepSeek wrapper. Not somebody else's cloud bot.\nKiki is your own agent and it lives on your phone.",
        ),
        Page(
            badge = "✈",
            title = "It works offline.",
            body = "Gemini Nano runs on your device. Airplane mode on?\nKiki still reads your screen, summarizes and acts.\nFree and private.",
        ),
        Page(
            badge = "⚡",
            title = "It works your apps.",
            body = "Kiki sees your screen and taps, types and scrolls for you.\nSmall steps run on-device; hard thinking goes to the cloud.\nEvery step shows which.",
        ),
    )
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(SplashBg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
        ) {
            // Skip (top right)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onFinish) {
                    Text("Skip", color = TextLo, fontSize = 14.sp)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f),
            ) { page ->
                OnboardingPage(pages[page])
            }

            // dots + Next
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(pages.size) { i ->
                        val active = pagerState.currentPage == i
                        Box(
                            modifier = Modifier
                                .size(if (active) 26.dp else 8.dp, 8.dp)
                                .background(
                                    if (active) Mint else Color(0xFF3A3E4A),
                                    RoundedCornerShape(999.dp),
                                ),
                        )
                    }
                }
                Button(
                    onClick = {
                        if (pagerState.currentPage < pages.size - 1) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else {
                            onFinish()
                        }
                    },
                    enabled = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color.Black),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 22.dp)
                        .height(54.dp),
                ) {
                    Text(
                        if (pagerState.currentPage < pages.size - 1) "Next" else "Start",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingPage(page: Page) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(Brush.linearGradient(listOf(Mint.copy(alpha = 0.22f), Color.Transparent)), RoundedCornerShape(22.dp))
                .background(Color(0xFF10231D), RoundedCornerShape(22.dp))
                .padding(1.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(page.badge, color = Mint, fontSize = 30.sp)
        }
        Spacer(Modifier.height(26.dp))
        Text(
            page.title,
            color = TextHi,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 36.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            page.body,
            color = TextLo,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(40.dp))
    }
}
