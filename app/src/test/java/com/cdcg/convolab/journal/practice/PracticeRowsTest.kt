package com.cdcg.convolab.journal.practice

import org.junit.Assert.*
import org.junit.Test

class PracticeRowsTest {
    private val answer = PracticeTurn("a1", "learner", "answer", "図書館に行きました。", emptyList(), emptyList())
    private val receipt = PracticeTurn("r1", "tutor", "correct", "正解！", emptyList(), emptyList(), "に marks the destination.")
    private val question = PracticeTurn("q2", "tutor", "question", "Where did you go?", emptyList(), emptyList())
    private val note = "That’s right, に marks the destination."

    @Test fun onlyTheNextTutorQuestionGetsTheReviewedNote() {
        val nextAnswer = answer.copy(id = "a2")
        val nextReceipt = receipt.copy(id = "r2", reinforcement = null)
        val rows = practiceRows(listOf(answer, receipt, question, nextAnswer, nextReceipt, question.copy(id = "q3")))
        assertEquals(listOf("a1", "q2", "a2", "q3"), rows.map { it.turn.id })
        assertEquals(listOf("r1", "r2"), rows.mapNotNull { it.reaction?.receiptId })
        assertEquals(listOf(null, note, null, null), rows.map { it.note })
        assertEquals(listOf(false, true, false, false), rows.map { it.needsCue })
    }

    @Test fun pendingAndRetriedExerciseKeepsOneNoteAndTheSameReaction() {
        val pending = practiceRows(listOf(answer, receipt))
        assertTrue(pending.last().noteOnly)
        assertEquals(note, pending.last().note)
        val retried = practiceRows(listOf(answer, receipt, question))
        assertEquals(pending.first(), retried.first())
        assertEquals(listOf(note), retried.mapNotNull { it.note })
        assertFalse(retried.last().noteOnly)
    }

    @Test fun preserveCapitalizedEnglishAndAvoidRepeatingTheCue() {
        val rows = practiceRows(listOf(answer, receipt.copy(reinforcement = " Use に here. "), question.copy(text = "Now try this one. What did you eat?")))
        assertEquals("That’s right. Use に here.", rows.last().note)
        assertFalse(rows.last().needsCue)
    }

    @Test fun existingAcknowledgmentsAndPromptPrefixesAreNotDuplicated() {
        for (line in listOf("That’s right, に marks the destination.", "That's right. Use に here.")) {
            val rows = practiceRows(listOf(answer, receipt.copy(reinforcement = line), question.copy(text = "Now try this one: Where did you go?")))
            assertEquals(line, rows.last().note)
            assertFalse(rows.last().needsCue)
        }
    }

    @Test fun shuffledReactionsAgreeAcrossClientsAfterReload() {
        val turns = (1..6).flatMap { listOf(answer.copy(id = "$it-answer"), receipt.copy(id = "$it-tutor", reinforcement = null)) }
        val rows = practiceRows(turns)
        assertEquals(listOf("🙌", "💕", "❤️", "💮", "💚", "💕"), rows.map { it.reaction?.emoji })
        assertEquals(rows, practiceRows(turns.map { it.copy() }))
        assertEquals(rows.take(4), practiceRows(turns.take(8)))
    }

    @Test fun keepUnpairedReceiptsMessagesAndFeedbackInPlace() {
        val turns = listOf(receipt, answer, receipt.copy(kind = "feedback"), question, answer.copy(kind = "message"), receipt)
        assertEquals(turns.map { PracticeRow(it) }, practiceRows(turns))
    }

    @Test fun neverReplaceAnAttachedReceiptOrLeakItsNoteAcrossAnotherTurn() {
        val another = receipt.copy(id = "r2")
        val rows = practiceRows(listOf(answer, receipt, another, question))
        assertEquals(receipt.id, rows.first().reaction?.receiptId)
        assertEquals(PracticeRow(receipt, note = note), rows[1])
        assertEquals(PracticeRow(another), rows[2])
        assertNull(rows.last().note)
    }
}
