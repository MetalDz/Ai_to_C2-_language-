package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.CoachMessage
import com.example.model.CoachPersona
import com.example.model.CoachScenario
import com.example.model.SpeechLanguage
import com.example.model.TurnFeedback
import org.json.JSONArray
import org.json.JSONObject

private val WHITESPACE_REGEX = Regex("\\s+")

@Entity(tableName = "live_talks")
data class LiveTalkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val scenarioName: String,
    val scenarioLabel: String,
    val personaName: String,
    val languageCode: String,
    val durationSeconds: Long,
    val turnCount: Int,
    val wordsSpoken: Int,
    val averageFluency: Int?,
    val isLiveVoice: Boolean,
    val messagesJson: String,
    val isFavorite: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
) {
    fun toCoachMessages(): List<CoachMessage> = runCatching {
        fun JSONObject.optSafe(key: String): String =
            if (isNull(key)) "" else optString(key)

        val arr = JSONArray(messagesJson)
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val feedbackObj = obj.optJSONObject("feedback")
            val feedback = feedbackObj?.let { f ->
                val repliesArr = f.optJSONArray("suggestedReplies")
                val replies = if (repliesArr != null) {
                    (0 until repliesArr.length()).mapNotNull { rIdx ->
                        if (repliesArr.isNull(rIdx)) null
                        else repliesArr.optString(rIdx).takeIf { it.isNotBlank() }
                    }
                } else {
                    emptyList()
                }
                TurnFeedback(
                    score = f.optInt("score", 0),
                    recast = f.optSafe("recast"),
                    tip = f.optSafe("tip"),
                    suggestedReplies = replies,
                    accentFocusWord = f.optSafe("accentFocusWord"),
                    stressGuide = f.optSafe("stressGuide"),
                    intonationCue = f.optSafe("intonationCue"),
                    shadowLine = f.optSafe("shadowLine"),
                )
            }
            CoachMessage(
                id = obj.optSafe("id"),
                isUser = obj.optBoolean("isUser", false),
                text = obj.optSafe("text"),
                isStreaming = false,
                timestampMs = obj.optLong("timestampMs", timestampMs),
                feedback = feedback,
                translationText = obj.optSafe("translationText").takeIf { it.isNotBlank() },
                isTranslating = false,
            )
        }
    }.getOrDefault(emptyList())

    val language: SpeechLanguage
        get() = SpeechLanguage.fromCode(languageCode)

    val persona: CoachPersona
        get() = CoachPersona.entries.firstOrNull { it.name == personaName } ?: CoachPersona.AI_COACH

    val scenario: CoachScenario
        get() = CoachScenario.entries.firstOrNull { it.name == scenarioName } ?: CoachScenario.FREE_CHAT
}

fun buildLiveTalkEntity(
    existingId: Long?,
    messages: List<CoachMessage>,
    scenario: CoachScenario,
    persona: CoachPersona,
    language: SpeechLanguage,
    durationSeconds: Long,
    isLiveVoice: Boolean,
    isFavorite: Boolean,
    timestampMs: Long = System.currentTimeMillis(),
): LiveTalkEntity {
    val cleanMessages = messages.filter { !it.isStreaming && it.text.isNotBlank() }
    val userMessages = cleanMessages.filter { it.isUser }
    val firstUserSnippet = userMessages.firstOrNull()?.text?.trim().orEmpty()
    val title = if (firstUserSnippet.isNotBlank()) {
        val compact = firstUserSnippet.replace(WHITESPACE_REGEX, " ")
        if (compact.length > 52) compact.take(49).trimEnd() + "…" else compact
    } else {
        scenario.label
    }
    val wordsSpoken = userMessages.sumOf { msg ->
        msg.text.trim().split(WHITESPACE_REGEX).count { it.isNotBlank() }
    }
    val scores = userMessages.mapNotNull { it.feedback?.score }
    val avgFluency = if (scores.isNotEmpty()) scores.average().toInt() else null

    val messagesArray = JSONArray().apply {
        cleanMessages.forEach { msg ->
            val obj = JSONObject()
                .put("id", msg.id)
                .put("isUser", msg.isUser)
                .put("text", msg.text)
                .put("timestampMs", msg.timestampMs)
            if (!msg.translationText.isNullOrBlank()) {
                obj.put("translationText", msg.translationText)
            }
            msg.feedback?.let { f ->
                val fObj = JSONObject()
                    .put("score", f.score)
                    .put("recast", f.recast)
                    .put("tip", f.tip)
                    .put("suggestedReplies", JSONArray(f.suggestedReplies))
                    .put("accentFocusWord", f.accentFocusWord)
                    .put("stressGuide", f.stressGuide)
                    .put("intonationCue", f.intonationCue)
                    .put("shadowLine", f.shadowLine)
                obj.put("feedback", fObj)
            }
            put(obj)
        }
    }

    return LiveTalkEntity(
        id = existingId ?: 0L,
        title = title,
        scenarioName = scenario.name,
        scenarioLabel = scenario.label,
        personaName = persona.name,
        languageCode = language.bcp47,
        durationSeconds = durationSeconds.coerceAtLeast(0L),
        turnCount = userMessages.size,
        wordsSpoken = wordsSpoken,
        averageFluency = avgFluency,
        isLiveVoice = isLiveVoice,
        messagesJson = messagesArray.toString(),
        isFavorite = isFavorite,
        timestampMs = timestampMs,
    )
}
