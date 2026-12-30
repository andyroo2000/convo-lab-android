package com.cdcg.convolab.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import android.os.Build
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.cdcg.convolab.BuildConfig

private const val support = "support@convo-lab.com"

private fun reportIntent(): Intent {
    val subject = "Journal beta · Android API ${Build.VERSION.SDK_INT} · ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    val body = "Steps to reproduce:\nWhat happened:\n\nLeave out writing, passwords and invitation codes."
    val link = "mailto:$support?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
    return Intent(Intent.ACTION_SENDTO, link.toUri())
}

@Composable
internal fun JournalHelpPanel() {
    val context = LocalContext.current
    var unavailable by remember { mutableStateOf(false) }
    Text("Drafts save on this device and sync to your account when online. Use a private device.")
    Text("Submit sends writing and relevant conversation to AI services for feedback. Voice services can read text for narration and prepare tutor questions. Journal records activity such as submissions and practice.")
    Text("Other learners can’t browse your entries. People running Journal and services processing your writing may have access. Avoid sensitive details.")
    Text("Deleting an entry removes its online conversation and practice. Offline copies and backups may remain. Beta storage isn’t guaranteed. Keep a copy of Draft and Final or ask us for help from your account email.")
    Text("Report a problem without including your writing, passwords or invitation codes. Review the message in your email app before sending.")
    SelectionContainer { Text(support) }
    TextButton(onClick = {
        try {
            context.startActivity(reportIntent())
        } catch (_: ActivityNotFoundException) {
            unavailable = true
        } catch (_: SecurityException) {
            unavailable = true
        }
    }) { Text("Draft a report") }
    if (unavailable) Text("Couldn’t open an email app. Copy the address above and include Android and app version ${BuildConfig.VERSION_NAME}.")
}
