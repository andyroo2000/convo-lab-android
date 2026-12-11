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
    private var session = PracticeSession("practice", source, 0, 1, false, null, null,
        PracticeProgress("exercise", emptyList(), true, null, listOf(question)))
    val requests = mutableListOf<PracticeRequest>()
    var fail = false
    var failGet = false
    var retries = 0
    var prepares = 0
    var prepareGate: CompletableDeferred<Unit>? = null
    override suspend fun prepare(source: PracticeSource): PracticeSession {
        prepares++
        prepareGate?.await()
        if (fail) throw IOException("Offline")
        return session
    }
    override suspend fun get(id: String): PracticeSession {
        if (failGet) throw IOException("Read failed")
        return session
    }
    override suspend fun retry(id: String): PracticeSession { retries++; return session }
    override suspend fun portraits(session: PracticeSession) = PracticePortraits()
    override suspend fun send(id: String, request: PracticeRequest): PracticeSession {
        requests += request
        if (fail) throw IOException("Response lost")
        session = session.copy(version = session.version + 1,
            progress = session.progress.copy(turns = session.progress.turns + question.copy(id = "clarify", kind = "message")))
        return session
    }
}
