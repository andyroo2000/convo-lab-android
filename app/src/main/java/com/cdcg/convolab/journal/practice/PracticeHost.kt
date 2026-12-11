package com.cdcg.convolab.journal.practice

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

val LocalPractice = compositionLocalOf<PracticeController?> { null }

@Composable
fun PracticeHost(controller: PracticeController?, content: @Composable () -> Unit) {
    val retained = rememberSaveableStateHolder()
    val state = controller?.state?.collectAsStateWithLifecycle()?.value
    CompositionLocalProvider(LocalPractice provides controller) {
        if (controller != null && state?.inLesson == true) PracticeScreen(state, controller) else retained.SaveableStateProvider("journal") { content() }
    }
}

@Composable
fun PracticeInvitation(source: PracticeSource) {
    val controller = LocalPractice.current ?: return
    val state by controller.state.collectAsStateWithLifecycle()
    LaunchedEffect(controller, source) { controller.warmTopics(source) }
    val selected = state.source == source && state.session != null
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        PracticeBubble(state.portraits) {
            PracticeText("Would you like to work on a few points from this entry?")
            if (!selected) PracticeButton("Choose practice topics", enabled = !state.sending) { controller.open(source) }
        }
        if (selected) {
            PracticeSelection(state, controller)
        } else if (state.source == source) PracticeStatus(state, controller)
    }
}

@Composable
private fun PracticeSelection(state: PracticeState, controller: PracticeController) {
    if (state.showsTopics) PracticeTopics(state, controller)
    else if (state.session?.busy != true) PracticeButton("Open practice") { controller.page(true) }
    PracticeStatus(state, controller)
}
