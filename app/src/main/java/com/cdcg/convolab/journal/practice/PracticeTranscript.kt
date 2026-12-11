package com.cdcg.convolab.journal.practice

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.cdcg.convolab.R
import com.cdcg.convolab.ui.JournalBubbles

@Composable
internal fun PracticeTranscript(state: PracticeState, session: PracticeSession) {
    val turns = session.progress.turns
    val rows = remember(turns) { practiceRows(turns) }
    val latest = turns.lastOrNull()
    val receipt = if (latest?.isQuestion == true) turns.getOrNull(turns.lastIndex - 1) else latest
    val anchor = remember { BringIntoViewRequester() }
    LaunchedEffect(latest?.id) {
        if (receipt?.isReceipt == true) anchor.bringIntoView()
    }
    rows.forEach { row -> key(row.turn.id) {
        val target = !row.noteOnly && (row.reaction?.receiptId ?: row.turn.id) == receipt?.id
        TranscriptBubble(row, state.portraits, if (target) Modifier.bringIntoViewRequester(anchor) else Modifier)
    } }
    session.pendingText?.let { PracticeBubble(state.portraits, learner = true) { PracticeText(it, learner = true) } }
}

@Composable
internal fun TranscriptBubble(row: PracticeRow, portraits: PracticePortraits, modifier: Modifier = Modifier) {
    val turn = row.turn
    val learner = turn.role == "learner"
    val reaction: (@Composable () -> Unit)? = row.reaction?.let { { CorrectReaction(it.emoji, modifier) } }
    Box(if (reaction == null) modifier else Modifier) {
        PracticeBubble(portraits, learner, reaction) {
            row.note?.let { PracticeText(it) }
            if (!row.noteOnly) {
                if (row.note != null) HorizontalDivider(color = Color(0xFFC6D9EE))
                Column(verticalArrangement = Arrangement.spacedBy(if (row.needsCue) 4.dp else 16.dp)) {
                    if (row.needsCue) PracticeText(NEXT_CUE)
                    if (turn.text.isNotBlank()) PracticeText(turn.text, learner, turn.segments)
                    PracticeExamples(turn.blocks)
                }
            }
        }
    }
}

@Composable
private fun CorrectReaction(emoji: String, modifier: Modifier) {
    val label = stringResource(R.string.correct_reaction)
    Surface(
        modifier.padding(start = 9.dp).size(41.dp).clearAndSetSemantics {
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
