package com.cdcg.convolab.journal.practice

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.cdcg.convolab.ui.JournalBrand
import com.cdcg.convolab.ui.JournalIcon
import com.cdcg.convolab.ui.JournalSymbol

internal class PracticePoint(progress: PracticeProgress) {
    val count = progress.topicIds.size
    val index = progress.topicIndex
    val title = progress.topics.find { it.id == progress.topicIds.getOrNull(index) }?.title
        ?: progress.lesson?.teaching?.title ?: "Practice"
    val hasNext = progress.hasNextPoint
    val canAdvance = !hasNext || progress.phase == "feedback" ||
        (progress.phase == "exercise" && progress.turns.any { it.isReceipt })
    val action = if (hasNext) "next" else "finish"
}

private val Green = Color(0xFF356133)
private val Hairline = Color(0xFFC9D3BC)

@Composable
internal fun PracticeLessonHeader(view: PracticePresentation, scroll: ScrollState, back: () -> Unit, choose: (String) -> Unit) {
    val progress = view.state.session?.progress
    val point = progress?.takeIf { it.phase != "topics" }?.let { PracticePoint(it) }
    val enabled = view.enabled && !view.state.asking
    val scrolled by remember(scroll) { derivedStateOf { scroll.value > 2 } }
    val shadow = animateFloatAsState(if (scrolled) 1f else 0f, tween(200), label = "Practice header shadow")
    Column(Modifier.fillMaxWidth().zIndex(1f).testTag("practice-header").background(Color(0xFFFBF9F3))
        .drawBehind {
            val y = size.height
            val height = 8.dp.toPx()
            val brush = Brush.verticalGradient(listOf(Color(0x26503C1B), Color.Transparent), y, y + height)
            drawRect(brush, Offset(0f, y), Size(size.width, height), alpha = shadow.value)
        }, horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val width = HeaderWidth(maxWidth / LocalDensity.current.fontScale)
            Column(Modifier.widthIn(max = 684.dp).fillMaxWidth().padding(horizontal = width.padding)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LessonLink(Link.Entry, width, true, back)
                    if (point != null) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { TopicMenu(point, enabled, choose) }
                        val destination = if (point.hasNext) Link.Next else Link.Finish
                        LessonLink(destination, width, enabled && point.canAdvance) { choose(point.action) }
                    }
                }
                point?.let { PointMeter(it) }
            }
        }
        HorizontalDivider(color = Hairline)
    }
}

private enum class Link(val label: String, val short: String, val symbol: String) {
    Entry("Back to entry", "Entry", "←"), Next("Next point", "Next", "→"), Finish("Finish practice", "Finish", "✓")
}

private class HeaderWidth(available: Dp) {
    val padding = if (available < 370.dp) 8.dp else 12.dp
    val compact = available < 690.dp
    val iconOnly = available < 300.dp
    val side = when {
        iconOnly -> 48.dp
        compact -> 68.dp
        else -> 136.dp
    }
}

@Composable
private fun LessonLink(link: Link, width: HeaderWidth, enabled: Boolean, click: () -> Unit) {
    TextButton(onClick = click, enabled = enabled, contentPadding = PaddingValues(0.dp),
        modifier = Modifier.width(width.side).semantics { contentDescription = link.label },
        colors = ButtonDefaults.textButtonColors(contentColor = Green)) {
        if (link == Link.Entry) Text(link.symbol)
        if (!width.iconOnly) {
            Spacer(Modifier.width(3.dp))
            Text(if (width.compact) link.short else link.label, fontSize = 13.sp, maxLines = 1)
            Spacer(Modifier.width(3.dp))
        }
        if (link != Link.Entry) Text(link.symbol)
    }
}

@Composable
private fun TopicMenu(point: PracticePoint, enabled: Boolean, choose: (String) -> Unit) {
    var open by remember(point.index, enabled) { mutableStateOf(false) }
    Row(Modifier.heightIn(min = 48.dp).clickable(enabled = enabled, role = Role.Button) { open = true }
        .semantics { contentDescription = "Practice options" }, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) {
        if (point.count > 0) {
            Text("${point.index + 1} / ${point.count}", fontSize = 11.sp, lineHeight = 15.sp, color = Green,
                modifier = Modifier.background(Color(0xFFE5EFD9), RoundedCornerShape(7.dp)).padding(horizontal = 5.dp, vertical = 3.dp))
        }
        Text(point.title, modifier = Modifier.weight(1f, fill = false), fontFamily = JournalBrand.Serif,
            color = Color(0xFF244832), fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 19.sp,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        JournalIcon(JournalSymbol.Down, Modifier.size(14.dp), Green)
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        DropdownMenuItem(text = { Text("Ask your tutor") }, onClick = { open = false; choose("ask") })
        if (point.hasNext) DropdownMenuItem(text = { Text("Finish for now") }, onClick = { open = false; choose("finish") })
    }
}

@Composable
private fun PointMeter(point: PracticePoint) {
    if (point.count == 0) return
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).height(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(point.count) { position ->
            val color = if (position <= point.index) Color(0xFF659C55) else Color(0xFFDBE5D6)
            Spacer(Modifier.weight(1f).fillMaxHeight().background(color, RoundedCornerShape(50)))
        }
    }
}
