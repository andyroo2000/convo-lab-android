package com.cdcg.convolab.journal.practice

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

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
            Animatable(0f).animateTo(1f, tween(450))
            intro = Intro.Typing
            Animatable(0f).animateTo(1f, tween(1080))
            intro = Intro.Revealing
            Animatable(0f).animateTo(1f, tween(520))
            intro = Intro.Ready
        }
    }
    return intro
}

@Composable
internal fun PracticeCheckIn(portraits: PracticePortraits, intro: Intro) {
    if (intro == Intro.Reading) return
    val entrance = remember { Animatable(if (intro == Intro.Typing) 0f else 1f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(300, easing = LinearOutSlowInEasing)) }
    val transition = updateTransition(Unit.takeUnless { intro == Intro.Typing }, label = "Tutor check-in")
    PracticeBubbleRow(portraits, false, Modifier.graphicsLayer {
        alpha = entrance.value
        translationY = (1f - entrance.value) * 12.dp.toPx()
    }) {
        TutorResponse(transition) { PracticeText("Does that make sense so far?") }
    }
}
