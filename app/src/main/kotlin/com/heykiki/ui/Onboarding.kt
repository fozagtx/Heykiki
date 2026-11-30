package com.heykiki.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.scale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
            Box(Modifier.fillMaxSize().background(P.Paper))
        }
    }
}

// ---------- Brand ----------

/** heykiki mark: a mouse pointer, lavender fill with an ink outline. */
@Composable
fun KikiMark(size: Dp, fill: Color = P.Lavender, outline: Color = P.Ink) {
    Canvas(Modifier.size(size)) {
        val u = this.size.minDimension / 24f
        // Pointer on a 24-unit grid, centred
        val dx = (12f - 11.75f) * u
        val dy = (12f - 12.2f) * u
        fun pt(x: Float, y: Float) = Offset(x * u + dx, y * u + dy)
        val path = Path().apply {
            val pts = listOf(5f to 3f, 5f to 19.5f, 9.4f to 15.3f, 12.2f to 21.4f, 15.2f to 20f, 12.4f to 14f, 18.5f to 13.6f)
            pts.forEachIndexed { i, (x, y) -> val o = pt(x, y); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
            close()
        }
        drawPath(path, fill)
        drawPath(path, outline, style = Stroke(width = 1.7f * u, join = StrokeJoin.Round))
    }
}

@Composable
private fun Logo() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        KikiMark(22.dp)
        Spacer(Modifier.width(6.dp))
        Text("heykiki", color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

// ---------- Splash ----------

@Composable
private fun Splash(onFinish: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    val kikiIn by animateFloatAsState(if (step >= 1) 1f else 0f, tween(600, easing = EaseOutStrong), label = "kiki")
    val nameIn by animateFloatAsState(if (step >= 2) 1f else 0f, tween(500, easing = EaseOutStrong), label = "name")

    LaunchedEffect(Unit) {
        step = 1
        delay(550)
        step = 2
        delay(1300)
        onFinish()
    }

    // Big Kiki on a strong colour, name fades in underneath
    Box(Modifier.fillMaxSize().background(P.Forest), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.alpha(kikiIn).scale(0.8f + 0.2f * kikiIn)) {
                Mascot(if (step >= 2) Mood.DONE else Mood.IDLE, 176.dp)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "heykiki",
                color = P.Paper,
                fontFamily = Serif,
                fontSize = 48.sp,
                modifier = Modifier.alpha(nameIn).offset(y = ((1f - nameIn) * 12).dp),
            )
        }
    }
}

// ---------- Onboarding ----------

/** One onboarding page: copy + what the collage acts out (mascot mood, tiles the pointer taps). */
private data class Page(val title: String, val body: String, val mood: Mood, val targets: List<Int>)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Onboarding(onFinish: () -> Unit) {
    // Tiles: 0 music, 1 doc, 2 messages, 3 search, 4 Kiki, 5 map, 6 post, 7 calendar, 8 camera
    val pages = listOf(
        Page("AI you own.", "Your own agent that works your apps for you.", Mood.IDLE, listOf(3, 2, 6, 8)),
        Page("Cloud or offline.\nYou pick.", "Big tasks use the cloud. Private ones stay on your phone.", Mood.READING, listOf(1, 7, 1, 5)),
        Page("Watch it work.", "Kiki searches, reads, types and taps. You see every step.", Mood.ACTING, listOf(3, 1, 2, 6)),
        Page("Give Kiki hands.", "Android only grants phone control from system Settings. Open it, choose Kiki Phone Control, turn it on — then come back here.", Mood.ACTING, listOf(2, 6, 3)),
    )
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.size - 1
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val connected by com.heykiki.screen.KikiAccessibilityService.connected.collectAsState()
    // Coming back from Settings re-creates nothing, so poll the service state while
    // the last page is visible and light up as soon as it binds.
    var justTurnedOn by remember { mutableStateOf(false) }
    LaunchedEffect(connected, last) {
        if (connected && last) justTurnedOn = true
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(P.Paper)
            .navigationBarsPadding(),
    ) {
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { i ->
            val p = pages[i]
            Column(Modifier.fillMaxSize()) {
                // Top bar: brand badge left, Skip right (kept off the collage so nothing is covered)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier
                            .background(P.Ink, RoundedCornerShape(999.dp))
                            .padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KikiMark(20.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("heykiki", color = P.Paper, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    if (!last) {
                        Text(
                            "Skip",
                            color = P.Ink,
                            fontFamily = Sans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            modifier = Modifier.clickable(onClick = onFinish).padding(horizontal = 8.dp, vertical = 8.dp),
                        )
                    }
                }
                // Collage, edge to edge, like a photo grid
                AgentCollage(p.mood, p.targets, Modifier.fillMaxWidth().weight(0.6f))
                // Copy, centred under the collage
                Column(
                    Modifier.fillMaxWidth().weight(0.4f).padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        p.title,
                        color = P.Ink,
                        fontFamily = Serif,
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        p.body,
                        color = K.TextLo,
                        fontFamily = Sans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                        lineHeight = 23.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // Page dots
        Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(pages.size) { i ->
                Box(
                    Modifier
                        .size(if (pager.currentPage == i) 22.dp else 7.dp, 7.dp)
                        .background(if (pager.currentPage == i) P.Ink else P.Line, RoundedCornerShape(999.dp)),
                )
            }
        }

        // Full-width CTA. On the last page it becomes the permission step.
        val needsPermission = last && !connected
        if (last) {
            Text(
                if (connected) "Phone control is on — Kiki can use your apps." else "Phone control is off — Kiki can only read your screen.",
                color = if (connected) P.Forest else K.TextLo,
                fontFamily = Sans,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
            )
            if (!connected) {
                Text(
                    "If Android says \u201CRestricted setting\u201D, open App info → ⋮ → Allow restricted settings, then come back.",
                    color = K.TextLo,
                    fontFamily = Sans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 2.dp),
                )
            }
        }
        Box(
            Modifier
                .padding(start = 24.dp, end = 24.dp, top = if (last) 6.dp else 20.dp, bottom = if (needsPermission) 4.dp else 20.dp)
                .fillMaxWidth()
                .height(58.dp)
                .pressScale()
                .background(if (connected && last) P.Forest else P.Ink, RoundedCornerShape(18.dp))
                .clickable {
                    when {
                        !last -> scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                        connected -> onFinish()
                        else -> com.heykiki.screen.KikiAccessibilityService.openSettings(ctx)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                when {
                    !last -> "Next"
                    connected -> "Get started"
                    else -> "Open Accessibility settings"
                },
                color = P.Paper,
                fontFamily = Sans,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            )
        }
        if (needsPermission) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Open App info",
                    color = P.Ink,
                    fontFamily = Sans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable {
                            // Straight to heykiki's App info, where "Allow restricted settings" lives.
                            ctx.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(android.net.Uri.parse("package:${ctx.packageName}"))
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
                Text("·", color = K.TextLo, fontSize = 14.sp)
                Text(
                    "Skip for now",
                    color = K.TextLo,
                    fontFamily = Sans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable(onClick = onFinish)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}
