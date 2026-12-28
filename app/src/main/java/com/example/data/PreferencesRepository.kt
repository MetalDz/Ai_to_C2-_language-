package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiVoiceProfile
import com.example.model.CefrLevel
import com.example.model.CoachStyle
import com.example.model.RegionalAccent
import com.example.model.SpeechLanguage
import com.example.model.ThemeMode
import com.example.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fluentai_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SOURCE_LANG = stringPreferencesKey("source_lang")
        val TARGET_LANGS = stringPreferencesKey("target_langs")
        val COACH_STYLE = stringPreferencesKey("coach_style")
        val CEFR_LEVEL = stringPreferencesKey("cefr_level")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val AUTO_ANALYZE = booleanPreferencesKey("auto_analyze")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AI_VOICE_ID = stringPreferencesKey("ai_voice_id")
        val USE_AI_VOICE = booleanPreferencesKey("use_ai_voice")
        val ENGLISH_REGION = stringPreferencesKey("english_region")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val sourceLang = prefs[Keys.SOURCE_LANG]?.let { SpeechLanguage.fromCode(it) } ?: SpeechLanguage.ENGLISH
        val targetLangsRaw = prefs[Keys.TARGET_LANGS]
        val targets = if (!targetLangsRaw.isNullOrBlank()) {
            targetLangsRaw.split(",")
                .filter { it.isNotBlank() }
                .map { SpeechLanguage.fromCode(it.trim()) }
                .distinct()
                .ifEmpty { SpeechLanguage.defaultTargets }
        } else {
            SpeechLanguage.defaultTargets
        }
        val coachStyle = prefs[Keys.COACH_STYLE]
            ?.let { name -> CoachStyle.entries.firstOrNull { it.name == name } }
            ?: CoachStyle.FRIENDLY_TUTOR
        val cefrLevel = CefrLevel.fromCode(prefs[Keys.CEFR_LEVEL])
        val themeMode = prefs[Keys.THEME_MODE]
            ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
            ?: ThemeMode.SYSTEM

        UserPreferences(
            sourceLanguage = sourceLang,
            targetLanguages = targets,
            coachStyle = coachStyle,
            cefrLevel = cefrLevel,
            dailyGoalMinutes = (prefs[Keys.DAILY_GOAL_MINUTES] ?: 10).coerceIn(1, 240),
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            reminderHour = (prefs[Keys.REMINDER_HOUR] ?: 18).coerceIn(0, 23),
            reminderMinute = (prefs[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
            autoAnalyzeAfterSpeech = prefs[Keys.AUTO_ANALYZE] ?: true,
            autoSpeakFirstTranslation = prefs[Keys.AUTO_SPEAK] ?: false,
            ttsSpeed = (prefs[Keys.TTS_SPEED] ?: 1.0f).coerceIn(0.7f, 1.3f),
            themeMode = themeMode,
            aiVoiceId = AiVoiceProfile.fromId(prefs[Keys.AI_VOICE_ID]).id,
            useAiVoice = prefs[Keys.USE_AI_VOICE] ?: true,
            englishRegion = RegionalAccent.fromCode(prefs[Keys.ENGLISH_REGION]),
        )
    }

    suspend fun setSourceLanguage(language: SpeechLanguage) {
        context.dataStore.edit { it[Keys.SOURCE_LANG] = language.bcp47 }
    }

    suspend fun setTargetLanguages(languages: List<SpeechLanguage>) {
        val safeList = languages.distinct().take(6).ifEmpty { listOf(SpeechLanguage.SPANISH) }
        context.dataStore.edit { it[Keys.TARGET_LANGS] = safeList.joinToString(",") { lang -> lang.bcp47 } }
    }

    suspend fun setCoachStyle(style: CoachStyle) {
        context.dataStore.edit { it[Keys.COACH_STYLE] = style.name }
    }

    suspend fun setCefrLevel(level: CefrLevel) {
        context.dataStore.edit { it[Keys.CEFR_LEVEL] = level.code }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(1, 240) }
    }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.REMINDER_ENABLED] = enabled
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setAutoAnalyze(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ANALYZE] = enabled }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setTtsSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.TTS_SPEED] = speed.coerceIn(0.7f, 1.3f) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAiVoiceId(voiceId: String) {
        context.dataStore.edit { it[Keys.AI_VOICE_ID] = AiVoiceProfile.fromId(voiceId).id }
    }

    suspend fun setUseAiVoice(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_AI_VOICE] = enabled }
    }

    suspend fun setEnglishRegion(region: RegionalAccent) {
        context.dataStore.edit { it[Keys.ENGLISH_REGION] = region.name }
    }

    suspend fun applySyncedPreferences(synced: UserPreferences) {
        context.dataStore.edit {
            it[Keys.SOURCE_LANG] = synced.sourceLanguage.bcp47
            it[Keys.TARGET_LANGS] = synced.targetLanguages.distinct().take(6).ifEmpty { listOf(SpeechLanguage.SPANISH) }
                .joinToString(",") { lang -> lang.bcp47 }
            it[Keys.COACH_STYLE] = synced.coachStyle.name
            it[Keys.CEFR_LEVEL] = synced.cefrLevel.code
            it[Keys.DAILY_GOAL_MINUTES] = synced.dailyGoalMinutes.coerceIn(1, 240)
            it[Keys.REMINDER_ENABLED] = synced.reminderEnabled
            it[Keys.REMINDER_HOUR] = synced.reminderHour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = synced.reminderMinute.coerceIn(0, 59)
            it[Keys.AUTO_ANALYZE] = synced.autoAnalyzeAfterSpeech
            it[Keys.AUTO_SPEAK] = synced.autoSpeakFirstTranslation
            it[Keys.TTS_SPEED] = synced.ttsSpeed.coerceIn(0.7f, 1.3f)
            it[Keys.THEME_MODE] = synced.themeMode.name
            it[Keys.AI_VOICE_ID] = AiVoiceProfile.fromId(synced.aiVoiceId).id
            it[Keys.USE_AI_VOICE] = synced.useAiVoice
            it[Keys.ENGLISH_REGION] = synced.englishRegion.name
        }
    }
}
