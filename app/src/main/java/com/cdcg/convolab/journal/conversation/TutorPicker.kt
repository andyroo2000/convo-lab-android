package com.cdcg.convolab.journal.conversation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cdcg.convolab.ui.*

private val secondaryInk = Color(0xFF5B6958)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorPicker(presentation: TutorPresentation) {
    val state = presentation.state.picker
    val editor = presentation.controller.picker
    ModalBottomSheet(
        onDismissRequest = editor::dismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = JournalBrand.Paper, contentColor = JournalStyle.Ink, dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PickerHeading(editor::dismiss)
            state.preferences?.let {
                TutorChoices(it, editor)
                HorizontalDivider(color = JournalStyle.Border)
                FeedbackChoices(it.feedbackLevel, editor)
            }
            if (state.loading || state.saving) LinearProgressIndicator(Modifier.fillMaxWidth(), color = JournalStyle.Green)
            state.error?.let {
                Text(it, color = JournalStyle.Red, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                JournalButton("Retry", editor::retry, enabled = !state.saving)
            }
        }
    }
}

@Composable
private fun PickerHeading(close: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(38.dp, 5.dp).background(JournalStyle.Border, CircleShape))
        Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
            Text("Tutor preferences", fontFamily = JournalBrand.Serif, fontWeight = FontWeight.SemiBold, fontSize = 24.sp,
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 46.dp).semantics { heading() })
            IconButton(close, Modifier.align(Alignment.CenterEnd).semantics { contentDescription = "Close Tutor preferences" }) {
                JournalIcon(JournalSymbol.Close, color = JournalStyle.Green)
            }
        }
    }
}

@Composable
private fun TutorChoices(preferences: TutorPreferences, editor: TutorPreferenceEditor) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        preferences.tutors.forEach { tutor ->
            JournalAvatarChoice(preferences.selectedId == tutor.id, tutor.name, true,
                Modifier.weight(1f), { editor.save(TutorEdit.Teacher(tutor)) }) {
                TutorPortrait(tutor, Modifier.size(80.dp).clearAndSetSemantics {})
            }
        }
    }
}

@Composable
private fun FeedbackChoices(selected: FeedbackLevel, editor: TutorPreferenceEditor) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("FEEDBACK FOR NEW ENTRIES", color = secondaryInk, style = MaterialTheme.typography.labelMedium,
            letterSpacing = 1.2.sp, modifier = Modifier.semantics { heading() })
        Surface(shape = RoundedCornerShape(16.dp), color = JournalStyle.Paper, border = BorderStroke(1.dp, JournalStyle.Border)) {
            Column(Modifier.selectableGroup()) {
                FeedbackLevel.entries.forEachIndexed { index, level ->
                    if (index > 0) HorizontalDivider(color = JournalStyle.Border)
                    LevelRow(level, selected == level) { editor.save(TutorEdit.Feedback(level)) }
                }
            }
        }
    }
}

@Composable
private fun LevelRow(level: FeedbackLevel, selected: Boolean, choose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(if (selected) JournalStyle.Sage else JournalStyle.Paper)
            .selectable(selected = selected, role = Role.RadioButton, onClick = choose).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(level.label, style = JournalStyle.Body, fontWeight = FontWeight.SemiBold,
                color = if (selected) JournalStyle.Green else JournalStyle.Ink)
            Text(level.detail, color = secondaryInk, fontFamily = JournalBrand.Body, fontSize = 13.sp, lineHeight = 18.sp)
        }
        if (selected) {
            JournalIcon(JournalSymbol.Check, Modifier.size(22.dp).background(JournalStyle.Green, CircleShape).padding(3.dp), Color.White)
        } else Box(Modifier.size(22.dp).border(1.5.dp, JournalStyle.Border, CircleShape))
    }
}
