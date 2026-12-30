package com.cdcg.convolab.journal.feedback

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.edit

@Composable
internal fun FirstFeedback(presentation: FeedbackPresentation, analysis: Analysis) {
    if (presentation.state.entry?.rootEntryId != null) return
    val key = LocalJournalViewPreferences.current?.introKey ?: return
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings = remember(context) { context.getSharedPreferences("journal_feedback", android.content.Context.MODE_PRIVATE) }
    var visible by rememberSaveable(key, analysis.id) { mutableStateOf(!settings.getBoolean(key, false)) }
    if (!visible) return
    LaunchedEffect(key) { settings.edit { putBoolean(key, true) } }
    val highlighted = analysis.result?.segments?.any { it.kind in setOf(SegmentKind.Correction, SegmentKind.Optional) }
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Draft shows your original writing. Optional suggestions are alternatives you can skip.")
        if (highlighted == true) Text("Tap the first highlight in Draft to see why your tutor suggested a change.")
        Text("Open Final to listen to the revised text, or reply to your tutor below. Adjust feedback for new entries in Tutor preferences.")
        TextButton(onClick = { visible = false }) { Text("Got it") }
    }
}
