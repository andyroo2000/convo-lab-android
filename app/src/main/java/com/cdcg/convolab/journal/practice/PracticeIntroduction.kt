package com.cdcg.convolab.journal.practice

import android.animation.ValueAnimator
import androidx.compose.runtime.*

internal enum class Intro { Reading, Typing, Revealing, Ready }

// A restored lesson is already readable. Animate only an incoming explanation
// and keep ordinary chat updates on the same point from replaying it.
@Composable
internal fun rememberIntroduction(session: PracticeSession?): Intro {
    val progress = session?.progress
    val topic = progress?.topicIndex?.takeIf { progress.phase == "explanation" && progress.lesson != null }
    var previous by remember(session?.id) { mutableStateOf(topic) }
    var intro by remember(session?.id, topic) {
        val fresh = topic != null && previous != topic && ValueAnimator.areAnimatorsEnabled()
        mutableStateOf(if (fresh) Intro.Reading else Intro.Ready)
    }
    SideEffect { previous = topic }
    LaunchedEffect(session?.id, topic) {
        if (intro == Intro.Reading) {
            waitForBeat(450)
            intro = Intro.Typing
            waitForBeat(TYPING_MS)
            intro = Intro.Revealing
            waitForBeat(BUBBLE_MS)
            intro = Intro.Ready
        }
    }
    return intro
}

@Composable
internal fun PracticeCheckIn(portraits: PracticePortraits, intro: Intro) {
    if (intro == Intro.Reading) return
    PracticeBubbleRow(portraits, false) {
        TutorResponse(typing = intro == Intro.Typing, animate = intro != Intro.Ready) {
            PracticeText("Does that make sense so far?")
        }
    }
}
