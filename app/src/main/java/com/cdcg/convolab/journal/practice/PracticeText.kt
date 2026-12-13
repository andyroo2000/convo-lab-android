package com.cdcg.convolab.journal.practice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.cdcg.convolab.journal.appearance.LocalJournalTypography
import com.cdcg.convolab.journal.feedback.FeedbackSegment
import com.cdcg.convolab.journal.feedback.SegmentKind
import com.cdcg.convolab.journal.text.*
import com.cdcg.convolab.ui.JournalBrand

@Composable
fun PracticeText(text: String, learner: Boolean = false, segments: List<PracticeSegment> = emptyList(), heading: Boolean = false) {
    val typography = LocalJournalTypography.current
    val runs = remember(learner, text, segments, typography.font, heading) {
        if (learner) learnerRuns(text, segments) else tutorRuns(text, typography.family, heading)
    }
    val size = if (heading) typography.size + 4 else typography.size
    RubyParagraph(runs, appearance = RubyAppearance(size, if (learner) typography.family else JournalBrand.Serif,
        LocalKnownKanji.current, if (learner) Color(0xFF39582D) else PracticeColors.Ink, compact = true))
}

private fun tutorRuns(text: String, japanese: FontFamily, heading: Boolean): List<RubyRun> {
    val source = FeedbackSegment("", "", SegmentKind.Plain, null, null, text, text, null, null)
    return CorrectionExplanationContent.runs(source).map {
        RubyRun(it.text, style = SpanStyle(fontFamily = if (it.japanese) japanese else JournalBrand.Serif,
            fontWeight = if (heading) FontWeight.SemiBold else FontWeight.Normal))
    }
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
