package com.example.data

import com.example.model.AccentDrillItem
import com.example.model.AccentLesson
import com.example.model.AccentLevel
import com.example.model.GrammarFillExercise
import com.example.model.GrammarRuleCard
import com.example.model.LessonTrack
import com.example.model.ListeningQuizItem

/**
 * Extended A0-to-C2 curriculum tracks pairing Grammar-to-Voice, Deep Accent Mechanics,
 * and interactive Ear-Training Quizzes alongside the core Accent Path.
 */
object CurriculumTracks {

    private val A0_GRAMMAR_1_RULE = GrammarRuleCard(
        title = "Pronouns & Core 'Be' Verb",
        pattern = "Subject + am / is / are + Complement",
        explanation = "Match 'I' with 'am', singular 'he/she/it' with 'is', and plural/you with 'are'. Link them smoothly when speaking aloud.",
        correctExample = "She is ready. -> She's ready.",
        commonMistake = "She are ready. / I are happy.",
    )

    private val A0_GRAMMAR_1_EXERCISES = listOf(
        GrammarFillExercise(
            id = "a0g1_ex1",
            prompt = "Choose the natural form",
            blankSentence = "I ___ glad to meet you today.",
            options = listOf("am", "is", "are"),
            correctOption = "am",
            explanation = "'I' always pairs with 'am' (contracted naturally as \"I'm\").",
            spokenTarget = "I'm glad to meet you today.",
        ),
        GrammarFillExercise(
            id = "a0g1_ex2",
            prompt = "Pick the matching verb",
            blankSentence = "They ___ at the station right now.",
            options = listOf("is", "are", "am"),
            correctOption = "are",
            explanation = "Plural subject 'they' uses 'are' (blended as \"they're\").",
            spokenTarget = "They're at the station right now.",
        ),
        GrammarFillExercise(
            id = "a0g1_ex3",
            prompt = "Singular subject check",
            blankSentence = "My coffee ___ still hot.",
            options = listOf("is", "are", "am"),
            correctOption = "is",
            explanation = "Singular noun 'coffee' takes 'is'.",
            spokenTarget = "My coffee is still hot.",
        ),
    )

    private val A0_GRAMMAR_1_ITEMS = listOf(
        AccentDrillItem("a0g1_1", "I'm", "I'm glad to meet you today.", "/aɪm/", "EYEM glad", "Blend 'I' and 'am' smoothly into one beat — don't stop between them.", "I'm glad"),
        AccentDrillItem("a0g1_2", "She's", "She's ready for the lesson.", "/ʃiːz/", "SHEEZ RED-ee", "Buzz the final Z gently and glide into 'ready'.", "She's ready"),
        AccentDrillItem("a0g1_3", "They're", "They're at the station right now.", "/ðɛər/", "THAIR at the STAY-shun", "Softly buzz TH, keep 'are' short and relaxed.", "They're at"),
        AccentDrillItem("a0g1_4", "It's", "It's a clear sunny morning.", "/ɪts/", "ITS a CLEAR", "Link 'it's' directly into 'a' so it sounds like 'it-sa'.", "It's a"),
    )

    private val A0_DEEP_1_ITEMS = listOf(
        AccentDrillItem("a0d1_1", "pʰ", "paper, park, please, open", "/pʰ/", "Puff of air on P", "Hold a tissue near your lips: word-initial P should make it gently jump.", "paper", isSoundUnit = true),
        AccentDrillItem("a0d1_2", "tʰ", "table, time, talk, today", "/tʰ/", "Crisp T puff", "Release the tongue tip sharply behind top teeth with a clean breath burst.", "time", isSoundUnit = true),
        AccentDrillItem("a0d1_3", "kʰ", "coffee, key, kind, keep", "/kʰ/", "Back-throat K puff", "Seal back tongue against soft palate, build slight air, and pop cleanly.", "coffee", isSoundUnit = true),
        AccentDrillItem("a0d1_4", "s / z", "sip, zip, bus, buzz", "/s/ vs /z/", "Air vs vocal buzz", "Touch your throat: S stays silent; Z vibrates your vocal cords strongly.", "sip / zip", isSoundUnit = true),
    )

