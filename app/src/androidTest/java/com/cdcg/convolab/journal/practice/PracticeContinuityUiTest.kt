package com.cdcg.convolab.journal.practice

import android.animation.ValueAnimator
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.takeOrElse
import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.JournalIds
import com.cdcg.convolab.journal.appearance.JournalFont
import com.cdcg.convolab.journal.appearance.JournalTypography
import com.cdcg.convolab.journal.appearance.LocalJournalTypography
import com.cdcg.convolab.journal.audio.NarrationVoice
import com.cdcg.convolab.journal.conversation.Tutor
import com.cdcg.convolab.typing.TestOutput
import com.cdcg.convolab.ui.ConvoLabTheme
import com.cdcg.convolab.ui.JournalBrand
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PracticeContinuityUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lesson = TwoPointLesson()
    private val controller = PracticeController(lesson, lesson, scope)
    private val typography = JournalTypography(JournalFont.Sans, 18)
    private val dots get() = compose.onNodeWithTag("practice-typing")
    private val bridge get() = compose.onNodeWithText("Nice, let’s take a look at the next point.")
    private val start get() = compose.onNodeWithText("Start exercise")
    private val checkIns get() = compose.onAllNodesWithText("Does that make sense so far?")
    @After fun stop() { scope.cancel() }

    @Test fun tutorNotesAndExamplesUseTheSameTypeSizeAndRespectTheJapaneseFont() {
        open()
        val teaching = lesson.first.teaching
        val example = teaching.examples.single()
        compose.onNodeWithTag("practice-explanation")
            .assert(hasAnyDescendant(hasText(teaching.explanation))).performScrollTo()
        compose.onNodeWithText("Point 1 of 2").assertIsDisplayed()
        assertType(teaching.explanation, JournalBrand.Serif)
        assertType(teaching.explanation, typography.family, teaching.explanation.indexOf("ない"))
        assertType(example.text, typography.family)
        assertType(example.translation, JournalBrand.Serif)
        assertType(lesson.answer, typography.family)
        frame("first-point")
    }

    @Test fun advancingAndStartingTheExercisePreservesBothPointsAndTheEarlierAnswer() {
        open()
        whileAdvancing {
            if (ValueAnimator.areAnimatorsEnabled()) verifySequence()
            assertSettled()
        }
        start.performScrollTo().assertIsDisplayed()
        frame("second-point")
        start.performClick()
        compose.waitUntil(5000) { controller.state.value.session?.progress?.phase == "exercise" }
        compose.onNodeWithContentDescription("Your answer").assertIsDisplayed()
        compose.onNodeWithText(lesson.second.exercise.instruction).assertIsDisplayed()
        frame("exercise")
        compose.onAllNodesWithTag("practice-explanation").assertCountEquals(2)
        compose.onNodeWithText(lesson.first.exercise.instruction).assertExists()
        bridge.assertExists()
        checkIns.assertCountEquals(2)
        compose.onNodeWithText(lesson.answer).performScrollTo().assertIsDisplayed()
    }

    @Test fun returningFromTheEntryKeepsHistoryWithoutReplayingTheTransition() {
        open()
        whileAdvancing {
            compose.onNodeWithContentDescription("Back to entry").performClick()
            compose.mainClock.advanceTimeBy(160)
            enterPractice()
            compose.mainClock.advanceTimeBy(320)
            assertSettled()
            compose.onNodeWithText(lesson.second.teaching.explanation).assertIsDisplayed()
            compose.onNodeWithText(lesson.answer).assertExists()
        }
    }

    @Test fun retryingAnInterruptedPointRevealsNotesWithoutRepeatingTheBridge() {
        lesson.failNextPoint = true
        open()
        whileAdvancing {
            bridge.assertExists()
            compose.onNodeWithText("Retry").assertIsDisplayed().performClick()
            compose.waitUntil(5000) { controller.state.value.session?.progress?.lesson == lesson.second }
            compose.mainClock.advanceTimeBy(640)
            if (ValueAnimator.areAnimatorsEnabled()) {
                bridge.assertIsDisplayed()
                dots.assertIsDisplayed()
                compose.onNodeWithText(lesson.second.teaching.explanation).assertDoesNotExist()
                compose.mainClock.advanceTimeBy(6000)
            }
            assertSettled()
            compose.onNodeWithText(lesson.second.teaching.explanation).assertIsDisplayed()
        }
    }

    private fun assertSettled() {
        dots.assertDoesNotExist()
        checkIns.assertCountEquals(2)
        bridge.assertExists()
        start.assertExists()
    }

    private fun open() {
        compose.setContent {
            ConvoLabTheme {
                CompositionLocalProvider(LocalJournalTypography provides typography) {
                    PracticeHost(controller) { PracticeInvitation(lesson.source) }
                }
            }
        }
        enterPractice()
        dots.assertDoesNotExist()
        checkIns.assertCountEquals(1)
    }

    private fun enterPractice() {
        compose.onNodeWithText("Choose practice topics").performClick()
        compose.waitUntil(5000) { controller.state.value.inLesson && !controller.state.value.sending }
    }

    private fun assertType(text: String, family: FontFamily, offset: Int = 0) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val input = layouts.single().layoutInput
        assertTrue(offset >= 0)
        val span = input.text.spanStyles.lastOrNull { offset in it.start until it.end }?.item
        assertEquals(family, span?.fontFamily ?: input.style.fontFamily)
        assertEquals(typography.size.sp, span?.fontSize?.takeOrElse { input.style.fontSize } ?: input.style.fontSize)
    }

    private fun whileAdvancing(inspect: () -> Unit) {
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithContentDescription("Next point").performClick()
            compose.waitUntil(5000) { controller.state.value.session?.progress?.topicIndex == 1 }
            compose.mainClock.advanceTimeBy(640)
            inspect()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    private fun verifySequence() {
        val notes = compose.onNodeWithText(lesson.second.teaching.explanation)
        dots.assertIsDisplayed()
        bridge.assertDoesNotExist()
        compose.onNodeWithText(lesson.answer).assertExists()
        compose.mainClock.advanceTimeBy(2300)
        bridge.assertIsDisplayed()
        dots.assertIsDisplayed()
        notes.assertDoesNotExist()
        frame("transition")
        compose.mainClock.advanceTimeBy(3200)
        notes.assertIsDisplayed()
        dots.assertIsDisplayed()
        checkIns.assertCountEquals(1)
        start.assertDoesNotExist()
        frame("check-in-typing")
        compose.mainClock.advanceTimeBy(TYPING_MS + BUBBLE_MS + 100L)
    }

    private fun frame(name: String) {
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        TestOutput.file("continuous-$name.png").outputStream().use {
            assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}

private class TwoPointLesson : PracticeGateway, PracticeStorage {
    var failNextPoint = false
    val source = PracticeSource(JournalId(JournalIds.newId()), JournalId(JournalIds.newId()))
    val first = PracticeLesson(
        PracticeTeaching("Past obligations", "Use 〜ないといけなかった to say you had to do something.",
            listOf(PracticeBlock("", "電車に乗らないといけなかった。", "I had to take the train."))),
        PracticeExercise("dialogue", "Tell a friend you had to study for a test last night.", emptyList()))
    val second = PracticeLesson(
        PracticeTeaching("Giving a reason", "Use から to explain why something happened.",
            listOf(PracticeBlock("", "雨が降ったから、家にいた。", "I stayed home because it rained."))),
        PracticeExercise("dialogue", "Tell a friend you stayed up late because you had to study.", emptyList()))
    val answer = "昨日の夜、テストの勉強をしないといけなかった。"
    private val topics = listOf(
        PracticeTopic("one", first.teaching.title, "correction", "Describe a past obligation."),
        PracticeTopic("two", second.teaching.title, "optional", "Give a reason."))
    private val turns = listOf(
        question(first),
        PracticeTurn("a", "learner", "answer", answer, emptyList(), emptyList()),
        PracticeTurn("f", "tutor", "feedback", "That’s right! You described what you had to do.", emptyList(), emptyList()))
    private var session = PracticeSession("lesson", source, 0, 1, false, null, null,
        PracticeProgress("feedback", topics, true, first, turns, topicIds = topics.map { it.id }))

    private fun question(lesson: PracticeLesson) =
        PracticeTurn("q", "tutor", "question", lesson.exercise.instruction, emptyList(), emptyList())

    override suspend fun send(id: String, request: PracticeRequest): PracticeSession {
        session = when (request.action) {
            "next" -> if (failNextPoint) session.copy(version = 2, error = "Could not finish",
                progress = session.progress.copy(topicIndex = 1, lesson = null, turns = emptyList())) else nextLesson()
            "ready" -> session.copy(version = session.version + 1,
                progress = session.progress.copy(phase = "exercise", turns = listOf(question(second))))
            else -> error("Unexpected action")
        }
        return session
    }

    private fun nextLesson() = session.copy(version = session.version + 1, error = null,
        progress = session.progress.copy(phase = "explanation", topicIndex = 1, lesson = second, turns = emptyList()))

    override suspend fun prepare(source: PracticeSource) = session
    override suspend fun get(id: String) = session
    override suspend fun retry(id: String): PracticeSession {
        check(session.error != null)
        session = nextLesson()
        return session
    }
    override suspend fun portraits(session: PracticeSession) = PracticePortraits(
        Tutor("hana", "Hana", "female", "hana-v1", null), NarrationVoice("1", "Narrator", "male-02-v2"))
    override fun read(source: PracticeSource) = PracticeDraft()
    override fun write(source: PracticeSource, draft: PracticeDraft) = Unit
}
