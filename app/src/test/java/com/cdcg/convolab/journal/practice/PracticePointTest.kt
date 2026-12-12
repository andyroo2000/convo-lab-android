package com.cdcg.convolab.journal.practice

import org.junit.Assert.*
import org.junit.Test

class PracticePointTest {
    private val lesson = PracticeProgress("exercise", listOf(
        PracticeTopic("one", "Past obligations", "correction", ""),
        PracticeTopic("two", "Giving a reason", "correction", "")
    ), true, null, emptyList(), topicIds = listOf("two", "one"))

    @Test fun followsTheSelectedOrderAndUsesFinishForTheFinalPoint() {
        assertEquals("Giving a reason", PracticePoint(lesson).title)
        val last = PracticePoint(lesson.copy(topicIndex = 1))
        assertEquals("Past obligations", last.title)
        assertEquals("finish", last.action)
        assertTrue(last.canAdvance)
        assertEquals("finish", PracticePoint(lesson.copy(topicIds = listOf("two"))).action)
    }

    @Test fun multiPointAdvancementRequiresFeedbackOrAnAcceptedAnswer() {
        assertFalse(PracticePoint(lesson.copy(phase = "explanation")).canAdvance)
        assertFalse(PracticePoint(lesson).canAdvance)
        val approved = PracticeTurn("ok", "tutor", "correct", "正解！", emptyList(), emptyList())
        val followUp = approved.copy(id = "q", kind = "question")
        val current = PracticePoint(lesson.copy(turns = listOf(approved, followUp)))
        assertTrue(current.canAdvance)
        assertEquals("next", current.action)
        assertTrue(PracticePoint(lesson.copy(phase = "feedback")).canAdvance)
    }
}
