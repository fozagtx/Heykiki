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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Kiki, the mascot: one soft lavender mouse-pointer silhouette with two tall pill eyes.
 * Soft gradient body with a shine, blush and a tiny mouth; mood shows in the eyes, mouth and motion.
 *  IDLE     slow float, blinks every ~3.5s
 *  THINKING eyes look up-right and narrow, slow tilt
 *  READING  eyes glance left and right
 *  ACTING   quick hop and tilt, focused (shorter) eyes
 *  DONE     happy ^ ^ eyes, a little bounce
 *  ERROR    flat bar eyes, slight droop, still
 *
 * Geometry is in a 0..100 box and matches scratchpad kiki-shape.json / docs/screenshots/mascot-moods.png.
 */
@Composable
fun KikiAvatar(mood: Mood, size: Dp = 64.dp, background: Color = Color.Transparent) {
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
    val loop by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            tween(
                when (mood) {
                    Mood.ACTING -> 650
                    Mood.DONE -> 900
                    Mood.READING -> 1800
                    Mood.THINKING -> 3200
                    else -> 2800
                },
                easing = LinearEasing,
            ),
        ),
        label = "loop",
    )
    val blink by t.animateFloat(
        1f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 3500
                1f at 0
                1f at 3250
                0.1f at 3330
                1f at 3440
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "blink",
    )

    Canvas(Modifier.size(size)) {
        val u = this.size.minDimension / 100f
        val wave = sin(loop * 2 * PI).toFloat()

        // Body offset (units) and tilt (degrees) per mood
        val lift = when (mood) {
            Mood.IDLE -> wave * 2f
            Mood.THINKING -> wave * 1f
            Mood.READING -> 0f
            Mood.ACTING -> -abs(wave) * 3f
            Mood.DONE -> -abs(wave) * 4.5f
            Mood.ERROR -> 2f
        }
        val tilt = when (mood) {
            Mood.THINKING -> -4f + wave * 2.5f
            Mood.ACTING -> wave * 5f
            Mood.ERROR -> 4f
            else -> 0f
        }

        // Soft shadow: shrinks as Kiki rises
        val shadowW = (20f + lift * 1.2f).coerceAtLeast(12f)
        drawOval(
            P.Ink.copy(alpha = 0.12f),
            topLeft = Offset((48f - shadowW) * u, 90f * u),
            size = Size(shadowW * 2f * u, 3.2f * u),
        )

        translate(top = lift * u) {
            rotate(tilt, pivot = Offset(46f * u, 50f * u)) {
                // Soft toy feel: lighter on top, deeper lavender below
                drawPath(
                    kikiPath(u),
                    Brush.verticalGradient(listOf(KikiTop, KikiBottom), startY = 12f * u, endY = 82f * u),
                )
                // Small shine on the head
                drawOval(
                    Color.White.copy(alpha = 0.55f),
                    topLeft = Offset(22f * u, 19f * u),
                    size = Size(6f * u, 9f * u),
                )
                // Blush
                if (mood != Mood.ERROR) {
                    drawOval(P.Peach.copy(alpha = 0.45f), Offset(21.5f * u, 51f * u), Size(6f * u, 3.4f * u))
                    drawOval(P.Peach.copy(alpha = 0.45f), Offset(44.5f * u, 51f * u), Size(6f * u, 3.4f * u))
                }
                drawEyes(mood, u, wave, blink)
                drawMouth(mood, u)
            }
        }
    }
}

/**
 * Rounded pointer silhouette (0..100 box, scaled by [u]): a big head with a short, small tail.
 * Built from a polygon with a corner radius per point.
 */
private val SHAPE = listOf(
    18f to 12f, 18f to 80f, 35f to 69f, 41f to 82f, 53f to 77f, 47f to 65f, 82f to 62f,
)
private val RADII = listOf(16f, 13f, 7f, 7f, 7f, 7f, 15f)