    private val A0_EAR_1_ITEMS = listOf(
        ListeningQuizItem(
            id = "a0e1_q1",
            focusContrast = "Vowel length /iː/ vs /ɪ/",
            audioTextA = "Please sit on the sheep.",
            audioTextB = "Please sit on the ship.",
            targetIsA = false,
            promptLabel = "Which word did you hear?",
            optionALabel = "sheep (long /iː/)",
            optionBLabel = "ship (short /ɪ/)",
            explanation = "'Ship' uses a quick, relaxed jaw drop; 'sheep' stretches wider and holds longer.",
        ),
        ListeningQuizItem(
            id = "a0e1_q2",
            focusContrast = "Voicing /s/ vs /z/",
            audioTextA = "I love the buzz.",
            audioTextB = "I love the bus.",
            targetIsA = true,
            promptLabel = "Which ending sound did you hear?",
            optionALabel = "buzz (voiced /z/)",
            optionBLabel = "bus (voiceless /s/)",
            explanation = "Before a voiced Z, the vowel stretches slightly longer and finishes with a buzz.",
        ),
        ListeningQuizItem(
            id = "a0e1_q3",
            focusContrast = "Vowel height /æ/ vs /ɛ/",
            audioTextA = "That's a bad pen.",
            audioTextB = "That's a bed pen.",
            targetIsA = true,
            promptLabel = "Which word came first?",
            optionALabel = "bad (open jaw /æ/)",
            optionBLabel = "bed (relaxed /ɛ/)",
            explanation = "'Bad' opens the jaw lower and wider than mid-vowel 'bed'.",
        ),
    )

    private val A0_EAR_1_SPEAK = listOf(
        AccentDrillItem("a0e1_s1", "sheep / ship", "sheep, ship, leave, live", "/iː/ vs /ɪ/", "Long vs short vowel", "Keep your lips relaxed for 'ship' and tense/wide for 'sheep'."),
        AccentDrillItem("a0e1_s2", "bus / buzz", "bus, buzz, ice, eyes", "/s/ vs /z/", "Air vs buzz", "Lengthen the vowel slightly before buzzing Z."),
        AccentDrillItem("a0e1_s3", "bad / bed", "bad, bed, man, men", "/æ/ vs /ɛ/", "Open vs mid", "Drop your chin lower on 'bad' and 'man'."),
    )

