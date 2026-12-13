package com.cdcg.convolab.journal.conversation

import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.feedback.WorkflowController
import com.cdcg.convolab.network.userMessage
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class TutorState(val source: QuestionSource? = null, val question: TutorQuestion? = null,
    val picker: TutorPickerState = TutorPickerState(), val busy: Boolean = false, val error: String? = null)

/** The question owns its historical tutor. Preference changes affect future questions. */
class TutorController(private val api: TutorGateway, private val scope: CoroutineScope) {
    private val mutableState = MutableStateFlow(TutorState())
    val state = mutableState.asStateFlow()
    val picker = TutorPreferenceEditor(api, scope, mutableState) {
        if (state.value.question?.tutor == null && state.value.source != null) reload()
    }
    val waitingTutor = picker.waitingTutor
    fun loadWaitingTutor() = picker.load()

    private var work: Job? = null
    private var generation = 0L

    suspend fun follow(workflow: WorkflowController) {
        workflow.state.map { current ->
            val entry = current.entry
            val analysis = current.snapshot?.analysis
            if (entry == null || !current.readyForConversation) null
            else QuestionSource(JournalId(entry.id), JournalId(requireNotNull(analysis).id), analysis.currentReplyId?.let(::JournalId))
        }.distinctUntilChanged().collect { source -> if (source == null) close() else open(source) }
    }

    fun open(source: QuestionSource) {
        close()
        mutableState.update { it.copy(source = source) }
        reload()
    }

    fun close() {
        generation++
        work?.cancel()
        mutableState.update { TutorState(picker = it.picker) }
    }

    fun reload() {
        val source = state.value.source ?: return
        // A saved teacher can supersede a still-running prepare for the same entry.
        val epoch = ++generation
        work?.cancel()
        mutableState.update { it.copy(busy = true, error = null) }
        work = scope.launch {
            try {
                val question = api.prepare(source)
                publish(epoch) { it.copy(question = question) }
            }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { publish(epoch) { it.copy(error = failure.userMessage()) } }
            finally { publish(epoch) { it.copy(busy = false) } }
        }
    }
    private fun publish(epoch: Long, change: (TutorState) -> TutorState) {
        if (epoch == generation) mutableState.update(change)
    }
}
