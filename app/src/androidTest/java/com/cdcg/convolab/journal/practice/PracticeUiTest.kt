package com.cdcg.convolab.journal.practice

import android.animation.ValueAnimator
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.Key
import com.cdcg.convolab.journal.audio.NarrationVoice
import com.cdcg.convolab.journal.conversation.Tutor
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.JournalIds
import com.cdcg.convolab.typing.TestOutput
import com.cdcg.convolab.ui.ConvoLabTheme
import com.cdcg.convolab.ui.AccountMenu
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.*
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PracticeUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @After fun stop() { scope.cancel() }

    @Test fun feedbackCanOpenAndCancelASeparateGrowingMessage() {
        val api = PracticeUiGateway()
        val controller = mount(api)
        askTutor()
        val message = compose.onNodeWithContentDescription("Message your tutor")
        compose.onNodeWithText("Keep practicing").assertDoesNotExist()
        compose.onNodeWithContentDescription("Send message").assertDoesNotExist()
        message.performTextInput("一行")
        val initialHeight = message.fetchSemanticsNode().boundsInRoot.height
        message.performTextReplacement("一行\n二行\n三行")
        compose.waitForIdle()
        assertTrue(message.fetchSemanticsNode().boundsInRoot.height > initialHeight)
        compose.onNodeWithContentDescription("Send message").assertIsDisplayed()
        frame(300, "message")
        val close = compose.onNodeWithContentDescription("Cancel message")
        close.performClick()
        message.assertDoesNotExist()
        askTutor()
        message.assertTextContains("一行\n二行\n三行")
        close.performClick()
        compose.onNodeWithText("Another example, please").assertDoesNotExist()
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        assertTrue(device.takeScreenshot(TestOutput.file("journal-practice-feedback.png")))
        compose.onNodeWithContentDescription("Finish practice").performClick()
        compose.waitUntil(5000) { controller.state.value.session?.progress?.phase == "complete" }
        assertEquals("finish", api.sent)
        compose.onNodeWithText("Practice again").performScrollTo().assertIsDisplayed()
    }
    @Test fun reviewedAnswerShowsNextQuestionAndKeepsMoveOnAvailable() {
        val api = PracticeUiGateway(startInExercise = true)
        val controller = mount(api)
        compose.onNodeWithContentDescription("Send answer").assertDoesNotExist()
        compose.onNodeWithText("Say something else").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your answer").performTextInput("おもしろかったです")
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
        compose.onNodeWithContentDescription("Send answer").performClick()
        compose.waitUntil(5000) { controller.state.value.session?.version == 2 }
        compose.onNodeWithText("Describe yesterday’s dinner.").assertExists()
        compose.onNodeWithText("いいですね！").assertDoesNotExist()
        compose.onNodeWithText("正解！").assertDoesNotExist()
        val reaction = compose.onNodeWithContentDescription("Correct").assertIsDisplayed().getUnclippedBoundsInRoot()
        val note = compose.onNodeWithText("That’s right, かった marks the past tense here.").getUnclippedBoundsInRoot()
        val cue = compose.onNodeWithText("Now try this one.").getUnclippedBoundsInRoot()
        val next = compose.onNodeWithText("Describe yesterday’s dinner.").getUnclippedBoundsInRoot()
        val answer = compose.onNodeWithText("おもしろかったです").getUnclippedBoundsInRoot()
        assertTrue(reaction.left < answer.left && reaction.right < answer.right)
        assertTrue(reaction.bottom <= note.top && note.bottom <= cue.top && cue.bottom <= next.top)
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        assertTrue(device.takeScreenshot(TestOutput.file("journal-practice-reaction.png")))
        compose.onNodeWithText("Another example, please").assertDoesNotExist()
        compose.onNodeWithText("Keep practicing").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your answer").assertIsDisplayed()
        compose.runOnIdle { controller.edit("未送信") }
        compose.onNodeWithContentDescription("Next point").assertIsEnabled().performClick()
        compose.onNodeWithText("Keep writing").performClick()
        compose.onNodeWithContentDescription("Your answer").assertTextContains("未送信")
        assertEquals("answer", api.sent)
        compose.onNodeWithContentDescription("Next point").performClick()
        compose.onNodeWithText("Discard and continue").performClick()
        compose.waitUntil(5000) { controller.state.value.session?.progress?.phase == "complete" }
        assertEquals("next", api.sent)
        assertTrue(controller.state.value.reply.isEmpty())
    }

    @Test fun answerMotionKeepsTheNextPromptAndActionsHiddenUntilExpansion() {
        val controller = mount(PracticeUiGateway(startInExercise = true))
        compose.runOnIdle { controller.edit("おもしろかったです") }
        val submit = compose.onNodeWithContentDescription("Send answer").assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        try {
            submit.performClick()
            compose.waitUntil(5000) { controller.state.value.session?.version == 2 }
            frame(160, "outgoing")
            if (ValueAnimator.areAnimatorsEnabled()) {
                compose.onNodeWithContentDescription("Correct").assertDoesNotExist()
                frame(368, "pop")
            }
            val reaction = compose.onNodeWithContentDescription("Correct").assertIsDisplayed()
            if (ValueAnimator.areAnimatorsEnabled()) assertReplyFrames(reaction)
            compose.onNodeWithTag("practice-typing").assertDoesNotExist()
            compose.onNodeWithText("Describe yesterday’s dinner.").assertIsDisplayed()
            compose.onNodeWithContentDescription("Your answer").assertExists()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    private fun assertReplyFrames(reaction: SemanticsNodeInteraction) {
        frame(656, "dots")
        compose.onNodeWithTag("practice-typing").assertIsDisplayed()
        compose.onNodeWithText("Describe yesterday’s dinner.").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your answer").assertDoesNotExist()
        val before = reaction.getUnclippedBoundsInRoot().top
        frame(864, "expand")
        frame(192, "crossfade")
        frame(448, "ready")
        assertTrue(reaction.getUnclippedBoundsInRoot().top <= before)
    }

    private fun frame(elapsed: Long, name: String) {
        compose.mainClock.advanceTimeBy(elapsed)
        compose.waitForIdle()
        val frame = compose.onRoot().captureToImage().asAndroidBitmap()
        TestOutput.file("practice-motion-$name.png").outputStream().use {
            assertTrue(frame.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }


    @Test fun hardwareEnterSendsAndShiftEnterAddsANewLine() {
        val controller = mount(PracticeUiGateway(startInExercise = true))
        val field = compose.onNodeWithContentDescription("Your answer")
        field.performTextInput("一行")
        field.performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Enter) } }
        compose.waitForIdle()
        assertEquals("一行\n", controller.state.value.reply)
        field.performTextInput("二行")
        field.performKeyInput { pressKey(Key.Enter) }
        compose.waitUntil(5000) { controller.state.value.session?.version == 2 }
        assertEquals("一行\n二行", controller.state.value.session?.progress?.turns?.get(1)?.text)
    }

    @Test fun askingDuringAnExercisePreservesTheUnsentAnswer() {
        val controller = mount(PracticeUiGateway(startInExercise = true))
        compose.runOnIdle { controller.edit("途中の答え") }
        compose.onNodeWithContentDescription("Practice options").performClick()
        compose.onNodeWithText("Skip to next point").assertDoesNotExist()
        compose.onNodeWithText("Ask your tutor").performClick()
        compose.onNodeWithContentDescription("Message your tutor").performTextInput("教えてください")
        compose.onNodeWithContentDescription("Cancel message").performClick()
        compose.onNodeWithContentDescription("Your answer").assertTextContains("途中の答え")
    }

    private fun askTutor() {
        compose.onNodeWithContentDescription("Practice options").performClick()
        compose.onNodeWithText("Ask your tutor").performClick()
    }

    @Test fun earlyFinishAsksBeforeDiscardingAndKeepsWritingOnCancel() {
        val api = PracticeUiGateway(startInExercise = true)
        val controller = mount(api)
        compose.runOnIdle { controller.edit("まだ書いています") }
        compose.onNodeWithContentDescription("Practice options").performClick()
        compose.onNodeWithText("Finish for now").performClick()
        compose.onNodeWithText("Keep writing").performClick()
        assertNull(api.sent)
        compose.onNodeWithContentDescription("Your answer").assertTextContains("まだ書いています")
    }

    @Test fun finalPointAsksBeforeFinishingWithAnUnsentAnswer() {
        val api = PracticeUiGateway(startInExercise = true, multiple = false)
        val controller = mount(api)
        compose.runOnIdle { controller.edit("未送信") }
        compose.onNodeWithContentDescription("Finish practice").performClick()
        compose.onNodeWithText("Discard your answer?").assertIsDisplayed()
        assertNull(api.sent)
        compose.onNodeWithText("Discard and continue").performClick()
        compose.waitUntil(5000) { controller.state.value.session?.progress?.phase == "complete" }
        assertEquals("finish", api.sent)
        assertTrue(controller.state.value.reply.isEmpty())
    }

    @Test fun aNarrowHeaderStaysPinnedAndCanReturnToTheLatestMessage() {
        val api = PracticeUiGateway(startInExercise = true, longHistory = true)
        val controller = makeController(api)
        compose.setContent {
            val state by controller.state.collectAsState()
            ConvoLabTheme { Box(Modifier.width(320.dp)) {
                PracticeScreen(state, controller, menu = { AccountMenu("Akiko", {}, null) })
            } }
        }
        compose.runOnIdle { controller.open(api.source) }
        compose.waitUntil(5000) { controller.state.value.session != null }
        val log = compose.onNodeWithTag("practice-transcript")
        val header = compose.onNodeWithTag("practice-header")
        val top = header.getUnclippedBoundsInRoot()
        val field = compose.onNodeWithContentDescription("Your answer")
        val bottom = field.getUnclippedBoundsInRoot()
        compose.onNodeWithContentDescription("Next point").assertIsNotEnabled()
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.onNodeWithText("Past obligations").assertIsDisplayed()
        log.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -100000f) }
        frame(500, "header-top")
        log.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 450f) }
        frame(500, "header-scrolled")
        assertEquals(top, header.getUnclippedBoundsInRoot())
        assertEquals(bottom, field.getUnclippedBoundsInRoot())
        compose.onNodeWithText("↓ Latest message").assertIsDisplayed().performClick()
        compose.onNodeWithText("↓ Latest message").assertDoesNotExist()
        compose.onNodeWithText("Reply to your friend now.").assertIsDisplayed()
    }

    @Test fun backReturnsToTheEntryWithTheUnsentReplyIntact() {
        val api = PracticeUiGateway(startInExercise = true)
        val controller = makeController(api)
        compose.setContent {
            ConvoLabTheme { PracticeHost(controller) { PracticeInvitation(api.source) } }
        }
        val invitation = compose.onNodeWithText("Choose practice topics")
        invitation.performClick()
        compose.waitUntil(5000) { controller.state.value.session != null }
        compose.onNodeWithContentDescription("Next point").assertIsNotEnabled()
        compose.runOnIdle { controller.edit("未送信") }
        compose.onNodeWithContentDescription("Back to entry").performClick()
        invitation.assertIsDisplayed().performClick()
        compose.waitUntil(5000) { controller.state.value.inLesson && !controller.state.value.sending }
        compose.onNodeWithContentDescription("Your answer").assertTextContains("未送信")
        assertNull(api.sent)
    }

    @Test fun feedbackOffersOnlyContinuationAndTheNextPointWhenOneRemains() {
        val api = PracticeUiGateway(multiple = true)
        mount(api)
        compose.onNodeWithContentDescription("Next point").assertIsDisplayed()
        compose.onNodeWithText("Say something else").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your answer").assertDoesNotExist()
        compose.onNodeWithText("Keep practicing").assertIsDisplayed().performClick()
        compose.waitUntil(5000) { api.sent == "another" }
    }

    @Test fun receivedNotesAppearOnlyOnAnnotatedReceipts() {
        val session = receivedSession()
        assertEquals(listOf("second"), session.progress.topicIds)
        assertFalse(PracticePoint(session.progress).hasNext)
        compose.setContent { ConvoLabTheme {
            Column(Modifier.width(300.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                PracticeTranscript(PracticeState(portraits = fixturePortraits), session)
            }
        } }
        compose.onNodeWithTag("practice-typing").assertDoesNotExist()
        compose.onAllNodesWithContentDescription("Correct").assertCountEquals(3)
        compose.onAllNodesWithText("That’s right, に marks the destination.").assertCountEquals(1)
        compose.onNodeWithText("Now try this one.").assertDoesNotExist()
        compose.onNodeWithText("正解！").assertDoesNotExist()
        compose.onNodeWithText("null").assertDoesNotExist()
    }

    @Test fun lastReviewedNoteIsVisibleAtCompletionWithoutAnotherPrompt() {
        val received = receivedSession()
        val completed = received.copy(progress = received.progress.copy(phase = "complete"))
        val controller = makeController(PracticeUiGateway())
        compose.setContent { ConvoLabTheme { PracticeScreen(PracticeState(session = completed, portraits = fixturePortraits), controller) } }
        compose.onNodeWithContentDescription("Correct").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("That’s right, に marks the destination.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Now try this one.").assertDoesNotExist()
        compose.onNodeWithText("Practice again").performScrollTo().assertIsDisplayed()
    }

    private fun receivedSession(): PracticeSession {
        val payload = JSONObject("""
            {
              "id":"${JournalIds.newId()}", "entryId":"${JournalIds.newId()}", "analysisId":"${JournalIds.newId()}",
              "replyRevision":0, "version":2, "busy":false,
              "state":{"phase":"exercise", "topics":[], "topicsReady":true, "topicIndex":0, "topicIds":["second"], "turns":[
                {"id":"a1","role":"learner","kind":"answer","text":"はい","blocks":[],"segments":[]},
                {"id":"c1","role":"tutor","kind":"correct","text":"正解！","blocks":[],"segments":[]},
                {"id":"a2","role":"learner","kind":"answer","text":"そうです","blocks":[],"segments":[]},
                {"id":"c2","role":"tutor","kind":"correct","text":"正解！","blocks":[],"segments":[],"reinforcement":null},
                {"id":"a3","role":"learner","kind":"answer","text":"図書館に行きました。","blocks":[],"segments":[]},
                {"id":"c3","role":"tutor","kind":"correct","text":"正解！","blocks":[],"segments":[],"reinforcement":"に marks the destination."}
              ]}
            }
        """)
        return PracticeJson.session(payload)
    }

    @Test fun correctionInvitationWarmsSilentlyThenOpensDirectly() {
        val api = PracticeUiGateway()
        val controller = makeController(api)
        compose.setContent {
            ConvoLabTheme { PracticeHost(controller) { PracticeInvitation(api.source) } }
        }
        compose.waitUntil(5000) { api.prepared }
        compose.onNodeWithText("Choose practice topics").assertIsDisplayed().performClick()
        compose.waitUntil(5000) { controller.state.value.session != null }
        compose.onNodeWithText("Open practice").assertDoesNotExist()
        compose.onNodeWithText("Exercises").assertDoesNotExist()
        compose.onNodeWithContentDescription("Finish practice").assertIsDisplayed()
        compose.onNodeWithText("Keep practicing").assertIsDisplayed()
    }

    private fun makeController(api: PracticeUiGateway): PracticeController {
        val storage = object : PracticeStorage {
            override fun read(source: PracticeSource) = PracticeDraft()
            override fun write(source: PracticeSource, draft: PracticeDraft) = Unit
        }
        return PracticeController(api, storage, scope)
    }

    private fun mount(api: PracticeUiGateway): PracticeController {
        val controller = makeController(api)
        compose.setContent {
            val state by controller.state.collectAsState()
            ConvoLabTheme { PracticeScreen(state, controller) }
        }
        compose.runOnIdle { controller.open(api.source) }
        compose.waitUntil(5000) { controller.state.value.session != null }
        return controller
    }

}

