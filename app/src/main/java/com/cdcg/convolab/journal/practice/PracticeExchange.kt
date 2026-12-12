package com.cdcg.convolab.journal.practice

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.runtime.*
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Only a tap in this screen creates a live exchange. Restored drafts, polling,
// retries and remounting an existing session have no animation to replay.
internal class PracticeDelivery(private val scroll: ScrollState) {
    var exchange by mutableStateOf<PracticeExchange?>(null)
        private set
    var viewportTop = 0f

    fun send(state: PracticeState, controller: PracticeController, action: String) {
        if (exchange != null || controller.state.value.busy) return
        if (action in animatedActions && ValueAnimator.areAnimatorsEnabled()) {
            exchange = PracticeExchange(state, action, scroll)
        }
        controller.send(action)
    }

    @Composable
    fun current(state: PracticeState): PracticeExchange? {
        val active = exchange ?: return null
        if (active.isActiveFor(state) && state.statusError == null) return active
        SideEffect { clear() }
        return null
    }

    fun clear() { exchange = null }

    private companion object {
        val animatedActions = setOf("answer", "message", "ready", "another")
    }
}

internal class PracticeExchange(state: PracticeState, action: String, val scroll: ScrollState) {
    private val sessionId = state.session?.id
    private val history = state.session?.progress?.turns.orEmpty().mapTo(mutableSetOf()) { it.id }
    val answering = action == "answer"
    private val submitted = state.reply.takeIf { answering || action == "message" }
    // Ready replaces the full explanation. Do not reserve its old scroll offset
    // in the shorter exercise, or the first prompt could start above the viewport.
    private val start = if (action == "ready") 0 else scroll.value
    val outgoing = Animatable(if (submitted != null) 0f else 1f)
    var arrived by mutableStateOf(submitted == null)
        private set
    var badgeReady by mutableStateOf(false)
    private var restingPosition = start
    private val height = start + scroll.viewportSize
    var limit by mutableIntStateOf(Int.MAX_VALUE)
    var complete by mutableStateOf(false)

    suspend fun arrive() {
        if (arrived) return
        outgoing.animateTo(1f, tween(BUBBLE_MS, easing = LinearEasing))
        restingPosition = scroll.value
        arrived = true
    }

    fun startFollowingReply() {
        restingPosition = scroll.value
    }

    fun followPosition(entrance: Float): Int {
        val from = if (arrived) restingPosition else start
        val progress = if (arrived) entrance else outgoing.value
        val distance = minOf(scroll.maxValue, limit) - from
        return from + (distance.coerceAtLeast(0) * scrollEase.transform(progress)).toInt()
    }

    fun isActiveFor(state: PracticeState) = !complete && sessionId == state.session?.id

    fun minHeight(density: Density) = with(density) { height.toDp() }

    fun isNew(id: String) = id !in history

    fun pending(rows: List<PracticeRow>): String? =
        submitted?.takeUnless { rows.any { it.turn.role == "learner" && isNew(it.turn.id) } }

    fun tutor(rows: List<PracticeRow>): PracticeRow? =
        rows.lastOrNull()?.takeIf { it.turn.role == "tutor" && isNew(it.turn.id) }

    fun approved(rows: List<PracticeRow>) =
        rows.any { it.reaction != null && isNew(it.turn.id) }

    fun locate(row: LayoutCoordinates, viewportTop: Float, padding: Int) {
        // Stop at the reaction for a long reply instead of scrolling past its start.
        limit = (scroll.value + row.positionInRoot().y - viewportTop - padding).toInt().coerceAtLeast(start)
    }
}

@Composable
internal fun FollowReply(exchange: PracticeExchange, entrance: () -> Float) {
    LaunchedEffect(exchange) {
        val scroll = exchange.scroll
        val following = launch {
            // Follow each entrance. A drag permanently takes over
            // scrolling for this exchange, even if the network response arrives later.
            snapshotFlow { exchange.followPosition(entrance()) }.collect { target ->
                if (!scroll.isScrollInProgress && target > scroll.value) scroll.scrollTo(target)
            }
        }
        scroll.interactionSource.interactions.first { it is DragInteraction.Start }
        following.cancel()
    }
}
