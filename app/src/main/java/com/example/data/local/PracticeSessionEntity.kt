package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.GrammarCorrection
import com.example.model.PronunciationHint
import com.example.model.SpeechAnalysisResult
import com.example.model.TranslationResult
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "practice_sessions")
data class PracticeSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val originalText: String,
    val correctedText: String,
    val fluencyScore: Int,
    val hasChanges: Boolean,
    val naturalAlternative: String,
    val coachTip: String,
    val sourceLanguageCode: String,
    val correctionsJson: String,
    val pronunciationJson: String,
    val translationsJson: String,
    val isFavorite: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
)

fun SpeechAnalysisResult.toEntity(): PracticeSessionEntity {
    val correctionsArr = JSONArray().apply {
        corrections.forEach { c ->
            put(
                JSONObject()
                    .put("original", c.original)
                    .put("corrected", c.corrected)
                    .put("category", c.category)
                    .put("explanation", c.explanation),
            )
        }
    }
    val hintsArr = JSONArray().apply {
        pronunciationHints.forEach { h ->
            put(
                JSONObject()
                    .put("word", h.word)
                    .put("stressGuide", h.stressGuide),
            )
        }
    }
    val translationsArr = JSONArray().apply {
        translations.forEach { t ->
            put(
                JSONObject()
                    .put("languageCode", t.languageCode)
                    .put("languageName", t.languageName)
                    .put("text", t.text)
                    .put("phoneticGuide", t.phoneticGuide)
                    .put("toneNote", t.toneNote),
            )
        }
    }
    return PracticeSessionEntity(
        originalText = originalText,
        correctedText = correctedText,
        fluencyScore = fluencyScore,
        hasChanges = hasChanges,
        naturalAlternative = naturalAlternative,
        coachTip = coachTip,
        sourceLanguageCode = sourceLanguageCode,
        correctionsJson = correctionsArr.toString(),
        pronunciationJson = hintsArr.toString(),
        translationsJson = translationsArr.toString(),
        timestampMs = timestampMs,
    )
}

fun PracticeSessionEntity.toAnalysisResult(): SpeechAnalysisResult {
    val corrections = runCatching {
        val arr = JSONArray(correctionsJson)
        (0 until arr.length()).mapNotNull { idx ->
            arr.optJSONObject(idx)?.let { obj ->
                GrammarCorrection(
                    original = obj.optString("original"),
                    corrected = obj.optString("corrected"),
                    category = obj.optString("category"),
                    explanation = obj.optString("explanation"),
                )
            }
        }
    }.getOrDefault(emptyList())

    val hints = runCatching {
        val arr = JSONArray(pronunciationJson)
        (0 until arr.length()).mapNotNull { idx ->
            arr.optJSONObject(idx)?.let { obj ->
                PronunciationHint(
                    word = obj.optString("word"),
                    stressGuide = obj.optString("stressGuide"),
                )
            }
        }
    }.getOrDefault(emptyList())

    val translations = runCatching {
        val arr = JSONArray(translationsJson)
        (0 until arr.length()).mapNotNull { idx ->
            arr.optJSONObject(idx)?.let { obj ->
                TranslationResult(
                    languageCode = obj.optString("languageCode"),
                    languageName = obj.optString("languageName"),
                    text = obj.optString("text"),
                    phoneticGuide = obj.optString("phoneticGuide"),
                    toneNote = obj.optString("toneNote"),
                )
            }
        }
    }.getOrDefault(emptyList())

    return SpeechAnalysisResult(
        originalText = originalText,
        correctedText = correctedText,
        fluencyScore = fluencyScore,
        hasChanges = hasChanges,
        corrections = corrections,
        naturalAlternative = naturalAlternative,
        coachTip = coachTip,
        pronunciationHints = hints,
        translations = translations,
        sourceLanguageCode = sourceLanguageCode,
        timestampMs = timestampMs,
    )
}
