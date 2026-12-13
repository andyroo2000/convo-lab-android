package com.cdcg.convolab.journal.practice

// The API replaces the previous lesson and its turns when the next point is queued.
// Keep snapshots in the open entry's view state, never in the graded session or draft.
internal fun PracticeState.acceptSession(next: PracticeSession): PracticeState {
    if (isOutdated(next)) return this
    val previous = session?.progress
    val points = when {
        previous == null || !session.continuesWith(next) -> emptyList()
        previous.topicIndex == next.progress.topicIndex -> history
        previous.lesson == null && previous.turns.isEmpty() -> history
        else -> history + previous
    }
    return copy(session = next, history = points)
}

private fun PracticeState.isOutdated(next: PracticeSession) =
    (source != null && source != next.source) ||
        (session != null && session.id == next.id && next.version < session.version)

private fun PracticeSession.continuesWith(next: PracticeSession): Boolean =
    id == next.id && source == next.source && replyRevision == next.replyRevision &&
        progress.phase != "topics" && next.progress.phase != "topics" &&
        progress.topicIndex <= next.progress.topicIndex && progress.topicIds == next.progress.topicIds
