package com.cdcg.convolab.journal.practice

import androidx.compose.animation.core.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

internal const val BUBBLE_MS = 400
internal const val TYPING_MS = 2200
internal const val CHECK_GRADE_MS = 800
internal const val REACTION_MS = 1467
internal const val REACTION_LEAD_MS = 1133
internal const val RETHINK_MS = 1267
internal const val BADGE_POP_MS = 480
internal const val ERASE_MS = 187

// Both sides use one curve. Keep layout, portraits and scroll progress independent
// of the slight overshoot on the bubble itself.
private val popEase = CubicBezierEasing(.24f, .65f, .36f, 1f)
private val appearEase = CubicBezierEasing(.2f, .74f, .24f, 1f)
internal val scrollEase = CubicBezierEasing(.32f, 0f, .13f, 1f)
private const val PEAK = .55f

internal fun bubbleScale(progress: Float): Float =
    if (progress < PEAK) .79f + .234f * popEase.transform(progress / PEAK)
    else 1.024f - .024f * popEase.transform((progress - PEAK) / (1f - PEAK))

internal fun Modifier.portraitEntrance(progress: () -> Float) = graphicsLayer {
    alpha = appearEase.transform((progress() * BUBBLE_MS / 233f).coerceAtMost(1f))
}

@Composable
internal fun bubbleEdge(learner: Boolean): Float =
    if (learner == (LocalLayoutDirection.current == LayoutDirection.Ltr)) 1f else 0f

@Composable
internal fun Modifier.bubbleEntrance(learner: Boolean, progress: () -> Float): Modifier {
    val edge = bubbleEdge(learner)
    return graphicsLayer {
        val center = (34.dp.toPx() / size.height.coerceAtLeast(1f)).coerceAtMost(.5f)
        transformOrigin = TransformOrigin(edge, center)
        val fraction = progress()
        scaleX = bubbleScale(fraction)
        scaleY = scaleX
        // The tail extends into the gutter, beyond the layer's layout bounds.
        compositingStrategy = CompositingStrategy.ModulateAlpha
        alpha = popEase.transform((fraction / PEAK).coerceAtMost(1f))
    }
}

internal suspend fun waitForBeat(duration: Int) {
    // Use the Compose clock so disabled animations and duration scaling apply
    // to the pauses as well as to the visible parts of the exchange.
    Animatable(0f).animateTo(1f, tween(duration))
}
