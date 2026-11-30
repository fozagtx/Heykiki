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
 * No mouth, no outline; mood shows only through the eyes and body motion.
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
fun KikiAvatar(mood: Mood, size: Dp = 64.dp, background: Color = P.Ink) {
    Box(
        Modifier
            .size(size)
            .background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Mascot(mood, size * 0.8f)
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
        val shadowW = (24f + lift * 1.2f).coerceAtLeast(14f)
        drawOval(
            P.Lavender.copy(alpha = 0.18f),
            topLeft = Offset((46f - shadowW) * u, 93.4f * u),
            size = Size(shadowW * 2f * u, 3.2f * u),
        )

        translate(top = lift * u) {
            rotate(tilt, pivot = Offset(46f * u, 55f * u)) {
                drawPath(kikiPath(u), P.Lavender)
                drawEyes(mood, u, wave, blink)
            }
        }
    }
}

/** Rounded pointer silhouette (0..100 box, scaled by [u]). Same path as kiki-shape.json. */
private fun kikiPath(u: Float): Path = Path().apply {
    moveTo(24.71f * u, 12.72f * u)
    quadraticBezierTo(16f * u, 6f * u, 16f * u, 17f * u)
    lineTo(16f * u, 72f * u)
    quadraticBezierTo(16f * u, 82f * u, 24.19f * u, 76.27f * u)
    lineTo(30.27f * u, 72.01f * u)
    quadraticBezierTo(36f * u, 68f * u, 38.82f * u, 74.41f * u)
    lineTo(44.18f * u, 86.59f * u)
    quadraticBezierTo(47f * u, 93f * u, 53.52f * u, 90.46f * u)
    lineTo(58.48f * u, 88.54f * u)
    quadraticBezierTo(65f * u, 86f * u, 62.21f * u, 79.58f * u)
    lineTo(57.39f * u, 68.5f * u)
    quadraticBezierTo(55f * u, 63f * u, 60.97f * u, 62.42f * u)
    lineTo(75.05f * u, 61.06f * u)
    quadraticBezierTo(86f * u, 60f * u, 77.29f * u, 53.28f * u)
    close()
}

// Eye placement: centre x 36, y 45, spacing 14, pill 4.6 x 11
private const val EYE_X = 36f
private const val EYE_Y = 45f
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

/** Turns a sine into a glance that holds at each side: snappy move, short dwell. */
private fun glance(w: Float): Float = (w * 1.6f).coerceIn(-1f, 1f)
