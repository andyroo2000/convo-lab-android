package com.cdcg.convolab.journal.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cdcg.convolab.R
import com.cdcg.convolab.ui.JournalBrand

internal data class PracticeRow(val turn: PracticeTurn, val receipt: PracticeTurn? = null) {
    val awaitingReceipt get() = receipt == null && turn.role == "learner" && turn.kind == "answer"
}

private val PracticeTurn.isReceipt get() = role == "tutor" && kind == "correct"

internal fun practiceRows(turns: List<PracticeTurn>): List<PracticeRow> = buildList {
    for (turn in turns) {
        if (turn.isReceipt && lastOrNull()?.awaitingReceipt == true) {
            this[lastIndex] = last().copy(receipt = turn)
        } else {
            add(PracticeRow(turn))
        }
    }
}

@Composable
internal fun PracticeTranscript(state: PracticeState, session: PracticeSession) {
    val turns = session.progress.turns
    val rows = remember(turns) { practiceRows(turns) }
    val latest = turns.lastOrNull()
    val receipt = if (latest?.kind == "question") turns.getOrNull(turns.lastIndex - 1) else latest
    val anchor = remember { BringIntoViewRequester() }
    LaunchedEffect(latest?.id) {
        if (receipt?.isReceipt == true) anchor.bringIntoView()
    }
    rows.forEach { row -> key(row.turn.id) {
        val target = (row.receipt ?: row.turn).id == receipt?.id
        TranscriptBubble(row, state.portraits, if (target) Modifier.bringIntoViewRequester(anchor) else Modifier)
    } }
    session.pendingText?.let { PracticeBubble(state.portraits, learner = true) { PracticeText(it, learner = true) } }
}

@Composable
private fun TranscriptBubble(row: PracticeRow, portraits: PracticePortraits, modifier: Modifier) {
    val turn = row.turn
    val learner = turn.role == "learner"
    val reaction: (@Composable () -> Unit)? = if (row.receipt != null) { { CorrectReaction(modifier) } } else null
    Box(if (reaction == null) modifier else Modifier) {
        PracticeBubble(portraits, learner, reaction) {
            PracticeText(turn.text, learner, turn.segments)
            PracticeExamples(turn.blocks)
            row.receipt?.reinforcement?.takeIf { it.isNotBlank() }?.let { Reinforcement(it) }
        }
    }
}

private val ReactionInk = Color(0xFF34633D)

@Composable
private fun Reinforcement(note: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(color = PracticeColors.GreenBorder)
        Text(note, color = ReactionInk, fontFamily = JournalBrand.Serif, fontSize = 18.sp, lineHeight = 23.sp)
    }
}

@Composable
private fun CorrectReaction(modifier: Modifier) {
    Surface(
        modifier.padding(end = 12.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        color = JournalBrand.Paper,
        contentColor = ReactionInk,
        border = BorderStroke(1.dp, PracticeColors.GreenBorder),
        shape = CircleShape,
        shadowElevation = 1.dp
    ) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(painterResource(R.drawable.ic_correct_reaction), "Correct", Modifier.size(17.dp))
            Text("いいですね！", fontFamily = remember { FontFamily(Font(R.font.noto_serif_jp)) }, fontSize = 14.sp)
        }
    }
}
