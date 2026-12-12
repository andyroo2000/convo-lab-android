package com.cdcg.convolab.journal.input

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cdcg.convolab.ui.*

data class WritingOptions(val label: String, val enabled: Boolean = true, val style: TextStyle = TextStyle.Default, val placeholder: String = "", val onSend: (() -> Unit)? = null)

@Composable
fun JournalWritingField(text: String, changed: (String) -> Unit, options: WritingOptions, modifier: Modifier = Modifier) {
    val session = LocalJournalInput.current
    val mode = session?.preference?.state?.collectAsStateWithLifecycle()?.value ?: JournalKeyboard.Device
    val editor = rememberJournalEditor(text, changed, session, mode)
    var choosing by remember { mutableStateOf(false) }
    if (mode == JournalKeyboard.Choose) {
        OutlinedButton(onClick = { choosing = true }, enabled = options.enabled) { Text("Choose keyboard") }
    } else InputEditorField(editor, options, modifier, mode)
    if (choosing && session != null) JournalSheet("What keyboard do you use?", { choosing = false }) {
        KeyboardChoices(session.preference, onboarding = true) { choosing = false }
    }
}

@Composable
private fun rememberJournalEditor(text: String, changed: (String) -> Unit, session: JournalInputSession?, mode: JournalKeyboard): JournalInputEditor {
    val host = LocalInputHost.current
    val onChange by rememberUpdatedState(changed)
    val editor = remember(session) { JournalInputEditor(text, session) { onChange(it) } }
    LaunchedEffect(text) { editor.external(text) }
    LaunchedEffect(mode) {
        editor.finish()
        editor.builtIn = mode == JournalKeyboard.BuiltIn
        if (editor.builtIn) session?.retry()
    }
    LaunchedEffect(editor) { snapshotFlow { editor.field.selection }.collect(editor::selectionChanged) }
    DisposableEffect(editor, host) { onDispose { host?.release(editor) } }
    return editor
}

@Composable
private fun InputEditorField(editor: JournalInputEditor, options: WritingOptions, modifier: Modifier, mode: JournalKeyboard) {
    val host = LocalInputHost.current
    val cursorSize = with(LocalDensity.current) { (options.style.fontSize.takeIf { it.isSpecified } ?: 20.sp).toPx() }
    val cursor = remember(editor, cursorSize) { JournalCursorBrush(cursorSize) }
    val submit = rememberJournalSubmit(editor, options.onSend)
    BasicTextField(state = editor.field, inputTransformation = { editor.transform(this) }, enabled = options.enabled,
        outputTransformation = {
            editor.snapshot.composition?.let { addStyle(SpanStyle(textDecoration = TextDecoration.Underline), it.first, it.last.coerceAtMost(length)) }
            editor.snapshot.section?.let { addStyle(SpanStyle(background = JournalBrand.Blue.copy(alpha = 0.12f)), it.first, it.last.coerceAtMost(length)) }
        },
        textStyle = options.style, cursorBrush = cursor,
        onTextLayout = { cursor.textLayout = it },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
            imeAction = if (submit == null) ImeAction.Default else ImeAction.Send,
            keyboardType = if (mode == JournalKeyboard.BuiltIn) KeyboardType.Ascii else KeyboardType.Text),
        onKeyboardAction = submit?.let { callback -> KeyboardActionHandler { callback.submit() } },
        modifier = modifier.submitKey(submit).drawWithContent { cursor.align(editor.field.selection.start); drawContent() }.onFocusChanged { if (it.isFocused) host?.focus(editor) }
            .semantics { contentDescription = options.label },
        decorator = { inner ->
            Column {
                editor.validationMessage?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
                Box {
                if (editor.snapshot.text.isEmpty()) Text(options.placeholder, style = options.style, color = androidx.compose.ui.graphics.Color(0x4D3C3C43))
                inner()
                }
            }
        })
}
