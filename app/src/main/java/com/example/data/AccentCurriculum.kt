package com.example.data

import com.example.model.AccentDrillItem
import com.example.model.AccentLesson
import com.example.model.AccentLessonContent
import com.example.model.AccentLessonProgress
import com.example.model.AccentLevel
import com.example.model.AccentStageSummary
import com.example.model.LessonTrack
import com.example.model.SpeechLanguage

object AccentCurriculum {

    private val ENGLISH_ALPHABET_A_M = listOf(
        AccentDrillItem("en_a", "A", "A, as in apple, day", "/eɪ/ · /æ/", "AY · short a", "Open wide for 'apple', or glide from 'eh' to 'ee' for the letter name A.", "Apple"),
        AccentDrillItem("en_b", "B", "B, as in butter, book", "/biː/ · /b/", "BEE · voiced b", "Press both lips together, build gentle voice pressure, then release crisply.", "Book"),
        AccentDrillItem("en_c", "C", "C, as in cat, city", "/siː/ · /k/ /s/", "SEE · hard k / soft s", "Hard C taps the back tongue on the soft palate; soft C hisses near the front teeth.", "City"),
        AccentDrillItem("en_d", "D", "D, as in day, door", "/diː/ · /d/", "DEE · voiced d", "Tap tongue tip lightly behind upper teeth with vocal cords vibrating.", "Door"),
        AccentDrillItem("en_e", "E", "E, as in echo, see", "/iː/ · /ɛ/", "EE · short e", "Smile slightly for long E; relax jaw slightly lower for short 'eh'.", "Echo"),
        AccentDrillItem("en_f", "F", "F, as in fine, coffee", "/ɛf/ · /f/", "EF · voiceless f", "Rest upper teeth softly on your lower lip and blow steady, unvoiced air.", "Coffee"),
        AccentDrillItem("en_g", "G", "G, as in go, gentle", "/dʒiː/ · /g/ /dʒ/", "JEE · hard g / soft j", "Hard G comes from the back throat; soft G starts with a quick 'd' tap and releases.", "Gentle"),
        AccentDrillItem("en_h", "H", "H, as in hello, breath", "/eɪtʃ/ · /h/", "AYCH · soft breath", "Let warm air glide freely out of an open throat without scraping.", "Hello"),
        AccentDrillItem("en_i", "I", "I, as in sit, time", "/aɪ/ · /ɪ/", "EYE · short i", "Keep short I relaxed and quick ('sit'), never stretched like 'seat'.", "Sit"),
        AccentDrillItem("en_j", "J", "J, as in jump, joy", "/dʒeɪ/ · /dʒ/", "JAY · voiced j", "Round lips slightly, tap tongue ridge, and voice a crisp 'dj' release.", "Joy"),
        AccentDrillItem("en_k", "K", "K, as in key, coffee", "/keɪ/ · /k/", "KAY · aspirated k", "Give word-initial K a tiny puff of air so it sounds bright and crisp.", "Key"),
        AccentDrillItem("en_l", "L", "L, as in light, ball", "/ɛl/ · /l/", "EL · light & dark l", "Lift tongue tip right behind upper teeth; keep the back tongue low for 'light'.", "Light"),
        AccentDrillItem("en_m", "M", "M, as in morning, calm", "/ɛm/ · /m/", "EM · nasal hum", "Close lips comfortably and let the voiced sound resonate through your nose.", "Morning"),
    ).map { it.copy(isSoundUnit = true) }

