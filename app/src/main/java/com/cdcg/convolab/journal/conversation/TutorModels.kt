package com.cdcg.convolab.journal.conversation

import com.cdcg.convolab.journal.JournalId

data class Tutor(val id: String, val name: String, val gender: String, val avatar: String, val avatarUrl: String?)
enum class FeedbackLevel(val wire: String, val label: String, val detail: String) {
    Gentle("gentle", "Gentle", "Fix mistakes and leave my phrasing alone."),
    Balanced("balanced", "Balanced", "Fix mistakes and suggest useful alternatives."),
    Thorough("thorough", "Thorough", "Also flag subtle differences in tone and flow.")
}

data class TutorPreferences(val selectedId: String?, val tutors: List<Tutor>, val feedbackLevel: FeedbackLevel = FeedbackLevel.Balanced) {
    val selected: Tutor? get() = tutors.firstOrNull { it.id == selectedId }
    val summary: String get() = listOfNotNull(selected?.name, feedbackLevel.label).joinToString(" · ")
}

sealed class TutorEdit(val field: String, val value: String) {
    abstract fun applyTo(preferences: TutorPreferences): TutorPreferences

    data class Teacher(val tutor: Tutor) : TutorEdit("tutorId", tutor.id) {
        override fun applyTo(preferences: TutorPreferences) = preferences.copy(selectedId = tutor.id)
    }

    data class Feedback(val level: FeedbackLevel) : TutorEdit("feedbackLevel", level.wire) {
        override fun applyTo(preferences: TutorPreferences) = preferences.copy(feedbackLevel = level)
    }
}

data class TutorQuestion(val id: String, val text: String, val reading: String, val translation: String,
    val tutor: Tutor?, val audioStatus: String?, val audioError: String?)
data class QuestionSource(val entryId: JournalId, val analysisId: JournalId, val replyId: JournalId? = null)

interface TutorGateway {
    suspend fun preferences(): TutorPreferences
    suspend fun save(edit: TutorEdit): TutorPreferences
    suspend fun prepare(source: QuestionSource): TutorQuestion
    suspend fun question(entryId: JournalId, questionId: JournalId): TutorQuestion
    suspend fun retryAudio(entryId: JournalId, questionId: JournalId): TutorQuestion
}
