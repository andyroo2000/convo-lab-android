package com.cdcg.convolab.journal.practice

import com.cdcg.convolab.journal.JournalIds
import com.cdcg.convolab.journal.JournalId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PracticeControllerTest {
    @Test fun uncertainAnswerRetriesTheSameRequestAfterReopening() = runTest {
        val gateway = PracticeFakeGateway()
        val storage = PracticeMemory()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val first = PracticeController(gateway, storage, backgroundScope, dispatcher)
        first.open(gateway.source)?.join()
        first.edit("  答え。\n")
        gateway.fail = true
        first.send("answer")
        runCurrent()
        assertNotNull(first.state.value.draft.pending)
        assertEquals("  答え。\n", first.state.value.reply)
        val original = gateway.requests.single()
        val next = PracticeController(gateway, storage, backgroundScope, dispatcher)
        next.open(gateway.source)?.join()
        gateway.fail = false
        next.retry()
        runCurrent()
        assertEquals(listOf(original, original), gateway.requests)
        assertNull(next.state.value.draft.pending)
        assertEquals("", next.state.value.reply)
    }

    @Test fun leavingAPointClearsOnlyAnAcknowledgedUnchangedReply() = runTest {
        val gateway = PracticeFakeGateway()
        val memory = PracticeMemory()
        val controller = PracticeController(gateway, memory, backgroundScope, StandardTestDispatcher(testScheduler))
        controller.open(gateway.source)?.join()
        controller.edit("途中の答え")
        gateway.fail = true
        controller.send("next")
        runCurrent()
        assertEquals("途中の答え", controller.state.value.reply)
        assertTrue(memory.draft.replies.containsValue("途中の答え"))
        gateway.fail = false
        controller.retry()?.join()
        assertEquals("", controller.state.value.reply)
        assertTrue(memory.draft.replies.isEmpty())
        assertNull(gateway.requests.last().text)

        gateway.submitGate = CompletableDeferred()
        controller.edit("別の答え")
        controller.send("finish")
        runCurrent()
        controller.edit("新しい答え")
        gateway.submitGate!!.complete(Unit)
        runCurrent()
        assertEquals("新しい答え", controller.state.value.reply)
    }

    @Test fun restartCannotResurrectADiscardedDraftAfterALostFinishResponse() = runTest {
        val gateway = PracticeFakeGateway()
        val memory = PracticeMemory()
        val controller = PracticeController(gateway, memory, backgroundScope, StandardTestDispatcher(testScheduler))
        val oldQuestion = "0:q1:false"
        memory.draft = PracticeDraft(PracticeRequest("lost", 1, "finish"), mapOf(oldQuestion to "未送信"))
        // The server already finished before the old request is replayed.
        gateway.session = gateway.session.copy(version = 2, progress = gateway.session.progress.copy(phase = "complete"))
        controller.open(gateway.source)?.join()
        controller.retry()?.join()
        assertNull(memory.draft.pending)
        gateway.fail = true
        controller.send("restart")
        runCurrent()
        assertEquals("未送信", memory.draft.replies[oldQuestion])
        gateway.fail = false
        controller.retry()?.join()
        gateway.session = gateway.session.copy(progress = gateway.session.progress.copy(phase = "exercise"))
        controller.refresh()?.join()
        assertEquals(oldQuestion, controller.state.value.step)
        assertEquals("", controller.state.value.reply)
        assertTrue(memory.draft.replies.isEmpty())
    }

    @Test fun clarificationKeepsTheUnfinishedExerciseAnswer() = runTest {
        val gateway = PracticeFakeGateway()
        val controller = PracticeController(gateway, PracticeMemory(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.open(gateway.source)?.join()
        controller.edit("途中の答え")
        controller.asking(true)
        controller.edit("もう少し説明してください。")
        controller.send("message")
        runCurrent()
        assertFalse(controller.state.value.asking)
        assertEquals("途中の答え", controller.state.value.reply)
    }

    @Test fun diskFailureBlocksSendingAndKeepsTheAnswer() = runTest {
        val gateway = PracticeFakeGateway()
        val memory = PracticeMemory()
        val controller = PracticeController(gateway, memory, backgroundScope, StandardTestDispatcher(testScheduler))
        controller.open(gateway.source)?.join()
        memory.fail = true
        controller.edit("消さないで")
        controller.send("answer")
        runCurrent()
        assertTrue(gateway.requests.isEmpty())
        assertEquals("消さないで", controller.state.value.reply)
        memory.fail = false
        controller.retry()
        runCurrent()
        assertEquals("消さないで", gateway.requests.single().text)
    }

    @Test fun visibleCorrectionsWarmOnceAndAnImmediateTapJoinsPreparation() = runTest {
        val gate = CompletableDeferred<Unit>()
        val gateway = PracticeFakeGateway().apply { prepareGate = gate }
        val controller = PracticeController(gateway, PracticeMemory(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.warmTopics(gateway.source)
        controller.warmTopics(gateway.source)
        runCurrent()
        assertNull(controller.state.value.source)
        assertFalse(controller.state.value.busy)
        controller.open(gateway.source)
        runCurrent()
        assertEquals(1, gateway.prepares)
        gate.complete(Unit)
        runCurrent()
        assertNotNull(controller.state.value.session)
        assertEquals(1, gateway.prepares)
    }

    @Test fun failedWarmupDoesNotExposeAnErrorOrPreventExplicitPreparation() = runTest {
        val gateway = PracticeFakeGateway().apply { fail = true }
        val controller = PracticeController(gateway, PracticeMemory(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.warmTopics(gateway.source)
        runCurrent()
        assertNull(controller.state.value.error)
        assertNull(controller.state.value.session)
        gateway.fail = false
        controller.open(gateway.source)?.join()
        assertNotNull(controller.state.value.session)
        assertEquals(2, gateway.prepares)
    }

    @Test fun preparationCanRetryAfterConnectionFailure() = runTest {
        val gateway = PracticeFakeGateway().apply { fail = true }
        val controller = PracticeController(gateway, PracticeMemory(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.open(gateway.source)?.join()
        assertNull(controller.state.value.session)
        gateway.fail = false
        controller.retry()
        runCurrent()
        assertNotNull(controller.state.value.session)
    }

    @Test fun retryAfterAReadFailureRefreshesWithoutRestartingGeneration() = runTest {
        val gateway = PracticeFakeGateway()
        val controller = PracticeController(gateway, PracticeMemory(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.open(gateway.source)?.join()
        gateway.failGet = true
        controller.refresh()?.join()
        assertNotNull(controller.state.value.error)
        gateway.failGet = false
        controller.retry()?.join()
        assertNull(controller.state.value.error)
        assertEquals(0, gateway.retries)
    }

    @Test fun openingAnAlreadyWarmedEntryFetchesCurrentProgressWithoutPreparingTwice() = runTest {
        val gateway = PracticeFakeGateway()
        val controller = PracticeController(gateway, PracticeMemory(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.warmTopics(gateway.source)
        runCurrent()
        controller.open(gateway.source)?.join()
        assertEquals(1, gateway.prepares)
        assertEquals(1, gateway.reads)
        assertTrue(controller.state.value.inLesson)
    }

    @Test fun onlyAdvancingToAnotherSelectedPointShowsLessonPreparation() {
        val gateway = PracticeFakeGateway()
        val request = PracticeRequest("next", 1, "next")
        fun advancing(ids: List<String>): PracticeState {
            val progress = PracticeProgress("feedback", emptyList(), true, null, emptyList(), topicIds = ids)
            val session = PracticeSession("practice", gateway.source, 0, 1, false, null, null, progress)
            return PracticeState(session = session, sending = true, draft = PracticeDraft(pending = request))
        }
        assertNull(advancing(listOf("second")).preparation())
        assertEquals(Preparation.Lesson, advancing(listOf("first", "second")).preparation())
    }

    @Test fun leavingDuringSelectionDoesNotReopenWhenTheServerResponds() = runTest {
        val gate = CompletableDeferred<Unit>()
        val gateway = PracticeFakeGateway().apply { submitGate = gate }
        val controller = PracticeController(gateway, PracticeMemory(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.open(gateway.source)?.join()
        controller.select("second")
        controller.send("select")
        runCurrent()
        assertEquals(Preparation.Lesson, controller.state.value.preparation())
        controller.page(false)
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("second"), gateway.requests.single().topicIds)
        assertFalse(controller.state.value.inLesson)
    }

    @Test fun returningToABusyLessonRefreshesOnceWithoutRacingThePoller() = runTest {
        val gate = CompletableDeferred<Unit>()
        val gateway = PracticeFakeGateway().apply { preparing = true; readGate = gate }
        val controller = PracticeController(gateway, PracticeMemory(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.open(gateway.source)?.join()
        assertTrue(controller.state.value.busy)
        controller.page(false)
        controller.stop()
        advanceTimeBy(2_000)
        assertEquals(0, gateway.reads)

        controller.open(gateway.source)
        runCurrent()
        controller.resume()
        advanceTimeBy(2_000)
        assertEquals(1, gateway.reads)
        gate.complete(Unit)
        runCurrent()
        assertTrue(controller.state.value.inLesson)
        assertFalse(controller.state.value.busy)
        assertTrue(controller.state.value.showsComposer)
        advanceTimeBy(2_000)
        assertEquals(1, gateway.reads)
        assertEquals(1, gateway.prepares)
    }

    @Test fun retryRestoresTheSelectionWithoutASpinnerHidingTheError() = runTest {
        val gateway = PracticeFakeGateway()
        val memory = PracticeMemory()
        val request = PracticeRequest("same-id", 1, "select", topicIds = listOf("second"))
        memory.write(gateway.source, PracticeDraft(pending = request))
        val controller = PracticeController(gateway, memory, backgroundScope, StandardTestDispatcher(testScheduler))
        controller.open(gateway.source)?.join()
        assertEquals(setOf("second"), controller.state.value.selected)
        assertNull(controller.state.value.preparation())
        assertNotNull(controller.state.value.statusError)
        controller.retry()?.join()
        assertEquals(request, gateway.requests.single())
    }

    @Test fun leavingPracticeSavesWithoutWaitingForTheTypingDelay() = runTest {
        val gateway = PracticeFakeGateway()
        val memory = PracticeMemory()
        val controller = PracticeController(gateway, memory, backgroundScope, StandardTestDispatcher(testScheduler))
        controller.open(gateway.source)?.join()
        controller.edit("最後の文字")
        controller.page(false)
        runCurrent()
        assertTrue(memory.draft.replies.containsValue("最後の文字"))
    }
}

private class PracticeMemory : PracticeStorage {
    var draft = PracticeDraft()
    var fail = false
    override fun read(source: PracticeSource) = draft
    override fun write(source: PracticeSource, draft: PracticeDraft) {
        if (fail) throw IOException("Disk full")
        this.draft = draft
    }
}

private class PracticeFakeGateway : PracticeGateway {
    val source = PracticeSource(JournalId(JournalIds.newId()), JournalId(JournalIds.newId()))
    private val question = PracticeTurn("q1", "tutor", "question", "Answer the question.", emptyList(), emptyList())
    var session = PracticeSession("practice", source, 0, 1, false, null, null,
        PracticeProgress("exercise", emptyList(), true, null, listOf(question)))
    val requests = mutableListOf<PracticeRequest>()
    var fail = false
    var failGet = false
    var retries = 0
    var reads = 0
    var preparing = false
    var readGate: CompletableDeferred<Unit>? = null
    var submitGate: CompletableDeferred<Unit>? = null
    var prepares = 0
    var prepareGate: CompletableDeferred<Unit>? = null
    override suspend fun prepare(source: PracticeSource): PracticeSession {
        prepares++
        prepareGate?.await()
        if (fail) throw IOException("Offline")
        return session.copy(busy = preparing)
    }
    override suspend fun get(id: String): PracticeSession {
        reads++
        readGate?.await()
        if (failGet) throw IOException("Read failed")
        return session
    }
    override suspend fun retry(id: String): PracticeSession { retries++; return session }
    override suspend fun portraits(session: PracticeSession) = PracticePortraits()
    override suspend fun send(id: String, request: PracticeRequest): PracticeSession {
        requests += request
        submitGate?.await()
        if (fail) throw IOException("Response lost")
        session = session.copy(version = session.version + 1,
            progress = session.progress.copy(turns = session.progress.turns + question.copy(id = "clarify", kind = "message")))
        return session
    }
}
