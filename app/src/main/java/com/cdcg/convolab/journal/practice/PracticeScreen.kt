package com.cdcg.convolab.journal.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.cdcg.convolab.journal.input.*
import com.cdcg.convolab.ui.JournalBrand

@Composable
fun PracticeScreen(state: PracticeState, controller: PracticeController) {
    val input = remember { JournalInputHost() }
    val scroll = rememberScrollState()
    val phase = state.session?.progress?.phase
    BackHandler { input.finish(); controller.page(false) }
    LifecycleStartEffect(controller) {
        controller.resume()
        onStopOrDispose { input.finish(); controller.stop() }
    }
    CompositionLocalProvider(LocalInputHost provides input) {
        Column(Modifier.fillMaxSize().background(PracticeColors.Paper).safeDrawingPadding().imePadding()) {
            Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 18.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                TextButton(onClick = { input.finish(); controller.page(false) }) { Text("← Back to Journal") }
                Text(if (phase == "complete") "Practice finished" else "Exercises", fontFamily = JournalBrand.Serif, fontSize = 34.sp, color = PracticeColors.Ink)
                if (phase != "complete" && phase != "topics") TextButton(onClick = { controller.send("finish") }, enabled = !state.busy) { Text("Finish for now") }
                PracticeLessonContent(state, controller)
                PracticeStatus(state, controller)
            }
            JournalInputFooter(compact = false) { }
        }
    }
}

@Composable
private fun PracticeLessonContent(state: PracticeState, controller: PracticeController) {
    val session = state.session ?: return
    val progress = session.progress
    if (progress.phase == "complete") { PracticeCompletion(state, controller); return }
    if (progress.phase == "topics" && progress.topicsReady) PracticeTopics(state, controller)
    if (progress.phase == "explanation") PracticeExplanation(state)
    PracticeTranscript(state, session)
    if (progress.phase in listOf("explanation", "exercise", "feedback")) PracticeActions(state, controller)
    if (state.showsComposer) PracticeComposer(state, controller)
}

@Composable
private fun PracticeCompletion(state: PracticeState, controller: PracticeController) {
    PracticeBubble(state.portraits) { PracticeText("We can stop here. You can come back whenever you’d like to practice more.") }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PracticeButton("Back to Journal") { controller.page(false) }
        PracticeButton("Practice again", enabled = !state.busy, secondary = true) { controller.send("restart") }
    }
}

@Composable
private fun PracticeExplanation(state: PracticeState) {
    val teaching = state.session?.progress?.lesson?.teaching ?: return
    Surface(color = PracticeColors.Green, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PracticeText(teaching.title); PracticeText(teaching.explanation); PracticeExamples(teaching.examples)
        }
    }
    PracticeBubble(state.portraits) { PracticeText("Does that make sense so far?") }
}

@Composable
private fun PracticeTranscript(state: PracticeState, session: PracticeSession) {
    val turns = session.progress.turns
    val latest = turns.lastOrNull()
    val receipt = if (latest?.kind == "question") turns.getOrNull(turns.lastIndex - 1) else latest
    val anchor = remember { BringIntoViewRequester() }
    LaunchedEffect(latest?.id) {
        if (receipt?.kind == "correct") anchor.bringIntoView()
    }
    turns.forEach { turn -> key(turn.id) {
        Box(if (turn.id == receipt?.id) Modifier.bringIntoViewRequester(anchor) else Modifier) {
            PracticeBubble(state.portraits, learner = turn.role == "learner") {
                PracticeText(turn.text, learner = turn.role == "learner", segments = turn.segments)
                PracticeExamples(turn.blocks)
            }
        }
    } }
    session.pendingText?.let { PracticeBubble(state.portraits, learner = true) { PracticeText(it, learner = true) } }
}
