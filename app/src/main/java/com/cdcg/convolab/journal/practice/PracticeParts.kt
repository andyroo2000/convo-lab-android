package com.cdcg.convolab.journal.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun PracticeButton(label: String, enabled: Boolean = true, secondary: Boolean = false, action: () -> Unit) {
    Button(onClick = action, enabled = enabled, shape = RoundedCornerShape(100), border = BorderStroke(1.dp, PracticeColors.Accent),
        colors = ButtonDefaults.buttonColors(containerColor = if (secondary) Color.White else PracticeColors.Accent,
            contentColor = if (secondary) PracticeColors.Accent else Color.White), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp)) { Text(label) }
}

@Composable
fun PracticeExamples(blocks: List<PracticeBlock>) {
    blocks.forEach { block ->
        Surface(color = Color.White, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, PracticeColors.BlueBorder)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PracticeText((if (block.speaker.isBlank()) "" else block.speaker + "： ") + block.text)
                if (block.translation.isNotBlank()) PracticeText(block.translation)
            }
        }
    }
}

@Composable
fun PracticeStatus(state: PracticeState, controller: PracticeController) {
    val error = state.statusError
    if (error != null) {
        Text(error, color = MaterialTheme.colorScheme.error)
        PracticeButton("Retry", enabled = !state.sending, secondary = true) { controller.retry() }
        if (state.session != null) TextButton(onClick = { controller.refresh() }, enabled = !state.sending) { Text("Reload practice") }
        return
    }
    if (!state.busy || state.draft.pending?.action in listOf("finish", "next")) return
    LinearProgressIndicator(Modifier.fillMaxWidth())
    Text(if (state.session?.pendingText == null) "Your tutor is preparing your practice…" else "Your tutor is reading your reply…")
}
