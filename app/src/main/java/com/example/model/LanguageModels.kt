package com.example.model

enum class SpeechLanguage(
    val bcp47: String,
    val displayName: String,
    val nativeName: String,
    val shortCode: String,
    val badge: String,
) {
    ENGLISH("en-US", "English", "English", "EN", "🇺🇸"),
    SPANISH("es-ES", "Spanish", "Español", "ES", "🇪🇸"),
    FRENCH("fr-FR", "French", "Français", "FR", "🇫🇷"),
    GERMAN("de-DE", "German", "Deutsch", "DE", "🇩🇪"),
    JAPANESE("ja-JP", "Japanese", "日本語", "JA", "🇯🇵"),
    ARABIC("ar-SA", "Arabic", "العربية", "AR", "🇸🇦"),
    CHINESE("zh-CN", "Chinese", "中文", "ZH", "🇨🇳"),
    PORTUGUESE("pt-BR", "Portuguese", "Português", "PT", "🇧🇷"),
    ITALIAN("it-IT", "Italian", "Italiano", "IT", "🇮🇹"),
    KOREAN("ko-KR", "Korean", "한국어", "KO", "🇰🇷");

    companion object {
        fun fromCode(code: String): SpeechLanguage =
            entries.firstOrNull { it.bcp47.equals(code, ignoreCase = true) || it.shortCode.equals(code, ignoreCase = true) }
                ?: ENGLISH

        val defaultTargets: List<SpeechLanguage> = listOf(SPANISH, FRENCH, JAPANESE, ARABIC)
    }
}

enum class CoachStyle(val label: String, val instructionHint: String) {
    FRIENDLY_TUTOR("Friendly Tutor", "Warm, encouraging, concise explanations suited for everyday learners."),
    EXECUTIVE_POLISH("Executive Polish", "Clear, poised, professional phrasing suitable for workplace communication."),
    NATIVE_CASUAL("Native Casual", "Idiomatic, relaxed phrasing that sounds like a natural local speaker."),
    PRONUNCIATION_FOCUS("Pronunciation", "Prioritize syllable stress, tricky sounds, and rhythm guidance."),
}

enum class CoachPersona(val title: String, val subtitle: String) {
    AI_COACH("AI Coach", "Precision grammar, stress cues & structured drills"),
    HUMAN_PARTNER("Human Partner", "Warm roleplay dialogue with gentle natural recasts"),
}

enum class LiveCallPhase {
    OFF,
    LISTENING,
    THINKING,
    SPEAKING,
    PAUSED,
}

enum class TurnPatienceMode(val label: String, val waitMs: Long?) {
    FAST("1.5s", 1_500L),
    PATIENT("2.8s", 2_800L),
    EXTRA("4.5s", 4_500L),
    MANUAL("Manual", null),
}

enum class CoachScenario(val label: String, val contextPrompt: String, val starterPrompt: String) {
    FREE_CHAT(
        "Free Chat",
        "An open, engaging everyday conversation about interests, work, or daily life.",
        "Hey! What would you like to talk about today?",
    ),
    COFFEE_SHOP(
        "Coffee Shop",
        "You are a friendly barista taking an order at a bustling specialty cafe.",
        "Hi there! Welcome in — what can I get started for you today?",
    ),
    JOB_INTERVIEW(
        "Job Interview",
        "You are a warm, professional hiring manager conducting a brief interview.",
        "Thanks for joining today. Could you tell me a little about yourself?",
    ),
    TRAVEL_CHECKIN(
        "Travel Check-In",
        "You are a helpful hotel reception desk host welcoming an international traveler.",
        "Good afternoon! Welcome to our hotel — do you have a reservation under your name?",
    ),
    SMALL_TALK(
        "Small Talk",
        "You are a friendly colleague chatting casually during a morning break.",
        "Morning! How was your weekend? Did you get up to anything fun?",
    ),
    DOCTOR_VISIT(
        "Clinic Visit",
        "You are a calm, attentive clinic nurse asking about symptoms clearly and kindly.",
        "Hello, please have a seat. What brings you in to see us today?",
    );

