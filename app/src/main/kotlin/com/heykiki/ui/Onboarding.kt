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
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
    var visible by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(700, easing = EaseOutStrong), label = "a")

    LaunchedEffect(Unit) {
        visible = true
        delay(1600)
        onFinish()
    }

    Box(Modifier.fillMaxSize().background(P.Paper), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(alpha)) {
            KikiMark(72.dp)
            Spacer(Modifier.height(20.dp))
            Text("heykiki", color = P.Ink, fontFamily = Serif, fontSize = 44.sp)
        }
    }
}

// ---------- Onboarding ----------

private data class Page(val title: String, val body: String, val art: @Composable () -> Unit)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Onboarding(onFinish: () -> Unit) {
    val pages = listOf(
        Page(
            "Works without internet.",
            "Turn on airplane mode. Kiki still reads your screen and tells you what's on it.",
        ) { OfflineArt() },
        Page(
            "Stays on your phone.",
            "Reading and summarizing your screen happens on the phone. It's free and private.",
        ) { PrivateArt() },
        Page(
            "Does it for you.",
            "Tell Kiki what you want. It taps, types and scrolls in your apps. Harder tasks use the cloud, and Kiki says when.",
        ) { AppsArt() },
    )
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.size - 1

    Column(
        Modifier
            .fillMaxSize()
            .background(P.Paper)
            .systemBarsPadding()
            .padding(horizontal = 28.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        Logo()

        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { i ->
            val p = pages[i]
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                p.art()
                Spacer(Modifier.height(36.dp))
                Text(p.title, color = P.Ink, fontFamily = Serif, fontSize = 46.sp, lineHeight = 50.sp)
                Spacer(Modifier.height(16.dp))
                Text(p.body, color = P.InkSoft, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp)
            }
        }

        // Footer: hairline, quiet text left, round ink arrow right
        Box(Modifier.fillMaxWidth().height(1.dp).background(P.Line))
        Row(
            Modifier.fillMaxWidth().padding(vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (last) "Get started" else "Skip",
                color = P.Ink,
                fontFamily = Sans,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f).clickable(onClick = onFinish).padding(vertical = 12.dp),
            )
            Box(
                Modifier
                    .size(52.dp)
                    .pressScale()
                    .background(P.Ink, CircleShape)
                    .clickable {
                        if (last) onFinish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.ArrowForward, contentDescription = if (last) "Get started" else "Next", tint = P.Paper)
            }
        }
    }
}

// ---------- Page art ----------

@Composable
private fun Pill(text: String, color: Color) {
    Text(
        text,
        color = P.Ink,
        fontFamily = Sans,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = Modifier.background(color, RoundedCornerShape(999.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun Dot(color: Color, icon: ImageVector, size: Dp = 84.dp) {
    Box(Modifier.size(size).background(color, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = P.Ink, modifier = Modifier.size(size * 0.38f))
    }
}

@Composable
private fun OfflineArt() {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill("Offline", P.Lavender)
            Spacer(Modifier.width(10.dp))
            Text("Airplane mode on", color = P.InkSoft, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        }
        Spacer(Modifier.height(28.dp))
        Dot(P.Lavender, Icons.Outlined.AirplanemodeActive, 120.dp)
    }
}

@Composable
private fun PrivateArt() {
    // Arch shapes, like a doorway: phone stays inside
    Box(Modifier.size(width = 180.dp, height = 200.dp)) {
        Box(
            Modifier
                .size(width = 150.dp, height = 190.dp)
                .background(P.Sage, RoundedCornerShape(topStart = 75.dp, topEnd = 75.dp)),
        )
        Box(
            Modifier
                .offset(x = 30.dp, y = 50.dp)
                .size(width = 120.dp, height = 150.dp)
                .background(P.Forest, RoundedCornerShape(topStart = 60.dp, topEnd = 60.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = P.Paper, modifier = Modifier.size(44.dp))
        }
    }
}

@Composable
private fun AppsArt() {
    Column(verticalArrangement = Arrangement.spacedBy((-6).dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
            Dot(P.Forest, Icons.Outlined.ChatBubbleOutline)
            Dot(P.Butter, Icons.Outlined.Map)
            Dot(P.Lavender, Icons.Outlined.PhotoCamera)
        }
        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
            Dot(P.Sage, Icons.Outlined.Call)
            Dot(P.Peach, Icons.Outlined.MusicNote)
        }
    }
}
