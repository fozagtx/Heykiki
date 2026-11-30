package com.heykiki.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Onboarding collage: a 3x3 grid of tiny app scenes with Kiki in the middle.
 * Kiki's pointer glides between [targets] and taps each one, so new users can
 * watch the agent search, read, type and post before they ever start.
 *
 * Tiles (index):  0 music    1 doc       2 messages
 *                 3 search   4 KIKI      5 map
 *                 6 post     7 calendar  8 camera
 */
@Composable
fun AgentCollage(mood: Mood, targets: List<Int>, modifier: Modifier = Modifier) {
    val loop = rememberInfiniteTransition(label = "collage")
    val t by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "t")

    var active by remember { mutableIntStateOf(-1) }
    var tapping by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier.background(P.Paper)) {
        val density = LocalDensity.current
        val gap = 3.dp
        val cellW = (maxWidth - gap * 2) / 3
        val cellH = (maxHeight - gap * 2) / 3
        fun centerOf(i: Int): Offset = with(density) {
            val c = i % 3
            val r = i / 3
            Offset(((cellW + gap) * c + cellW * 0.62f).toPx(), ((cellH + gap) * r + cellH * 0.6f).toPx())
        }

        val pointer = remember { Animatable(centerOf(4), Offset.VectorConverter) }
        LaunchedEffect(targets) {
            while (true) {
                for (i in targets) {
                    pointer.animateTo(centerOf(i), tween(750, easing = EaseOutStrong))
                    active = i
                    tapping = true
                    delay(260)
                    tapping = false
                    delay(1100)
                }
            }
        }

        // Grid
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            repeat(3) { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(3) { c ->
                        val i = r * 3 + c
                        val pop by animateFloatAsState(if (active == i) 1.04f else 1f, tween(260, easing = EaseOutStrong), label = "pop$i")
                        Box(Modifier.size(cellW, cellH).scale(pop)) {
                            Tile(i, t, active == i, mood)
                        }
                    }
                }
            }
        }

        // Tap ripple + pointer on top
        val ripple by animateFloatAsState(if (tapping) 1f else 0f, tween(if (tapping) 260 else 500), label = "ripple")
        Canvas(Modifier.fillMaxSize()) {
            if (ripple > 0.01f) {
                drawCircle(
                    P.Peach.copy(alpha = (1f - ripple) * 0.9f + 0.1f),
                    radius = 10.dp.toPx() + ripple * 22.dp.toPx(),
                    center = pointer.value,
                    style = Stroke(3.dp.toPx()),
                )
            }
        }
        val tip = pointer.value
        val pressScale by animateFloatAsState(if (tapping) 0.85f else 1f, tween(160), label = "press")
        Box(
            Modifier
                .offset { IntOffset((tip.x - 6.dp.toPx()).roundToInt(), (tip.y - 4.dp.toPx()).roundToInt()) }
                .scale(pressScale),
        ) {
            KikiMark(40.dp)
        }
    }
}

// ---------- Tiles ----------

@Composable
private fun Tile(i: Int, t: Float, active: Boolean, mood: Mood) {
    when (i) {
        0 -> MusicTile(t)
        1 -> DocTile(t, active)
        2 -> MessagesTile(t, active)
        3 -> SearchTile(t, active)
        4 -> Box(Modifier.fillMaxSize().background(P.Ink), contentAlignment = Alignment.Center) {
            Mascot(mood, 108.dp)
        }
        5 -> MapTile(t)
        6 -> PostTile(active)
        7 -> CalendarTile(t)
        else -> CameraTile(active)
    }
}

private val TilePad = 10.dp
private val Card = Color(0xFFF7F8F5)

@Composable
private fun Bar(width: Float, color: Color = P.Ink.copy(alpha = 0.18f), h: Int = 6) {
    Box(Modifier.fillMaxWidth(width).height(h.dp).background(color, RoundedCornerShape(3.dp)))
}

/** Photo search: a query types itself, results fill in below. */
@Composable
private fun SearchTile(t: Float, active: Boolean) {
    val query = "beach sunsets"
    val shown = query.take(((t * 1.6f).coerceAtMost(1f) * query.length).toInt())
    Column(Modifier.fillMaxSize().background(P.Lavender).padding(TilePad)) {
        Row(
            Modifier.fillMaxWidth().height(26.dp).background(Card, RoundedCornerShape(13.dp)).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, null, tint = P.Ink, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(shown, color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
        }
        Spacer(Modifier.height(8.dp))
        val tones = listOf(P.Peach, P.Butter, P.Forest, P.Sage)
        repeat(2) { r ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(2) { c ->
                    val show = t > 0.55f + (r * 2 + c) * 0.08f || active
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .background(if (show) tones[r * 2 + c] else Card, RoundedCornerShape(6.dp)),
                    )
                }
            }
            if (r == 0) Spacer(Modifier.height(5.dp))
        }
    }
}

