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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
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
    // Surfaces: sage paper, lighter cards
    val Bg = Color(0xFFDDE1DB)
    val Surface = Color(0xFFEEF0EC)
    val SurfaceHi = Color(0xFFE4E8E2)
    val Hairline = Color(0x26121212)
    val HairlineSoft = Color(0x14121212)

    // Text: ink ramp
    val TextHi = Color(0xFF121212)
    val Text = Color(0xFF2B2E2B)
    val TextLo = Color(0xFF6B706B)

    // Accent (forest) kept under the old names for any leftover uses
    val Mint = Color(0xFF4F7D57)
    val MintPress = Color(0xFF3F6746)
    val MintDim = Color(0xFFA8D5B4)
    val MintLine = Color(0x664F7D57)

    // Connectivity warning
    val Amber = Color(0xFFB4582A)

    // Bubbles
    val BubbleUser = Color(0xFF121212)
    val BubbleNano = Color(0xFFE7DDF8)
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
    val HairlineInk = Color(0x1A121212)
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
        colorScheme = lightColorScheme(
            background = K.Bg,
            onBackground = K.TextHi,
            surface = K.Bg,
            onSurface = K.TextHi,
            primary = P.Ink,
            onPrimary = P.Paper,
        ),
        content = content,
    )
}

/** Tier colours, same as onboarding: lavender = on your phone, sage = cloud. */
fun tierColor(tier: NanoBrain.Tier): Color =
    if (tier == NanoBrain.Tier.ON_DEVICE) P.Lavender else P.Sage

/** Tier badge: pastel pill with ink text. */
@Composable
fun TierBadge(tier: NanoBrain.Tier, modifier: Modifier = Modifier) {
    val isNano = tier == NanoBrain.Tier.ON_DEVICE
    Row(
        modifier
            .background(tierColor(tier), K.rFull)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (isNano) Icons.Outlined.PhoneAndroid else Icons.Outlined.Cloud,
            contentDescription = null,
            tint = P.Ink,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        androidx.compose.material3.Text(
            if (isNano) "On your phone" else "Cloud",
            color = P.Ink,
            fontFamily = Sans,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