    private val ENGLISH_ALPHABET_N_Z = listOf(
        AccentDrillItem("en_n", "N", "N, as in name, sun", "/ɛn/ · /n/", "EN · alveolar nasal", "Seal tongue tip behind upper teeth and hum through the nose.", "Name"),
        AccentDrillItem("en_o", "O", "O, as in open, hot", "/oʊ/ · /ɑː/", "OH · rounded glide", "Start rounded and tighten lips slightly into a tiny 'w' finish for 'open'.", "Open"),
        AccentDrillItem("en_p", "P", "P, as in paper, cup", "/piː/ · /p/", "PEE · crisp puff", "Pop both lips with a small puff of air on stressed P words.", "Paper"),
        AccentDrillItem("en_q", "Q", "Q, as in question, quick", "/kjuː/ · /kw/", "KYOO · k + w glide", "Pair a crisp back K immediately with rounded lips sliding into W.", "Quick"),
        AccentDrillItem("en_r", "R", "R, as in river, right", "/ɑːr/ · /ɹ/", "AR · curled/bunched r", "Do NOT tap the roof of your mouth. Pull the tongue back slightly and round lips lightly.", "River"),
        AccentDrillItem("en_s", "S", "S, as in sun, listen", "/ɛs/ · /s/", "ES · crisp hiss", "Channel air through a narrow groove right behind your top front teeth.", "Sun"),
        AccentDrillItem("en_t", "T", "T, as in time, water", "/tiː/ · /t/", "TEE · crisp / flap t", "Give a crisp puff at the start of words; soften to a quick tap between vowels like 'water'.", "Time"),
        AccentDrillItem("en_u", "U", "U, as in cup, music", "/juː/ · /ʌ/", "YOO · relaxed uh", "For short U ('cup'), drop jaw neutrally with a lazy central tongue.", "Music"),
        AccentDrillItem("en_v", "V", "V, as in voice, very", "/viː/ · /v/", "VEE · voiced lip-bite", "Gently vibrate lower lip against upper front teeth — never press both lips together like B.", "Voice"),
        AccentDrillItem("en_w", "W", "W, as in water, warm", "/ˈdʌbəl.juː/ · /w/", "DUB-ul-yoo · round w", "Purse lips into a tight small circle first, then open quickly into the vowel.", "Water"),
        AccentDrillItem("en_x", "X", "X, as in box, extra", "/ɛks/ · /ks/", "EKS · k + s cluster", "Finish the back K crisply and glide immediately into a clean S hiss.", "Extra"),
        AccentDrillItem("en_y", "Y", "Y, as in yes, happy", "/waɪ/ · /j/", "WYE · front glide", "Raise the middle tongue high toward the hard palate for 'yes'.", "Yes"),
        AccentDrillItem("en_z", "Z", "Z, as in zero, breeze", "/ziː/ · /z/", "ZEE · buzzing s", "Hold the exact S mouth shape and turn on vocal-cord buzzing.", "Zero"),
    ).map { it.copy(isSoundUnit = true) }

    private val ENGLISH_CORE_VOWELS = listOf(
        AccentDrillItem("en_v1", "iː / ɪ", "sheep, ship, leave, live", "/iː/ vs /ɪ/", "Long tense vs short lax", "Stretch lips wide and hold 'sheep'; relax jaw and drop slightly for quick 'ship'.", "sheep / ship", isSoundUnit = true),
        AccentDrillItem("en_v2", "æ / ɛ", "bad, bed, man, men", "/æ/ vs /ɛ/", "Wide open vs mid front", "Drop your jaw noticeably lower for 'bad' than for 'bed'.", "bad / bed", isSoundUnit = true),
        AccentDrillItem("en_v3", "ə", "about, sofa, comfortable", "/ə/", "Relaxed schwa 'uh'", "Unstressed vowels shrink to a super quick, lazy neutral 'uh'.", "a-BOUT", isSoundUnit = true),
        AccentDrillItem("en_v4", "oʊ", "go home slowly", "/oʊ/", "Two-part round glide", "Never keep O flat — finish by rounding your lips subtly upward.", "go home", isSoundUnit = true),
    )

    private val ENGLISH_SIGNATURE_CONSONANTS = listOf(
        AccentDrillItem("en_c1", "θ", "think, thank you, three", "/θ/", "Soft voiceless TH", "Peek your tongue tip gently between front teeth and blow quiet air — no 't' or 's'.", "think", isSoundUnit = true),
        AccentDrillItem("en_c2", "ð", "this, that, weather, breathe", "/ð/", "Buzzed voiced TH", "Keep tongue tip softly between teeth while turning your voice on.", "weather", isSoundUnit = true),
        AccentDrillItem("en_c3", "ɹ / l", "light, right, really, late", "/ɹ/ vs /l/", "Liquid contrast", "Touch tongue tip up for L; curl/bunch it back without touching for R.", "light / right", isSoundUnit = true),
        AccentDrillItem("en_c4", "v / w", "very well, warm voice", "/v/ vs /w/", "Teeth-lip vs round lips", "Upper teeth brush lower lip for V; round both lips in an O for W.", "very well", isSoundUnit = true),
    )

