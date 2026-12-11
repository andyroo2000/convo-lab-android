package com.cdcg.convolab.journal.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.*
import com.cdcg.convolab.journal.audio.VoicePortrait
import com.cdcg.convolab.journal.conversation.TutorPortrait
import com.cdcg.convolab.ui.JournalBrand

object PracticeColors {
    val Blue = Color(0xFFE5EFFC)
    val BlueBorder = Color(0xFFD4E3F8)
    val Green = Color(0xFFEDF3E4)
    val GreenBorder = Color(0xFFCBDCBC)
    val Accent = Color(0xFF477F35)
    val Paper = Color(0xFFFAF9F3)
    val Ink = Color(0xFF502007)
}

@Composable
fun PracticeBubble(
    portraits: PracticePortraits,
    learner: Boolean = false,
    reaction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = PracticeBubbleShape(learner)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
        if (!learner) PracticePortrait(portraits, false)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy((-10).dp)) {
            Column(Modifier.fillMaxWidth().background(if (learner) PracticeColors.Green else PracticeColors.Blue, shape)
                .border(BorderStroke(1.dp, if (learner) PracticeColors.GreenBorder else PracticeColors.BlueBorder), shape).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
            reaction?.invoke()
        }
        if (learner) PracticePortrait(portraits, true)
    }
}

@Composable
private fun PracticePortrait(portraits: PracticePortraits, learner: Boolean) {
    Column(Modifier.width(80.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(Modifier.size(80.dp).background(Color.White, CircleShape).border(1.dp, PracticeColors.BlueBorder, CircleShape)) {
            if (learner) portraits.narrator?.let { VoicePortrait(it, Modifier.fillMaxSize()) }
            else portraits.tutor?.let { TutorPortrait(it, Modifier.fillMaxSize()) }
        }
        if (!learner) Text("先生", fontFamily = JournalBrand.Serif, fontSize = 17.sp, color = Color(0xFF80756A))
    }
}

private class PracticeBubbleShape(private val right: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = with(density) { 18.dp.toPx() }
        val tail = with(density) { 10.dp.toPx() }
        val center = with(density) { 34.dp.toPx() }
        val body = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius))) }
        val edge = if (right) size.width else 0f
        val point = if (right) edge + tail else -tail
        val triangle = Path().apply { moveTo(edge, center - tail); lineTo(point, center); lineTo(edge, center + tail); close() }
        return Outline.Generic(Path.combine(PathOperation.Union, body, triangle))
    }
}
