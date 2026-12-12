package com.cdcg.convolab.journal.practice

import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.JournalIds
import com.cdcg.convolab.ui.ConvoLabTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PracticeMotionUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val source = PracticeSource(JournalId(JournalIds.newId()), JournalId(JournalIds.newId()))
    private val answer = PracticeTurn("a", "learner", "answer", "図書館に行きました。", emptyList(), emptyList())
    private val receipt = PracticeTurn("r", "tutor", "correct", "正解！", emptyList(), emptyList(), "に marks the destination.")
    private val prompt = PracticeTurn("q", "tutor", "question", "What did you read?", emptyList(), emptyList())
    private val reviewed = listOf(answer, receipt)
    private val note = "That’s right, に marks the destination."
    private val scroll = ScrollState(0)
    private var state by mutableStateOf(snapshot(emptyList()))

    @Test fun delayedQuestionReplacesTheWaitingDotsWithoutAnotherPause() {
        val exchange = mount("answer", snapshot(reviewed, busy = true))
        compose.mainClock.advanceTimeBy(2700)
        compose.onNodeWithText(note).assertIsDisplayed()
        compose.onNodeWithTag("practice-typing").assertIsDisplayed()
        compose.runOnUiThread { state = snapshot(reviewed + prompt) }
        compose.mainClock.advanceTimeBy(680)
        compose.onAllNodesWithText(note).assertCountEquals(1)
        compose.onNodeWithText(prompt.text).assertIsDisplayed()
        compose.onNodeWithTag("practice-typing").assertDoesNotExist()
        assertTrue(exchange.complete)
    }

    @Test fun aFinalUnannotatedApprovalNeverShowsEmptyDots() {
        val exchange = mount("answer", snapshot(listOf(answer, receipt.copy(reinforcement = null))))
        compose.mainClock.advanceTimeBy(900)
        compose.onNodeWithContentDescription("Correct").assertIsDisplayed()
        compose.onNodeWithTag("practice-typing").assertDoesNotExist()
        assertTrue(exchange.complete)
    }

    @Test fun readyShowsTheNewPromptButNeverReplaysAnOldAnswer() {
        val history = snapshot(reviewed)
        val exchange = mount("ready", snapshot(reviewed + prompt), history)
        assertFalse(exchange.isNew(receipt.id))
        assertTrue(exchange.isNew(prompt.id))
        compose.mainClock.advanceTimeBy(320)
        compose.onNodeWithTag("practice-typing").assertIsDisplayed()
        compose.onNodeWithText(prompt.text).assertDoesNotExist()
        compose.mainClock.advanceTimeBy(1550)
        compose.onNodeWithText(prompt.text).assertIsDisplayed()
        assertTrue(exchange.complete)
    }

    @Test fun unreviewedFeedbackGoesFromDotsToTextWithoutAReaction() {
        val feedback = prompt.copy(kind = "feedback", text = "Try the past tense here.")
        val exchange = mount("answer", snapshot(listOf(answer, feedback)))
        compose.mainClock.advanceTimeBy(750)
        compose.onNodeWithTag("practice-typing").assertIsDisplayed()
        compose.onNodeWithText(feedback.text).assertDoesNotExist()
        compose.mainClock.advanceTimeBy(1550)
        compose.onNodeWithText(feedback.text).assertIsDisplayed()
        compose.onNodeWithContentDescription("Correct").assertDoesNotExist()
        assertTrue(exchange.complete)
    }

    @Test fun chatUsesTheNetworkWaitAndDoesNotRepeatTheSubmittedText() {
        val text = "もう一つ例をください。"
        val draft = snapshot(emptyList()).copy(asking = true)
        val initial = draft.copy(draft = PracticeDraft(replies = mapOf(draft.step to text)))
        val exchange = mount("message", snapshot(emptyList(), busy = true), initial)
        compose.mainClock.advanceTimeBy(1620)
        compose.onNodeWithText(text).assertIsDisplayed()
        compose.onNodeWithTag("practice-typing").assertIsDisplayed()
        val turns = listOf(answer.copy(kind = "message", text = text), prompt.copy(kind = "feedback"))
        compose.runOnUiThread { state = snapshot(turns) }
        compose.mainClock.advanceTimeBy(680)
        compose.onAllNodesWithText(text).assertCountEquals(1)
        compose.onNodeWithText(prompt.text).assertIsDisplayed()
        assertTrue(exchange.complete)
    }

    private fun mount(action: String, sent: PracticeState, initial: PracticeState = state): PracticeExchange {
        val exchange = PracticeExchange(initial, action, scroll)
        state = sent
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ConvoLabTheme {
                Column(Modifier.width(340.dp).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    PracticeTranscript(state, requireNotNull(state.session), exchange.takeUnless { it.complete })
                }
            }
        }
        return exchange
    }

    private fun snapshot(turns: List<PracticeTurn>, busy: Boolean = false): PracticeState {
        val progress = PracticeProgress("exercise", emptyList(), true, null, turns)
        return PracticeState(session = PracticeSession("lesson", source, 0, 1, busy, null, null, progress))
    }
}