    val allLessons: List<AccentLesson> = listOf(
        // Stage A0 — Alphabet & Core Sounds
        AccentLesson(
            id = "a0_l1", orderIndex = 0, level = AccentLevel.A0,
            title = "Alphabet Sounds A–M",
            subtitle = "Core letter names & mouth placement",
            focusSkill = "Alphabet",
            aiPromptFocus = "Individual letter sounds A through M, accurate vowel glides, crisp consonant releases, and clear mouth shape.",
            builtInEnglishItems = ENGLISH_ALPHABET_A_M,
        ),
        AccentLesson(
            id = "a0_l2", orderIndex = 1, level = AccentLevel.A0,
            title = "Alphabet Sounds N–Z",
            subtitle = "Liquids, sibilants & clean finishes",
            focusSkill = "Alphabet",
            aiPromptFocus = "Individual letter sounds N through Z, paying special attention to R, S, Z, V, W, and aspirated P/T.",
            builtInEnglishItems = ENGLISH_ALPHABET_N_Z,
        ),
        AccentLesson(
            id = "a0_l3", orderIndex = 2, level = AccentLevel.A0,
            title = "Core Vowels & Schwa",
            subtitle = "Tense vs lax vowel length & neutral reductions",
            focusSkill = "Vowels",
            aiPromptFocus = "Distinguishing pure/tense vs short/lax vowels and pronouncing relaxed unstressed vowels accurately.",
            builtInEnglishItems = ENGLISH_CORE_VOWELS,
        ),
        AccentLesson(
            id = "a0_l4", orderIndex = 3, level = AccentLevel.A0,
            title = "Signature Consonants",
            subtitle = "The sounds that define a native accent",
            focusSkill = "Consonants",
            aiPromptFocus = "Mastering the target language's most distinctive consonant sounds (e.g., TH/R/L/V/W in English, rolled R/J in Spanish, uvular R in French, etc.).",
            builtInEnglishItems = ENGLISH_SIGNATURE_CONSONANTS,
        ),

        // Stage A1 — First Words & Stress
        AccentLesson(
            id = "a1_l1", orderIndex = 4, level = AccentLevel.A1,
            title = "Warm Greetings",
            subtitle = "Friendly pitch & crisp opening words",
            focusSkill = "Clarity",
            aiPromptFocus = "Clear everyday greetings with natural warmth, welcoming pitch movement, and clean final consonants.",
        ),
        AccentLesson(
            id = "a1_l2", orderIndex = 5, level = AccentLevel.A1,
            title = "Two-Syllable Stress",
            subtitle = "Hit the strong beat, soften the weak one",
            focusSkill = "Word Stress",
            aiPromptFocus = "Audible contrast between stressed and unstressed syllables in high-frequency A1 words.",
        ),
        AccentLesson(
            id = "a1_l3", orderIndex = 6, level = AccentLevel.A1,
            title = "Numbers & Daily Times",
            subtitle = "Crisp articulation people hear on the first try",
            focusSkill = "Articulation",
            aiPromptFocus = "Distinguishing tricky numbers, times, days, and prices (e.g., thirteen vs thirty) clearly.",
        ),
        AccentLesson(
            id = "a1_l4", orderIndex = 7, level = AccentLevel.A1,
            title = "Polite Requests",
            subtitle = "Gentle rising tone that sounds effortless",
            focusSkill = "Intonation",
            aiPromptFocus = "Short polite everyday requests with smooth, warm intonation and soft word transitions.",
        ),

        // Stage A2 — Connected Rhythm
        AccentLesson(
            id = "a2_l1", orderIndex = 8, level = AccentLevel.A2,
            title = "Word Linking Basics",
            subtitle = "Smooth consonant-to-vowel bridges",
            focusSkill = "Linking",
            aiPromptFocus = "Connecting adjacent words smoothly without choppy glottal pauses between them.",
        ),
        AccentLesson(
            id = "a2_l2", orderIndex = 9, level = AccentLevel.A2,
            title = "Past Tense & Endings",
            subtitle = "Clean final syllables & morphological cues",
            focusSkill = "Endings",
            aiPromptFocus = "Pronouncing final grammatical endings clearly and accurately without adding extra vowels.",
        ),
        AccentLesson(
            id = "a2_l3", orderIndex = 10, level = AccentLevel.A2,
            title = "Questions & Melody",
            subtitle = "Yes/no rises vs open-question falls",
            focusSkill = "Melody",
            aiPromptFocus = "Natural question pitch contours differentiating closed vs open questions.",
        ),
        AccentLesson(
            id = "a2_l4", orderIndex = 11, level = AccentLevel.A2,
            title = "Cafe & Travel Flow",
            subtitle = "Real-world phrases at comfortable speed",
            focusSkill = "Rhythm",
            aiPromptFocus = "Practical ordering, directions, and hotel check-in phrases spoken with smooth natural cadence.",
        ),

        // Stage B1 — Natural Flow
        AccentLesson(
            id = "b1_l1", orderIndex = 12, level = AccentLevel.B1,
            title = "Sentence Stress Music",
            subtitle = "Lift meaning words, glide through grammar words",
            focusSkill = "Prosody",
            aiPromptFocus = "Emphasizing key content words while reducing function words to create authentic speech rhythm.",
        ),
        AccentLesson(
            id = "b1_l2", orderIndex = 13, level = AccentLevel.B1,
            title = "Natural Contractions",
            subtitle = "Speak fluently the way locals actually talk",
            focusSkill = "Reductions",
            aiPromptFocus = "Blending everyday contractions and natural rapid-speech reductions smoothly without mumbling.",
        ),
        AccentLesson(
            id = "b1_l3", orderIndex = 14, level = AccentLevel.B1,
            title = "Storytelling Pauses",
            subtitle = "Breath groups that keep listeners engaged",
            focusSkill = "Pacing",
            aiPromptFocus = "Using natural micro-pauses and pitch resets to tell short anecdotes cleanly.",
        ),
        AccentLesson(
            id = "b1_l4", orderIndex = 15, level = AccentLevel.B1,
            title = "Opinions & Pushback",
            subtitle = "Sound confident and diplomatic together",
            focusSkill = "Tone",
            aiPromptFocus = "Expressing opinions and polite disagreement with soft, diplomatic pitch curves.",
        ),

        // Stage B2 — Nuance & Contrasts
        AccentLesson(
            id = "b2_l1", orderIndex = 16, level = AccentLevel.B2,
            title = "Minimal Pairs Precision",
            subtitle = "High-stakes look-alike sound contrasts",
            focusSkill = "Contrasts",
            aiPromptFocus = "Crisp acoustic distinction between commonly confused sound pairs in connected sentences.",
        ),
        AccentLesson(
            id = "b2_l2", orderIndex = 17, level = AccentLevel.B2,
            title = "Idioms & Phrasal Flow",
            subtitle = "Place stress on the right particle",
            focusSkill = "Idioms",
            aiPromptFocus = "Natural stress placement and melody inside common idiomatic expressions and phrasal verbs.",
        ),
        AccentLesson(
            id = "b2_l3", orderIndex = 18, level = AccentLevel.B2,
            title = "Executive Clarity",
            subtitle = "Crisp pace and poised vocal authority",
            focusSkill = "Authority",
            aiPromptFocus = "Clear articulation, grounded falling endings, and confident pacing suited for presentations and interviews.",
        ),
        AccentLesson(
            id = "b2_l4", orderIndex = 19, level = AccentLevel.B2,
            title = "Contrastive Emphasis",
            subtitle = "Shift meaning just by moving your stress",
            focusSkill = "Emphasis",
            aiPromptFocus = "Using pitch peak and lengthening on specific words to signal contrast or surprise.",
        ),

        // Stage C1 — Native Prosody
        AccentLesson(
            id = "c1_l1", orderIndex = 20, level = AccentLevel.C1,
            title = "Register Shifting",
            subtitle = "Move seamlessly from boardroom to bistro",
            focusSkill = "Register",
            aiPromptFocus = "Contrasting crisp formal articulation with relaxed natural colloquial delivery.",
        ),
        AccentLesson(
            id = "c1_l2", orderIndex = 21, level = AccentLevel.C1,
            title = "Thought Groups & Breath",
            subtitle = "Sculpt long ideas so every clause lands",
            focusSkill = "Chunking",
            aiPromptFocus = "Dividing complex sentences into natural intonational phrases with disciplined pauses.",
        ),
        AccentLesson(
            id = "c1_l3", orderIndex = 22, level = AccentLevel.C1,
            title = "Multi-Clause Fluency",
            subtitle = "Keep melody steady across complex syntax",
            focusSkill = "Flow",
            aiPromptFocus = "Sustaining smooth connected rhythm, vowel quality, and crisp transitions across long sentences.",
        ),
        AccentLesson(
            id = "c1_l4", orderIndex = 23, level = AccentLevel.C1,
            title = "Persuasive Pitch",
            subtitle = "Warm resonance, rule-of-three cadence",
            focusSkill = "Rhetoric",
            aiPromptFocus = "Dynamic pitch variation, purposeful deceleration, and authoritative phrasing to persuade listeners.",
        ),

        // Stage C2 — Mastery & Artistry
        AccentLesson(
            id = "c2_l1", orderIndex = 24, level = AccentLevel.C2,
            title = "Irony & Subtle Tone",
            subtitle = "Say one thing, imply another through melody",
            focusSkill = "Subtlety",
            aiPromptFocus = "Fine-grained pitch timing, wry pauses, and understated stress conveying irony, humor, or nuance.",
        ),
        AccentLesson(
            id = "c2_l2", orderIndex = 25, level = AccentLevel.C2,
            title = "Micro-Intonation Craft",
            subtitle = "Near-native inflection across tight phrases",
            focusSkill = "Inflection",
            aiPromptFocus = "Subtle final pitch tails, secondary stress balance, and effortless vowel reduction matching native speakers.",
        ),
        AccentLesson(
            id = "c2_l3", orderIndex = 26, level = AccentLevel.C2,
            title = "Rapid Connected Speech",
            subtitle = "Articulate clarity at brisk native tempo",
            focusSkill = "Speed",
            aiPromptFocus = "Fast natural assimilation, elision, and seamless linking while preserving razor-sharp intelligibility.",
        ),
        AccentLesson(
            id = "c2_l4", orderIndex = 27, level = AccentLevel.C2,
            title = "C2 Capstone Showcase",
            subtitle = "Full-spectrum native-level performance",
            focusSkill = "Mastery",
            passScore = 82,
            masteryScore = 93,
            aiPromptFocus = "Holistic near-native evaluation of segmental precision, rhythm, pitch artistry, resonance, and natural presence.",
        ),
    )

