package com.cdcg.convolab.journal.practice

import com.cdcg.convolab.journal.*
import com.cdcg.convolab.journal.audio.*
import com.cdcg.convolab.journal.conversation.TutorApi
import org.json.JSONObject
import org.json.JSONException

class PracticeApi(private val api: JournalApi) : PracticeGateway {
    override suspend fun prepare(source: PracticeSource) = call(JournalRequest(JournalMethod.POST, JournalApi.path(source.entryId.value) + "/practice",
        JSONObject().put("analysisId", source.analysisId.value)))
    override suspend fun get(id: String) = call(JournalRequest(JournalMethod.GET, path(id)))
    override suspend fun send(id: String, request: PracticeRequest) = call(JournalRequest(JournalMethod.POST, path(id) + "/turn", PracticeJson.request(request)))
    override suspend fun retry(id: String) = call(JournalRequest(JournalMethod.POST, path(id) + "/retry"))
    override suspend fun portraits(session: PracticeSession): PracticePortraits {
        val tutor = tutor()
        val audio = JournalAudioApi(api)
        val source = AudioSource(session.source.entryId, AudioContent.Final(session.source.analysisId, session.replyRevision, "", "", ""))
        val selected = audio.selectedVoice(source)
        return PracticePortraits(tutor, audio.voices().firstOrNull { it.id == selected })
    }
    override suspend fun tutor(): com.cdcg.convolab.journal.conversation.Tutor? {
        val preferences = TutorApi(api).preferences()
        return preferences.tutors.firstOrNull { it.id == (preferences.selectedId ?: "hana") }
    }
    private suspend fun call(request: JournalRequest): PracticeSession = try { PracticeJson.session(api.request(request).getJSONObject("data")) }
        catch (failure: JSONException) { throw JournalResponseFailure(failure) }
    private fun path(id: String) = "/api/journal/practice/" + JournalIds.normalize(id)
}
