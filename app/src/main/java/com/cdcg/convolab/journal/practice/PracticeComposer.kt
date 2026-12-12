package com.cdcg.convolab.journal.practice

import androidx.compose.animation.core.tween
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cdcg.convolab.journal.appearance.LocalJournalTypography
import com.cdcg.convolab.journal.input.*

private val SendGreen = Color(0xFF407936)

@Composable
internal fun PracticeComposer(state: PracticeState, controller: PracticeController, send: (String) -> Unit) {
    val input = LocalInputHost.current
    val keyboard = LocalSoftwareKeyboardController.current
    val enabled = !state.busy && state.session?.error == null
    val close = {
        input?.finish()
        keyboard?.hide()
        controller.asking(false)
    }
    val submit = {
        if (enabled && controller.state.value.canSubmit) {
            input?.finish()
            keyboard?.hide()
            send(if (state.asking) "message" else "answer")
        }
    }
    HorizontalDivider(color = Color(0xFFDFDFD2))
    Box(Modifier.fillMaxWidth().background(Color(0xFFF3F2E9)), contentAlignment = Alignment.Center) {
        Row(Modifier.widthIn(max = 688.dp).fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            if (state.asking) DismissMessage(enabled, close)
            Box(Modifier.weight(1f)) { PracticeField(state, controller, enabled, submit) }
            AnimatedVisibility(state.reply.isNotBlank(), enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = .72f),
                exit = ExitTransition.None) {
                SendReply(state.asking, enabled && state.canSubmit, submit)
            }
        }
    }
}

internal val PracticeState.canSubmit: Boolean
    get() = !busy && reply.isNotBlank() && reply.codePointCount(0, reply.length) <= 3000

@Composable
private fun PracticeField(state: PracticeState, controller: PracticeController, enabled: Boolean, submit: () -> Unit) {
    val typography = LocalJournalTypography.current
    var focused by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    var mounted by remember { mutableStateOf(false) }
    val style = typography.style.copy(color = Color(0xFF39582D), lineHeight = (typography.size * 1.4).sp)
    val options = WritingOptions(if (state.asking) "Message your tutor" else "Your answer", enabled, style,
        if (state.asking) "先生にメッセージ…" else "返事を書く…", submit)
    Surface(color = Color.White, shape = RoundedCornerShape(25.dp),
        border = BorderStroke(1.dp, if (focused) SendGreen else Color(0xFFC8D2BC))) {
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 9.dp),
            contentAlignment = Alignment.CenterStart) {
            JournalWritingField(state.reply, controller::edit, options,
                Modifier.fillMaxWidth().heightIn(max = 112.dp).focusRequester(requester).onGloballyPositioned { mounted = true }.onFocusChanged { focused = it.isFocused })
        }
    }
    if (state.asking && mounted) LaunchedEffect(Unit) { requester.requestFocus() }
}

@Composable
private fun DismissMessage(enabled: Boolean, onDismiss: () -> Unit) {
    IconButton(onClick = onDismiss, enabled = enabled, modifier = Modifier.semantics { contentDescription = "Cancel message" }) {
        Canvas(Modifier.size(22.dp)) {
            val side = size.width
            drawLine(SendGreen, Offset(side * .2f, side * .2f), Offset(side * .8f, side * .8f), 2.dp.toPx(), StrokeCap.Round)
            drawLine(SendGreen, Offset(side * .8f, side * .2f), Offset(side * .2f, side * .8f), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
private fun SendReply(asking: Boolean, enabled: Boolean, onSend: () -> Unit) {
    val label = if (asking) "Send message" else "Send answer"
    IconButton(onClick = onSend, enabled = enabled,
        modifier = Modifier.size(48.dp).background(if (enabled) SendGreen else Color.Gray, RoundedCornerShape(50))
            .semantics { contentDescription = label }) {
        Canvas(Modifier.size(24.dp)) {
            val u = size.width / 24
            val plane = Path().apply {
                moveTo(2*u, 3*u); lineTo(23*u, 12*u); lineTo(2*u, 21*u)
                lineTo(5*u, 13*u); lineTo(15*u, 12*u); lineTo(5*u, 11*u); close()
            }
            drawPath(plane, Color.White)
        }
    }
}
