package com.cdcg.convolab.journal.conversation

import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.JournalIds
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TutorControllerTest {
    private val source = QuestionSource(JournalId(JournalIds.newId()), JournalId(JournalIds.newId()))

    @Test fun accountMenuCanChooseTutorBeforeAnEntryHasFeedback() = runTest {
        val api = TutorFixture()
        val controller = TutorController(api, backgroundScope)
        controller.reload()
        runCurrent()
        assertFalse(controller.state.value.busy)
        controller.picker.show()
        runCurrent()
        assertTrue(controller.state.value.picker.visible)
        assertEquals(2, controller.state.value.picker.preferences?.tutors?.size)
        controller.picker.save(TutorEdit.Teacher(api.ren))
        runCurrent()
        assertEquals("ren", controller.state.value.picker.preferences?.selectedId)
        assertFalse(controller.state.value.busy)
        assertNull(controller.state.value.question)
        assertEquals(0, api.prepared)
        assertTrue(controller.state.value.picker.visible)
    }

    @Test fun changingPreferencePreservesExistingQuestionAttribution() = runTest {
        val api = TutorFixture()
        val controller = TutorController(api, backgroundScope)
        controller.open(source)
        runCurrent()
        controller.picker.show()
        runCurrent()
        controller.picker.save(TutorEdit.Teacher(api.ren))
        runCurrent()
        assertEquals("ren", controller.state.value.picker.preferences?.selectedId)
        assertEquals("hana", controller.state.value.question?.tutor?.id)
        assertEquals(1, api.prepared)
        assertTrue(controller.state.value.picker.visible)
    }

    @Test fun failedPickerCanRetryWithoutLosingTheQuestion() = runTest {
        val api = TutorFixture().apply { failCatalog = true }
        val controller = TutorController(api, backgroundScope)
        controller.open(source)
        runCurrent()
        controller.picker.show()
        runCurrent()
        assertTrue(controller.state.value.picker.visible)
        assertNotNull(controller.state.value.picker.error)
        assertNotNull(controller.state.value.question)
        api.failCatalog = false
        controller.picker.retry()
        runCurrent()
        assertEquals(2, controller.state.value.picker.preferences?.tutors?.size)
        assertNull(controller.state.value.picker.error)
    }

    @Test fun canceledOldQuestionCannotReplaceTheNewEntry() = runTest {
        val api = TutorFixture()
        val late = CompletableDeferred<TutorQuestion>()
        api.prepareResult = { withContext(NonCancellable) { late.await() } }
        val controller = TutorController(api, backgroundScope)
        controller.open(source)
        runCurrent()
        val next = source.copy(entryId = JournalId(JournalIds.newId()))
        val newQuestion = api.sample.copy(id = JournalIds.newId(), text = "New question")
        api.prepareResult = { newQuestion }
        controller.open(next)
        runCurrent()
        late.complete(api.sample)
        runCurrent()
        assertEquals(next, controller.state.value.source)
        assertEquals(newQuestion, controller.state.value.question)
        assertFalse(controller.state.value.busy)
    }

    @Test fun dismissingAnInFlightPreferenceCannotReopenThePicker() = runTest {
        val api = TutorFixture()
        val controller = TutorController(api, backgroundScope)
        controller.open(source)
        runCurrent()
        controller.picker.show()
        runCurrent()
        val response = CompletableDeferred<TutorPreferences>()
        api.saveResult = { response.await() }
        controller.picker.save(TutorEdit.Teacher(api.ren))
        runCurrent()
        controller.picker.dismiss()
        response.complete(TutorPreferences("ren", listOf(api.hana, api.ren)))
        runCurrent()
        assertFalse(controller.state.value.picker.visible)
        assertFalse(controller.state.value.busy)
        assertEquals(api.hana, controller.state.value.question?.tutor)
        assertEquals(api.ren, controller.waitingTutor.value)
    }

    @Test fun anUnassignedQuestionIsPreparedAgainAfterChoosing() = runTest {
        val api = TutorFixture().apply { prepareResult = { sample.copy(tutor = null) } }
        val controller = TutorController(api, backgroundScope)
        controller.open(source)
        runCurrent()
        assertFalse(controller.state.value.picker.visible)
        controller.picker.show()
        runCurrent()
        api.prepareResult = { api.sample.copy(tutor = api.ren) }
        controller.picker.save(TutorEdit.Teacher(api.ren))
        runCurrent()
        assertEquals(api.ren, controller.state.value.question?.tutor)
        assertEquals(2, api.prepared)
    }

    @Test fun aTeacherSaveSupersedesAnInFlightUnassignedQuestion() = runTest {
        val api = TutorFixture()
        val late = CompletableDeferred<TutorQuestion>()
        api.prepareResult = { withContext(NonCancellable) { late.await() } }
        val controller = TutorController(api, backgroundScope)
        controller.open(source)
        controller.picker.show()
        runCurrent()
        assertTrue(controller.state.value.busy)
        api.prepareResult = { api.sample.copy(tutor = api.ren) }
        controller.picker.save(TutorEdit.Teacher(api.ren))
        runCurrent()
        assertEquals(api.ren, controller.state.value.question?.tutor)
        late.complete(api.sample.copy(tutor = null))
        runCurrent()
        assertEquals(api.ren, controller.state.value.question?.tutor)
        assertEquals(2, api.prepared)
        assertFalse(controller.state.value.busy)
    }

    @Test fun anInterruptedWorkerLeavesTheLatestPreferencesRetryable() = runTest {
        val api = TutorFixture()
        val controller = TutorController(api, backgroundScope)
        val editor = controller.picker
        editor.show()
        runCurrent()
        val original = api.saveResult
        api.saveResult = { throw CancellationException("interrupted request") }
        editor.save(TutorEdit.Feedback(FeedbackLevel.Gentle))
        editor.save(TutorEdit.Teacher(api.ren))
        editor.save(TutorEdit.Feedback(FeedbackLevel.Thorough))
        runCurrent()
        assertFalse(controller.state.value.picker.saving)
        assertNotNull(controller.state.value.picker.error)
        assertEquals("Hana · Balanced", controller.state.value.picker.preferences?.summary)
        api.saveResult = original
        editor.retry()
        runCurrent()
        assertNull(controller.state.value.picker.error)
        assertEquals("Ren · Thorough", controller.state.value.picker.preferences?.summary)
        assertEquals(3, api.edits.size)
        editor.save(TutorEdit.Feedback(FeedbackLevel.Gentle))
        runCurrent()
        assertEquals("Ren · Gentle", controller.state.value.picker.preferences?.summary)
    }

    @Test fun waitingPortraitLoadsWithoutOpeningThePickerOrPreparingAQuestion() = runTest {
        val api = TutorFixture()
        val controller = TutorController(api, backgroundScope)
        controller.loadWaitingTutor()
        runCurrent()
        assertEquals(api.hana, controller.waitingTutor.value)
        assertFalse(controller.state.value.picker.visible)
        assertEquals(0, api.prepared)
        controller.close()
        assertEquals(api.hana, controller.waitingTutor.value)
    }

    @Test fun anOlderPortraitReadCannotUndoANewTutorChoice() = runTest {
        val api = TutorFixture()
        val response = CompletableDeferred<TutorPreferences>()
        val controller = TutorController(api, backgroundScope)
        controller.picker.show()
        runCurrent()
        api.catalogResult = { response.await() }
        controller.loadWaitingTutor()
        runCurrent()
        controller.picker.save(TutorEdit.Teacher(api.ren))
        runCurrent()
        response.complete(TutorPreferences("hana", listOf(api.hana, api.ren)))
        runCurrent()
        assertEquals(api.ren, controller.waitingTutor.value)
    }

    @Test fun rapidChangesRemainVisibleAndSaveInOrderAcrossSheetAndEntryChanges() = runTest {
        val api = TutorFixture()
        val controller = TutorController(api, backgroundScope)
        val editor = controller.picker
        editor.show()
        runCurrent()
        val first = CompletableDeferred<Unit>()
        val original = api.saveResult
        api.saveResult = { first.await(); original(it) }
        val gentle = TutorEdit.Feedback(FeedbackLevel.Gentle)
        val thorough = TutorEdit.Feedback(FeedbackLevel.Thorough)
        val teacher = TutorEdit.Teacher(api.ren)
        editor.save(gentle)
        runCurrent()
        editor.save(teacher)
        editor.save(thorough)
        editor.save(thorough)
        editor.dismiss()
        controller.open(source)
        editor.show()
        runCurrent()
        assertEquals(listOf(gentle), api.edits)
        assertEquals("Ren · Thorough", controller.state.value.picker.preferences?.summary)
        assertTrue(controller.state.value.picker.saving)
        first.complete(Unit)
        runCurrent()
        assertEquals(listOf(gentle, teacher, thorough), api.edits)
        assertEquals("Ren · Thorough", controller.state.value.picker.preferences?.summary)
        assertFalse(controller.state.value.picker.saving)
        assertEquals(api.hana, controller.state.value.question?.tutor)
        assertEquals(api.ren, controller.waitingTutor.value)
    }

    @Test fun failedChangeRollsBackOnlyItsFieldAndRetriesAfterReopening() = runTest {
        val api = TutorFixture()
        val controller = TutorController(api, backgroundScope)
        val editor = controller.picker
        editor.show()
        runCurrent()
        val original = api.saveResult
        api.saveResult = { if (it is TutorEdit.Feedback) throw java.io.IOException("offline") else original(it) }
        editor.save(TutorEdit.Feedback(FeedbackLevel.Gentle))
        editor.save(TutorEdit.Teacher(api.ren))
        editor.dismiss()
        runCurrent()
        assertEquals("Ren · Balanced", controller.state.value.picker.preferences?.summary)
        editor.show()
        assertNotNull(controller.state.value.picker.error)
        api.saveResult = original
        editor.retry()
        runCurrent()
        assertEquals("Ren · Gentle", controller.state.value.picker.preferences?.summary)
        assertNull(controller.state.value.picker.error)
        assertEquals(3, api.edits.size)
        assertEquals(0, api.prepared)
    }

    @Test fun aSupersededFailureDoesNotUndoOrRetryTheLastTap() = runTest {
        val api = TutorFixture()
        val controller = TutorController(api, backgroundScope)
        val editor = controller.picker
        editor.show()
        runCurrent()
        val original = api.saveResult
        val gentle = TutorEdit.Feedback(FeedbackLevel.Gentle)
        api.saveResult = { if (it == gentle) throw java.io.IOException("offline") else original(it) }
        editor.save(gentle)
        editor.save(TutorEdit.Feedback(FeedbackLevel.Thorough))
        runCurrent()
        assertEquals(2, api.edits.size)
        assertEquals("Hana · Thorough", controller.state.value.picker.preferences?.summary)
        assertNull(controller.state.value.picker.error)
    }
}

