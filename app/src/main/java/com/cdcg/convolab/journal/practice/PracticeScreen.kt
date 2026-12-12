package com.cdcg.convolab.journal.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import com.cdcg.convolab.journal.NotebookHeader
import com.cdcg.convolab.journal.NotebookMenu
import kotlinx.coroutines.launch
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
fun PracticeScreen(state: PracticeState, controller: PracticeController, contents: () -> Unit = {}, menu: NotebookMenu = {}) {
    val input = remember { JournalInputHost() }
    val scroll = rememberScrollState()
    val delivery = remember(controller) { PracticeDelivery(scroll) }
    val view = PracticePresentation(state, delivery.current(state), rememberIntroduction(state.session))
    LaunchedEffect(view.phase, view.preparing) {
        if (view.opensAtTop) scroll.scrollTo(0)
    }
    val closeInput = closePracticeInput(input)
    val back = { closeInput(); controller.page(false) }
    val navigate = rememberPracticeNavigation(view, controller, closeInput) { action ->
        if (action == "ask") controller.asking(true)
        else delivery.send(controller.state.value, controller, action)
    }
    BackHandler(onBack = back)
    FollowComposer(scroll, state.asking)
    LifecycleStartEffect(controller) {
        controller.resume()
        onStopOrDispose { delivery.clear(); input.finish(); controller.stop() }
    }
    CompositionLocalProvider(LocalInputHost provides input) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFFF3F2E9)).navigationBarsPadding()
            .background(JournalBrand.Green).safeDrawingPadding().imePadding()) {
            val compact = maxHeight < 260.dp
            Column(Modifier.fillMaxSize().background(PracticeColors.Paper)) {
                if (!compact) Box(Modifier.background(JournalBrand.Green)) {
                    NotebookHeader(true, { back(); contents() }, menu, compactItems = true)
                }
                if (view.phase != "complete") PracticeLessonHeader(view, scroll, back, navigate)
                PracticeLog(view, controller, delivery, scroll)
                if (view.preparing == null) PracticeDock(state, controller, delivery, view.active)
                JournalInputDock(compact = true)
            }
        }
    }
}

@Composable
private fun closePracticeInput(input: JournalInputHost): () -> Unit {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return { input.finish(); keyboard?.hide(); focus.clearFocus() }
}

@Composable
private fun ColumnScope.PracticeLog(view: PracticePresentation, controller: PracticeController, delivery: PracticeDelivery, scroll: ScrollState) {
    val minimum = view.active?.minHeight(LocalDensity.current) ?: 0.dp
    Box(Modifier.fillMaxWidth().weight(1f).onGloballyPositioned { delivery.viewportTop = it.positionInRoot().y },
        contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 696.dp).fillMaxWidth().testTag("practice-transcript")
            .verticalScroll(scroll).heightIn(min = minimum).padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)) {
            PracticeTitle(view.phase)
            PracticeLessonContent(view, controller, delivery)
        }
        if (view.showJump) LatestMessage(scroll)
    }
}

@Composable
private fun PracticeTitle(phase: String?) {
    val title = when (phase) {
        "complete" -> "Practice finished"
        null, "topics" -> "Journal practice"
        else -> return
    }
    Text(title, fontFamily = JournalBrand.Serif, fontSize = 34.sp, color = PracticeColors.Ink)
}

private val PracticePresentation.showJump: Boolean
    get() = active == null && preparing == null && phase in listOf("exercise", "feedback")

@Composable
private fun BoxScope.LatestMessage(scroll: ScrollState) {
    val threshold = with(LocalDensity.current) { 70.dp.roundToPx() }
    val show by remember(scroll, threshold) { derivedStateOf {
        scroll.maxValue != Int.MAX_VALUE && scroll.maxValue - scroll.value >= threshold
    } }
    val scope = rememberCoroutineScope()
    if (show) {
        ElevatedButton(onClick = { scope.launch { scroll.animateScrollTo(scroll.maxValue) } },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
            colors = ButtonDefaults.elevatedButtonColors(containerColor = Color(0xFFFFFEF6), contentColor = Color(0xFF335E2C))) {
            Text("↓ Latest message", fontSize = 14.sp)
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
