package com.cdcg.convolab.journal.practice

import com.cdcg.convolab.network.ApiFailure
import com.cdcg.convolab.network.userMessage
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class PracticeController(private val api: PracticeGateway, private val storage: PracticeStorage, private val scope: CoroutineScope, private val io: CoroutineDispatcher = Dispatchers.IO) {
    private val mutableState = MutableStateFlow(PracticeState())
    val state = mutableState.asStateFlow()
    private var polling: Job? = null
    private var saving: Job? = null
    private var warmup: Pair<PracticeSource, Deferred<PracticeSession?>>? = null
    private val writes = Mutex()
    init {
        scope.launch {
            try { val tutor = api.tutor(); mutableState.update { it.copy(portraits = it.portraits.copy(tutor = tutor)) } }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* Retry portraits when a practice session opens. */ }
        }
    }

    fun warmTopics(source: PracticeSource) {
        if (warmup?.first == source || state.value.source == source) return
        // A warm request never changes the open entry, its draft or the invitation.
        warmup = source to scope.async {
            try { api.prepare(source) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { null }
        }
    }

    fun open(source: PracticeSource) = action {
        val inflight = warmup?.takeIf { it.first == source && it.second.isActive }?.second
        if (state.value.source != source) {
            polling?.cancel()
            saving?.cancel()
            check(saveDraft()) { "Your reply could not be saved. Keep this screen open." }
            val portraits = state.value.portraits
            val draft = withContext(io) { storage.read(source) }
            mutableState.value = PracticeState(source = source, draft = draft, sending = true, portraits = portraits)
        }
        accept(inflight?.await() ?: api.prepare(source))
        loadPortraits()
    }
    fun select(id: String) { mutableState.update { it.copy(selected = if (id in it.selected) it.selected - id else it.selected + id) } }
    fun asking(value: Boolean) { mutableState.update { it.copy(asking = value) } }
    fun page(value: Boolean) { mutableState.update { it.copy(inLesson = value) }; if (!value) flush() }
    fun flush(): Job { saving?.cancel(); return scope.launch { saveDraft() } }
    fun stop() { polling?.cancel(); polling = null; flush() }
    fun resume() { if (state.value.session?.busy == true) startPolling() }
    fun edit(text: String) {
        mutableState.update { it.copy(draft = it.draft.copy(replies = it.draft.replies + (it.step to text))) }
        saving?.cancel()
        saving = scope.launch { delay(250); saveDraft() }
    }
    fun send(action: String) {
        val current = state.value
        val session = current.session ?: return
        if (current.busy) return
        val text = current.reply.takeIf { action == "answer" || action == "message" }
        if (text != null && invalidAnswer(text)) return
        val input = PracticeRequest(UUID.randomUUID().toString(), session.version, action, text,
            current.selected.toList().takeIf { action == "select" })
        mutableState.update { it.copy(draft = it.draft.copy(pending = input)) }
        submit()
    }
    fun retry() = action {
        val current = state.value
        if (current.session == null) {
            val source = current.source ?: return@action
            accept(api.prepare(source))
        }
        if (state.value.draft.pending != null) sendPending()
        else state.value.session?.let { accept(if (it.error == null) api.get(it.id) else api.retry(it.id)) }
        loadPortraits()
    }
    fun refresh() = action { state.value.session?.let { accept(api.get(it.id)) }; loadPortraits() }

    private fun submit() = action { sendPending() }
    private suspend fun sendPending() {
        val current = state.value
        val input = current.draft.pending ?: return
        val session = current.session ?: return
        saving?.cancel()
        check(saveDraft()) { "Your reply could not be saved. Keep this screen open." }
        try {
            val result = api.send(session.id, input)
            mutableState.update { it.copy(draft = it.draft.copy(pending = null, replies = acknowledgedReplies(it, current, input)),
                asking = false, inLesson = it.inLesson || input.action == "select") }
            accept(result)
            saveDraft()
        } catch (failure: ApiFailure) {
            if (failure.status == 409 || failure.status == 422) {
                mutableState.update { it.copy(draft = it.draft.copy(pending = null)) }; saveDraft()
                refreshAfterConflict(session)
            }
            throw failure
        }
    }
    private fun acknowledgedReplies(state: PracticeState, original: PracticeState, request: PracticeRequest): Map<String, String> {
        if (request.text == null || state.draft.replies[original.step] != request.text) return state.draft.replies
        return state.draft.replies - original.step
    }
    private suspend fun refreshAfterConflict(session: PracticeSession) {
        try { accept(api.get(session.id)) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Preserve the original rejection and the editable answer. */ }
    }
    private fun accept(value: PracticeSession) {
        mutableState.update { if (value.version < (it.session?.version ?: 0)) it else it.copy(session = value) }
        if (value.busy) startPolling()
    }
    private fun startPolling() {
        if (polling?.isActive == true) return
        polling = scope.launch {
            try {
                while (state.value.session?.busy == true) {
                    delay(1500)
                    val session = state.value.session ?: return@launch
                    accept(api.get(session.id))
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { mutableState.update { it.copy(error = failure.userMessage()) } }
        }
    }
    private suspend fun loadPortraits() {
        val session = state.value.session ?: return
        try { val portraits = api.portraits(session); mutableState.update { it.copy(portraits = portraits) } }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* A missing portrait does not discard a saved lesson. */ }
    }
    private fun invalidAnswer(text: String) = text.isBlank() || text.codePointCount(0, text.length) > 3000
    private suspend fun saveDraft(): Boolean = writes.withLock { persistDraft() }
    private suspend fun persistDraft(): Boolean {
        val current = state.value
        val source = current.source ?: return true
        return try { withContext(io) { ensureActive(); storage.write(source, current.draft) }; true }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { mutableState.update { it.copy(error = "Your reply could not be saved on this device. Keep this screen open.") }; false }
    }
    private fun action(work: suspend () -> Unit): Job? {
        if (state.value.sending) return null
        mutableState.update { it.copy(sending = true, error = null) }
        return scope.launch {
            try { work() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { mutableState.update { it.copy(error = failure.userMessage()) } }
            finally { mutableState.update { it.copy(sending = false) } }
        }
    }
}