    val grammarLessons: List<AccentLesson> = listOf(
        // A0 Grammar
        AccentLesson(
            id = "a0_g1", orderIndex = 0, level = AccentLevel.A0, track = LessonTrack.GRAMMAR,
            title = "Pronouns & Core 'Be'",
            subtitle = "I am, you are, he/she is — contracted smoothly",
            focusSkill = "Pronouns",
            aiPromptFocus = "Personal pronouns with core copula/to-be verb forms, spoken contractions, and smooth subject-verb rhythm.",
            builtInEnglishItems = A0_GRAMMAR_1_ITEMS,
            builtInGrammarRule = A0_GRAMMAR_1_RULE,
            builtInGrammarExercises = A0_GRAMMAR_1_EXERCISES,
        ),
        AccentLesson(
            id = "a0_g2", orderIndex = 1, level = AccentLevel.A0, track = LessonTrack.GRAMMAR,
            title = "Articles & Word Order",
            subtitle = "Unstressed a/an/the inside simple statements",
            focusSkill = "Word Order",
            aiPromptFocus = "Basic articles/determiners and foundational Subject-Verb-Object order spoken with reduced unstressed articles.",
        ),
        // A1 Grammar
        AccentLesson(
            id = "a1_g1", orderIndex = 2, level = AccentLevel.A1, track = LessonTrack.GRAMMAR,
            title = "Present Simple vs Continuous",
            subtitle = "Habits vs right-now actions with crisp -s/-ing",
            focusSkill = "Tenses",
            aiPromptFocus = "Contrasting habitual present simple and ongoing present continuous with clear verb endings and natural stress.",
        ),
        AccentLesson(
            id = "a1_g2", orderIndex = 3, level = AccentLevel.A1, track = LessonTrack.GRAMMAR,
            title = "Plurals & Prepositions",
            subtitle = "Time, place, and smooth prepositional links",
            focusSkill = "Prepositions",
            aiPromptFocus = "Plural nouns, possessives, and high-frequency time/place prepositions linked seamlessly into short phrases.",
        ),
        // A2 Grammar
        AccentLesson(
            id = "a2_g1", orderIndex = 4, level = AccentLevel.A2, track = LessonTrack.GRAMMAR,
            title = "Past Simple & Irregulars",
            subtitle = "Tell yesterday's story with clean past endings",
            focusSkill = "Past Tense",
            aiPromptFocus = "Regular and irregular past verbs spoken naturally, keeping endings crisp without adding extra vowels.",
        ),
        AccentLesson(
            id = "a2_g2", orderIndex = 5, level = AccentLevel.A2, track = LessonTrack.GRAMMAR,
            title = "Future Plans & Modals",
            subtitle = "Going to, will, can & polite could requests",
            focusSkill = "Modals",
            aiPromptFocus = "Natural future expressions and polite modal requests spoken with reduced auxiliaries and warm rising intonation.",
        ),
        // B1 Grammar
        AccentLesson(
            id = "b1_g1", orderIndex = 6, level = AccentLevel.B1, track = LessonTrack.GRAMMAR,
            title = "Present Perfect vs Past",
            subtitle = "Connect life experience to right now smoothly",
            focusSkill = "Aspect",
            aiPromptFocus = "Choosing between present perfect and past simple in real anecdotes, with blended 'I've/we've' contractions.",
        ),
        AccentLesson(
            id = "b1_g2", orderIndex = 7, level = AccentLevel.B1, track = LessonTrack.GRAMMAR,
            title = "Conditionals & Relatives",
            subtitle = "If-clauses and natural linking with who/which/that",
            focusSkill = "Clauses",
            aiPromptFocus = "First and second conditionals plus defining relative clauses chunked cleanly with breath-group pauses.",
        ),
        // B2 Grammar
        AccentLesson(
            id = "b2_g1", orderIndex = 8, level = AccentLevel.B2, track = LessonTrack.GRAMMAR,
            title = "Passive & Deduction Modals",
            subtitle = "Must have, might have & neutral professional tone",
            focusSkill = "Deduction",
            aiPromptFocus = "Passive voice and past modals of deduction spoken smoothly ('must've', 'might've') with poised intonation.",
        ),
        AccentLesson(
            id = "b2_g2", orderIndex = 9, level = AccentLevel.B2, track = LessonTrack.GRAMMAR,
            title = "Gerunds & Discourse Flow",
            subtitle = "Connector words that make arguments sound fluent",
            focusSkill = "Cohesion",
            aiPromptFocus = "Gerund vs infinitive patterns and advanced discourse markers ('however', 'nevertheless', 'in fact') with pause reset.",
        ),
        // C1 Grammar
        AccentLesson(
            id = "c1_g1", orderIndex = 10, level = AccentLevel.C1, track = LessonTrack.GRAMMAR,
            title = "Inversion & Cleft Focus",
            subtitle = "'Rarely have I...' and 'What matters is...'",
            focusSkill = "Emphasis",
            aiPromptFocus = "Negative inversion and cleft sentences delivering dramatic rhetorical stress and crisp clause boundaries.",
        ),
        AccentLesson(
            id = "c1_g2", orderIndex = 11, level = AccentLevel.C1, track = LessonTrack.GRAMMAR,
            title = "Subjunctive & Hedging",
            subtitle = "Executive diplomacy and nuanced precision",
            focusSkill = "Nuance",
            aiPromptFocus = "Formal subjunctive structures and subtle hedging phrases spoken with diplomatic, authoritative cadence.",
        ),
        // C2 Grammar
        AccentLesson(
            id = "c2_g1", orderIndex = 12, level = AccentLevel.C2, track = LessonTrack.GRAMMAR,
            title = "Collocations & Ellipsis",
            subtitle = "Say more with less using native shorthand",
            focusSkill = "Style",
            aiPromptFocus = "High-level idiomatic collocations and natural stylistic ellipsis delivered effortlessly at native tempo.",
        ),
        AccentLesson(
            id = "c2_g2", orderIndex = 13, level = AccentLevel.C2, track = LessonTrack.GRAMMAR,
            title = "Rhetorical Parallelism",
            subtitle = "Triads, contrast & near-native persuasion",
            focusSkill = "Rhetoric",
            aiPromptFocus = "Balanced parallel syntax, understatement, and ironic phrasing performed with refined pitch artistry.",
        ),
    )

