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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Shared palette (kept in sync with ChatApp.kt tokens)
private val SplashBg = Color(0xFF0B0C10)
private val Mint = Color(0xFF5CF2C7)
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
            // Flat mint K mark: one color, no glow
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .scale(scale)
                    .background(Mint, RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("K", color = Color(0xFF06231A), fontSize = 44.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "heykiki",
                color = TextHi,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            )
        }
    }
}

// ---------- Onboarding ----------

private data class Page(
    val eyebrow: String,
    val title: String,
    val accent: String,
    val body: String,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Onboarding(onFinish: () -> Unit) {
    val pages = listOf(
        Page(
            eyebrow = "Meet Kiki",
            title = "The agent\nthat's ",
            accent = "yours.",
            body = "Kiki lives on your phone, not in somebody else's cloud.",
        ),
        Page(
            eyebrow = "Private by default",
            title = "Works even\n",
            accent = "offline.",
            body = "Gemini Nano runs on your device, so Kiki still reads your screen in airplane mode.",
        ),
        Page(
            eyebrow = "Hands-free",
            title = "Taps your\n",
            accent = "apps for you.",
            body = "Kiki sees your screen and taps, types and scrolls. Every step shows where it ran.",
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
            Column(horizontalAlignment = Alignment.Start, modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    shape = K.rFull,
                    colors = ButtonDefaults.buttonColors(containerColor = K.Mint, contentColor = Color(0xFF06231A)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp)
                        .height(56.dp)
                        .pressScale(),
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
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        // Eyebrow pill
        Text(
            page.eyebrow,
            color = Mint,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp,
            modifier = Modifier
                .background(K.MintDim, K.rFull)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
        Spacer(Modifier.height(20.dp))
        // Headline with one accent phrase
        Text(
            buildAnnotatedString {
                append(page.title)
                withStyle(SpanStyle(color = Mint)) { append(page.accent) }
            },
            color = TextHi,
            fontSize = 44.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 48.sp,
            letterSpacing = (-1).sp,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            page.body,
            color = K.Text,
            fontSize = 16.sp,
            lineHeight = 24.sp,
        )
        Spacer(Modifier.height(24.dp))
    }
}
