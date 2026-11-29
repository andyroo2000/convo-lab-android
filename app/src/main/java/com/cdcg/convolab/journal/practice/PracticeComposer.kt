package com.cdcg.convolab.journal.practice

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cdcg.convolab.journal.appearance.LocalJournalTypography
import com.cdcg.convolab.journal.input.*

@Composable
fun PracticeComposer(state: PracticeState, controller: PracticeController) {
    val input = LocalInputHost.current
    val keyboard = LocalSoftwareKeyboardController.current
    val typography = LocalJournalTypography.current
    val progress = state.session?.progress
    val enabled = !state.busy && state.session?.error == null
    PracticeBubble(state.portraits, learner = true) {
        JournalWritingField(state.reply, controller::edit,
            WritingOptions(if (state.asking) "Your message" else "Your answer", enabled,
                typography.style.copy(color = PracticeColors.Ink, lineHeight = (typography.size * 1.8).sp), "返事を書く…"), Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.asking) TextButton(onClick = { controller.asking(false) }, enabled = enabled) { Text("Cancel") }
            PracticeButton(if (state.asking) "Send message" else "Submit answer", enabled = enabled && state.reply.isNotBlank() && state.reply.codePointCount(0, state.reply.length) <= 3000) {
                input?.finish(); keyboard?.hide(); controller.send(if (state.asking) "message" else "answer")
            }
        }
    }
}

@Composable
fun PracticeActions(state: PracticeState, controller: PracticeController) {
    val progress = state.session?.progress
    val enabled = !state.busy && state.session?.error == null
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (progress?.phase == "explanation") PracticeButton("I understand", enabled) { controller.send("ready") }
        if (progress?.phase == "feedback") {
            PracticeButton("Another example, please", enabled) { controller.send("another") }
        }
        if (progress?.phase == "feedback" || progress?.turns?.any { it.kind == "correct" } == true) {
            PracticeButton("Let’s move on", enabled, secondary = true) { controller.send("next") }
        }
        PracticeButton("Say something else", enabled, secondary = true) { controller.asking(true) }
    }
}
