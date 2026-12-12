package com.cdcg.convolab.journal.practice

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*

internal val String.leavesPracticePoint get() = this == "next" || this == "finish"

// The dialog belongs to this exact question and session. A refresh must not redirect
// an old confirmation to a different question or a newly typed answer.
@Composable
internal fun rememberPracticeNavigation(
    view: PracticePresentation, controller: PracticeController,
    closeInput: () -> Unit, navigate: (String) -> Unit
): (String) -> Unit {
    val state = view.state
    var pending by remember(state.session?.id, state.session?.version, state.step) {
        mutableStateOf<Pair<String, String>?>(null)
    }
    pending?.let { (action, draft) ->
        ConfirmUnsentAnswer(action, cancel = { pending = null }) {
            pending = null
            if (controller.state.value.reply == draft && view.enabled) navigate(action)
        }
    }
    return { action ->
        // Commit any composing kana before checking the answer.
        closeInput()
        val draft = controller.state.value.reply
        if (action.leavesPracticePoint && draft.isNotBlank()) pending = action to draft
        else navigate(action)
    }
}

@Composable
private fun ConfirmUnsentAnswer(action: String, cancel: () -> Unit, discard: () -> Unit) {
    val destination = if (action == "next") "move to the next point" else "finish practice"
    AlertDialog(
        onDismissRequest = cancel,
        title = { Text("Discard your answer?") },
        text = { Text("Your answer hasn’t been sent. It will be discarded if you $destination.") },
        dismissButton = { TextButton(onClick = cancel) { Text("Keep writing") } },
        confirmButton = { TextButton(onClick = discard) { Text("Discard and continue") } }
    )
}
