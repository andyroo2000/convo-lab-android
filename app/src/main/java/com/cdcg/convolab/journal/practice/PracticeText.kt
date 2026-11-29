package com.cdcg.convolab.journal.practice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.cdcg.convolab.R
import com.cdcg.convolab.journal.appearance.LocalJournalTypography
import com.cdcg.convolab.journal.feedback.FeedbackSegment
import com.cdcg.convolab.journal.feedback.SegmentKind
import com.cdcg.convolab.journal.text.*
import com.cdcg.convolab.ui.JournalBrand

@Composable
fun PracticeText(text: String, learner: Boolean = false, segments: List<PracticeSegment> = emptyList()) {
    val typography = LocalJournalTypography.current
    val japanese = remember { FontFamily(Font(R.font.noto_serif_jp)) }
    val runs = if (learner) learnerRuns(text, segments) else {
        val source = FeedbackSegment("", "", SegmentKind.Plain, null, null, text, text, null, null)
        CorrectionExplanationContent.runs(source).map { RubyRun(it.text, style = SpanStyle(fontFamily = if (it.japanese) japanese else JournalBrand.Serif)) }
    }
    RubyParagraph(runs, appearance = RubyAppearance(typography.size, if (learner) typography.family else JournalBrand.Serif,
        LocalKnownKanji.current, if (learner) Color(0xFF39582D) else PracticeColors.Ink, compact = true))
}

private fun learnerRuns(text: String, segments: List<PracticeSegment>): List<RubyRun> {
    if (segments.isEmpty()) return listOf(RubyRun(text))
    return segments.map { segment ->
        when (segment.kind) {
            "correction" -> RubyRun(segment.reading, Color(0xFFFAE7E9), underline = RubyUnderline(Color(0xFFCC6A7D)))
            "optional" -> RubyRun(segment.reading, Color(0xFFF8EFD1), underline = RubyUnderline(Color(0xFFBD9655)))
            else -> RubyRun(segment.reading)
        }
    }
}
