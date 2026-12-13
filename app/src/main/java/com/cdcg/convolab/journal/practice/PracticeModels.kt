package com.cdcg.convolab.journal.practice

import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.conversation.Tutor
import com.cdcg.convolab.journal.audio.NarrationVoice

data class PracticeSource(val entryId: JournalId, val analysisId: JournalId)
data class PracticeBlock(val speaker: String, val text: String, val translation: String)
data class PracticeTopic(val id: String, val title: String, val kind: String, val reason: String)
data class PracticeTeaching(val title: String, val explanation: String, val examples: List<PracticeBlock>)
data class PracticeExercise(val format: String, val instruction: String, val blocks: List<PracticeBlock>)
data class PracticeLesson(val teaching: PracticeTeaching, val exercise: PracticeExercise)
data class PracticeSegment(val text: String, val reading: String, val kind: String)
data class PracticeTurn(val id: String, val role: String, val kind: String, val text: String,
    val blocks: List<PracticeBlock>, val segments: List<PracticeSegment>, val reinforcement: String? = null)
data class PracticeProgress(val phase: String, val topics: List<PracticeTopic>, val topicsReady: Boolean,
    val lesson: PracticeLesson?, val turns: List<PracticeTurn>, val topicIndex: Int = 0,
    val topicIds: List<String> = emptyList()) {
    val hasNextPoint: Boolean get() = topicIndex + 1 < topicIds.size
}
data class PracticeSession(val id: String, val source: PracticeSource, val replyRevision: Int, val version: Int,
    val busy: Boolean, val error: String?, val pendingText: String?, val progress: PracticeProgress)
data class PracticeRequest(val requestId: String, val expectedVersion: Int, val action: String,
    val text: String? = null, val topicIds: List<String>? = null)
data class PracticePortraits(val tutor: Tutor? = null, val narrator: NarrationVoice? = null)
data class PracticeDraft(val pending: PracticeRequest? = null, val replies: Map<String, String> = emptyMap())
data class PracticeState(val source: PracticeSource? = null, val session: PracticeSession? = null, val sending: Boolean = false,
    val error: String? = null, val selected: Set<String> = emptySet(), val inLesson: Boolean = false,
    val asking: Boolean = false, val draft: PracticeDraft = PracticeDraft(), val portraits: PracticePortraits = PracticePortraits(),
    val history: List<PracticeProgress> = emptyList()) {
    val busy: Boolean get() = sending || session?.busy == true || draft.pending != null
    val step: String get() = "${session?.progress?.topicIndex ?: 0}:${session?.progress?.turns?.lastOrNull { it.kind == "question" }?.id ?: "teaching"}:$asking"
    val showsComposer: Boolean get() = (asking || session?.progress?.hasQuestion == true) && session?.pendingText == null
    val showsTopics: Boolean get() = session?.progress?.let { it.phase == "topics" && it.topicsReady } == true
    val statusError: String? get() = error ?: session?.error ?: if (draft.pending != null && !sending) "Sending was interrupted. Retry to send the same response." else null
    val reply: String get() = draft.replies[step].orEmpty()
}
private val PracticeProgress.hasQuestion: Boolean get() = phase == "exercise" && turns.isNotEmpty()

interface PracticeGateway {
    suspend fun prepare(source: PracticeSource): PracticeSession
    suspend fun get(id: String): PracticeSession
    suspend fun send(id: String, request: PracticeRequest): PracticeSession
    suspend fun retry(id: String): PracticeSession
    suspend fun portraits(session: PracticeSession): PracticePortraits
    suspend fun tutor(): Tutor? = null
}
interface PracticeStorage {
    fun read(source: PracticeSource): PracticeDraft
    fun write(source: PracticeSource, draft: PracticeDraft)
}
