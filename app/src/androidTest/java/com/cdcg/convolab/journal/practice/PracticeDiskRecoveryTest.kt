package com.cdcg.convolab.journal.practice

import androidx.test.platform.app.InstrumentationRegistry
import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.JournalIds
import java.io.File
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class PracticeDiskRecoveryTest {
    @Test fun damagedDraftIsPreservedAndDoesNotPreventNewReplies() {
        val root = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, UUID.randomUUID().toString())
        val source = PracticeSource(JournalId(JournalIds.newId()), JournalId(JournalIds.newId()))
        File(root, "journal/1").mkdirs()
        try {
            val store = PracticeDiskStore(root, 1)
            store.write(source, PracticeDraft(replies = mapOf("answer" to "最初の答え")))
            val directory = File(root, "journal/1/practice")
            val file = directory.listFiles()!!.single()
            file.writeText("damaged original answer")
            assertEquals(PracticeDraft(), store.read(source))
            assertEquals("damaged original answer", directory.listFiles()!!.single().readText())
            val replacement = PracticeDraft(replies = mapOf("answer" to "新しい答え"))
            store.write(source, replacement)
            assertEquals(replacement, store.read(source))
            assertEquals(2, directory.listFiles()!!.size)
        } finally { root.deleteRecursively() }
    }
}
