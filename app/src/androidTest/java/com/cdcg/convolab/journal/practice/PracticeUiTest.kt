package com.cdcg.convolab.journal.practice

import androidx.activity.ComponentActivity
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
        val storage = object : PracticeStorage {
            override fun read(source: PracticeSource) = PracticeDraft()
            override fun write(source: PracticeSource, draft: PracticeDraft) = Unit
        }
        val controller = PracticeController(api, storage, scope)
        compose.setContent {
            val state by controller.state.collectAsState()
            ConvoLabTheme { PracticeScreen(state, controller) }
        }
        compose.runOnIdle { controller.open(api.source) }
        compose.waitUntil(5000) { controller.state.value.session != null }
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
}

private class PracticeUiGateway : PracticeGateway {
    val source = PracticeSource(JournalId(JournalIds.newId()), JournalId(JournalIds.newId()))
    private val turns = listOf(
        PracticeTurn("question", "tutor", "question", "Tell your friend that the movie was interesting.", listOf(PracticeBlock("A", "映画[えいが]はどうでしたか。", "How was the movie?")), emptyList()),
        PracticeTurn("answer", "learner", "answer", "おもしろいでした", emptyList(), listOf(PracticeSegment("おもしろ", "おもしろ", "plain"), PracticeSegment("いでした", "いでした", "correction"))),
        PracticeTurn("feedback", "tutor", "feedback", "Use おもしろかったです to describe how the movie was.", listOf(PracticeBlock("", "映画[えいが]はおもしろかったです。", "The movie was interesting.")), emptyList()))
    private var session = PracticeSession("practice", source, 0, 1, false, null, null, PracticeProgress("feedback", emptyList(), true, null, turns))
    override suspend fun prepare(source: PracticeSource) = session
    override suspend fun get(id: String) = session
    override suspend fun retry(id: String) = session
    override suspend fun portraits(session: PracticeSession) = PracticePortraits()
    override suspend fun send(id: String, request: PracticeRequest): PracticeSession {
        session = session.copy(version = session.version + 1, progress = session.progress.copy(phase = "complete"))
        return session
    }
}
