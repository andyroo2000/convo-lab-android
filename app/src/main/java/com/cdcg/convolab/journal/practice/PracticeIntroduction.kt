package com.cdcg.convolab.journal.practice

import android.animation.ValueAnimator
import androidx.compose.runtime.*
import kotlinx.coroutines.flow.first

internal enum class Introduction(val duration: Int) {
    TypingBridge(1400), Bridge(BUBBLE_MS), Pause(330),
    TypingNotes(1750), Notes(BUBBLE_MS), Reading(1080),
    Initial(450), TypingPrompt(TYPING_MS), Prompt(BUBBLE_MS), Ready(0);

    val settled get() = this == Ready
    val next get() = when (this) {
        Reading -> TypingPrompt
        Ready -> Ready
        else -> entries[ordinal + 1]
    }
}

internal fun PracticeState.introPoint(): Int? {
    val progress = session?.progress ?: return null
    if (progress.phase in listOf("topics", "complete")) return null
    if (history.isEmpty() && progress.lesson == null) return null
    return progress.topicIndex
}

internal fun PracticeState.startIntroduction(previous: Int?, motion: Boolean, retryNotes: Boolean = false): Introduction {
    val point = introPoint() ?: return Introduction.Ready
    val progress = session?.progress ?: return Introduction.Ready
    return when {
        !motion || progress.turns.isNotEmpty() -> Introduction.Ready
        previous == point -> resumeIntroduction(retryNotes)
        history.isNotEmpty() -> Introduction.TypingBridge
        progress.phase == "explanation" -> Introduction.Initial
        else -> Introduction.Ready
    }
}

private fun PracticeState.resumeIntroduction(retryNotes: Boolean): Introduction {
    if (history.isEmpty()) return Introduction.Ready
    val waiting = busy && session?.progress?.lesson == null
    return if (retryNotes || waiting) Introduction.TypingNotes else Introduction.Ready
}

// A point has one clock, whether it arrives instantly or after several polls.
// Reopening, retrying or starting the exercise must not replay the introduction.
@Composable
internal fun rememberIntroduction(state: PracticeState): Introduction {
    val session = state.session ?: return Introduction.Ready
    val point = state.introPoint()
    val motion = ValueAnimator.areAnimatorsEnabled()
    val interrupted = state.statusError != null || !motion
    val waiting by rememberUpdatedState(state.busy && session.progress.lesson == null)
    var previous by remember(session.id, session.replyRevision) { mutableStateOf(point) }
    var retryNotes by remember(session.id, session.replyRevision, point) { mutableStateOf(false) }
    var stage by remember(session.id, session.replyRevision, point, interrupted) {
        mutableStateOf(state.startIntroduction(previous, !interrupted, retryNotes))
    }
    SideEffect {
        previous = point
        retryNotes = state.statusError != null && session.progress.lesson == null
    }
    LaunchedEffect(session.id, session.replyRevision, point, interrupted) {
        while (!stage.settled) {
            waitForBeat(stage.duration)
            if (stage == Introduction.TypingNotes) snapshotFlow { waiting }.first { !it }
            stage = stage.next
        }
    }
    return stage
}
