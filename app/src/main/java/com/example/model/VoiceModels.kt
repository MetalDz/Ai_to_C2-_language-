package com.example.model

enum class VoiceGender(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
}

enum class RegionalAccent(
    val label: String,
    val shortBadge: String,
    val englishBcp47: String?,
) {
    AUTO("Auto", "Auto", null),
    US("American", "US", "en-US"),
    UK("British", "UK", "en-GB"),
    AU("Australian", "AU", "en-AU");

    fun resolveLanguageTag(baseLanguageTag: String): String {
        val override = englishBcp47 ?: return baseLanguageTag
        return if (baseLanguageTag.startsWith("en", ignoreCase = true)) override else baseLanguageTag
    }

    companion object {
        fun fromCode(code: String?): RegionalAccent =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: AUTO
    }
}

/**
 * 10 distinct neural AI voice profiles (5 Male, 5 Female) backed by Gemini prebuilt TTS voices,
 * paired with tuned pitch/rate fallbacks for offline Android TextToSpeech.
 */
enum class AiVoiceProfile(
    val id: String,
    val displayName: String,
    val geminiVoiceName: String,
    val gender: VoiceGender,
    val styleLabel: String,
    val description: String,
    val pitchFallback: Float,
    val rateMultiplier: Float,
) {
    // --- 5 Male Voices ---
    CHARON(
        id = "charon",
        displayName = "Charon",
        geminiVoiceName = "Charon",
        gender = VoiceGender.MALE,
        styleLabel = "Calm",
        description = "Steady, informative baritone coach",
        pitchFallback = 0.86f,
        rateMultiplier = 0.98f,
    ),
    PUCK(
        id = "puck",
        displayName = "Puck",
        geminiVoiceName = "Puck",
        gender = VoiceGender.MALE,
        styleLabel = "Lively",
        description = "Upbeat, friendly everyday energy",
        pitchFallback = 0.96f,
        rateMultiplier = 1.03f,
    ),
    ORUS(
        id = "orus",
        displayName = "Orus",
        geminiVoiceName = "Orus",
        gender = VoiceGender.MALE,
        styleLabel = "Crisp",
        description = "Clear, firm executive articulation",
        pitchFallback = 0.89f,
        rateMultiplier = 1.00f,
    ),
    FENRIR(
        id = "fenrir",
        displayName = "Fenrir",
        geminiVoiceName = "Fenrir",
        gender = VoiceGender.MALE,
        styleLabel = "Expressive",
        description = "Warm, energetic storytelling delivery",
        pitchFallback = 0.92f,
        rateMultiplier = 1.02f,
    ),
    ENCELADUS(
        id = "enceladus",
        displayName = "Enceladus",
        geminiVoiceName = "Enceladus",
        gender = VoiceGender.MALE,
        styleLabel = "Soft",
        description = "Gentle, relaxed breathy cadence",
        pitchFallback = 0.84f,
        rateMultiplier = 0.94f,
    ),

    // --- 5 Female Voices ---
    KORE(
        id = "kore",
        displayName = "Kore",
        geminiVoiceName = "Kore",
        gender = VoiceGender.FEMALE,
        styleLabel = "Confident",
        description = "Firm, polished studio clarity",
        pitchFallback = 1.02f,
        rateMultiplier = 1.00f,
    ),
    AOEDE(
        id = "aoede",
        displayName = "Aoede",
        geminiVoiceName = "Aoede",
        gender = VoiceGender.FEMALE,
        styleLabel = "Natural",
        description = "Breezy, relaxed conversational flow",
        pitchFallback = 1.05f,
        rateMultiplier = 1.02f,
    ),
    LEDA(
        id = "leda",
        displayName = "Leda",
        geminiVoiceName = "Leda",
        gender = VoiceGender.FEMALE,
        styleLabel = "Bright",
        description = "Youthful, encouraging tutor tone",
        pitchFallback = 1.12f,
        rateMultiplier = 1.04f,
    ),
    ZEPHYR(
        id = "zephyr",
        displayName = "Zephyr",
        geminiVoiceName = "Zephyr",
        gender = VoiceGender.FEMALE,
        styleLabel = "Clear",
        description = "Articulate high-intelligibility diction",
        pitchFallback = 1.08f,
        rateMultiplier = 0.97f,
    ),
    SULAFAT(
        id = "sulafat",
        displayName = "Sulafat",
        geminiVoiceName = "Sulafat",
        gender = VoiceGender.FEMALE,
        styleLabel = "Warm",
        description = "Rich, empathetic coaching presence",
        pitchFallback = 0.99f,
        rateMultiplier = 0.95f,
    );

    companion object {
        val maleVoices: List<AiVoiceProfile> = entries.filter { it.gender == VoiceGender.MALE }
        val femaleVoices: List<AiVoiceProfile> = entries.filter { it.gender == VoiceGender.FEMALE }

        fun fromId(id: String?): AiVoiceProfile =
            entries.firstOrNull {
                it.id.equals(id, ignoreCase = true) ||
                    it.name.equals(id, ignoreCase = true) ||
                    it.geminiVoiceName.equals(id, ignoreCase = true)
            } ?: CHARON

        fun forGender(gender: VoiceGender): List<AiVoiceProfile> =
            if (gender == VoiceGender.MALE) maleVoices else femaleVoices

        fun previewSampleFor(language: SpeechLanguage): String = when (language) {
            SpeechLanguage.ENGLISH -> "Hello! Listen closely to my rhythm and repeat right after me."
            SpeechLanguage.SPANISH -> "¡Hola! Escucha con atención mi ritmo y repite conmigo."
            SpeechLanguage.FRENCH -> "Bonjour ! Écoute attentivement mon rythme et répète après moi."
            SpeechLanguage.GERMAN -> "Hallo! Hör genau auf meinen Rhythmus und sprich mir nach."
            SpeechLanguage.JAPANESE -> "こんにちは！私のリズムをよく聞いて、続いて発音しましょう。"
            SpeechLanguage.ARABIC -> "مرحباً! استمع جيداً إلى إيقاعي وكرر بعدي."
            SpeechLanguage.CHINESE -> "你好！仔细听我的节奏，然后跟我一起朗读。"
            SpeechLanguage.PORTUGUESE -> "Olá! Ouça com atenção o meu ritmo e repita comigo."
            SpeechLanguage.ITALIAN -> "Ciao! Ascolta attentamente il mio ritmo e ripeti dopo di me."
            SpeechLanguage.KOREAN -> "안녕하세요! 제 리듬을 잘 듣고 따라 말해 보세요."
        }
    }
}
