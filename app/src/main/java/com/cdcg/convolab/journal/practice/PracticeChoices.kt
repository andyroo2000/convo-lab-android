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
    if (state.asking) return
    if (progress.phase !in listOf("explanation", "exercise", "feedback")) return
    var open by remember(progress.phase) { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, enabled = enabled,
            modifier = Modifier.semantics { contentDescription = "Practice options" }) {
            Text("•••", color = PracticeColors.Accent)
        }
        DropdownMenu(expanded = open && enabled, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Ask your tutor") }, onClick = { open = false; ask() })
            if (progress.canSkip) {
                DropdownMenuItem(text = { Text("Skip to next point") }, onClick = { open = false; send("next") })
            }
        }
    }
}

@Composable
internal fun PracticeDock(state: PracticeState, controller: PracticeController, delivery: PracticeDelivery, active: PracticeExchange?) {
    val progress = state.session?.progress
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
        progress?.phase == "feedback" && !state.busy && state.statusError == null -> {
            FlowRow(dock.padding(horizontal = 8.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.Center) {
                PracticeChoice("Keep practicing") { send("another") }
                PracticeChoice(if (progress.hasNextPoint) "Next point" else "Finish practice") { send("next") }
            }
        }
    }
}

internal val PracticeProgress.canSkip: Boolean
    get() = phase == "exercise" && hasNextPoint && turns.any { it.isReceipt }

@Composable
private fun PracticeChoice(text: String, choose: () -> Unit) {
    OutlinedButton(onClick = choose, border = BorderStroke(1.dp, Color(0xFF7B9D6B)),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF39582D), containerColor = Color(0xFFFFFEF9))) {
        Text(text, fontSize = 14.sp)
    }
}
