package com.cdcg.convolab.journal.practice

internal data class PracticeReaction(val receiptId: String, val emoji: String)
internal data class PracticeRow(
    val turn: PracticeTurn,
    val reaction: PracticeReaction? = null,
    val note: String? = null
) {
    val noteOnly get() = note != null && turn.isReceipt
    val needsCue get() = note != null && turn.isQuestion && !turn.text.trimStart().startsWith(NEXT_CUE.dropLast(1), ignoreCase = true)
}

internal const val NEXT_CUE = "Now try this one."
internal val PracticeTurn.isReceipt get() = role == "tutor" && kind == "correct"
internal val PracticeTurn.isQuestion get() = role == "tutor" && kind == "question"
private val PracticeTurn.isAnswer get() = role == "learner" && kind == "answer"

internal fun practiceRows(turns: List<PracticeTurn>): List<PracticeRow> = buildList {
    val reactions = ReactionDeck()
    val pending = ArrayDeque(turns)
    while (pending.isNotEmpty()) {
        val turn = pending.removeFirst()
        if (turn.isAnswer && pending.firstOrNull()?.isReceipt == true) {
            val receipt = pending.removeFirst()
            add(PracticeRow(turn, reactions.pick(receipt.id)))
            receipt.noteText()?.let { note ->
                val followUp = if (pending.firstOrNull()?.isQuestion == true) pending.removeFirst() else receipt
                add(PracticeRow(followUp, note = note))
            }
        } else {
            add(PracticeRow(turn))
        }
    }
}

private fun PracticeTurn.noteText(): String? {
    val text = reinforcement?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (text.replace('’', '\'').startsWith("That's right", ignoreCase = true)) return text
    return if (text.first().isUpperCase()) "That’s right. $text" else "That’s right, $text"
}

// Rebuild the same sequence from the server's receipt IDs after reload or retry.
private class ReactionDeck {
    private val bank = listOf("💕", "😊", "✨", "💮", "👏", "🌸", "💚", "🙌", "🎉", "❤️")
    private val recent = ArrayDeque<String>()

    fun pick(receiptId: String): PracticeReaction {
        val available = bank.filterNot { it in recent }
        val hash = receiptId.encodeToByteArray().fold(2166136261u) { value, byte ->
            (value xor byte.toUByte().toUInt()) * 16777619u
        }
        val emoji = available[(hash % available.size.toUInt()).toInt()]
        recent.addLast(emoji)
        if (recent.size > 2) recent.removeFirst()
        return PracticeReaction(receiptId, emoji)
    }
}
