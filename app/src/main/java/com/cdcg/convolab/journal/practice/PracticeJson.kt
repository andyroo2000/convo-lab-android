package com.cdcg.convolab.journal.practice

import com.cdcg.convolab.journal.JournalId
import com.cdcg.convolab.journal.JournalIds
import com.cdcg.convolab.journal.nullableString
import org.json.JSONArray
import org.json.JSONObject

object PracticeJson {
    fun session(json: JSONObject): PracticeSession {
        val state = json.getJSONObject("state")
        val progress = PracticeProgress(state.getString("phase"), state.getJSONArray("topics").objects(::topic), state.getBoolean("topicsReady"),
            state.optJSONObject("lesson")?.let(::lesson), state.getJSONArray("turns").objects(::turn), state.getInt("topicIndex"),
            state.topicIds().orEmpty())
        return PracticeSession(JournalIds.normalize(json.getString("id")), PracticeSource(JournalId(json.getString("entryId")), JournalId(json.getString("analysisId"))),
            json.getInt("replyRevision"), json.getInt("version"), json.getBoolean("busy"), json.nullableString("error"), json.nullableString("pendingText"), progress)
    }
    private fun topic(json: JSONObject) = PracticeTopic(json.getString("id"), json.getString("title"), json.getString("kind"), json.getString("reason"))
    private fun block(json: JSONObject) = PracticeBlock(json.getString("speaker"), json.getString("text"), json.getString("translation"))
    private fun lesson(json: JSONObject): PracticeLesson {
        val teaching = json.getJSONObject("teaching")
        val exercise = json.getJSONObject("exercise")
        return PracticeLesson(PracticeTeaching(teaching.getString("title"), teaching.getString("explanation"), teaching.getJSONArray("examples").objects(::block)),
            PracticeExercise(exercise.getString("format"), exercise.getString("instruction"), exercise.getJSONArray("blocks").objects(::block)))
    }
    private fun turn(json: JSONObject) = PracticeTurn(json.getString("id"), json.getString("role"), json.getString("kind"), json.getString("text"),
        json.getJSONArray("blocks").objects(::block), json.getJSONArray("segments").objects {
            PracticeSegment(it.getString("text"), it.getString("reading"), it.getString("kind"))
        }, json.nullableString("reinforcement"))
    fun request(value: PracticeRequest): JSONObject = JSONObject().put("requestId", value.requestId).put("expectedVersion", value.expectedVersion)
        .put("action", value.action).apply { value.text?.let { put("text", it) }; value.topicIds?.let { put("topicIds", JSONArray(it)) } }
    fun request(json: JSONObject) = PracticeRequest(json.getString("requestId"), json.getInt("expectedVersion"), json.getString("action"),
        json.nullableString("text"), json.topicIds())
    private fun JSONObject.topicIds() = optJSONArray("topicIds")?.let { values -> (0 until values.length()).map(values::getString) }
    private fun <T> JSONArray.objects(read: (JSONObject) -> T): List<T> = (0 until length()).map { read(getJSONObject(it)) }
}
