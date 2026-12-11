package com.cdcg.convolab.journal.practice

import org.junit.Assert.assertEquals
import org.junit.Test

class PracticeRowsTest {
    private val answer = PracticeTurn("a1", "learner", "answer", "図書館に行きました。", emptyList(), emptyList())
    private val receipt = PracticeTurn("r1", "tutor", "correct", "正解！", emptyList(), emptyList(), "に marks the destination.")
    private val question = PracticeTurn("q2", "tutor", "question", "Where did you go?", emptyList(), emptyList())

    @Test fun correctReceiptStaysOnItsOwnAnswerWhenAnotherQuestionArrives() {
        val nextAnswer = answer.copy(id = "a2")
        val nextReceipt = receipt.copy(id = "r2", reinforcement = null)
        val rows = practiceRows(listOf(answer, receipt, question, nextAnswer, nextReceipt))
        assertEquals(listOf(PracticeRow(answer, receipt), PracticeRow(question), PracticeRow(nextAnswer, nextReceipt)), rows)
    }

    @Test fun keepUnpairedReceiptsMessagesAndFeedbackInPlace() {
        val turns = listOf(receipt, answer, receipt.copy(kind = "feedback"), question, answer.copy(kind = "message"), receipt)
        assertEquals(turns.map { PracticeRow(it) }, practiceRows(turns))
    }

    @Test fun neverReplaceAnAttachedReceiptWithALaterOne() {
        val another = receipt.copy(id = "r2")
        assertEquals(listOf(PracticeRow(answer, receipt), PracticeRow(another)), practiceRows(listOf(answer, receipt, another)))
    }
}
