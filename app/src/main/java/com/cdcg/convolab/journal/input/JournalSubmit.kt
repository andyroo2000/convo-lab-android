package com.cdcg.convolab.journal.input

import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import kotlinx.coroutines.flow.drop

/** Only attached to message fields. A conversion-confirming Enter must not also send. */
internal class JournalSubmit(private val editor: JournalInputEditor, private val send: () -> Unit) {
    private var lastConversion = -1000L
    private val composing get() = editor.field.composition != null || editor.snapshot.composition != null

    suspend fun observeConversions() {
        snapshotFlow { composing }.drop(1).collect { active ->
            if (!active) lastConversion = SystemClock.uptimeMillis()
        }
    }

    fun submit() {
        if (editor.snapshot.composition != null) {
            editor.accept()
            return
        }
        if (!composing && SystemClock.uptimeMillis() - lastConversion > 55) send()
    }

    fun handle(event: KeyEvent): Boolean {
        if (event.key != Key.Enter && event.key != Key.NumPadEnter) return false
        if (event.isShiftPressed) return false
        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) submit()
        return true
    }
}

@Composable
internal fun rememberJournalSubmit(editor: JournalInputEditor, send: (() -> Unit)?): JournalSubmit? {
    if (send == null) return null
    val latest by rememberUpdatedState(send)
    val submit = remember(editor) { JournalSubmit(editor) { latest() } }
    LaunchedEffect(submit) { submit.observeConversions() }
    return submit
}

internal fun Modifier.submitKey(submit: JournalSubmit?) =
    if (submit == null) this else onPreviewKeyEvent(submit::handle)