    val allTrackLessons: List<AccentLesson> by lazy {
        allLessons + CurriculumTracks.grammarLessons +
            CurriculumTracks.deepAccentLessons + CurriculumTracks.listeningLessons
    }

    fun lessonsForTrack(track: LessonTrack): List<AccentLesson> =
        CurriculumTracks.lessonsForTrack(track)

    fun lessonsForLevel(level: AccentLevel): List<AccentLesson> =
        allLessons.filter { it.level == level }

    fun lessonsFor(level: AccentLevel, track: LessonTrack): List<AccentLesson> =
        lessonsForTrack(track).filter { it.level == level }

    fun builtInContentIfAvailable(lesson: AccentLesson, language: SpeechLanguage): AccentLessonContent? {
        if (language == SpeechLanguage.ENGLISH &&
            (lesson.builtInEnglishItems.isNotEmpty() || lesson.builtInListeningItems.isNotEmpty() || lesson.builtInGrammarRule != null)
        ) {
            return AccentLessonContent(
                lessonId = lesson.id,
                languageCode = language.bcp47,
                coachIntro = when (lesson.id) {
                    "a0_l1" -> "Tap any letter to hear the native sound, then say it aloud so I can coach your exact mouth shape."
                    "a0_l2" -> "Focus on smooth R, crisp S/Z contrast, and lip-to-teeth V — these unlock instant clarity."
                    "a0_l3" -> "Native rhythm relies on vowel contrast and relaxed weak vowels ('uh')."
                    "a0_g1" -> "Review the pattern, pick the matching verb form, then speak the sentence aloud for accent coaching."
                    "a0_d1" -> "Feel the puff of air on P/T/K and vocal-cord buzz on Z before recording your take."
                    "a0_e1" -> "Listen first and train your ear to spot each contrast — then practice saying them aloud."
                    else -> "Listen closely to tongue placement and airflow before recording your take."
                },
                prosodyNote = "Pass at ${lesson.passScore}% to unlock the next lesson. Aim for ${lesson.masteryScore}%+ for Mastery.",
                items = lesson.builtInEnglishItems,
                grammarRule = lesson.builtInGrammarRule,
                grammarExercises = lesson.builtInGrammarExercises,
                listeningItems = lesson.builtInListeningItems,
            )
        }
        return null
    }