    val deepAccentLessons: List<AccentLesson> = listOf(
        // A0 Deep Accent
        AccentLesson(
            id = "a0_d1", orderIndex = 0, level = AccentLevel.A0, track = LessonTrack.DEEP_ACCENT,
            title = "Aspiration & Voicing",
            subtitle = "Pop p/t/k air puffs & feel vocal-cord buzz",
            focusSkill = "Mechanics",
            aiPromptFocus = "Deep physical mechanics of aspirated voiceless stops (p/t/k) vs unaspirated sounds and voiced vs voiceless vibration.",
            builtInEnglishItems = A0_DEEP_1_ITEMS,
        ),
        AccentLesson(
            id = "a0_d2", orderIndex = 1, level = AccentLevel.A0, track = LessonTrack.DEEP_ACCENT,
            title = "Syllable Beats & Release",
            subtitle = "Count beats cleanly without dropping final sounds",
            focusSkill = "Boundaries",
            aiPromptFocus = "Clean syllable boundary control, open jaw posture, and audible yet soft release of final consonants.",
        ),
        // A1 Deep Accent
        AccentLesson(
            id = "a1_d1", orderIndex = 2, level = AccentLevel.A1, track = LessonTrack.DEEP_ACCENT,
            title = "Pitch Anchors",
            subtitle = "Avoid monotone speech with crisp stressed peaks",
            focusSkill = "Pitch",
            aiPromptFocus = "Using clear pitch rise and duration contrast to anchor the stressed syllable of everyday words.",
        ),
        AccentLesson(
            id = "a1_d2", orderIndex = 3, level = AccentLevel.A1, track = LessonTrack.DEEP_ACCENT,
            title = "Final Consonant Clarity",
            subtitle = "Hear the difference between 'cap', 'cat', 'back'",
            focusSkill = "Endings",
            aiPromptFocus = "Keeping word-final stops, nasals, and fricatives clear without adding an extra trailing vowel.",
        ),
        // A2 Deep Accent
        AccentLesson(
            id = "a2_d1", orderIndex = 4, level = AccentLevel.A2, track = LessonTrack.DEEP_ACCENT,
            title = "-ed & -s Ending Rules",
            subtitle = "Master /t/, /d/, /ɪd/ and /s/, /z/, /ɪz/ splits",
            focusSkill = "Allomorphs",
            aiPromptFocus = "Exact phonetic realization of grammatical verb and plural endings based on preceding voicing.",
        ),
        AccentLesson(
            id = "a2_d2", orderIndex = 5, level = AccentLevel.A2, track = LessonTrack.DEEP_ACCENT,
            title = "Weak Function Words",
            subtitle = "Reduce to, for, of, and, can naturally",
            focusSkill = "Weak Forms",
            aiPromptFocus = "Compressing unstressed function words (prepositions, articles, conjunctions) to unlock authentic rhythm.",
        ),
        // B1 Deep Accent
        AccentLesson(
            id = "b1_d1", orderIndex = 6, level = AccentLevel.B1, track = LessonTrack.DEEP_ACCENT,
            title = "Flap T & Glottal Stops",
            subtitle = "Sound effortless in 'water', 'better', 'mountain'",
            focusSkill = "Allophones",
            aiPromptFocus = "Intervocalic flap T, held glottal T, and crisp aspirated T distribution in natural conversational speech.",
        ),
        AccentLesson(
            id = "b1_d2", orderIndex = 7, level = AccentLevel.B1, track = LessonTrack.DEEP_ACCENT,
            title = "Schwa & Reductions",
            subtitle = "Shrink unstressed syllables into effortless glue",
            focusSkill = "Schwa",
            aiPromptFocus = "Mastering neutral unstressed vowel reduction so content words spring forward effortlessly.",
        ),
        // B2 Deep Accent
        AccentLesson(
            id = "b2_d1", orderIndex = 8, level = AccentLevel.B2, track = LessonTrack.DEEP_ACCENT,
            title = "Intrusive /w/, /j/ & R",
            subtitle = "Smooth vowel-to-vowel bridges with zero gaps",
            focusSkill = "Linking",
            aiPromptFocus = "Inserting natural glide transitions (/w/, /j/, linking R) across adjacent vowel boundaries.",
        ),
        AccentLesson(
            id = "b2_d2", orderIndex = 9, level = AccentLevel.B2, track = LessonTrack.DEEP_ACCENT,
            title = "Phrasal Verb Stress",
            subtitle = "Turn ON vs turn it on — stress shifts meaning",
            focusSkill = "Stress Timing",
            aiPromptFocus = "Distinguishing noun vs verb stress pairs and particle stress inside common phrasal verbs.",
        ),
        // C1 Deep Accent
        AccentLesson(
            id = "c1_d1", orderIndex = 10, level = AccentLevel.C1, track = LessonTrack.DEEP_ACCENT,
            title = "Assimilation & Elision",
            subtitle = "'Did you' -> /dɪdʒu/ & vanishing middle consonants",
            focusSkill = "Connected",
            aiPromptFocus = "Natural rapid-speech assimilation, palatalization, and consonant cluster elision while staying crystal clear.",
        ),
        AccentLesson(
            id = "c1_d2", orderIndex = 11, level = AccentLevel.C1, track = LessonTrack.DEEP_ACCENT,
            title = "Dark L vs Light L",
            subtitle = "Shape velar resonance on 'ball', 'feel', 'milk'",
            focusSkill = "Resonance",
            aiPromptFocus = "Contrasting front tongue-tip light L with back-raised dark L resonance and subtle vowel coloring.",
        ),
        // C2 Deep Accent
        AccentLesson(
            id = "c2_d1", orderIndex = 12, level = AccentLevel.C2, track = LessonTrack.DEEP_ACCENT,
            title = "US / UK / AU Accent Shift",
            subtitle = "Compare rhoticity, vowels & cadence across regions",
            focusSkill = "Regional",
            aiPromptFocus = "Highlighting authentic regional accent markers (e.g., rhotic vs non-rhotic R, trap-bath split, intonation drift).",
        ),
        AccentLesson(
            id = "c2_d2", orderIndex = 13, level = AccentLevel.C2, track = LessonTrack.DEEP_ACCENT,
            title = "Resonance & Vocal Presence",
            subtitle = "Grounded endings, chest warmth & stage poise",
            focusSkill = "Artistry",
            aiPromptFocus = "Eliminating unintended vocal fry or uptalk, sustaining rich vocal resonance and intentional pace at C2 level.",
        ),
    )

