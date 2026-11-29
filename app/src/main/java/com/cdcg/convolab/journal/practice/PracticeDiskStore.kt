package com.cdcg.convolab.journal.practice

import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import org.json.JSONObject

class PracticeDiskStore(root: File, accountId: Long) : PracticeStorage {
    private val directory = File(root, "journal/$accountId/practice")
    @Synchronized override fun read(source: PracticeSource): PracticeDraft {
        val bytes = try { file(source).readFully() } catch (_: FileNotFoundException) { return PracticeDraft() }
        val json = JSONObject(bytes.toString(Charsets.UTF_8))
        val replies = json.getJSONObject("replies")
        return PracticeDraft(json.optJSONObject("pending")?.let(PracticeJson::request), replies.keys().asSequence().associateWith(replies::getString))
    }
    @Synchronized override fun write(source: PracticeSource, draft: PracticeDraft) {
        read(source) // Preserve unreadable local work instead of silently replacing it.
        check(directory.parentFile?.isDirectory == true) { "Journal storage is unavailable" }
        check(directory.isDirectory || directory.mkdirs()) { "Practice storage could not be created" }
        val json = JSONObject().put("replies", JSONObject(draft.replies)).put("pending", draft.pending?.let(PracticeJson::request))
        val file = file(source)
        val stream = file.startWrite()
        try { stream.write(json.toString().toByteArray(Charsets.UTF_8)); file.finishWrite(stream) }
        catch (failure: Exception) { file.failWrite(stream); throw failure }
    }
    private fun file(source: PracticeSource) = AtomicFile(File(directory, "${source.entryId.value}-${source.analysisId.value}.json"))
}
