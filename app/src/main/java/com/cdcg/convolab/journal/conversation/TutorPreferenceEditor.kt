package com.cdcg.convolab.journal.conversation

import com.cdcg.convolab.network.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TutorPickerState(
    val visible: Boolean = false,
    val preferences: TutorPreferences? = null,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
)

/** Account-scoped. Entry changes and closing the sheet must not cancel preference writes. */
class TutorPreferenceEditor(
    private val api: TutorGateway,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<TutorState>,
    private val teacherChanged: () -> Unit,
) {
    private val portrait = MutableStateFlow<Tutor?>(null)
    val waitingTutor = portrait.asStateFlow()
    private var confirmed: TutorPreferences? = null
    private var revision = 0L
    private val pending = ArrayDeque<TutorEdit>()
    private val failed = mutableMapOf<String, TutorEdit>()

    fun show() {
        update { it.copy(visible = true) }
        load()
    }

    fun dismiss() = update { it.copy(visible = false) }

    fun load() {
        if (pending.isNotEmpty() || failed.isNotEmpty()) return
        val request = ++revision
        update { it.copy(loading = true, error = null) }
        scope.launch { fetchPreferences(request) }
    }

    private suspend fun fetchPreferences(request: Long) {
        try {
            val preferences = api.preferences()
            if (request != revision) return
            confirm(preferences)
            update { it.copy(preferences = preferences, loading = false) }
        } catch (failure: Exception) {
            if (request == revision) update { it.copy(loading = false, error = failure.userMessage()) }
            if (failure is CancellationException) throw failure
        }
    }

    fun retry() {
        if (failed.isEmpty()) load()
        else failed.values.toList().forEach(::save)
    }

    fun save(edit: TutorEdit) {
        val current = state.value.picker.preferences ?: return
        if (edit.applyTo(current) == current && edit.field !in failed) return
        revision++
        failed.remove(edit.field)
        pending.addLast(edit)
        preview()
        if (pending.size == 1) scope.launch { drain() }
    }

    private suspend fun drain() {
        try {
            while (pending.isNotEmpty()) submit(pending.first())
        } catch (cancelled: CancellationException) {
            // Keep the last intent for each field retryable even if a child request was cancelled.
            pending.forEach { failed[it.field] = it }
            pending.clear()
            preview()
            throw cancelled
        }
    }

    private suspend fun submit(edit: TutorEdit) {
        try {
            confirm(api.save(edit))
            if (edit is TutorEdit.Teacher) teacherChanged()
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { failed[edit.field] = edit }
        pending.removeFirst()
        pending.forEach { failed.remove(it.field) }
        preview()
    }

    private fun confirm(preferences: TutorPreferences) {
        confirmed = preferences
        portrait.value = preferences.selected ?: preferences.tutors.firstOrNull()
    }

    private fun preview() {
        val projected = pending.fold(requireNotNull(confirmed)) { prefs, edit -> edit.applyTo(prefs) }
        val error = if (failed.isEmpty()) null else "Some tutor preferences couldn’t be saved. Please try again."
        update { it.copy(preferences = projected, loading = false, saving = pending.isNotEmpty(), error = error) }
    }

    private fun update(change: (TutorPickerState) -> TutorPickerState) {
        state.update { it.copy(picker = change(it.picker)) }
    }
}
