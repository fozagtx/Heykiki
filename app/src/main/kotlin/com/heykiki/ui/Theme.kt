package com.heykiki.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.heykiki.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heykiki.brain.NanoBrain

/**
 * heykiki design tokens. One accent (mint) + grayscale. Hairlines, not borders.
 * Motion: crisp ease-out, 200-250ms, press = scale 0.97 (Emil-style).
 */

object K {
    // Surfaces: elevation by tint, never by stacked borders
    val Bg = Color(0xFF0B0C10)
    val Surface = Color(0xFF131419)
    val SurfaceHi = Color(0xFF1A1C23)
    val Hairline = Color(0x14FFFFFF)   // 8% white
    val HairlineSoft = Color(0x0DFFFFFF) // 5% white

    // Text: grayscale ramp
    val TextHi = Color(0xFFEDEFF4)
    val Text = Color(0xFFB9BEC9)
    val TextLo = Color(0xFF8A90A0)

    // The single accent
    val Mint = Color(0xFF5CF2C7)
    val MintPress = Color(0xFF46D9AF)
    val MintDim = Color(0x2E5CF2C7)    // 18% mint
    val MintLine = Color(0x525CF2C7)   // 32% mint

    // Semantic-only secondary (connectivity state)
    val Amber = Color(0xFFFFB86C)

    // Bubbles
    val BubbleUser = Color(0xFF1D2130)
    val BubbleNano = Color(0xFF12211B)
    val BubbleKiki = Surface

    // Radii scale: 12 / 16 / 22 / full
    val rSm = 12.dp
    val rMd = 16.dp
    val rLg = 22.dp
    val rFull = RoundedCornerShape(999.dp)
}

/**
 * Light "paper" palette for splash + onboarding: sage paper, ink, pastel accents.
 */
object P {
    val Paper = Color(0xFFDDE1DB)
    val Ink = Color(0xFF121212)
    val InkSoft = Color(0xFF3B3F3B)
    val Line = Color(0x33121212)
    val Lavender = Color(0xFFCDB4F2)
    val Forest = Color(0xFF4F7D57)
    val Sage = Color(0xFFA8D5B4)
    val Butter = Color(0xFFF1E676)
    val Peach = Color(0xFFEE9C6C)
}

/** Display serif (Gloock) + body sans (Manrope, variable). Both SIL OFL. */
val Serif = FontFamily(Font(R.font.gloock))

@OptIn(ExperimentalTextApi::class)
val Sans = FontFamily(
    Font(R.font.manrope, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.manrope, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.manrope, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

/** The one easing. Strong ease-out (cubic-bezier(0.23, 1, 0.32, 1)). */
val EaseOutStrong = androidx.compose.animation.core.CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

/** Press feedback: scale to 0.97 over 120ms, release springy. */
fun Modifier.pressScale(): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = if (pressed) 60 else 160, easing = EaseOutStrong),
        label = "pressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Material theme for the whole app. */
@Composable
fun KikiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = K.Bg,
            surface = K.Surface,
            primary = K.Mint,
            onPrimary = Color(0xFF0A1410),
        ),
        content = content,
    )
}

/** Tier badge: quiet pill, mint only when on-device. */
@Composable
fun TierBadge(tier: NanoBrain.Tier, modifier: Modifier = Modifier) {
    val isNano = tier == NanoBrain.Tier.ON_DEVICE
    val color = if (isNano) K.Mint else K.TextLo
    Row(
        modifier = modifier
            .background(if (isNano) K.MintDim else K.HairlineSoft, K.rFull)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(5.dp)
                .background(color, CircleShape),
        )
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(5.dp))
        androidx.compose.material3.Text(
            if (isNano) "on-device · free · private" else "in cloud",
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
        )
    }
}