private class TutorFixture : TutorGateway {
    val hana = Tutor("hana", "Hana", "F", "hana-v1", null)
    val ren = Tutor("ren", "Ren", "M", "ren-v1", null)
    val sample = TutorQuestion(JournalIds.newId(), "何をしましたか。", "何[なに]をしましたか。", "What did you do?", hana, "ready", null)
    var prepared = 0
    var failCatalog = false
    var catalogResult: suspend () -> TutorPreferences = { saved }
    var prepareResult: suspend () -> TutorQuestion = { sample }
    override suspend fun prepare(source: QuestionSource): TutorQuestion { prepared++; return prepareResult() }
    override suspend fun preferences(): TutorPreferences {
        if (failCatalog) throw java.io.IOException("offline")
        return catalogResult()
    }
    private var saved = TutorPreferences("hana", listOf(hana, ren))
    val edits = mutableListOf<TutorEdit>()
    var saveResult: suspend (TutorEdit) -> TutorPreferences = { it.applyTo(saved) }
    override suspend fun save(edit: TutorEdit): TutorPreferences {
        edits.add(edit)
        saved = saveResult(edit)
        return saved
    }
    override suspend fun question(entryId: JournalId, questionId: JournalId) = sample
    override suspend fun retryAudio(entryId: JournalId, questionId: JournalId) = sample
}
