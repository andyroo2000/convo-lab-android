package com.cdcg.convolab.journal

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class JournalDraftSyncLayoutTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun statusChangesKeepTheNextControlInPlace() {
        var status by mutableStateOf<String?>(null)
        var scale by mutableFloatStateOf(1f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                Column(Modifier.width(160.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    JournalDraftSyncStatus(status)
                    Spacer(Modifier.size(12.dp).testTag("next-control"))
                }
            }
        }
        for (fontScale in listOf(1f, 2f)) {
            compose.runOnIdle { scale = fontScale }
            val control = compose.onNodeWithTag("next-control")
            val initial = control.fetchSemanticsNode().boundsInRoot.top
            for (message in listOf("Saved on this device", "Syncing…", "Synced", null)) {
                compose.runOnIdle { status = message }
                val label = compose.onNodeWithTag("journal-sync-status")
                if (message == null) label.assertDoesNotExist() else label.assertTextEquals(message)
                assertEquals(initial, control.fetchSemanticsNode().boundsInRoot.top, 0f)
            }
        }
    }
}
