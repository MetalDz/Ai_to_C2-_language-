const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const {
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  serverTimestamp,
  Timestamp,
} = require("firebase/firestore");

const PROJECT_ID = "gen-lang-client-0782304421";
const DB_ID = "ai-studio-android-fluentai-c8ea3cac-8bdf-45b4-a4f0-7fee3cee0942";

let testEnv;

function validPhrasePayload(overrides = {}) {
  return {
    originalText: "I go store yesterday",
    correctedText: "I went to the store yesterday.",
    fluencyScore: 76,
    hasChanges: true,
    naturalAlternative: "I ran to the store yesterday.",
    coachTip: "Use past tense 'went' with 'yesterday'.",
    sourceLanguageCode: "en-US",
    correctionsJson: "[]",
    pronunciationJson: "[]",
    translationsJson: "[]",
    favorite: false,
    timestampMs: 1735000000000,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

function validLiveTalkPayload(overrides = {}) {
  return {
    title: "Ordering Espresso",
    scenarioName: "CAFE",
    scenarioLabel: "At a Cafe",
    personaName: "AI_COACH",
    languageCode: "en-US",
    durationSeconds: 185,
    turnCount: 6,
    wordsSpoken: 74,
    averageFluency: 88,
    liveVoice: true,
    messagesJson: "[]",
    favorite: true,
    timestampMs: 1735000100000,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

function validCustomScenarioPayload(overrides = {}) {
  return {
    title: "Tech Job Interview",
    contextPrompt: "You are a hiring manager interviewing me for an Android engineer role.",
    starterPrompt: "Hi! Tell me about a challenging app feature you shipped recently.",
    languageCode: "en-US",
    cefrLevel: "B2",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

function validFlashcardPayload(overrides = {}) {
  return {
    prompt: "Ask for the check politely",
    targetPhrase: "Could we grab the check whenever you have a moment?",
    languageCode: "en-US",
    sourceType: "talk",
    hint: "Rising intonation on 'moment'",
    intervalDays: 0,
    easeFactor: 2.5,
    repetitions: 0,
    dueAtMs: 1735000200000,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

function validSettingsPayload(overrides = {}) {
  return {
    sourceLanguage: "en-US",
    targetLanguages: ["es-ES", "fr-FR"],
    coachStyle: "FRIENDLY_TUTOR",
    cefrLevel: "B1",
    dailyGoalMinutes: 10,
    reminderEnabled: true,
    reminderHour: 18,
    reminderMinute: 0,
    ttsSpeed: 1.0,
    themeMode: "SYSTEM",
    autoAnalyze: true,
    autoSpeak: false,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

function validAccentProgressPayload(overrides = {}) {
  return {
    languageCode: "en-US",
    lessonId: "a0_l1",
    cefrLevel: "A0",
    bestScore: 84,
    attempts: 1,
    completed: true,
    lastFeedbackTip: "Keep your tongue tip gently between teeth for TH.",
    completedAtMs: 1735000300000,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

function validWeakSoundPayload(overrides = {}) {
  return {
    languageCode: "en-US",
    soundLabel: "TH sound",
    lessonId: "a0_l1",
    examplePhrase: "Think about this",
    tip: "Rest your tongue lightly between your teeth.",
    bestScore: 62,
    attempts: 1,
    resolved: false,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

after(async () => {
  await testEnv?.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

test("Global deny & unauthenticated access denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DB_ID);
  await assertFails(getDoc(doc(unauthDb, "users/alice/phrases/p_1")));
  await assertFails(setDoc(doc(unauthDb, "users/alice/phrases/p_1"), validPhrasePayload()));
  await assertFails(getDoc(doc(unauthDb, "random/doc")));

  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  await assertFails(getDoc(doc(aliceDb, "users/alice")));
  await assertFails(setDoc(doc(aliceDb, "users/alice"), { name: "Alice" }));
  await assertFails(getDoc(doc(aliceDb, "unknown/path")));
});

test("Cross-user isolation prevents reading, listing, writing, and deleting", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);

  await assertSucceeds(setDoc(doc(aliceDb, "users/alice/phrases/p_1"), validPhrasePayload()));
  await assertSucceeds(setDoc(doc(aliceDb, "users/alice/flashcards/c_1"), validFlashcardPayload()));
  await assertSucceeds(setDoc(doc(aliceDb, "users/alice/customScenarios/sc_1"), validCustomScenarioPayload()));
  await assertSucceeds(setDoc(doc(aliceDb, "users/alice/settings/profile"), validSettingsPayload()));
  await assertSucceeds(setDoc(doc(aliceDb, "users/alice/accentProgress/en_a0_l1"), validAccentProgressPayload()));
  await assertSucceeds(setDoc(doc(aliceDb, "users/alice/weakSounds/en_th_sound"), validWeakSoundPayload()));

  await assertFails(getDoc(doc(bobDb, "users/alice/phrases/p_1")));
  await assertFails(getDocs(collection(bobDb, "users/alice/phrases")));
  await assertFails(updateDoc(doc(bobDb, "users/alice/phrases/p_1"), { favorite: true, updatedAt: serverTimestamp() }));
  await assertFails(deleteDoc(doc(bobDb, "users/alice/phrases/p_1")));
  await assertFails(getDoc(doc(bobDb, "users/alice/flashcards/c_1")));
  await assertFails(getDoc(doc(bobDb, "users/alice/customScenarios/sc_1")));
  await assertFails(getDoc(doc(bobDb, "users/alice/settings/profile")));
  await assertFails(getDoc(doc(bobDb, "users/alice/accentProgress/en_a0_l1")));
  await assertFails(getDocs(collection(bobDb, "users/alice/accentProgress")));
  await assertFails(getDoc(doc(bobDb, "users/alice/weakSounds/en_th_sound")));
  await assertFails(getDocs(collection(bobDb, "users/alice/weakSounds")));
});

test("Phrases CRUD, immutable createdAt, extra field rejection, and bounds", async () => {
  const db = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const ref = doc(db, "users/alice/phrases/p_100");

  await assertSucceeds(setDoc(ref, validPhrasePayload()));
  await assertSucceeds(getDoc(ref));
  await assertSucceeds(getDocs(collection(db, "users/alice/phrases")));

  // Valid update preserving createdAt
  await assertSucceeds(updateDoc(ref, { favorite: true, updatedAt: serverTimestamp() }));

  // Reject immutable createdAt tamper
  await assertFails(updateDoc(ref, { createdAt: Timestamp.fromMillis(1000), updatedAt: serverTimestamp() }));

  // Reject extra unknown field on create
  await assertFails(setDoc(doc(db, "users/alice/phrases/p_extra"), validPhrasePayload({ extraField: "nope" })));

  // Reject out-of-range fluencyScore
  await assertFails(setDoc(doc(db, "users/alice/phrases/p_bad"), validPhrasePayload({ fluencyScore: 105 })));

  // Reject future createdAt
  await assertFails(
    setDoc(
      doc(db, "users/alice/phrases/p_future"),
      validPhrasePayload({ createdAt: Timestamp.fromMillis(Date.now() + 86400000) }),
    ),
  );

  await assertSucceeds(deleteDoc(ref));
});

test("LiveTalks CRUD with optional averageFluency", async () => {
  const db = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const ref1 = doc(db, "users/alice/liveTalks/t_1");
  const ref2 = doc(db, "users/alice/liveTalks/t_2");

  await assertSucceeds(setDoc(ref1, validLiveTalkPayload()));
  const withoutAvg = validLiveTalkPayload();
  delete withoutAvg.averageFluency;
  await assertSucceeds(setDoc(ref2, withoutAvg));

  await assertSucceeds(updateDoc(ref1, { favorite: false, updatedAt: serverTimestamp() }));
  await assertFails(setDoc(doc(db, "users/alice/liveTalks/t_bad"), validLiveTalkPayload({ averageFluency: -5 })));
  await assertSucceeds(deleteDoc(ref1));
});

test("CustomScenarios CRUD and CEFR enum enforcement", async () => {
  const db = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const ref = doc(db, "users/alice/customScenarios/sc_1");

  await assertSucceeds(setDoc(ref, validCustomScenarioPayload()));
  await assertSucceeds(updateDoc(ref, { cefrLevel: "C1", updatedAt: serverTimestamp() }));
  await assertFails(setDoc(doc(db, "users/alice/customScenarios/sc_bad"), validCustomScenarioPayload({ cefrLevel: "Z9" })));
  await assertFails(setDoc(doc(db, "users/alice/customScenarios/sc_empty"), validCustomScenarioPayload({ title: "" })));
  await assertSucceeds(deleteDoc(ref));
});

test("Flashcards CRUD, SM-2 review update, optional hint & lastScore", async () => {
  const db = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const ref = doc(db, "users/alice/flashcards/c_en_1");

  await assertSucceeds(setDoc(ref, validFlashcardPayload()));
  const noHint = validFlashcardPayload();
  delete noHint.hint;
  await assertSucceeds(setDoc(doc(db, "users/alice/flashcards/c_en_2"), noHint));

  // SM-2 partial update
  await assertSucceeds(
    updateDoc(ref, {
      intervalDays: 6,
      easeFactor: 2.6,
      repetitions: 2,
      lastScore: 92,
      dueAtMs: 1735518600000,
      updatedAt: serverTimestamp(),
    }),
  );

  // Reject easeFactor below SM-2 floor (1.3)
  await assertFails(updateDoc(ref, { easeFactor: 1.0, updatedAt: serverTimestamp() }));
  // Reject invalid sourceType
  await assertFails(setDoc(doc(db, "users/alice/flashcards/c_bad"), validFlashcardPayload({ sourceType: "web" })));
  await assertSucceeds(deleteDoc(ref));
});

test("Settings profile CRUD, docId restriction, list denial, and bounds", async () => {
  const db = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const ref = doc(db, "users/alice/settings/profile");

  await assertSucceeds(setDoc(ref, validSettingsPayload()));
  await assertSucceeds(getDoc(ref));
  await assertFails(getDocs(collection(db, "users/alice/settings")));
  await assertFails(setDoc(doc(db, "users/alice/settings/other"), validSettingsPayload()));

  await assertSucceeds(
    updateDoc(ref, {
      cefrLevel: "C2",
      dailyGoalMinutes: 15,
      reminderEnabled: false,
      ttsSpeed: 1.15,
      themeMode: "DARK",
      aiVoiceId: "puck",
      useAiVoice: true,
      englishRegion: "UK",
      updatedAt: serverTimestamp(),
    }),
  );

  await assertFails(updateDoc(ref, { englishRegion: "NZ", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { useAiVoice: "yes", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { dailyGoalMinutes: 0, updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { reminderHour: 24, updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { themeMode: "PURPLE", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { createdAt: Timestamp.fromMillis(1), updatedAt: serverTimestamp() }));
  await assertSucceeds(deleteDoc(ref));
});

test("AccentProgress CRUD, A0-C2 enum, immutable identity fields, and bounds", async () => {
  const db = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const ref = doc(db, "users/alice/accentProgress/en_a0_l1");

  await assertSucceeds(setDoc(ref, validAccentProgressPayload()));
  const withoutOptionals = validAccentProgressPayload({ completed: false, lessonId: "a0_l2" });
  delete withoutOptionals.lastFeedbackTip;
  delete withoutOptionals.completedAtMs;
  await assertSucceeds(setDoc(doc(db, "users/alice/accentProgress/en_a0_l2"), withoutOptionals));

  await assertSucceeds(
    updateDoc(ref, {
      bestScore: 94,
      attempts: 2,
      completed: true,
      lastFeedbackTip: "Great smooth R sound!",
      updatedAt: serverTimestamp(),
    }),
  );

  // Reject out-of-range score, invalid CEFR level, and immutable lessonId tamper
  await assertFails(setDoc(doc(db, "users/alice/accentProgress/en_bad1"), validAccentProgressPayload({ bestScore: 105 })));
  await assertFails(setDoc(doc(db, "users/alice/accentProgress/en_bad2"), validAccentProgressPayload({ cefrLevel: "D1" })));
  await assertFails(updateDoc(ref, { lessonId: "c2_l4", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { attempts: 0, updatedAt: serverTimestamp() }));
  await assertSucceeds(deleteDoc(ref));
});

test("WeakSounds CRUD, immutable identity fields, and bounds", async () => {
  const db = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const ref = doc(db, "users/alice/weakSounds/en_th_sound");

  await assertSucceeds(setDoc(ref, validWeakSoundPayload()));
  await assertSucceeds(getDoc(ref));
  await assertSucceeds(getDocs(collection(db, "users/alice/weakSounds")));

  await assertSucceeds(
    updateDoc(ref, {
      bestScore: 86,
      attempts: 2,
      resolved: true,
      tip: "Great clean release!",
      examplePhrase: "Three things together",
      updatedAt: serverTimestamp(),
    }),
  );

  await assertFails(setDoc(doc(db, "users/alice/weakSounds/en_bad1"), validWeakSoundPayload({ bestScore: 105 })));
  await assertFails(setDoc(doc(db, "users/alice/weakSounds/en_bad2"), validWeakSoundPayload({ soundLabel: "" })));
  await assertFails(updateDoc(ref, { soundLabel: "R sound", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { createdAt: Timestamp.fromMillis(1), updatedAt: serverTimestamp() }));
  await assertSucceeds(deleteDoc(ref));
});