private val fixturePortraits = PracticePortraits(
    Tutor("hana", "Hana", "female", "hana-v1", null),
    NarrationVoice("1", "Narrator", "male-02-v2")
)

private class PracticeUiGateway(startInExercise: Boolean = false, multiple: Boolean = startInExercise, longHistory: Boolean = false) : PracticeGateway {
    val source = PracticeSource(JournalId(JournalIds.newId()), JournalId(JournalIds.newId()))
    private val turns = listOf(
        PracticeTurn("question", "tutor", "question", "Tell your friend that the movie was interesting.", listOf(PracticeBlock("A", "映画[えいが]はどうでしたか。", "How was the movie?")), emptyList()),
        PracticeTurn("answer", "learner", "answer", "おもしろいでした", emptyList(), listOf(PracticeSegment("おもしろ", "おもしろ", "plain"), PracticeSegment("いでした", "いでした", "correction"))),
        PracticeTurn("feedback", "tutor", "feedback", "Use おもしろかったです to describe how the movie was.", listOf(PracticeBlock("", "映画[えいが]はおもしろかったです。", "The movie was interesting.")), emptyList()))
    private val topics = listOf(PracticeTopic("one", "Past obligations", "correction", ""),
        PracticeTopic("two", "Giving a reason", "correction", ""))
    private val history = when {
        longHistory -> List(8) { turns.first().copy(id = "earlier-$it") } +
            turns.first().copy(id = "last", text = "Reply to your friend now.", blocks = emptyList())
        startInExercise -> turns.take(1)
        else -> turns
    }
    private var session = PracticeSession("practice", source, 0, 1, false, null, null, PracticeProgress(if (startInExercise) "exercise" else "feedback", topics, true, null, history,
        topicIds = if (multiple) listOf("one", "two") else listOf("two")))
    @Volatile var prepared = false
    @Volatile var sent: String? = null
    override suspend fun prepare(source: PracticeSource): PracticeSession {
        prepared = true
        return session
    }
    override suspend fun get(id: String) = session
    override suspend fun retry(id: String) = session
    override suspend fun portraits(session: PracticeSession) = fixturePortraits
    override suspend fun send(id: String, request: PracticeRequest): PracticeSession {
        sent = request.action
        val progress = if (request.action == "answer") {
            session.progress.copy(turns = session.progress.turns + listOf(
                PracticeTurn("answer", "learner", "answer", requireNotNull(request.text), emptyList(), emptyList()),
                PracticeTurn("correct", "tutor", "correct", "正解！", emptyList(), emptyList(), "かった marks the past tense here."),
                PracticeTurn("next", "tutor", "question", "Describe yesterday’s dinner.", emptyList(), emptyList())))
        } else session.progress.copy(phase = "complete")
        session = session.copy(version = session.version + 1, progress = progress)
        return session
    }
}