    fun progressMapForLanguage(
        allProgress: List<AccentLessonProgress>,
        language: SpeechLanguage,
    ): Map<String, AccentLessonProgress> =
        allProgress
            .filter { it.languageCode.equals(language.bcp47, ignoreCase = true) }
            .associateBy { it.lessonId }

    fun isLessonUnlocked(
        lesson: AccentLesson,
        progressByLessonId: Map<String, AccentLessonProgress>,
    ): Boolean {
        val group = lessonsForTrack(lesson.track)
        val idx = group.indexOfFirst { it.id == lesson.id }
        if (idx <= 0) return true
        val prev = group.getOrNull(idx - 1) ?: return true
        return progressByLessonId[prev.id]?.completed == true
    }

    fun nextLessonAfter(lesson: AccentLesson): AccentLesson? {
        val group = lessonsForTrack(lesson.track)
        val idx = group.indexOfFirst { it.id == lesson.id }
        return if (idx >= 0) group.getOrNull(idx + 1) else null
    }

    fun recommendedNextLesson(
        progressByLessonId: Map<String, AccentLessonProgress>,
        track: LessonTrack = LessonTrack.ACCENT,
    ): AccentLesson {
        val group = lessonsForTrack(track)
        val firstIncompleteUnlocked = group.firstOrNull { lesson ->
            isLessonUnlocked(lesson, progressByLessonId) && progressByLessonId[lesson.id]?.completed != true
        }
        return firstIncompleteUnlocked ?: group.last()
    }

