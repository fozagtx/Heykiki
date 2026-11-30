package com.heykiki.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Kiki, the mascot: a round lavender buddy with the heykiki pointer as an antenna.
 * Its face and motion follow what the agent is doing:
 *  IDLE     gentle bob, blinks now and then
 *  THINKING eyes look up, three dots float above
 *  READING  eyes scan left to right
 *  ACTING   antenna pointer taps down, a ripple spreads
 *  DONE     happy closed eyes, a little bounce
 *  ERROR    flat eyes, small frown
 */
@Composable
fun KikiAvatar(mood: Mood, size: Dp = 64.dp, background: Color = P.Ink) {
    Box(
        Modifier
            .size(size)
            .background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Mascot(mood, size)
    }
}

@Composable
fun Mascot(mood: Mood, size: Dp) {
    val t = rememberInfiniteTransition(label = "kiki")
    // 0..1 looping clock for bobbing / scanning / tapping
    val loop by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            tween(
                when (mood) {
                    Mood.ACTING -> 700
                    Mood.READING -> 1600
                    Mood.DONE -> 900
                    else -> 2400
                },
                easing = LinearEasing,
            ),
        ),
        label = "loop",
    )
    // Blink: eyes open most of the time, a quick close every ~3.5s
    val blink by t.animateFloat(
        1f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 3500
                1f at 0
                1f at 3200
                0.1f at 3300
                1f at 3420
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "blink",
    )

    Canvas(Modifier.size(size)) {
        val u = this.size.minDimension / 100f
        val wave = sin(loop * 2 * PI).toFloat()

        val bob = when (mood) {
            Mood.IDLE, Mood.THINKING, Mood.READING -> wave * 2f * u
            Mood.DONE -> -kotlin.math.abs(wave) * 5f * u
            Mood.ACTING -> 0f
            Mood.ERROR -> 0f
        }

        translate(top = bob) {
            // Antenna stem + pointer tip (taps down when acting)
            val tap = if (mood == Mood.ACTING) kotlin.math.max(0f, wave) * 5f * u else 0f
            drawLine(P.Lavender, Offset(50 * u, 34 * u), Offset(50 * u, (22 * u) + tap), strokeWidth = 3f * u, cap = StrokeCap.Round)
            pointer(Offset(47 * u, 6 * u + tap), 0.9f * u)

            // Tap ripple
            if (mood == Mood.ACTING) {
                drawCircle(
                    P.Peach.copy(alpha = (1f - loop) * 0.8f),
                    radius = (6 + loop * 14) * u,
                    center = Offset(54 * u, 22 * u),
                    style = Stroke(2f * u),
                )
            }

            // Body
            drawOval(P.Lavender, topLeft = Offset(20 * u, 32 * u), size = Size(60 * u, 54 * u))

            // Cheeks
            drawCircle(P.Peach.copy(alpha = 0.75f), 4.5f * u, Offset(32 * u, 66 * u))
            drawCircle(P.Peach.copy(alpha = 0.75f), 4.5f * u, Offset(68 * u, 66 * u))

            // Eyes
            val look = when (mood) {
                Mood.READING -> Offset(wave * 5f * u, 1f * u)
                Mood.THINKING -> Offset(3f * u, -4f * u)
                else -> Offset.Zero
            }
            when (mood) {
                Mood.DONE -> {
                    happyEye(Offset(40 * u, 58 * u), u)
                    happyEye(Offset(60 * u, 58 * u), u)
                }
                Mood.ERROR -> {
                    drawLine(P.Ink, Offset(35 * u, 58 * u), Offset(45 * u, 58 * u), 3f * u, StrokeCap.Round)
                    drawLine(P.Ink, Offset(55 * u, 58 * u), Offset(65 * u, 58 * u), 3f * u, StrokeCap.Round)
                }
                else -> {
                    val open = if (mood == Mood.ACTING) 0.75f else blink
                    eye(Offset(40 * u, 57 * u) + look, u, open)
                    eye(Offset(60 * u, 57 * u) + look, u, open)
                }
            }

            // Mouth
            val mouth = Path()
            when (mood) {
                Mood.ERROR -> {
                    mouth.moveTo(44 * u, 73 * u); mouth.quadraticBezierTo(50 * u, 68 * u, 56 * u, 73 * u)
                    drawPath(mouth, P.Ink, style = Stroke(2.5f * u, cap = StrokeCap.Round))
                }
                Mood.THINKING, Mood.READING ->
                    drawCircle(P.Ink, 2.2f * u, Offset(50 * u, 70 * u))
                else -> {
                    mouth.moveTo(44 * u, 68 * u); mouth.quadraticBezierTo(50 * u, 74 * u, 56 * u, 68 * u)
                    drawPath(mouth, P.Ink, style = Stroke(2.5f * u, cap = StrokeCap.Round))
                }
            }

            // Thinking dots
            if (mood == Mood.THINKING) {
                repeat(3) { i ->
                    val a = ((loop * 3 - i).mod(3f)).let { if (it < 1f) it else 0f }
                    drawCircle(P.Butter.copy(alpha = 0.4f + a * 0.6f), 3f * u, Offset((70 + i * 8) * u, (30 - i * 6) * u))
                }
            }
        }
    }
}

private fun DrawScope.eye(c: Offset, u: Float, open: Float) {
    val w = 7f * u
    val h = 10f * u * open
    drawOval(P.Ink, topLeft = Offset(c.x - w / 2, c.y - h / 2), size = Size(w, h))
    if (open > 0.5f) drawCircle(Color.White, 1.6f * u, Offset(c.x + 1.2f * u, c.y - 2f * u))
}

private fun DrawScope.happyEye(c: Offset, u: Float) {
    val p = Path().apply {
        moveTo(c.x - 5 * u, c.y + 2 * u)
        quadraticBezierTo(c.x, c.y - 5 * u, c.x + 5 * u, c.y + 2 * u)
    }
    drawPath(p, P.Ink, style = Stroke(3f * u, cap = StrokeCap.Round))
}

/** The heykiki pointer, drawn at [origin] with scale [s] (24-unit grid). */
private fun DrawScope.pointer(origin: Offset, s: Float) {
    val pts = listOf(5f to 3f, 5f to 19.5f, 9.4f to 15.3f, 12.2f to 21.4f, 15.2f to 20f, 12.4f to 14f, 18.5f to 13.6f)
    val path = Path().apply {
        pts.forEachIndexed { i, (x, y) ->
            val px = origin.x + (x - 5f) * s
            val py = origin.y + (y - 3f) * s
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    drawPath(path, P.Butter)
    drawPath(path, P.Ink, style = Stroke(1.6f * s, join = StrokeJoin.Round))
}
