package com.cdcg.convolab.journal.conversation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.audio.*
import com.cdcg.convolab.R
import com.cdcg.convolab.journal.text.RubyText
import com.cdcg.convolab.ui.*

class TutorPresentation(val state: TutorState, val controller: TutorController)

@Composable
fun TutorCard(presentation: TutorPresentation) {
    val state = presentation.state
    val question = state.question
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (question != null && question.tutor == null) {
            Text("Choose a tutor in the Journal menu to continue.", fontFamily = JournalBrand.Serif)
        }
        if (question != null) TeacherQuestion(question, state.source?.entryId)
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            TextButton(onClick = presentation.controller::reload, enabled = !state.busy) { Text("Retry tutor") }
        }
    }
}

@Composable
fun TeacherQuestion(question: TutorQuestion, parentId: JournalId? = null) {
    val source = remember(parentId, question) { parentId?.let { AudioSource(it,
        AudioContent.Question(JournalId(question.id), question.text, question.reading.ifBlank { question.text }, "${question.tutor?.name ?: "Tutor"}'s question")) } }
    var english by rememberSaveable(question.id) { mutableStateOf(false) }
    Surface(color = Color.White, contentColor = JournalBrand.Ink, shape = RoundedCornerShape(12.dp), border = JournalBubbles.Tutor) {
        Column {
            Row(Modifier.fillMaxWidth().background(Color(0xFFE4EFFC)).padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                question.tutor?.let { TutorPortrait(it, Modifier.size(88.dp)) }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) { if (source != null) AudioControls(source) }
                TextButton(onClick = { english = !english }, modifier = Modifier.sizeIn(minWidth = 56.dp, minHeight = 48.dp).semantics { contentDescription = if (english) "Hide English" else "Show English" }) { Text("En", fontSize = 20.sp, color = Color(0xFF3265AD)) }
            }
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (source == null) RubyText(question.reading.ifBlank { question.text })
                else AudioReading(source)
                if (english) Text(question.translation, fontFamily = JournalBrand.Serif)
            }
        }
    }
}

@Composable
fun TutorPortrait(tutor: Tutor, modifier: Modifier = Modifier) {
    val artwork = when (tutor.avatar) {
        "hana-v1" -> R.drawable.tutor_female_v2
        "ren-v1" -> R.drawable.tutor_male_v2
        else -> null
    }
    if (artwork != null) Image(painterResource(artwork), "${tutor.name}, your tutor", modifier.clip(CircleShape))
    else Box(modifier.background(Color(0xFFE4EFFC), CircleShape), contentAlignment = Alignment.Center) { Text(tutor.name, color = JournalBrand.Ink) }
}
