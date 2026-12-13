package com.cdcg.convolab.journal.practice

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PracticePoints(
    view: PracticePresentation, progress: PracticeProgress, delivery: PracticeDelivery, scroll: ScrollState
) {
    val state = view.state
    state.history.forEachIndexed { index, point ->
        key(point.topicIndex) {
            if (index > 0) PointBridge(state.portraits, Introduction.Ready)
            PointMessages(point, state.portraits, Introduction.Ready)
            val rows = remember(point.turns) { practiceRows(point.turns) }
            rows.forEach { TranscriptBubble(it, state.portraits) }
        }
    }
    key(state.introPoint()) {
        val notes = Modifier.followPoint(view, delivery, scroll)
        if (state.history.isNotEmpty()) PointBridge(state.portraits, view.intro)
        PointMessages(progress, state.portraits, view.intro, notes)
    }
}

@Composable
private fun PointBridge(portraits: PracticePortraits, stage: Introduction) {
    IntroBubble(portraits, stage, Introduction.TypingBridge) {
        PracticeText("Nice, let’s take a look at the next point.")
    }
}

@Composable
private fun PointMessages(
    point: PracticeProgress, portraits: PracticePortraits, stage: Introduction, modifier: Modifier = Modifier
) {
    if (stage < Introduction.TypingNotes) return
    val notes = point.lesson?.teaching
    if (notes == null && stage != Introduction.TypingNotes) return
    IntroBubble(portraits, stage, Introduction.TypingNotes, modifier.testTag("practice-explanation")) {
        if (notes != null) Teaching(point, notes)
    }
    if (stage >= Introduction.TypingPrompt) {
        IntroBubble(portraits, stage, Introduction.TypingPrompt) {
            PracticeText("Does that make sense so far?")
        }
    }
}

@Composable
private fun Teaching(point: PracticeProgress, notes: PracticeTeaching) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (point.topicIds.isNotEmpty()) {
            Text("Point ${point.topicIndex + 1} of ${point.topicIds.size}", color = Color(0xFF506985), fontSize = 14.sp)
        }
        PracticeText(notes.title, heading = true)
    }
    PracticeText(notes.explanation)
    PracticeExamples(notes.examples)
}

@Composable
private fun IntroBubble(
    portraits: PracticePortraits, stage: Introduction, typing: Introduction,
    modifier: Modifier = Modifier, content: @Composable () -> Unit
) {
    PracticeBubbleRow(portraits, false, modifier) {
        TutorResponse(typing = stage == typing, animate = stage == typing || stage == typing.next, content = content)
    }
}
