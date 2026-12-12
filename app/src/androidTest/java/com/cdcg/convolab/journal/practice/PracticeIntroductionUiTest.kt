package com.cdcg.convolab.journal.practice

import android.animation.ValueAnimator
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.JournalIds
import com.cdcg.convolab.journal.conversation.Tutor
import com.cdcg.convolab.typing.TestOutput
import com.cdcg.convolab.ui.ConvoLabTheme
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PracticeIntroductionUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lesson = GuidedLesson()
    private val controller = PracticeController(lesson, lesson, scope)
    private val checkIn get() = compose.onNodeWithText("Does that make sense so far?")
    private val start get() = compose.onNodeWithText("Start exercise")
    private val dots get() = compose.onNodeWithTag("practice-typing")
    @After fun stop() { scope.cancel() }

    @Test fun selectingJustTheSecondPointShowsPreparationThenAnAnimatedCheckIn() {
        open()
        compose.onNodeWithText("Making the final assignment clear").performClick()
        compose.onNodeWithText("Start practice").performScrollTo().performClick()
        compose.waitUntil(5000) { lesson.chosen != null }
        assertEquals(listOf("second"), lesson.chosen)
        assertPreparing()
        frame("preparing")
        lesson.submitted.complete(Unit)
        compose.waitUntil(5000) { controller.state.value.session?.busy == true }
        assertPreparing()
        revealExplanation()
        start.performScrollTo().performClick()
        compose.onNodeWithContentDescription("Your answer").assertIsDisplayed()
        compose.onNodeWithText("Say something else").assertDoesNotExist()
        compose.onNodeWithText("Keep practicing").assertDoesNotExist()
        frame("exercise")
    }

    @Test fun anExistingExplanationOpensImmediatelyAndAllowsQuestions() {
        lesson.restored = true
        open()
        checkIn.assertExists()
        dots.assertDoesNotExist()
        start.assertExists()
        compose.onNodeWithContentDescription("Practice options").performClick()
        compose.onNodeWithText("Ask your tutor").performClick()
        start.assertDoesNotExist()
        compose.onNodeWithContentDescription("Message your tutor").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cancel message").performClick()
        dots.assertDoesNotExist()
        start.assertExists()
    }

    @Test fun shortBubblesShrinkAndLongBubblesLeaveSpaceOnTheOppositeSide() {
        val longText = "A longer sentence that wraps across several lines."
        compose.setContent { ConvoLabTheme {
            Column(Modifier.width(300.dp)) {
                PracticeBubble(PracticePortraits()) { PracticeText("Hi") }
                PracticeBubble(PracticePortraits(), learner = true) { PracticeText("はい") }
                PracticeBubble(PracticePortraits()) { PracticeText(longText) }
                PracticeBubble(PracticePortraits(), learner = true) { PracticeText(longText + "!") }
            }
        } }
        fun bounds(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot()
        assertTrue(bounds("Hi").right < 170.dp)
        assertTrue(bounds("はい").left > 130.dp)
        assertTrue(bounds(longText).right <= 265.dp)
        assertTrue(bounds(longText + "!").left >= 35.dp)
    }

    private fun open() {
        compose.setContent { ConvoLabTheme { PracticeHost(controller) { PracticeInvitation(lesson.source) } } }
        compose.onNodeWithText("Choose practice topics").performClick()
        compose.waitUntil(5000) { controller.state.value.session != null && !controller.state.value.sending }
    }

    private fun assertPreparing() {
        compose.onNodeWithTag("journal-thinking").assertIsDisplayed()
        compose.onNodeWithText("Your tutor is preparing your practice…").assertIsDisplayed()
        compose.onNodeWithText("Start practice").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your answer").assertDoesNotExist()
    }

    private fun revealExplanation() {
        compose.mainClock.autoAdvance = false
        try {
            lesson.generated.complete(Unit)
            compose.waitUntil(8000) { controller.state.value.session?.progress?.phase == "explanation" }
            compose.mainClock.advanceTimeBy(160)
            compose.onNodeWithText("Make “final” describe the right thing").assertIsDisplayed()
            if (ValueAnimator.areAnimatorsEnabled()) {
                checkIn.assertDoesNotExist()
                compose.mainClock.advanceTimeBy(800)
                dots.assertIsDisplayed()
                start.assertDoesNotExist()
                frame("typing")
                compose.mainClock.advanceTimeBy(1400)
            }
            dots.assertDoesNotExist()
            checkIn.assertExists()
            start.assertExists()
            frame("explanation")
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    private fun frame(name: String) {
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        TestOutput.file("guided-$name.png").outputStream().use {
            assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}

private class GuidedLesson : PracticeGateway, PracticeStorage {
    val source = PracticeSource(JournalId(JournalIds.newId()), JournalId(JournalIds.newId()))
    private val topics = listOf(
        PracticeTopic("first", "Adjective sentence endings", "correction", "Practice casual endings."),
        PracticeTopic("second", "Making the final assignment clear", "optional", "Make it clear which assignment was the last one.")
    )
    private val initial = PracticeSession("lesson", source, 0, 1, false, null, null,
        PracticeProgress("topics", topics, true, null, emptyList()))
    private val question = PracticeExercise("dialogue", "Tell your friend you finished your final university assignment in one casual sentence.",
        listOf(PracticeBlock("A", "宿題[しゅくだい]はもう終わった？", "Have you finished your homework yet?")))
    private val teaching = PracticeTeaching("Make “final” describe the right thing",
        "Put 最後の directly before 宿題[しゅくだい] to describe the last assignment.",
        listOf(PracticeBlock("", "これは今年の最後のテストです。", "This is the final test of the year.")))
    private val ready = initial.copy(version = 3, progress = initial.progress.copy(phase = "explanation",
        lesson = PracticeLesson(teaching, question), topicIds = listOf("second")))
    var restored = false
    @Volatile var chosen: List<String>? = null
    val submitted = CompletableDeferred<Unit>()
    val generated = CompletableDeferred<Unit>()
    override suspend fun prepare(source: PracticeSource) = if (restored) ready else initial
    override suspend fun get(id: String): PracticeSession {
        if (chosen == null) return prepare(source)
        generated.await()
        return ready
    }
    override suspend fun send(id: String, request: PracticeRequest): PracticeSession {
        if (request.action == "select") {
            chosen = request.topicIds
            submitted.await()
            return initial.copy(version = 2, busy = true)
        }
        check(request.action == "ready")
        val turn = PracticeTurn("q", "tutor", "question", question.instruction, question.blocks, emptyList())
        return ready.copy(version = 4, progress = ready.progress.copy(phase = "exercise", turns = listOf(turn)))
    }
    override suspend fun retry(id: String) = error("Unexpected retry")
    override suspend fun portraits(session: PracticeSession) = PracticePortraits(Tutor("hana", "Hana", "female", "hana-v1", null))
    override fun read(source: PracticeSource) = PracticeDraft()
    override fun write(source: PracticeSource, draft: PracticeDraft) = Unit
}
