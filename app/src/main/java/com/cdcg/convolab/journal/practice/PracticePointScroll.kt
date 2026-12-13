package com.cdcg.convolab.journal.practice

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// The dots and new message grow below the retained chat. Stop at the first
// line of long notes, and hand control to the reader as soon as they drag.
@Composable
internal fun Modifier.followPoint(view: PracticePresentation, delivery: PracticeDelivery, scroll: ScrollState): Modifier {
    val point = view.state.session?.progress ?: return this
    if (point.turns.isNotEmpty() || view.state.introPoint() == null) return this
    val padding = with(LocalDensity.current) { 20.dp.roundToPx() }
    var limit by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val moving by rememberUpdatedState(!view.intro.settled)
    LaunchedEffect(scroll) {
        val follow = launch {
            withFrameNanos { }
            if (moving) scroll.animateScrollTo(minOf(limit, scroll.maxValue), tween(300))
            snapshotFlow { minOf(limit, scroll.maxValue) }.collect { target ->
                if (target > scroll.value && !scroll.isScrollInProgress) scroll.scrollTo(target)
            }
        }
        scroll.interactionSource.interactions.first { it is DragInteraction.Start }
        follow.cancel()
    }
    return onGloballyPositioned {
        limit = (scroll.value + it.positionInRoot().y - delivery.viewportTop - padding).toInt().coerceAtLeast(0)
    }
}