    val listeningLessons: List<AccentLesson> = listOf(
        AccentLesson(
            id = "a0_e1", orderIndex = 0, level = AccentLevel.A0, track = LessonTrack.LISTENING,
            title = "Vowel & Voicing Ears",
            subtitle = "Hear ship/sheep, bad/bed, and s/z before speaking",
            focusSkill = "Ear Quiz",
            aiPromptFocus = "Minimal-pair auditory discrimination training for core vowel length/height and voiced vs voiceless consonants.",
            builtInEnglishItems = A0_EAR_1_SPEAK,
            builtInListeningItems = A0_EAR_1_ITEMS,
        ),
        AccentLesson(
            id = "a1_e1", orderIndex = 1, level = AccentLevel.A1, track = LessonTrack.LISTENING,
            title = "Stress & Numbers Ears",
            subtitle = "Spot THIRteen vs thirTEEN instantly",
            focusSkill = "Word Stress",
            aiPromptFocus = "Auditory quizzes contrasting syllable stress positions and easily confused numbers/times.",
        ),
        AccentLesson(
            id = "a2_e1", orderIndex = 2, level = AccentLevel.A2, track = LessonTrack.LISTENING,
            title = "Endings & Questions Ears",
            subtitle = "Catch quiet past endings & rising question tails",
            focusSkill = "Endings",
            aiPromptFocus = "Training the ear to catch subtle final -ed/-s endings and statement vs question pitch contours.",
        ),
        AccentLesson(
            id = "b1_e1", orderIndex = 3, level = AccentLevel.B1, track = LessonTrack.LISTENING,
            title = "Reductions Radar",
            subtitle = "Decode fast contractions & blended phrases",
            focusSkill = "Reductions",
            aiPromptFocus = "Listening discrimination between full citation forms and natural rapid reduced speech.",
        ),
        AccentLesson(
            id = "b2_e1", orderIndex = 4, level = AccentLevel.B2, track = LessonTrack.LISTENING,
            title = "Contrastive Stress Ears",
            subtitle = "Hear what the speaker secretly emphasized",
            focusSkill = "Emphasis",
            aiPromptFocus = "Identifying shifted sentence emphasis and minimal-pair words inside full spoken sentences.",
        ),
        AccentLesson(
            id = "c1_e1", orderIndex = 5, level = AccentLevel.C1, track = LessonTrack.LISTENING,
            title = "Tone & Subtext Ears",
            subtitle = "Detect polite doubt, warmth & executive cues",
            focusSkill = "Register",
            aiPromptFocus = "Subtle intonation discrimination revealing politeness, hedging, authority, or hidden reservation.",
        ),
        AccentLesson(
            id = "c2_e1", orderIndex = 6, level = AccentLevel.C2, track = LessonTrack.LISTENING,
            title = "Irony & Rapid Decode",
            subtitle = "Catch wry tone & fast native elisions first try",
            focusSkill = "Mastery",
            passScore = 82,
            masteryScore = 93,
            aiPromptFocus = "C2-level ear training on ironic vs sincere pitch curves, rapid connected speech, and subtle regional cues.",
        ),
    )

    fun lessonsForTrack(track: LessonTrack): List<AccentLesson> = when (track) {
        LessonTrack.ACCENT -> AccentCurriculum.allLessons
        LessonTrack.GRAMMAR -> grammarLessons
        LessonTrack.DEEP_ACCENT -> deepAccentLessons
        LessonTrack.LISTENING -> listeningLessons
    }
}
