package com.cdcg.convolab.journal.practice

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.cdcg.convolab.R
import com.cdcg.convolab.ui.JournalBubbles

@Composable
internal fun PracticeTranscript(
    state: PracticeState, session: PracticeSession, exchange: PracticeExchange? = null, viewportTop: Float = 0f
) {
    val turns = session.progress.turns
    val rows = remember(turns) { practiceRows(turns) }
    val reply = exchange?.tutor(rows)
    val focus = Modifier.transcriptFocus(rows, exchange)
    rows.forEach { row ->
        if (row !== reply) key(row.turn.id) {
            val fresh = exchange?.isNew(row.turn.id) == true && row.turn.role == "learner"
            val motion = if (fresh) exchange else null
            val anchor = if (row === rows.last()) focus else Modifier
            Box(anchor.outgoing(motion)) { TranscriptBubble(row, state.portraits, motion) }
        }
    }
    val pending = if (exchange == null) session.pendingText else exchange.pending(rows)
    pending?.let { text ->
        Box(Modifier.outgoing(exchange)) { PracticeBubble(state.portraits, learner = true) { PracticeText(text, learner = true) } }
    }
    if (exchange != null) key(exchange) { LiveTutorReply(state, exchange, reply, viewportTop) }
}

private fun Modifier.outgoing(exchange: PracticeExchange?): Modifier {
    if (exchange == null) return this
    return graphicsLayer {
        val fraction = exchange.outgoing.value
        translationY = (1f - fraction) * 78.dp.toPx()
        scaleX = .94f + .06f * fraction
        scaleY = scaleX
        alpha = .05f + .95f * fraction
    }
}

// Only scroll on a newly encountered row outside a live exchange. Once the
// animation hands off to the settled transcript, the turn ID is unchanged.
@Composable
private fun Modifier.transcriptFocus(rows: List<PracticeRow>, exchange: PracticeExchange?): Modifier {
    val anchor = remember { BringIntoViewRequester() }
    val last = rows.lastOrNull()
    val bounds = remember { mutableStateOf(IntSize.Zero) }
    val includeBadge = rows.getOrNull(rows.lastIndex - 1)?.reaction != null
    val above = with(LocalDensity.current) { if (includeBadge) 80.dp.toPx() else 0f }
    LaunchedEffect(last?.turn?.id) {
        if (last == null || exchange != null) return@LaunchedEffect
        withFrameNanos { }
        val size = bounds.value
        anchor.bringIntoView(Rect(0f, -above, size.width.toFloat(), size.height.toFloat()))
    }
    return bringIntoViewRequester(anchor).onSizeChanged { bounds.value = it }
}

@Composable
internal fun TranscriptBubble(row: PracticeRow, portraits: PracticePortraits, motion: PracticeExchange? = null) {
    val reaction: (@Composable () -> Unit)? = row.reaction?.let { receipt ->
        { if (motion?.arrived == false) Spacer(Modifier.size(41.dp)) else CorrectReaction(receipt.emoji, motion != null) }
    }
    PracticeBubble(portraits, row.turn.role == "learner", reaction) { TranscriptText(row) }
}

@Composable
internal fun TranscriptText(row: PracticeRow) {
    val turn = row.turn
    row.note?.let { PracticeText(it) }
    if (!row.noteOnly) {
        if (row.note != null) HorizontalDivider(color = Color(0xFFC6D9EE))
        Column(verticalArrangement = Arrangement.spacedBy(if (row.needsCue) 4.dp else 16.dp)) {
            if (row.needsCue) PracticeText(NEXT_CUE)
            if (turn.text.isNotBlank()) PracticeText(turn.text, turn.role == "learner", turn.segments)
            PracticeExamples(turn.blocks)
        }
    }
}

@Composable
private fun CorrectReaction(emoji: String, pop: Boolean) {
    val label = stringResource(R.string.correct_reaction)
    val scale = remember { Animatable(if (pop) 0.68f else 1f) }
    LaunchedEffect(Unit) {
        if (pop) scale.animateTo(1f, keyframes { durationMillis = 360; 1.08f at 234 })
    }
    Surface(
        Modifier.padding(start = 9.dp).size(41.dp).graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            alpha = ((scale.value - 0.68f) / 0.32f).coerceIn(0f, 1f)
        }.clearAndSetSemantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = label
        },
        color = PracticeColors.Blue,
        border = BorderStroke(1.dp, JournalBubbles.Reaction),
        shape = CircleShape,
        shadowElevation = 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            // The glyph is an icon inside a fixed ring, with a spoken label above.
            val density = LocalDensity.current
            Text(emoji, fontSize = with(density) { 22.dp.toSp() }, lineHeight = with(density) { 26.dp.toSp() })
        }
    }
}
