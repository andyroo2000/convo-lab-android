package com.cdcg.convolab.journal.practice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.cdcg.convolab.journal.feedback.JournalThinkingPanel
import com.cdcg.convolab.journal.feedback.LocalThinkingTutor

internal enum class Preparation(val message: Pair<String, String>) {
    Topics("練習するポイントを探しています。" to "Finding points to practice…"),
    Lesson("練習問題を作っています。" to "Your tutor is preparing your practice…")
}

internal fun PracticeState.preparation(): Preparation? {
    if (!busy || statusError != null) return null
    if (draft.pending?.action == "select") return Preparation.Lesson
    if (session == null) return Preparation.Topics
    if (draft.pending?.action == "next" && session.progress.hasNextPoint) return Preparation.Lesson
    return session.preparationForStep()
}

private fun PracticeSession.preparationForStep(): Preparation? {
    if (progress.phase == "topics") return if (progress.topicsReady) Preparation.Lesson else Preparation.Topics
    // On advance the previous phase may persist until the tutor finishes the new lesson.
    val awaitingLesson = progress.lesson == null && progress.turns.isEmpty()
    if (busy && awaitingLesson) return Preparation.Lesson
    return null
}

@Composable
internal fun PracticePreparing(preparation: Preparation, portraits: PracticePortraits) {
    CompositionLocalProvider(LocalThinkingTutor provides portraits.tutor) {
        JournalThinkingPanel(preparation.message, preparation.message.second)
    }
}

internal class PracticePresentation(val state: PracticeState, val active: PracticeExchange?, val intro: Intro) {
    private val progress = state.session?.progress
    val phase = progress?.phase
    val preparing = state.preparation()
    val enabled: Boolean get() = active == null && intro == Intro.Ready && !state.busy && state.statusError == null
    val showStart: Boolean get() = phase == "explanation" && enabled && !state.asking
    val opensAtTop: Boolean get() = preparing != null || phase in listOf("topics", "complete") ||
        (phase == "explanation" && progress?.turns.isNullOrEmpty())
}
