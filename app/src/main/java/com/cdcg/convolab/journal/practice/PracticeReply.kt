package com.cdcg.convolab.journal.practice

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.sin

private enum class ReplyPhase { Waiting, Typing, Pause, Restart, Message }

@Composable
internal fun LiveTutorReply(
    state: PracticeState, exchange: PracticeExchange, rows: List<PracticeRow>, viewportTop: Float
) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(exchange) { exchange.arrive() }
    FollowReply(exchange) { entrance.value }
    if (!exchange.arrived) return
    val reply = exchange.tutor(rows)
    val canReply = reactionLeadElapsed(exchange, exchange.approved(rows))
    if (reply == null && !state.busy) {
        // Final approval without a note has no follow-up to type.
        if (canReply) SideEffect { exchange.complete = true }
        return
    }
    val phase = rememberReplyPhase(exchange.answering, canReply, reply != null)
    if (phase == ReplyPhase.Waiting) return
    val message = phase == ReplyPhase.Message
    LaunchedEffect(message) {
        exchange.startFollowingReply()
        entrance.snapTo(0f)
        entrance.animateTo(1f, tween(BUBBLE_MS, easing = LinearEasing))
    }
    val padding = with(LocalDensity.current) { 86.dp.roundToPx() }
    val location = Modifier.onGloballyPositioned { exchange.locate(it, viewportTop, padding) }
    val portrait = if (message) Modifier else Modifier.portraitEntrance { entrance.value }
    PracticeBubbleRow(state.portraits, false, location, portrait) {
        if (message) TutorMessage(requireNotNull(reply), state.busy, exchange)
        else TutorTyping(phase)
    }
}

@Composable
private fun reactionLeadElapsed(exchange: PracticeExchange, approved: Boolean): Boolean {
    LaunchedEffect(exchange) {
        if (exchange.answering) waitForBeat(REACTION_MS)
        exchange.badgeReady = true
    }
    val showing = approved && exchange.badgeReady
    var elapsed by remember { mutableStateOf(false) }
    LaunchedEffect(showing) {
        if (showing) {
            waitForBeat(REACTION_LEAD_MS)
            elapsed = true
        }
    }
    return !approved || elapsed
}

@Composable
private fun rememberReplyPhase(answering: Boolean, canReply: Boolean, ready: Boolean): ReplyPhase {
    val allowed by rememberUpdatedState(canReply)
    val received by rememberUpdatedState(ready)
    var phase by remember { mutableStateOf(ReplyPhase.Waiting) }
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (answering) waitForBeat(CHECK_GRADE_MS)
        snapshotFlow { allowed }.first { it }
        phase = ReplyPhase.Typing
        waitForBeat(TYPING_MS)
        finished = true
        if (!received) {
            phase = ReplyPhase.Pause
            waitForBeat(RETHINK_MS)
            if (!received) phase = ReplyPhase.Restart
        }
    }
    // A reply can arrive during the pause. Reveal it immediately, even while
    // the timer is sleeping, and never replay typing for a late question.
    if (!finished) return phase
    return if (ready && canReply) ReplyPhase.Message else phase
}

@Composable
private fun TutorMessage(row: PracticeRow, busy: Boolean, exchange: PracticeExchange) {
    var settled by remember { mutableStateOf(false) }
    TutorResponse(typing = false, onShown = { settled = true }) {
        TranscriptText(row)
        if (row.noteOnly && busy) TypingDots()
    }
    if (settled && !busy) SideEffect { exchange.complete = true }
}

@Composable
private fun TutorTyping(phase: ReplyPhase) {
    // Erase only the bubble, keeping its space and the portrait steady.
    val fade = remember(phase) { Animatable(1f) }
    if (phase == ReplyPhase.Pause) LaunchedEffect(fade) {
        fade.animateTo(0f, tween(ERASE_MS, easing = EaseIn))
    }
    val erased by remember(fade) { derivedStateOf { fade.value == 0f } }
    val edge = bubbleEdge(learner = false)
    Box(Modifier.size(86.dp, 68.dp).graphicsLayer {
        compositingStrategy = CompositingStrategy.ModulateAlpha
        alpha = fade.value
        transformOrigin = TransformOrigin(edge, .5f)
        scaleX = .94f + .06f * alpha
        scaleY = scaleX
    }) {
        if (!erased) TutorResponse(typing = true) {}
    }
}

@Composable
internal fun TutorResponse(
    typing: Boolean, animate: Boolean = true, onShown: () -> Unit = {}, content: @Composable () -> Unit
) {
    val progress = remember(typing) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(typing) {
        if (animate) progress.animateTo(1f, tween(BUBBLE_MS, easing = LinearEasing))
        onShown()
    }
    val bubble = Modifier.bubbleEntrance(learner = false) { progress.value }.speechBubble(learner = false)
    if (typing) Box(bubble) { TypingDots() }
    else Column(bubble.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { content() }
}

@Composable
private fun TypingDots() {
    val cycle = rememberInfiniteTransition(label = "Tutor typing")
    val time by cycle.animateFloat(0f, 1400f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "Dot bounce")
    Canvas(Modifier.size(86.dp, 68.dp).testTag("practice-typing")) {
        repeat(3) { index ->
            val phase = ((time - index * 173f) / 644f).coerceIn(0f, 1f)
            val x = center.x + (index - 1) * 14.dp.toPx()
            val lift = sin(phase * PI).toFloat()
            val y = center.y - lift * 5.dp.toPx()
            drawCircle(Color(0xFF7499C2), 3.5.dp.toPx(), Offset(x, y), alpha = .58f + .42f * lift)
        }
    }
}
