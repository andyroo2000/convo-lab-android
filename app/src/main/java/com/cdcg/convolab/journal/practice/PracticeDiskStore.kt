package com.cdcg.convolab.journal.practice

import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import org.json.JSONObject
import org.json.JSONException
import java.security.MessageDigest

class PracticeDiskStore(root: File, accountId: Long) : PracticeStorage {
    private val directory = File(root, "journal/$accountId/practice")
    @Synchronized override fun read(source: PracticeSource): PracticeDraft {
        val bytes = try { file(source).readFully() } catch (_: FileNotFoundException) { return PracticeDraft() }
        return try { decode(bytes) } catch (_: JSONException) {
            preserve(source, bytes)
            PracticeDraft()
        }
    }
    private fun decode(bytes: ByteArray): PracticeDraft {
        val json = JSONObject(bytes.toString(Charsets.UTF_8))
        val replies = json.getJSONObject("replies")
        return PracticeDraft(json.optJSONObject("pending")?.let(PracticeJson::request), replies.keys().asSequence().associateWith(replies::getString))
    }
    private fun preserve(source: PracticeSource, bytes: ByteArray) {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val backup = AtomicFile(File(directory, "${source.entryId.value}-${source.analysisId.value}.recovery-$digest"))
        writeBytes(backup, bytes)
        file(source).delete()
    }
    @Synchronized override fun write(source: PracticeSource, draft: PracticeDraft) {
        check(directory.parentFile?.isDirectory == true) { "Journal storage is unavailable" }
        check(directory.isDirectory || directory.mkdirs()) { "Practice storage could not be created" }
        val json = JSONObject().put("replies", JSONObject(draft.replies)).put("pending", draft.pending?.let(PracticeJson::request))
        writeBytes(file(source), json.toString().toByteArray(Charsets.UTF_8))
    }
    private fun writeBytes(file: AtomicFile, bytes: ByteArray) {
        val stream = file.startWrite()
        try { stream.write(bytes); file.finishWrite(stream) }
        catch (failure: Exception) { file.failWrite(stream); throw failure }
    }
    private fun file(source: PracticeSource) = AtomicFile(File(directory, "${source.entryId.value}-${source.analysisId.value}.json"))
}