    fun currentLevel(
        progressByLessonId: Map<String, AccentLessonProgress>,
        track: LessonTrack = LessonTrack.ACCENT,
    ): AccentLevel {
        val group = lessonsForTrack(track)
        val completedAll = group.all { progressByLessonId[it.id]?.completed == true }
        if (completedAll) return AccentLevel.C2
        return recommendedNextLesson(progressByLessonId, track).level
    }

    fun stageSummaries(
        progressByLessonId: Map<String, AccentLessonProgress>,
        track: LessonTrack = LessonTrack.ACCENT,
    ): List<AccentStageSummary> = AccentLevel.entries.map { level ->
        val group = lessonsFor(level, track)
        AccentStageSummary(
            level = level,
            completedCount = group.count { progressByLessonId[it.id]?.completed == true },
            totalCount = group.size,
            masteredCount = group.count { (progressByLessonId[it.id]?.bestScore ?: 0) >= it.masteryScore },
        )
    }

    fun averageBestScore(
        progressByLessonId: Map<String, AccentLessonProgress>,
    ): Int? {
        val scores = progressByLessonId.values.map { it.bestScore }.filter { it > 0 }
        return if (scores.isEmpty()) null else scores.average().toInt()
    }

    fun progressDocId(language: SpeechLanguage, lessonId: String): String =
        "${language.shortCode.lowercase()}_${lessonId.lowercase()}"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)

    fun weakSoundDocId(language: SpeechLanguage, soundLabel: String): String {
        val slug = soundLabel.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "sound" }
        return "ws_${language.shortCode.lowercase()}_${slug.take(36)}_${soundLabel.lowercase().hashCode().toUInt()}"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)
    }
}
