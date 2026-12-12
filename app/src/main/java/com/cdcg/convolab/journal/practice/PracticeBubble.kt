package com.cdcg.convolab.journal.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.cdcg.convolab.ui.JournalBubbles
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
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
    entrance: (() -> Float)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val bubble = if (entrance == null) Modifier else Modifier.bubbleEntrance(learner, entrance)
    val portrait = if (entrance == null) Modifier else Modifier.portraitEntrance(entrance)
    PracticeBubbleRow(portraits, learner, portrait = portrait) {
        Column(verticalArrangement = Arrangement.spacedBy((-20).dp)) {
            Column(bubble.speechBubble(learner).padding(18.dp)
                .padding(bottom = if (reaction != null) 7.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
            reaction?.invoke()
        }
    }
}

@Composable
internal fun PracticeBubbleRow(
    portraits: PracticePortraits, learner: Boolean, modifier: Modifier = Modifier,
    portrait: Modifier = Modifier, content: @Composable () -> Unit
) {
    val side = if (learner) Alignment.End else Alignment.Start
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
        val narrow = maxWidth < 600.dp
        val size = if (narrow) 56.dp else 80.dp
        Row(Modifier.align(if (learner) Alignment.TopEnd else Alignment.TopStart).fillMaxWidth(if (narrow) .94f else .90f),
            horizontalArrangement = Arrangement.spacedBy(16.dp, side)) {
            if (!learner) PracticePortrait(portraits, false, size, portrait)
            Box(Modifier.weight(1f, fill = false)) { content() }
            if (learner) PracticePortrait(portraits, true, size, portrait)
        }
    }
}

@Composable
private fun PracticePortrait(portraits: PracticePortraits, learner: Boolean, size: Dp, modifier: Modifier) {
    Column(modifier.width(size), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(Modifier.size(size).background(Color.White, CircleShape).border(1.dp, PracticeColors.BlueBorder, CircleShape)) {
            if (learner) portraits.narrator?.let { VoicePortrait(it, Modifier.fillMaxSize()) }
            else portraits.tutor?.let { TutorPortrait(it, Modifier.fillMaxSize()) }
        }
        if (!learner) Text("先生", fontFamily = JournalBrand.Serif, fontSize = 17.sp, color = Color(0xFF80756A))
    }
}

// The tail projects into the gutter. Paint a single continuous stroke on the union
// so the border is not clipped at the content bounds or drawn across the join.
internal fun Modifier.speechBubble(learner: Boolean) = drawWithCache {
    val width = JournalBubbles.Width.toPx()
    val inset = width / 2
    val radius = 18.dp.toPx()
    val tail = 10.dp.toPx()
    val center = minOf(34.dp.toPx(), size.height / 2)
    val body = Path().apply { addRoundRect(RoundRect(inset, inset, size.width - inset, size.height - inset, CornerRadius(radius))) }
    val right = learner == (layoutDirection == LayoutDirection.Ltr)
    val edge = if (right) size.width - inset else inset
    val point = if (right) edge + tail else edge - tail
    val triangle = Path().apply { moveTo(edge, center - tail); lineTo(point, center); lineTo(edge, center + tail); close() }
    val outline = Path.combine(PathOperation.Union, body, triangle)
    val stroke = Stroke(width, join = StrokeJoin.Round)
    onDrawWithContent {
        drawPath(outline, if (learner) PracticeColors.Green else PracticeColors.Blue)
        clipPath(body) { this@onDrawWithContent.drawContent() }
        drawPath(outline, if (learner) JournalBubbles.LearnerLine else JournalBubbles.TutorLine, style = stroke)
    }
}
