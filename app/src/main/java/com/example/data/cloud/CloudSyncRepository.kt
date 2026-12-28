package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.AccentCurriculum
import com.example.data.local.LiveTalkEntity
import com.example.data.local.PracticeSessionEntity
import com.example.model.AccentLessonProgress
import com.example.model.AccentLevel
import com.example.model.AiVoiceProfile
import com.example.model.CefrLevel
import com.example.model.CoachStyle
import com.example.model.CustomScenario
import com.example.model.FlashcardItem
import com.example.model.RegionalAccent
import com.example.model.Sm2Update
import com.example.model.SpeechLanguage
import com.example.model.ThemeMode
import com.example.model.UserPreferences
import com.example.model.WeakSoundRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val VALID_DOC_ID_REGEX = Regex("[^a-zA-Z0-9_\\-]")

class CloudSyncRepository(
    context: Context,
) {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id),
    )

    private fun requireUserId(): String {
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in to sync with cloud storage.")
        }
        return uid
    }

    private fun userRoot(uid: String): DocumentReference =
        db.collection("users").document(uid)

    fun phraseDocId(entity: PracticeSessionEntity): String =
        "p_${entity.timestampMs}_${entity.originalText.hashCode().toUInt()}"
            .replace(VALID_DOC_ID_REGEX, "_")
            .take(120)

    fun liveTalkDocId(entity: LiveTalkEntity): String =
        "t_${entity.timestampMs}"
            .replace(VALID_DOC_ID_REGEX, "_")
            .take(120)

    fun flashcardDocId(targetPhrase: String, languageCode: String): String =
        "c_${languageCode.lowercase().replace(VALID_DOC_ID_REGEX, "_")}_${targetPhrase.trim().lowercase().hashCode().toUInt()}"
            .take(120)

    // --- Real-time Observers ---

    fun observeCustomScenarios(userId: String): Flow<List<CustomScenario>> {
        if (userId.isBlank()) return emptyFlow()
        val path = "users/$userId/customScenarios"
        return userRoot(userId)
            .collection("customScenarios")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            CustomScenario::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }.getOrNull()
                }.sortedBy { it.title.lowercase() }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val fsError = error.findFirestoreException()
                handleFirestoreError(fsError ?: error, OperationType.LIST, path)
            }
    }

    fun observeFlashcards(userId: String): Flow<List<FlashcardItem>> {
        if (userId.isBlank()) return emptyFlow()
        val path = "users/$userId/flashcards"
        return userRoot(userId)
            .collection("flashcards")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            FlashcardItem::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }.getOrNull()
                }.sortedBy { it.dueAtMs }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val fsError = error.findFirestoreException()
                handleFirestoreError(fsError ?: error, OperationType.LIST, path)
            }
    }

    fun observeAccentProgress(userId: String): Flow<List<AccentLessonProgress>> {
        if (userId.isBlank()) return emptyFlow()
        val path = "users/$userId/accentProgress"
        return userRoot(userId)
            .collection("accentProgress")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            AccentLessonProgress::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }.getOrNull()
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val fsError = error.findFirestoreException()
                handleFirestoreError(fsError ?: error, OperationType.LIST, path)
            }
    }

    fun observeWeakSounds(userId: String): Flow<List<WeakSoundRecord>> {
        if (userId.isBlank()) return emptyFlow()
        val path = "users/$userId/weakSounds"
        return userRoot(userId)
            .collection("weakSounds")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            WeakSoundRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }.getOrNull()
                }.filter { !it.resolved }
                    .sortedBy { it.bestScore }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val fsError = error.findFirestoreException()
                handleFirestoreError(fsError ?: error, OperationType.LIST, path)
            }
    }

    // --- One-shot Pull Helpers ---

    suspend fun fetchSyncedPhrases(): Result<List<PracticeSessionEntity>> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/phrases"
        return try {
            val snap = userRoot(uid).collection("phrases").get().await()
            val items = snap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                PracticeSessionEntity(
                    originalText = (data["originalText"] as? String).orEmpty(),
                    correctedText = (data["correctedText"] as? String).orEmpty(),
                    fluencyScore = (data["fluencyScore"] as? Number)?.toInt() ?: 0,
                    hasChanges = (data["hasChanges"] as? Boolean) ?: false,
                    naturalAlternative = (data["naturalAlternative"] as? String).orEmpty(),
                    coachTip = (data["coachTip"] as? String).orEmpty(),
                    sourceLanguageCode = (data["sourceLanguageCode"] as? String) ?: SpeechLanguage.ENGLISH.bcp47,
                    correctionsJson = (data["correctionsJson"] as? String) ?: "[]",
                    pronunciationJson = (data["pronunciationJson"] as? String) ?: "[]",
                    translationsJson = (data["translationsJson"] as? String) ?: "[]",
                    isFavorite = (data["favorite"] as? Boolean) ?: false,
                    timestampMs = (data["timestampMs"] as? Number)?.toLong() ?: 0L,
                ).takeIf { it.originalText.isNotBlank() && it.timestampMs > 0L }
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchSyncedLiveTalks(): Result<List<LiveTalkEntity>> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/liveTalks"
        return try {
            val snap = userRoot(uid).collection("liveTalks").get().await()
            val items = snap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                LiveTalkEntity(
                    title = (data["title"] as? String).orEmpty(),
                    scenarioName = (data["scenarioName"] as? String) ?: "FREE_CHAT",
                    scenarioLabel = (data["scenarioLabel"] as? String) ?: "Free Chat",
                    personaName = (data["personaName"] as? String) ?: "AI_COACH",
                    languageCode = (data["languageCode"] as? String) ?: SpeechLanguage.ENGLISH.bcp47,
                    durationSeconds = (data["durationSeconds"] as? Number)?.toLong() ?: 0L,
                    turnCount = (data["turnCount"] as? Number)?.toInt() ?: 0,
                    wordsSpoken = (data["wordsSpoken"] as? Number)?.toInt() ?: 0,
                    averageFluency = (data["averageFluency"] as? Number)?.toInt(),
                    isLiveVoice = (data["liveVoice"] as? Boolean) ?: false,
                    messagesJson = (data["messagesJson"] as? String) ?: "[]",
                    isFavorite = (data["favorite"] as? Boolean) ?: false,
                    timestampMs = (data["timestampMs"] as? Number)?.toLong() ?: 0L,
                ).takeIf { it.title.isNotBlank() && it.timestampMs > 0L }
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchSettingsProfile(): Result<UserPreferences?> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/settings/profile"
        return try {
            val doc = userRoot(uid).collection("settings").document("profile").get().await()
            val data = doc.data ?: return Result.success(null)
            val targets = (data["targetLanguages"] as? List<*>)
                ?.mapNotNull { (it as? String)?.let(SpeechLanguage::fromCode) }
                ?.distinct()
                ?.take(6)
                ?.ifEmpty { SpeechLanguage.defaultTargets }
                ?: SpeechLanguage.defaultTargets
            val coachStyleName = data["coachStyle"] as? String
            val themeName = data["themeMode"] as? String
            Result.success(
                UserPreferences(
                    sourceLanguage = SpeechLanguage.fromCode((data["sourceLanguage"] as? String) ?: "en-US"),
                    targetLanguages = targets,
                    coachStyle = CoachStyle.entries.firstOrNull { it.name == coachStyleName } ?: CoachStyle.FRIENDLY_TUTOR,
                    cefrLevel = CefrLevel.fromCode(data["cefrLevel"] as? String),
                    dailyGoalMinutes = ((data["dailyGoalMinutes"] as? Number)?.toInt() ?: 10).coerceIn(1, 240),
                    reminderEnabled = (data["reminderEnabled"] as? Boolean) ?: false,
                    reminderHour = ((data["reminderHour"] as? Number)?.toInt() ?: 18).coerceIn(0, 23),
                    reminderMinute = ((data["reminderMinute"] as? Number)?.toInt() ?: 0).coerceIn(0, 59),
                    autoAnalyzeAfterSpeech = (data["autoAnalyze"] as? Boolean) ?: true,
                    autoSpeakFirstTranslation = (data["autoSpeak"] as? Boolean) ?: false,
                    ttsSpeed = ((data["ttsSpeed"] as? Number)?.toFloat() ?: 1.0f).coerceIn(0.7f, 1.3f),
                    themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM,
                    aiVoiceId = AiVoiceProfile.fromId(data["aiVoiceId"] as? String).id,
                    useAiVoice = (data["useAiVoice"] as? Boolean) ?: true,
                    englishRegion = RegionalAccent.fromCode(data["englishRegion"] as? String),
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    // --- Mutations (Preserving Immutable createdAt) ---

    suspend fun upsertPhrase(entity: PracticeSessionEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = phraseDocId(entity)
        val path = "users/$uid/phrases/$docId"
        val docRef = userRoot(uid).collection("phrases").document(docId)
        val basePayload = mapOf<String, Any>(
            "originalText" to entity.originalText.trim().take(4000).ifBlank { "-" },
            "correctedText" to entity.correctedText.trim().take(4000).ifBlank { "-" },
            "fluencyScore" to entity.fluencyScore.coerceIn(0, 100),
            "hasChanges" to entity.hasChanges,
            "naturalAlternative" to entity.naturalAlternative.take(4000),
            "coachTip" to entity.coachTip.take(2000),
            "sourceLanguageCode" to entity.sourceLanguageCode.take(20),
            "correctionsJson" to entity.correctionsJson.take(20000),
            "pronunciationJson" to entity.pronunciationJson.take(10000),
            "translationsJson" to entity.translationsJson.take(30000),
            "favorite" to entity.isFavorite,
            "timestampMs" to entity.timestampMs.coerceAtLeast(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        return writeWithImmutableCreatedAt(docRef, basePayload, path)
    }

    suspend fun deletePhrase(entity: PracticeSessionEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = phraseDocId(entity)
        val path = "users/$uid/phrases/$docId"
        return try {
            userRoot(uid).collection("phrases").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertLiveTalk(entity: LiveTalkEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = liveTalkDocId(entity)
        val path = "users/$uid/liveTalks/$docId"
        val docRef = userRoot(uid).collection("liveTalks").document(docId)
        val basePayload = mutableMapOf<String, Any?>(
            "title" to entity.title.trim().take(200).ifBlank { "Live Talk" },
            "scenarioName" to entity.scenarioName.take(80).ifBlank { "FREE_CHAT" },
            "scenarioLabel" to entity.scenarioLabel.take(120).ifBlank { "Free Chat" },
            "personaName" to entity.personaName.take(60).ifBlank { "AI_COACH" },
            "languageCode" to entity.languageCode.take(20).ifBlank { "en-US" },
            "durationSeconds" to entity.durationSeconds.coerceIn(0L, 864000L),
            "turnCount" to entity.turnCount.coerceIn(0, 10000),
            "wordsSpoken" to entity.wordsSpoken.coerceIn(0, 500000),
            "averageFluency" to entity.averageFluency?.coerceIn(0, 100),
            "liveVoice" to entity.isLiveVoice,
            "messagesJson" to entity.messagesJson.take(200000),
            "favorite" to entity.isFavorite,
            "timestampMs" to entity.timestampMs.coerceAtLeast(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value as Any }
        return writeWithImmutableCreatedAt(docRef, basePayload, path)
    }

    suspend fun deleteLiveTalk(entity: LiveTalkEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = liveTalkDocId(entity)
        val path = "users/$uid/liveTalks/$docId"
        return try {
            userRoot(uid).collection("liveTalks").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertCustomScenario(
        title: String,
        contextPrompt: String,
        starterPrompt: String,
        language: SpeechLanguage,
        level: CefrLevel,
        existingId: String? = null,
    ): Result<String> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val safeTitle = title.trim().take(80)
        val safeContext = contextPrompt.trim().take(800)
        val safeStarter = starterPrompt.trim().take(400)
        if (safeTitle.isBlank() || safeContext.isBlank() || safeStarter.isBlank()) {
            return Result.failure(IllegalArgumentException("Please fill in title, situation, and opening line."))
        }
        val docId = (existingId?.takeIf { it.isNotBlank() } ?: "sc_${System.currentTimeMillis()}")
            .replace(VALID_DOC_ID_REGEX, "_")
            .take(120)
        val path = "users/$uid/customScenarios/$docId"
        val docRef = userRoot(uid).collection("customScenarios").document(docId)
        val payload = mapOf<String, Any>(
            "title" to safeTitle,
            "contextPrompt" to safeContext,
            "starterPrompt" to safeStarter,
            "languageCode" to language.bcp47.take(20),
            "cefrLevel" to level.code,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        return writeWithImmutableCreatedAt(docRef, payload, path).map { docId }
    }

    suspend fun deleteCustomScenario(scenarioId: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val safeId = scenarioId.replace(VALID_DOC_ID_REGEX, "_").take(120)
        val path = "users/$uid/customScenarios/$safeId"
        return try {
            userRoot(uid).collection("customScenarios").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertFlashcard(
        prompt: String,
        targetPhrase: String,
        languageCode: String,
        sourceType: String,
        hint: String? = null,
    ): Result<String> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val safePrompt = prompt.trim().take(1000)
        val safeTarget = targetPhrase.trim().take(1000)
        if (safePrompt.isBlank() || safeTarget.isBlank()) {
            return Result.failure(IllegalArgumentException("Prompt and target phrase cannot be empty."))
        }
        val docId = flashcardDocId(safeTarget, languageCode)
        val path = "users/$uid/flashcards/$docId"
        val docRef = userRoot(uid).collection("flashcards").document(docId)
        val safeSource = sourceType.takeIf { it in setOf("phrase", "talk", "manual") } ?: "manual"
        val payload = mutableMapOf<String, Any?>(
            "prompt" to safePrompt,
            "targetPhrase" to safeTarget,
            "languageCode" to languageCode.take(20),
            "sourceType" to safeSource,
            "hint" to hint?.trim()?.take(300)?.takeIf { it.isNotBlank() },
            "intervalDays" to 0,
            "easeFactor" to 2.5,
            "repetitions" to 0,
            "dueAtMs" to System.currentTimeMillis(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value as Any }
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                // Keep existing spaced-repetition schedule; just refresh prompt/hint if changed
                val patch = mutableMapOf<String, Any?>(
                    "prompt" to safePrompt,
                    "hint" to hint?.trim()?.take(300)?.takeIf { it.isNotBlank() },
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }.mapValues { it.value as Any }
                docRef.update(patch).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordFlashcardReview(cardId: String, update: Sm2Update): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val safeId = cardId.replace(VALID_DOC_ID_REGEX, "_").take(120)
        val path = "users/$uid/flashcards/$safeId"
        return try {
            userRoot(uid).collection("flashcards").document(safeId)
                .update(
                    mapOf(
                        "intervalDays" to update.intervalDays.coerceIn(0, 3650),
                        "easeFactor" to update.easeFactor.coerceIn(1.3, 5.0),
                        "repetitions" to update.repetitions.coerceIn(0, 1000),
                        "lastScore" to update.lastScore.coerceIn(0, 100),
                        "dueAtMs" to update.dueAtMs.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFlashcard(cardId: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val safeId = cardId.replace(VALID_DOC_ID_REGEX, "_").take(120)
        val path = "users/$uid/flashcards/$safeId"
        return try {
            userRoot(uid).collection("flashcards").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun pushSettingsProfile(preferences: UserPreferences): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/settings/profile"
        val docRef = userRoot(uid).collection("settings").document("profile")
        val safeTargets = preferences.targetLanguages
            .map { it.bcp47.take(20) }
            .distinct()
            .take(6)
            .ifEmpty { listOf(SpeechLanguage.SPANISH.bcp47) }
        val payload = mapOf<String, Any>(
            "sourceLanguage" to preferences.sourceLanguage.bcp47.take(20),
            "targetLanguages" to safeTargets,
            "coachStyle" to preferences.coachStyle.name,
            "cefrLevel" to preferences.cefrLevel.code,
            "dailyGoalMinutes" to preferences.dailyGoalMinutes.coerceIn(1, 240),
            "reminderEnabled" to preferences.reminderEnabled,
            "reminderHour" to preferences.reminderHour.coerceIn(0, 23),
            "reminderMinute" to preferences.reminderMinute.coerceIn(0, 59),
            "ttsSpeed" to preferences.ttsSpeed.coerceIn(0.5f, 2.0f).toDouble(),
            "themeMode" to preferences.themeMode.name,
            "autoAnalyze" to preferences.autoAnalyzeAfterSpeech,
            "autoSpeak" to preferences.autoSpeakFirstTranslation,
            "aiVoiceId" to AiVoiceProfile.fromId(preferences.aiVoiceId).id,
            "useAiVoice" to preferences.useAiVoice,
            "englishRegion" to preferences.englishRegion.name,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        return writeWithImmutableCreatedAt(docRef, payload, path)
    }

    suspend fun recordWeakSound(
        language: SpeechLanguage,
        soundLabel: String,
        lessonId: String,
        examplePhrase: String,
        tip: String,
        score: Int,
    ): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val cleanLabel = soundLabel.trim().take(60)
        if (cleanLabel.isBlank()) return Result.success(Unit)
        val docId = AccentCurriculum.weakSoundDocId(language, cleanLabel)
        val path = "users/$uid/weakSounds/$docId"
        val docRef = userRoot(uid).collection("weakSounds").document(docId)
        val clampedScore = score.coerceIn(0, 100)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    tx.set(
                        docRef,
                        mapOf(
                            "languageCode" to language.bcp47.take(20),
                            "soundLabel" to cleanLabel,
                            "lessonId" to lessonId.trim().take(40).ifBlank { "a0_l1" },
                            "examplePhrase" to examplePhrase.trim().take(200),
                            "tip" to tip.trim().take(300),
                            "bestScore" to clampedScore,
                            "attempts" to 1,
                            "resolved" to (clampedScore >= 80),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    val prevBest = (snap.getLong("bestScore") ?: 0L).toInt().coerceIn(0, 100)
                    val prevAttempts = (snap.getLong("attempts") ?: 0L).toInt().coerceIn(0, 9999)
                    val nextBest = maxOf(prevBest, clampedScore)
                    tx.update(
                        docRef,
                        mapOf(
                            "bestScore" to nextBest,
                            "attempts" to (prevAttempts + 1).coerceIn(1, 10000),
                            "tip" to tip.trim().take(300),
                            "examplePhrase" to examplePhrase.trim().take(200),
                            "resolved" to (nextBest >= 80),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun dismissWeakSound(record: WeakSoundRecord): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val safeId = record.id.ifBlank {
            AccentCurriculum.weakSoundDocId(SpeechLanguage.fromCode(record.languageCode), record.soundLabel)
        }.replace(VALID_DOC_ID_REGEX, "_").take(120)
        val path = "users/$uid/weakSounds/$safeId"
        return try {
            userRoot(uid).collection("weakSounds").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAccentLessonAttempt(
        language: SpeechLanguage,
        lessonId: String,
        level: AccentLevel,
        score: Int,
        passed: Boolean,
        feedbackTip: String?,
    ): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = AccentCurriculum.progressDocId(language, lessonId)
        val path = "users/$uid/accentProgress/$docId"
        val docRef = userRoot(uid).collection("accentProgress").document(docId)
        val clampedScore = score.coerceIn(0, 100)
        val safeTip = feedbackTip?.trim()?.take(400)?.takeIf { it.isNotBlank() }
        val safeLessonId = lessonId.trim().take(40).ifBlank { "a0_l1" }
        val nowMs = System.currentTimeMillis()
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    val payload = mutableMapOf<String, Any?>(
                        "languageCode" to language.bcp47.take(20),
                        "lessonId" to safeLessonId,
                        "cefrLevel" to level.code,
                        "bestScore" to clampedScore,
                        "attempts" to 1,
                        "completed" to passed,
                        "lastFeedbackTip" to safeTip,
                        "completedAtMs" to if (passed) nowMs else null,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }.mapValues { it.value as Any }
                    tx.set(docRef, payload)
                } else {
                    val prevBest = (snap.getLong("bestScore") ?: 0L).toInt().coerceIn(0, 100)
                    val prevAttempts = (snap.getLong("attempts") ?: 0L).toInt().coerceIn(0, 9999)
                    val prevCompleted = snap.getBoolean("completed") ?: false
                    val prevCompletedAt = snap.getLong("completedAtMs")
                    val patch = mutableMapOf<String, Any?>(
                        "bestScore" to maxOf(prevBest, clampedScore),
                        "attempts" to (prevAttempts + 1).coerceIn(1, 10000),
                        "completed" to (prevCompleted || passed),
                        "lastFeedbackTip" to safeTip,
                        "completedAtMs" to (prevCompletedAt ?: if (passed) nowMs else null),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }.mapValues { it.value as Any }
                    tx.update(docRef, patch)
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun writeWithImmutableCreatedAt(
        docRef: DocumentReference,
        payload: Map<String, Any>,
        path: String,
    ): Result<Unit> {
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (snap.exists()) {
                    tx.update(docRef, payload)
                } else {
                    tx.set(docRef, payload + ("createdAt" to FieldValue.serverTimestamp()))
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
