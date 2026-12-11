package com.cdcg.convolab.journal.practice

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.JournalIds
import com.cdcg.convolab.typing.TestOutput
import com.cdcg.convolab.ui.ConvoLabTheme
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
        compose.onNodeWithText("Say something else").performScrollTo().performClick()
        val message = compose.onNodeWithContentDescription("Your message")
        message.performScrollTo().performTextInput("一行")
        val initialHeight = message.fetchSemanticsNode().boundsInRoot.height
        message.performTextReplacement("一行\n二行\n三行")
        compose.waitForIdle()
        assertTrue(message.fetchSemanticsNode().boundsInRoot.height > initialHeight)
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
        compose.onNodeWithText("Cancel").performScrollTo().performClick()
        message.assertDoesNotExist()
        compose.onNodeWithText("Another example, please").performScrollTo().assertIsDisplayed()
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        assertTrue(device.takeScreenshot(TestOutput.file("journal-practice-feedback.png")))
        compose.onNodeWithText("Let’s move on").performScrollTo().performClick()
        compose.waitUntil(5000) { controller.state.value.session?.progress?.phase == "complete" }
        compose.onNodeWithText("Practice again").performScrollTo().assertIsDisplayed()
    }
    @Test fun reviewedAnswerShowsNextQuestionAndKeepsMoveOnAvailable() {
        val api = PracticeUiGateway(startInExercise = true)
        val controller = mount(api)
        compose.onNodeWithContentDescription("Your answer").performScrollTo().performTextInput("おもしろかったです")
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
        compose.onNodeWithText("Submit answer").performScrollTo().performClick()
        compose.waitUntil(5000) { controller.state.value.session?.version == 2 }
        compose.onNodeWithText("Describe yesterday’s dinner.").assertExists()
        compose.onNodeWithText("いいですね！").assertIsDisplayed()
        compose.onNodeWithContentDescription("Correct").assertIsDisplayed()
        compose.onNodeWithText("正解！").assertDoesNotExist()
        compose.onNodeWithText("かった marks the past tense here.").assertIsDisplayed()
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        assertTrue(device.takeScreenshot(TestOutput.file("journal-practice-reaction.png")))
        compose.onNodeWithText("Another example, please").assertDoesNotExist()
        compose.onNodeWithText("Let’s move on").performScrollTo().performClick()
        compose.waitUntil(5000) { controller.state.value.session?.progress?.phase == "complete" }
    }

    @Test fun receivedNotesAppearOnlyOnAnnotatedReceipts() {
        val session = receivedSession()
        compose.setContent { ConvoLabTheme { Column { PracticeTranscript(PracticeState(), session) } } }
        compose.onAllNodesWithText("いいですね！").assertCountEquals(3)
        compose.onAllNodesWithText("に marks the destination.").assertCountEquals(1)
        compose.onNodeWithText("正解！").assertDoesNotExist()
        compose.onNodeWithText("null").assertDoesNotExist()
    }

    private fun receivedSession(): PracticeSession {
        val payload = JSONObject("""
            {
              "id":"${JournalIds.newId()}", "entryId":"${JournalIds.newId()}", "analysisId":"${JournalIds.newId()}",
              "replyRevision":0, "version":2, "busy":false,
              "state":{"phase":"exercise", "topics":[], "topicsReady":true, "topicIndex":0, "turns":[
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

    @Test fun correctionInvitationWarmsBeforeTapAndRemainsClosed() {
        val api = PracticeUiGateway()
        val controller = makeController(api)
        compose.setContent {
            ConvoLabTheme { PracticeHost(controller) { PracticeInvitation(api.source) } }
        }
        compose.waitUntil(5000) { api.prepared }
        compose.onNodeWithText("Choose practice topics").assertIsDisplayed().performClick()
        compose.waitUntil(5000) { controller.state.value.session != null }
        compose.onNodeWithText("Open practice").assertIsDisplayed()
        compose.onNodeWithText("Exercises").assertDoesNotExist()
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

private class PracticeUiGateway(startInExercise: Boolean = false) : PracticeGateway {
    val source = PracticeSource(JournalId(JournalIds.newId()), JournalId(JournalIds.newId()))
    private val turns = listOf(
        PracticeTurn("question", "tutor", "question", "Tell your friend that the movie was interesting.", listOf(PracticeBlock("A", "映画[えいが]はどうでしたか。", "How was the movie?")), emptyList()),
        PracticeTurn("answer", "learner", "answer", "おもしろいでした", emptyList(), listOf(PracticeSegment("おもしろ", "おもしろ", "plain"), PracticeSegment("いでした", "いでした", "correction"))),
        PracticeTurn("feedback", "tutor", "feedback", "Use おもしろかったです to describe how the movie was.", listOf(PracticeBlock("", "映画[えいが]はおもしろかったです。", "The movie was interesting.")), emptyList()))
    private var session = PracticeSession("practice", source, 0, 1, false, null, null, PracticeProgress(if (startInExercise) "exercise" else "feedback", emptyList(), true, null, if (startInExercise) turns.take(1) else turns))
    @Volatile var prepared = false
    override suspend fun prepare(source: PracticeSource): PracticeSession {
        prepared = true
        return session
    }
    override suspend fun get(id: String) = session
    override suspend fun retry(id: String) = session
    override suspend fun portraits(session: PracticeSession) = PracticePortraits()
    override suspend fun send(id: String, request: PracticeRequest): PracticeSession {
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
