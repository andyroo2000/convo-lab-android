package com.cdcg.convolab.journal.feedback

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.cdcg.convolab.ui.JournalBubbles
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.SpanStyle
import com.cdcg.convolab.R
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.cdcg.convolab.journal.appearance.LocalJournalTypography
import com.cdcg.convolab.journal.text.*

@Composable
fun CorrectionPopover(segment: FeedbackSegment, anchor: Rect, dismiss: () -> Unit) {
    val density = LocalDensity.current
    val margin = with(density) { 16.dp.roundToPx() }
    val pointer = remember { mutableStateOf(PopoverPointer()) }
    val position = remember(anchor, margin) { CorrectionPosition(anchor, margin) { pointer.value = it } }
    val screen = LocalWindowInfo.current.containerSize
    val width = with(density) { screen.width.toDp() }
    val height = with(density) { screen.height.toDp() }
    Popup(popupPositionProvider = position, onDismissRequest = dismiss, properties = PopupProperties(focusable = true)) {
        CompositionLocalProvider(LocalRubyOnPaper provides false) {
        Box(Modifier.width(minOf(360.dp, width - 32.dp)).heightIn(max = height * .75f).testTag("correction-popover")) {
            Column(Modifier.padding(vertical = 8.dp).shadow(7.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
                .background(Color.White).verticalScroll(rememberScrollState()).testTag("correction-scroll")) {
                CorrectionPassage(segment)
                CorrectionExplanation(segment)
            }
            CorrectionPointer(pointer, segment.replacement != null, Modifier.matchParentSize())
        }
        }
    }
}

@Composable
private fun CorrectionPassage(segment: FeedbackSegment) {
    val replacement = segment.replacement ?: return
    val known = LocalKnownKanji.current
    val size = maxOf(19, LocalJournalTypography.current.size - 2)
    val original = segment.reading.ifEmpty { segment.text }.ifEmpty { "Insert" }
    val corrected = (segment.replacementReading ?: replacement).ifEmpty { "Remove" }
    Column(Modifier.fillMaxWidth().background(Color(0xFF398C43)).padding(horizontal = 18.dp, vertical = 14.dp)) {
        val serif = remember { FontFamily(Font(R.font.noto_serif_jp, weight = FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700)))) }
        RubyParagraph(listOf(RubyRun(original, style = SpanStyle(color = Color(0xFFFFF7A9))), RubyRun(" → $corrected", style = SpanStyle(color = Color(0xFFFFFDF2)))),
            appearance = RubyAppearance(size, serif, known, Color(0xFFFFFDF2), Color(0xFFFFF7A9), compact = true))
    }
}

@Composable
private fun CorrectionPointer(placement: State<PopoverPointer>, edited: Boolean, modifier: Modifier) {
    // Placement is consumed only during drawing: no composition/layout feedback loop.
    // Both orientations use the same fixed padding, and layout finishes before this draw.
    Canvas(modifier) {
        val pointer = placement.value
        val width = JournalBubbles.Width.toPx()
        val inset = width / 2
        val margin = minOf(37.dp.toPx(), size.width / 2)
        val center = pointer.x.toFloat().coerceIn(margin, size.width - margin)
        val top = 8.dp.roundToPx() + inset
        val edge = if (pointer.top) top else size.height - top
        val tip = if (pointer.top) inset else size.height - inset
        val triangle = Path().apply { moveTo(center - 12.dp.toPx(), edge); lineTo(center, tip); lineTo(center + 12.dp.toPx(), edge); close() }
        val body = Path().apply { addRoundRect(RoundRect(inset, top, size.width - inset, size.height - top, CornerRadius(24.dp.toPx() - inset))) }
        drawPath(triangle, if (pointer.top && edited) Color(0xFF398C43) else Color.White)
        drawPath(Path.combine(PathOperation.Union, body, triangle), JournalBubbles.TutorLine, style = Stroke(width, join = StrokeJoin.Round))
    }
}

internal data class PopoverPointer(val top: Boolean = true, val x: Int = 100)

internal class CorrectionPosition(private val anchor: Rect, private val margin: Int, private val placed: (PopoverPointer) -> Unit) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val center = anchorBounds.left + anchor.center.x.toInt()
        val left = (center - popupContentSize.width / 2).coerceIn(margin, maxOf(margin, windowSize.width - popupContentSize.width - margin))
        val below = anchorBounds.top + anchor.bottom.toInt()
        val above = anchorBounds.top + anchor.top.toInt() - popupContentSize.height
        val top = above < margin
        val y = (if (top) below else above).coerceIn(margin, maxOf(margin, windowSize.height - popupContentSize.height - margin))
        placed(PopoverPointer(top, center - left))
        return IntOffset(left, y)
    }
}