    fun starterFor(language: SpeechLanguage): String = when (language) {
        SpeechLanguage.ENGLISH -> starterPrompt
        SpeechLanguage.SPANISH -> when (this) {
            FREE_CHAT -> "¡Hola! ¿De qué te gustaría hablar hoy?"
            COFFEE_SHOP -> "¡Hola! Bienvenido. ¿Qué te puedo preparar hoy?"
            JOB_INTERVIEW -> "Gracias por venir hoy. ¿Puedes hablarme un poco sobre ti?"
            TRAVEL_CHECKIN -> "¡Buenas tardes! Bienvenido al hotel. ¿Tienes una reserva a tu nombre?"
            SMALL_TALK -> "¡Buenos días! ¿Cómo estuvo tu fin de semana?"
            DOCTOR_VISIT -> "Hola, por favor toma asiento. ¿Qué te trae hoy por aquí?"
        }
        SpeechLanguage.FRENCH -> when (this) {
            FREE_CHAT -> "Salut ! De quoi aimerais-tu parler aujourd'hui ?"
            COFFEE_SHOP -> "Bonjour ! Bienvenue. Qu'est-ce que je peux vous préparer ?"
            JOB_INTERVIEW -> "Merci d'être là aujourd'hui. Pouvez-vous vous présenter brièvement ?"
            TRAVEL_CHECKIN -> "Bonjour et bienvenue ! Avez-vous une réservation à votre nom ?"
            SMALL_TALK -> "Salut ! Comment s'est passé ton week-end ?"
            DOCTOR_VISIT -> "Bonjour, asseyez-vous. Qu'est-ce qui vous amène aujourd'hui ?"
        }
        SpeechLanguage.GERMAN -> when (this) {
            FREE_CHAT -> "Hallo! Worüber möchtest du heute sprechen?"
            COFFEE_SHOP -> "Hallo und willkommen! Was darf ich dir heute zubereiten?"
            JOB_INTERVIEW -> "Danke, dass du heute hier bist. Kannst du kurz etwas über dich erzählen?"
            TRAVEL_CHECKIN -> "Guten Tag! Willkommen im Hotel. Haben Sie eine Reservierung?"
            SMALL_TALK -> "Guten Morgen! Wie war dein Wochenende?"
            DOCTOR_VISIT -> "Hallo, bitte nimm Platz. Was führt dich heute zu uns?"
        }
        SpeechLanguage.JAPANESE -> when (this) {
            FREE_CHAT -> "こんにちは！今日はどんなお話をしましょうか？"
            COFFEE_SHOP -> "いらっしゃいませ！今日は何をお作りしましょうか？"
            JOB_INTERVIEW -> "本日はお越しいただきありがとうございます。自己紹介をお願いします。"
            TRAVEL_CHECKIN -> "こんにちは、ようこそ！ご予約のお名前をお伺いできますか？"
            SMALL_TALK -> "おはようございます！週末はどう過ごされましたか？"
            DOCTOR_VISIT -> "こんにちは、どうぞお掛けください。今日はどうされましたか？"
        }
        SpeechLanguage.ARABIC -> when (this) {
            FREE_CHAT -> "مرحباً! عمّ تود أن نتحدث اليوم؟"
            COFFEE_SHOP -> "أهلاً بك! ماذا تحب أن أطلب لك اليوم؟"
            JOB_INTERVIEW -> "شكراً لانضمامك اليوم. هل يمكنك أن تحدثني قليلاً عن نفسك؟"
            TRAVEL_CHECKIN -> "مساء الخير! أهلاً بك في الفندق. هل لديك حجز باسمك؟"
            SMALL_TALK -> "صباح الخير! كيف كانت عطلة نهاية الأسبوع؟"
            DOCTOR_VISIT -> "مرحباً، تفضل بالجلوس. ما الذي تشكو منه اليوم؟"
        }
        SpeechLanguage.CHINESE -> when (this) {
            FREE_CHAT -> "你好！今天想聊点什么？"
            COFFEE_SHOP -> "你好，欢迎光临！今天想点什么喝的？"
            JOB_INTERVIEW -> "感谢你今天的到来。能简单介绍一下自己吗？"
            TRAVEL_CHECKIN -> "下午好，欢迎入住！请问您有预订吗？"
            SMALL_TALK -> "早上好！你周末过得怎么样？"
            DOCTOR_VISIT -> "你好，请坐。今天感觉哪里不舒服？"
        }
        SpeechLanguage.PORTUGUESE -> when (this) {
            FREE_CHAT -> "Oi! Sobre o que você gostaria de conversar hoje?"
            COFFEE_SHOP -> "Olá! Bem-vindo. O que posso preparar para você hoje?"
            JOB_INTERVIEW -> "Obrigado por participar hoje. Pode falar um pouco sobre você?"
            TRAVEL_CHECKIN -> "Boa tarde! Bem-vindo ao hotel. Você tem uma reserva no seu nome?"
            SMALL_TALK -> "Bom dia! Como foi o seu fim de semana?"
            DOCTOR_VISIT -> "Olá, por favor sente-se. O que trouxe você aqui hoje?"
        }
        SpeechLanguage.ITALIAN -> when (this) {
            FREE_CHAT -> "Ciao! Di cosa ti piacerebbe parlare oggi?"
            COFFEE_SHOP -> "Ciao! Benvenuto. Cosa posso prepararti oggi?"
            JOB_INTERVIEW -> "Grazie per essere qui oggi. Puoi parlarmi un po' di te?"
            TRAVEL_CHECKIN -> "Buongiorno! Benvenuto in hotel. Ha una prenotazione a suo nome?"
            SMALL_TALK -> "Buongiorno! Com'è andato il fine settimana?"
            DOCTOR_VISIT -> "Buongiorno, si accomodi. Cosa la porta qui oggi?"
        }
        SpeechLanguage.KOREAN -> when (this) {
            FREE_CHAT -> "안녕하세요! 오늘은 어떤 이야기를 나눠볼까요?"
            COFFEE_SHOP -> "어서 오세요! 오늘 어떤 음료를 드릴까요?"
            JOB_INTERVIEW -> "오늘 함께해 주셔서 감사합니다. 간단한 자기소개 부탁드립니다."
            TRAVEL_CHECKIN -> "안녕하세요, 호텔에 오신 것을 환영합니다. 예약하신 성함이 어떻게 되세요?"
            SMALL_TALK -> "좋은 아침이에요! 주말 잘 보내셨어요?"
            DOCTOR_VISIT -> "안녕하세요, 앉으세요. 오늘 어디가 불편해서 오셨나요?"
        }
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

data class GrammarCorrection(
    val original: String,
    val corrected: String,
    val category: String,
    val explanation: String,
)

data class PronunciationHint(
    val word: String,
    val stressGuide: String,
)

data class TranslationResult(
    val languageCode: String,
    val languageName: String,
    val text: String,
    val phoneticGuide: String,
    val toneNote: String,
)

data class SpeechAnalysisResult(
    val originalText: String,
    val correctedText: String,
    val fluencyScore: Int,
    val hasChanges: Boolean,
    val corrections: List<GrammarCorrection>,
    val naturalAlternative: String,
    val coachTip: String,
    val pronunciationHints: List<PronunciationHint>,
    val translations: List<TranslationResult>,
    val sourceLanguageCode: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class TurnFeedback(
    val score: Int,
    val recast: String = "",
    val tip: String = "",
    val suggestedReplies: List<String> = emptyList(),
    val accentFocusWord: String = "",
    val stressGuide: String = "",
    val intonationCue: String = "",
    val shadowLine: String = "",
)

data class LiveSessionSummary(
    val totalTurns: Int,
    val durationSeconds: Long,
    val averageFluency: Int?,
    val wordsSpoken: Int,
    val language: SpeechLanguage,
    val scenarioLabel: String,
    val highlights: List<Pair<String, String>>,
)

data class CoachMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
    val feedback: TurnFeedback? = null,
    val translationText: String? = null,
    val isTranslating: Boolean = false,
)

data class UserPreferences(
    val sourceLanguage: SpeechLanguage = SpeechLanguage.ENGLISH,
    val targetLanguages: List<SpeechLanguage> = SpeechLanguage.defaultTargets,
    val coachStyle: CoachStyle = CoachStyle.FRIENDLY_TUTOR,
    val cefrLevel: CefrLevel = CefrLevel.B1,
    val dailyGoalMinutes: Int = 10,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 18,
    val reminderMinute: Int = 0,
    val autoAnalyzeAfterSpeech: Boolean = true,
    val autoSpeakFirstTranslation: Boolean = false,
    val ttsSpeed: Float = 1.0f,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val aiVoiceId: String = AiVoiceProfile.CHARON.id,
    val useAiVoice: Boolean = true,
    val englishRegion: RegionalAccent = RegionalAccent.AUTO,
)
