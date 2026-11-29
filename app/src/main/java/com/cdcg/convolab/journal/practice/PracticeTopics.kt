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
fun PracticeTopics(state: PracticeState, controller: PracticeController) {
    val topics = state.session?.progress?.topics.orEmpty()
    if (topics.isEmpty()) Text("There aren’t any points that need practice from this entry.") else {
        Text("Choose the points you’d like to work on.")
        topics.forEach { topic ->
            Surface(onClick = { controller.select(topic.id) }, enabled = !state.busy, color = Color.White,
                shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, PracticeColors.GreenBorder)) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Checkbox(checked = topic.id in state.selected, onCheckedChange = null)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PracticeText(topic.title)
                        if (topic.kind == "optional") Text("Optional improvement", style = MaterialTheme.typography.labelSmall)
                        PracticeText(topic.reason)
                    }
                }
            }
        }
        PracticeButton("Start practice", enabled = !state.busy && state.selected.isNotEmpty()) { controller.send("select") }
    }
}
