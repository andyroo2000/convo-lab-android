package com.cdcg.convolab.journal.practice

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun LiveTutorReply(
    state: PracticeState, exchange: PracticeExchange, reply: PracticeRow?, viewportTop: Float
) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(exchange) { exchange.arrive() }
    FollowReply(exchange) { entrance.value }
    if (!exchange.arrived) return
    if (reply == null && !state.busy) {
        // A final approval with no note has nothing else for the tutor to say.
        LaunchedEffect(exchange) {
            Animatable(0f).animateTo(1f, tween(420))
            exchange.complete = true
        }
        return
    }
    val ready = rememberReplyTiming(entrance, exchange.answering, reply?.turn?.kind)
    val visible by remember { derivedStateOf { entrance.value > 0f } }
    if (!visible) return
    val transition = updateTransition(if (ready) reply else null, label = "Tutor response")
    val padding = with(LocalDensity.current) { 86.dp.roundToPx() }
    Row(Modifier.fillMaxWidth().onGloballyPositioned { exchange.locate(it, viewportTop, padding) }
        .graphicsLayer { alpha = entrance.value; translationY = (1f - entrance.value) * 12.dp.toPx() },
        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        PracticePortrait(state.portraits, false)
        Box(Modifier.weight(1f)) { TutorResponse(transition, state.busy) }
    }
    if (ready && !state.busy) CompleteReply(transition, exchange)
}

@Composable
private fun CompleteReply(transition: Transition<PracticeRow?>, exchange: PracticeExchange) {
    if (transition.currentState == transition.targetState && !transition.isRunning) SideEffect { exchange.complete = true }
}

@Composable
private fun rememberReplyTiming(entrance: Animatable<Float, AnimationVector1D>, answering: Boolean, kind: String?): Boolean {
    // Start while the request is in flight. Skip the reaction beat for feedback.
    val beat = remember { Animatable(if (answering) 0f else 1f) }
    val hold = remember { Animatable(0f) }
    LaunchedEffect(Unit) { if (answering) beat.animateTo(1f, tween(420)) }
    val elapsed by remember { derivedStateOf { beat.value == 1f } }
    val enter = elapsed || kind == "feedback"
    LaunchedEffect(enter) {
        if (!enter) return@LaunchedEffect
        entrance.animateTo(1f, tween(300, easing = LinearOutSlowInEasing))
        hold.animateTo(1f, tween(780))
    }
    return remember { derivedStateOf { hold.value == 1f } }.value
}

@Composable
private fun TutorResponse(transition: Transition<PracticeRow?>, busy: Boolean) {
    transition.AnimatedContent(
        modifier = Modifier.speechBubble(learner = false).drawWithCache {
            // Fade the last few pixels of text as the lower edge expands past it.
            val edge = Brush.verticalGradient(listOf(Color.Transparent, PracticeColors.Blue),
                startY = size.height - 18.dp.toPx(), endY = size.height)
            onDrawWithContent { drawContent(); drawRect(edge) }
        },
        contentAlignment = Alignment.TopStart,
        transitionSpec = {
            // Reveal the text after its right padding fits inside the expanding outline.
            (fadeIn(tween(300, delayMillis = 220)) togetherWith fadeOut(tween(180)))
                .using(SizeTransform { _, _ -> tween(520, easing = EaseOutQuint) })
        }
    ) { row ->
        val outgoing = row != transition.targetState
        val content = if (outgoing) Modifier.clearAndSetSemantics { } else Modifier
        if (row == null) TypingDots()
        else Column(content.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val pending = remember { row.noteOnly && busy }
            TranscriptText(row)
            if (pending) TypingDots()
        }
    }
}

@Composable
private fun TypingDots() {
    val cycle = rememberInfiniteTransition(label = "Tutor typing")
    val time by cycle.animateFloat(0f, 1050f, infiniteRepeatable(tween(1050, easing = LinearEasing)), label = "Dot bounce")
    Canvas(Modifier.size(86.dp, 68.dp).testTag("practice-typing")) {
        repeat(3) { index ->
            val phase = ((time - index * 130f) / 483f).coerceIn(0f, 1f)
            val x = center.x + (index - 1) * 14.dp.toPx()
            val lift = sin(phase * PI).toFloat()
            val y = center.y - lift * 5.dp.toPx()
            drawCircle(Color(0xFF7499C2), 3.5.dp.toPx(), Offset(x, y), alpha = .58f + .42f * lift)
        }
    }
}