/** Document: a highlight sweeps along the line Kiki is reading. */
@Composable
private fun DocTile(t: Float, active: Boolean) {
    Column(Modifier.fillMaxSize().background(Card).padding(TilePad), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Bar(0.7f, P.Ink.copy(alpha = 0.75f), 8)
        val widths = listOf(1f, 0.92f, 0.97f, 0.6f, 0.9f, 0.8f)
        val reading = ((t * widths.size).toInt()).coerceIn(0, widths.size - 1)
        widths.forEachIndexed { idx, w ->
            Box(Modifier.fillMaxWidth(w).height(6.dp)) {
                Bar(1f)
                if (idx == reading) {
                    val sweep = (t * widths.size) - reading
                    Box(Modifier.fillMaxWidth(sweep.coerceIn(0.05f, 1f)).height(6.dp).background(if (active) P.Butter else P.Butter.copy(alpha = 0.8f), RoundedCornerShape(3.dp)))
                }
            }
        }
    }
}

/** Messages: a reply bubble pops in. */
@Composable
private fun MessagesTile(t: Float, active: Boolean) {
    Column(Modifier.fillMaxSize().background(P.Sage).padding(TilePad), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth(0.75f).height(18.dp).background(Card, RoundedCornerShape(9.dp)))
        Box(Modifier.fillMaxWidth(0.55f).height(18.dp).background(Card, RoundedCornerShape(9.dp)))
        if (t > 0.45f || active) {
            Box(Modifier.fillMaxWidth().padding(start = 22.dp).height(18.dp).background(P.Ink, RoundedCornerShape(9.dp)))
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().height(20.dp).background(Card, RoundedCornerShape(10.dp)))
    }
}

/** Music: a track plays. */
@Composable
private fun MusicTile(t: Float) {
    Column(Modifier.fillMaxSize().background(P.Peach).padding(TilePad), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth().background(P.Ink, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(34.dp).background(P.Lavender, CircleShape))
            Box(Modifier.size(8.dp).background(P.Ink, CircleShape))
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(5.dp).background(P.Ink.copy(alpha = 0.2f), RoundedCornerShape(3.dp))) {
            Box(Modifier.fillMaxWidth(t).height(5.dp).background(P.Ink, RoundedCornerShape(3.dp)))
        }
    }
}

/** Map: a pin drops and bounces. */
@Composable
private fun MapTile(t: Float) {
    Box(Modifier.fillMaxSize().background(P.Butter)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val road = Color.White.copy(alpha = 0.9f)
            drawLine(road, Offset(0f, h * 0.3f), Offset(w, h * 0.55f), 7.dp.toPx())
            drawLine(road, Offset(w * 0.35f, 0f), Offset(w * 0.6f, h), 7.dp.toPx())
            drawLine(road, Offset(0f, h * 0.85f), Offset(w, h * 0.75f), 4.dp.toPx())
        }
        val bounce = kotlin.math.abs(kotlin.math.sin(t * Math.PI * 2)).toFloat() * 8f
        Box(
            Modifier.align(Alignment.Center).offset(y = (-bounce).dp)
                .size(22.dp).background(P.Peach, CircleShape).border(3.dp, P.Ink, CircleShape),
        )
    }
}

/** Post composer: text, then the Post button lights up when Kiki taps it. */
@Composable
private fun PostTile(active: Boolean) {
    Column(Modifier.fillMaxSize().background(P.Forest).padding(TilePad)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().background(Card, RoundedCornerShape(10.dp)).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).background(P.Lavender, CircleShape))
                Spacer(Modifier.width(5.dp))
                Bar(0.6f, P.Ink.copy(alpha = 0.6f))
            }
            Bar(1f)
            Bar(0.8f)
        }
        Spacer(Modifier.height(7.dp))
        Text(
            "Post",
            color = P.Ink,
            fontFamily = Sans,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.End)
                .background(if (active) P.Butter else P.Sage, RoundedCornerShape(99.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

/** Calendar: one slot blinks as Kiki books it. */
@Composable
private fun CalendarTile(t: Float) {
    Column(Modifier.fillMaxSize().background(Card).padding(TilePad), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Bar(0.5f, P.Ink.copy(alpha = 0.75f), 8)
        repeat(3) { r ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(4) { c ->
                    val hit = r == 1 && c == 2
                    Box(
                        Modifier.weight(1f).fillMaxHeight().background(
                            if (hit) P.Lavender.copy(alpha = 0.4f + 0.6f * t) else P.Ink.copy(alpha = 0.08f),
                            RoundedCornerShape(5.dp),
                        ),
                    )
                }
            }
        }
    }
}

/** Camera: viewfinder and shutter. */
@Composable
private fun CameraTile(active: Boolean) {
    Column(Modifier.fillMaxSize().background(Color(0xFFF6C4A6)).padding(TilePad), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth().border(2.dp, P.Ink, RoundedCornerShape(10.dp)))
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.size(26.dp).background(if (active) P.Ink else Card, CircleShape).border(3.dp, P.Ink, CircleShape),
        )
    }
}
