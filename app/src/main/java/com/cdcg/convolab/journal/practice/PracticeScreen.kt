package com.cdcg.convolab.journal.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.cdcg.convolab.journal.input.*
import com.cdcg.convolab.ui.JournalBrand
import com.cdcg.convolab.ui.JournalBubbles

@Composable
fun PracticeScreen(state: PracticeState, controller: PracticeController) {
    val input = remember { JournalInputHost() }
    val scroll = rememberScrollState()
    val delivery = remember(controller) { PracticeDelivery(scroll) }
    val view = PracticePresentation(state, delivery.current(state), rememberIntroduction(state.session))
    LaunchedEffect(view.phase, view.preparing) {
        if (view.opensAtTop) scroll.scrollTo(0)
    }
    BackHandler { input.finish(); controller.page(false) }
    FollowComposer(scroll, state.asking)
    LifecycleStartEffect(controller) {
        controller.resume()
        onStopOrDispose { delivery.clear(); input.finish(); controller.stop() }
    }
    CompositionLocalProvider(LocalInputHost provides input) {
        Column(Modifier.fillMaxSize().background(PracticeColors.Paper).safeDrawingPadding().imePadding()) {
            if (view.phase != "complete") PracticeHeader(state, controller, delivery, view.enabled)
            val minimum = view.active?.minHeight(LocalDensity.current) ?: 0.dp
            Column(Modifier.fillMaxWidth().weight(1f).onGloballyPositioned { delivery.viewportTop = it.positionInRoot().y }
                .verticalScroll(scroll).heightIn(min = minimum).padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Text(practiceTitle(view.phase), fontFamily = JournalBrand.Serif, fontSize = 34.sp, color = PracticeColors.Ink)
                PracticeLessonContent(view, controller, delivery)
            }
            if (view.preparing == null) PracticeDock(state, controller, delivery, view.active)
            JournalInputDock(compact = true)
        }
    }
}

private fun practiceTitle(phase: String?) = when (phase) {
    "complete" -> "Practice finished"
    null, "topics" -> "Journal practice"
    else -> "Exercises"
}

@Composable
private fun PracticeHeader(state: PracticeState, controller: PracticeController, delivery: PracticeDelivery, enabled: Boolean) {
    val input = LocalInputHost.current
    val phase = state.session?.progress?.phase
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            TextButton(onClick = { input?.finish(); controller.page(false) }) { Text("← Back to Journal", fontSize = 14.sp) }
        }
        if (phase in listOf("explanation", "exercise", "feedback")) {
            TextButton(onClick = { input?.finish(); controller.send("finish") }, enabled = enabled) { Text("Finish for now", fontSize = 14.sp) }
            PracticeOptions(state, enabled, { input?.finish(); controller.asking(true) }) {
                input?.finish()
                delivery.send(controller.state.value, controller, it)
            }
        }
    }
}

@Composable
private fun FollowComposer(scroll: ScrollState, asking: Boolean) {
    val threshold = with(LocalDensity.current) { 24.dp.roundToPx() }
    LaunchedEffect(asking, threshold) {
        if (asking) scroll.scrollTo(scroll.maxValue)
        var previous = scroll.viewportSize
        var nearEnd = scroll.maxValue - scroll.value < threshold
        snapshotFlow { Triple(scroll.viewportSize, scroll.maxValue, scroll.value) }.collect { (height, end, _) ->
            val keepEnd = height < previous && nearEnd
            previous = height
            if (keepEnd && !scroll.isScrollInProgress) scroll.scrollTo(end)
            nearEnd = end - scroll.value < threshold
        }
    }
}

@Composable
private fun ColumnScope.PracticeLessonContent(view: PracticePresentation, controller: PracticeController, delivery: PracticeDelivery) {
    val state = view.state
    val preparing = view.preparing
    if (preparing != null) {
        PracticePreparing(preparing, state.portraits)
        return
    }
    PracticePhase(view, controller, delivery.viewportTop)
    if (view.active == null) PracticeStatus(state, controller)
    if (view.showStart) {
        Box(Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally)) {
            PracticeButton("Start exercise") { delivery.send(state, controller, "ready") }
        }
    }
}

@Composable
private fun PracticePhase(view: PracticePresentation, controller: PracticeController, viewportTop: Float) {
    val state = view.state
    val session = state.session ?: return
    if (view.phase == "complete" && view.active == null) { PracticeCompletion(state, controller); return }
    if (state.showsTopics) PracticeTopics(state, controller)
    if (view.phase == "explanation") PracticeExplanation(state, view.intro)
    PracticeTranscript(state, session, view.active, viewportTop)
}

@Composable
private fun PracticeCompletion(state: PracticeState, controller: PracticeController) {
    val turns = state.session?.progress?.turns.orEmpty()
    if (turns.lastOrNull()?.isReceipt == true) {
        val rows = remember(turns) { practiceRows(turns) }
        rows.takeLast(if (rows.last().noteOnly) 2 else 1).forEach { TranscriptBubble(it, state.portraits) }
    }
    PracticeBubble(state.portraits) { PracticeText("We can stop here. You can come back whenever you’d like to practice more.") }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PracticeButton("Back to Journal") { controller.page(false) }
        PracticeButton("Practice again", enabled = !state.busy, secondary = true) { controller.send("restart") }
    }
}

@Composable
private fun PracticeExplanation(state: PracticeState, intro: Intro) {
    val teaching = state.session?.progress?.lesson?.teaching ?: return
    Surface(color = PracticeColors.Green, border = JournalBubbles.Learner, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PracticeText(teaching.title); PracticeText(teaching.explanation); PracticeExamples(teaching.examples)
        }
    }
    PracticeCheckIn(state.portraits, intro)
}
