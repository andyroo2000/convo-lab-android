package com.cdcg.convolab.journal.practice

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PracticeOptions(state: PracticeState, enabled: Boolean, ask: () -> Unit, send: (String) -> Unit) {
    val progress = state.session?.progress ?: return
    val exercise = progress.phase == "exercise"
    if (state.asking) return
    if (!exercise && progress.phase != "feedback") return
    var open by remember(progress.phase) { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, enabled = enabled,
            modifier = Modifier.semantics { contentDescription = "Practice options" }) {
            Text("•••", color = PracticeColors.Accent)
        }
        DropdownMenu(expanded = open && enabled, onDismissRequest = { open = false }) {
            if (exercise) {
                DropdownMenuItem(text = { Text("Ask your tutor") }, onClick = { open = false; ask() })
                if (progress.turns.any { it.isReceipt }) {
                    DropdownMenuItem(text = { Text("Skip to next point") }, onClick = { open = false; send("next") })
                }
            } else DropdownMenuItem(text = { Text("Another example, please") }, onClick = { open = false; send("another") })
        }
    }
}

@Composable
internal fun PracticeDock(state: PracticeState, controller: PracticeController, delivery: PracticeDelivery, active: PracticeExchange?) {
    val phase = state.session?.progress?.phase
    // Keep the scroll viewport stable during the handoff to an empty composer.
    val dock = Modifier.fillMaxWidth().heightIn(min = 79.dp)
    if (active != null) {
        Spacer(dock)
        return
    }
    val send: (String) -> Unit = { delivery.send(controller.state.value, controller, it) }
    when {
        state.showsComposer -> Column(dock, verticalArrangement = Arrangement.Bottom) {
            key(state.step) { PracticeComposer(state, controller, send) }
        }
        phase == "feedback" || phase == "explanation" -> {
            val explanation = phase == "explanation"
            val enabled = !state.busy && state.session?.error == null
            FlowRow(dock.padding(horizontal = 8.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.Center) {
                PracticeChoice(if (explanation) "I understand" else "Let’s move on", enabled) {
                    send(if (explanation) "ready" else "next")
                }
                PracticeChoice("Say something else", enabled) { controller.asking(true) }
            }
        }
    }
}

@Composable
private fun PracticeChoice(text: String, enabled: Boolean, choose: () -> Unit) {
    OutlinedButton(onClick = choose, enabled = enabled, border = BorderStroke(1.dp, Color(0xFF7B9D6B)),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF39582D), containerColor = Color(0xFFFFFEF9))) {
        Text(text, fontSize = 14.sp)
    }
}
