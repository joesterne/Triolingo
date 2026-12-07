# IvritQuest

**IvritQuest** is an Android Jetpack Compose application for learning modern Hebrew vocabulary, reading (with optional *Niqqud* vowel points), conversation, and pronunciation.

## Features

- **Structured Learning Path & Interactive Lessons (`LearnPathScreen`, `LessonSessionOverlay`)**
  - Seeded curriculum organized by units and lessons with grammar notes, spaced-repetition tracking, audio listening, multiple-choice quizzes, and spoken pronunciation exercises.
- **Real-Time Hebrew Speech Comparison Activity (`HebrewPronunciationActivity`, `HebrewPhraseComparator`)**
  - Captures microphone speech (`RECORD_AUDIO`) using `SpeechRecognizer` (`he-IL` partial results and RMS level) with an `AudioRecorderHelper` + Firebase AI fallback.
  - Compares spoken Hebrew against target phrases in real time—stripping Niqqud/punctuation and normalizing final-form (*Sofit*) letters—while rendering a live accuracy gauge, waveform visualizer, and word-by-word match chips.
- **AI Pronunciation Studio, Tutor Chat & Live Voice (`PracticeSpeakScreen`, `TutorChatScreen`, `GeminiTutorService`)**
  - Powered by **Firebase AI Logic** (`Firebase.ai`) and **Firebase App Check** (`AppCheckInit`) for pronunciation scoring, syllable breakdowns, native Hebrew TTS playback, persona-based Hebrew tutoring, and live voice sessions.
- **Vocabulary Bank & Searchable Offline Hebrew Dictionary (`VocabularyScreen`, `OfflineHebrewDictionaryComponent`, `DictionaryEntryEntity`, `DictionarySeed`)**
  - Personal vocabulary deck with mastery level controls (`0–5`), custom word creation (automatically indexed into the offline dictionary), and audio playback.
  - Dedicated **Offline Dictionary** mode powered by **Room** (`dictionary_entries`, preloaded with 60 rich entries) for instant lookup by Hebrew (with or without *Niqqud*), transliteration, English translation, lexicographical definition, Hebrew root (*Shoresh*), usage notes, and example sentences—complete with part-of-speech filters, saved bookmarks, TTS audio, and pronunciation practice.
- **Daily 5-Word Challenge (`DailyChallengeScreen`, `DailyChallengeGenerator`)**
  - Generates 5 multiple-choice review questions prioritizing recently practiced words with combo XP and instant feedback.
- **Streaks, Daily Goals & Weekly Progress Charts (`StreakManager`, `StreakDataStoreRepository`, `DailyGoalScreen`, `WeeklyProgressScreen`)**
  - Tracks consecutive days of app activity (`StreakManager`) and study minutes/XP (`StreakDataStoreRepository`) in **Jetpack DataStore**.
  - Interactive daily learning goal configuration (`ThemePreferencesRepository`) and a 7-day weekly study minutes chart powered by **Vico**.
- **Achievement Badges & User Profile (`UserProfileScreen`)**
  - Rewards milestones such as consecutive streaks (e.g., *7-Day Streak*), vocabulary counts (*100 Words Learned*), and pronunciation mastery (*Perfect Pronunciation*).
- **Daily Practice Reminders (`DailyGoalReminderScheduler`, `DailyHebrewReminderWorker`)**
  - Uses **WorkManager** (and `BOOT_COMPLETED` receiver) to schedule daily local practice notifications tailored to the user's goal time and current streak status.
- **Offline Room Cache & Firestore Cloud Sync (`IvritDatabase`, `FirestoreProgressSyncWorker`, `FirestoreSyncRepository`)**
  - Caches units, lessons, words, dictionary entries, and local progress in **Room** for offline study, queueing pending updates in `pending_progress_sync` and synchronizing to **Cloud Firestore** via `WorkManager` (`NetworkType.CONNECTED`) and connectivity callbacks when back online.
  - Authenticates users via **Firebase Auth** and **Jetpack Credential Manager** (Google Sign-In).

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3, edge-to-edge layouts (`enableEdgeToEdge()`)
- **Architecture:** MVVM with `StateFlow` and `Lifecycle` collection (`collectAsStateWithLifecycle`)
- **Local Persistence:** Room (`2.7.0` with KSP), Jetpack DataStore Preferences (`1.1.7`)
- **Background Work:** WorkManager (`2.10.1`)
- **Charts:** Vico (`2.1.4`)
- **Cloud & AI:** Firebase BOM (`34.17.0` — Auth, Firestore, AI Logic, App Check), Jetpack Credential Manager
- **Testing:** JUnit 4, Robolectric (`4.16.1`), `kotlinx-coroutines-test`, WorkManager Testing

## Project Structure

```text
app/src/main/java/com/example/
├── AppCheckInit.kt                 # Firebase App Check initialization
├── HebrewPronunciationActivity.kt  # Dedicated live microphone phrase comparison Activity
├── MainActivity.kt                 # Main Compose host, navigation tabs, lifecycle streak tracking
├── auth/                           # Google Sign-In via Credential Manager & Firebase Auth
├── data/
│   ├── ai/                         # GeminiTutorService & AudioHelpers
│   ├── local/                      # Room entities/DAO/DB (v5), CurriculumSeed, DictionarySeed, StreakManager, DataStore repos
│   └── remote/                     # FirestoreSyncRepository
├── notifications/                  # WorkManager daily reminder scheduler & worker
├── speech/                         # HebrewPhraseComparator (Niqqud/Sofit normalization & live scoring)
├── sync/                           # FirestoreProgressSyncWorker & offline sync queue engine
└── ui/
    ├── IvritViewModel.kt           # Core state management & offline/cloud coordination
    ├── AiStudioViewModel.kt        # Tutor chat & live voice state
    ├── components/                 # Shared Compose UI components, OfflineHebrewDictionaryComponent & top bar
    ├── screens/                    # Feature screens (Learn, Vocab, Speak, Tutor, Progress, Profile, etc.)
    ├── state/                      # UI state models & DailyChallengeGenerator
    └── theme/                      # Material 3 theme, colors, shapes & typography
```

## Configuration & Firebase Setup

- **Android SDK:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`
- **Firebase Config:** `app/google-services.json` and `firestore.rules` / `firebase-blueprint.json` define the project setup and per-user Firestore schemas (`/users/{userId}`, `wordProgress`, `lessonProgress`, `studyActivity`).
- **API Keys / Attestation:** Firebase AI Logic uses **Firebase App Check** (`configureAppCheck`) rather than a client-side `GEMINI_API_KEY`. Any additional third-party secrets belong in `.env` / Secrets management rather than source code or `local.properties`.

## Build & Test

Run unit and Robolectric tests locally on the JVM using Gradle:

```bash
gradle :app:testDebugUnitTest
```

Build the debug APK:

```bash
gradle :app:assembleDebug
```