private fun kikiPath(u: Float): Path = Path().apply {
    val n = SHAPE.size
    fun pt(i: Int) = SHAPE[(i + n) % n]
    for (i in 0 until n) {
        val (px, py) = pt(i - 1); val (cx, cy) = pt(i); val (nx, ny) = pt(i + 1)
        val l1 = kotlin.math.hypot(px - cx, py - cy); val l2 = kotlin.math.hypot(nx - cx, ny - cy)
        val r = minOf(RADII[i], l1 / 2, l2 / 2)
        val ax = cx + (px - cx) / l1 * r; val ay = cy + (py - cy) / l1 * r
        val bx = cx + (nx - cx) / l2 * r; val by = cy + (ny - cy) / l2 * r
        if (i == 0) moveTo(ax * u, ay * u) else lineTo(ax * u, ay * u)
        quadraticBezierTo(cx * u, cy * u, bx * u, by * u)
    }
    close()
}

// Eye placement: centre x 36, y 45, spacing 14, pill 4.6 x 11
private const val EYE_X = 36f
private const val EYE_Y = 43f
private const val EYE_GAP = 14f
private const val EYE_W = 4.6f
private const val EYE_H = 11f

private fun DrawScope.drawEyes(mood: Mood, u: Float, wave: Float, blink: Float) {
    val xs = listOf(EYE_X - EYE_GAP / 2, EYE_X + EYE_GAP / 2)
    when (mood) {
        Mood.DONE -> xs.forEach { cx ->
            val p = Path().apply {
                moveTo((cx - 4f) * u, (EYE_Y + 2f) * u)
                quadraticBezierTo(cx * u, (EYE_Y - 6f) * u, (cx + 4f) * u, (EYE_Y + 2f) * u)
            }
            drawPath(p, P.Ink, style = Stroke(3.2f * u, cap = StrokeCap.Round))
        }
        Mood.ERROR -> xs.forEach { cx ->
            drawRoundRect(
                P.Ink,
                topLeft = Offset((cx - 4f) * u, (EYE_Y + 2f) * u),
                size = Size(8f * u, 3.4f * u),
                cornerRadius = CornerRadius(1.7f * u),
            )
        }
        else -> {
            val (dx, dy, scaleH) = when (mood) {
                Mood.THINKING -> Triple(2f, -2.5f, 0.82f)
                Mood.READING -> Triple(glance(wave) * 2.5f, 0f, 1f)
                Mood.ACTING -> Triple(0f, 0f, 0.75f)
                else -> Triple(0f, 0f, blink)
            }
            val h = EYE_H * scaleH
            xs.forEach { cx ->
                drawRoundRect(
                    P.Ink,
                    topLeft = Offset((cx + dx - EYE_W / 2) * u, (EYE_Y + dy - h / 2) * u),
                    size = Size(EYE_W * u, h * u),
                    cornerRadius = CornerRadius(EYE_W / 2 * u),
                )
            }
        }
    }
}

private val KikiTop = Color(0xFFE4D6FB)
private val KikiBottom = Color(0xFFB596EA)

/** Tiny mouth: a smile most of the time, a bigger grin when done, an "o" when thinking, a wobble on error. */
private fun DrawScope.drawMouth(mood: Mood, u: Float) {
    val cx = EYE_X
    val y = 54f
    val stroke = Stroke(2.6f * u, cap = StrokeCap.Round)
    when (mood) {
        Mood.THINKING -> drawCircle(P.Ink, 1.8f * u, Offset(cx * u, (y + 1f) * u))
        Mood.ERROR -> drawPath(
            Path().apply {
                moveTo((cx - 4f) * u, (y + 2f) * u)
                quadraticBezierTo(cx * u, (y - 1.5f) * u, (cx + 4f) * u, (y + 2f) * u)
            },
            P.Ink, style = stroke,
        )
        else -> {
            val w = if (mood == Mood.DONE) 5f else 3.5f
            val d = if (mood == Mood.DONE) 5f else 3.5f
            drawPath(
                Path().apply {
                    moveTo((cx - w) * u, y * u)
                    quadraticBezierTo(cx * u, (y + d) * u, (cx + w) * u, y * u)
                },
                P.Ink, style = stroke,
            )
        }
    }
}

/** Turns a sine into a glance that holds at each side: snappy move, short dwell. */
private fun glance(w: Float): Float = (w * 1.6f).coerceIn(-1f, 1f)
