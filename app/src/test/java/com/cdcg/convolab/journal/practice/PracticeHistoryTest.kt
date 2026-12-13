package com.cdcg.convolab.journal.practice

import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.JournalIds
import org.junit.Assert.*
import org.junit.Test

class PracticeHistoryTest {
    private val source = PracticeSource(JournalId(JournalIds.newId()), JournalId(JournalIds.newId()))
    private val lesson = PracticeLesson(
        PracticeTeaching("Past obligations", "Use 〜ないといけなかった.", emptyList()),
        PracticeExercise("dialogue", "Tell a friend.", emptyList())
    )
    private val answer = PracticeTurn("a", "learner", "answer", "帰らないといけなかった。", emptyList(), emptyList())
    private val first = PracticeProgress("feedback", emptyList(), true, lesson, listOf(answer),
        topicIds = listOf("a", "b", "c"))
    private val session = PracticeSession("s", source, 1, 2, false, null, null, first)
    private val initial = PracticeState(source, session)
    private val queued = session.copy(version = 3, busy = true, progress = first.copy(
        topicIndex = 1, turns = emptyList(), lesson = null
    ))
    private val second = session.copy(version = 4, progress = queued.progress.copy(
        phase = "explanation", lesson = lesson.copy(teaching = lesson.teaching.copy(title = "Another point"))
    ))

    @Test fun aSlowPointArchivesOnceWhileKeepingTheGradedTurnsSeparate() {
        val waiting = initial.acceptSession(queued)
        assertNull(waiting.preparation())
        assertEquals(listOf(first), waiting.history)
        assertEquals(Introduction.TypingBridge, waiting.startIntroduction(0, motion = true))
        val arrived = waiting.acceptSession(queued).acceptSession(second)
        assertEquals(listOf(first), arrived.history)
        assertTrue(arrived.session!!.progress.turns.isEmpty())
        assertEquals(Introduction.Ready, arrived.startIntroduction(1, motion = true))
        assertSame(arrived, arrived.acceptSession(queued))
        assertFalse(PracticePresentation(arrived, null, Introduction.Ready).opensAtTop)
    }

    @Test fun anInstantPointAndALaterAdvanceRetainEarlierPointsInOrder() {
        val arrived = initial.acceptSession(second)
        val third = second.copy(version = 5, progress = second.progress.copy(topicIndex = 2))
        val result = arrived.acceptSession(third)
        assertEquals(listOf(first, second.progress), result.history)
        assertEquals(Introduction.TypingBridge, result.startIntroduction(1, motion = true))
        assertEquals(Introduction.Ready, result.startIntroduction(1, motion = false))
        assertEquals(Introduction.Ready, result.startIntroduction(2, motion = true))
    }

    @Test fun restartRevisionAndChangedTopicOrderDropOldMessages() {
        val arrived = initial.acceptSession(second)
        val progress = second.progress
        val replacements = listOf(
            second.copy(id = "other", version = 1),
            second.copy(replyRevision = 2),
            second.copy(progress = progress.copy(phase = "topics")),
            second.copy(progress = progress.copy(topicIndex = 0)),
            second.copy(progress = progress.copy(topicIds = first.topicIds.reversed()))
        )
        replacements.forEach { assertTrue(arrived.acceptSession(it).history.isEmpty()) }
        val stale = second.copy(source = source.copy(analysisId = JournalId(JournalIds.newId())))
        assertSame(arrived, arrived.acceptSession(stale))
    }

    @Test fun aFailedPointKeepsTheTranscriptAndRetryAvailable() {
        val waiting = initial.acceptSession(queued)
        val failed = waiting.acceptSession(queued.copy(busy = false, error = "Retry"))
        assertNull(failed.preparation())
        assertEquals("Retry", failed.statusError)
        val retried = failed.acceptSession(second)
        assertEquals(listOf(first), retried.history)
        assertEquals(Introduction.Ready, failed.startIntroduction(1, motion = true))
        assertEquals(Introduction.TypingNotes, waiting.startIntroduction(1, motion = true))
        assertEquals(Introduction.TypingNotes, retried.startIntroduction(1, motion = true, retryNotes = true))
        assertEquals(Introduction.Ready, retried.startIntroduction(1, motion = false, retryNotes = true))
    }

    @Test fun retryingNotesFollowsTheSameCheckInSequenceWithoutTheBridge() {
        val stages = generateSequence(Introduction.TypingNotes) { it.next.takeUnless { step -> step.settled } }
        assertEquals(listOf(Introduction.TypingNotes, Introduction.Notes, Introduction.Reading,
            Introduction.TypingPrompt, Introduction.Prompt), stages.toList())
    }

    @Test fun anInitialLessonSkipsTheBridgeAndRestoredLessonsSkipTheDelay() {
        val restored = PracticeState(source, second)
        assertEquals(Introduction.Initial, restored.startIntroduction(null, motion = true))
        assertEquals(Introduction.Ready, restored.startIntroduction(1, motion = true))
        assertEquals(Introduction.Ready, restored.startIntroduction(null, motion = false))
        assertEquals(Introduction.Ready, initial.startIntroduction(null, motion = true))
    }
}
