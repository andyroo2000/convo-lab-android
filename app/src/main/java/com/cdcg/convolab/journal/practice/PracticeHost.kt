package com.cdcg.convolab.journal.practice

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.cdcg.convolab.journal.NotebookMenu
import androidx.lifecycle.compose.collectAsStateWithLifecycle

val LocalPractice = compositionLocalOf<PracticeController?> { null }

@Composable
fun PracticeHost(controller: PracticeController?, contents: () -> Unit = {}, menu: NotebookMenu = {}, content: @Composable () -> Unit) {
    val retained = rememberSaveableStateHolder()
    val state = controller?.state?.collectAsStateWithLifecycle()?.value
    CompositionLocalProvider(LocalPractice provides controller) {
        if (controller != null && state?.inLesson == true) PracticeScreen(state, controller, contents, menu) else retained.SaveableStateProvider("journal") { content() }
    }
}

@Composable
fun PracticeInvitation(source: PracticeSource) {
    val controller = LocalPractice.current ?: return
    val state by controller.state.collectAsStateWithLifecycle()
    LaunchedEffect(controller, source) { controller.warmTopics(source) }
    var requested by remember(source) { mutableStateOf(false) }
    PracticeBubble(state.portraits) {
        PracticeText("Would you like to work on a few points from this entry?")
        PracticeButton("Choose practice topics", enabled = !state.sending) { requested = true; controller.open(source) }
        if (requested) state.error?.let { androidx.compose.material3.Text(it) }
    }
}
