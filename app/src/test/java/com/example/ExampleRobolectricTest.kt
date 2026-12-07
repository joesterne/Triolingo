package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.example.data.local.DailyStreakState
import com.example.data.local.IvritDatabase
import com.example.data.local.LocalCurriculumRepository
import com.example.data.local.StreakDataStoreRepository
import com.example.data.local.StreakManager
import com.example.data.local.SyncOperationType
import com.example.data.local.SyncQueueStatus
import com.example.data.local.ThemePreferencesRepository
import com.example.data.remote.WordProgressDoc
import com.example.notifications.DailyGoalReminderScheduler
import com.example.notifications.DailyHebrewReminderWorker
import com.example.speech.HebrewPhraseComparator
import com.example.speech.WordMatchStatus
import com.example.sync.FirestoreProgressSyncWorker
import com.example.sync.OfflineProgressSyncEngine
import com.example.sync.ProgressRemoteSyncGateway
import com.example.sync.ProgressSyncScheduler
import com.example.ui.state.DailyChallengeGenerator
import org.robolectric.Robolectric
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("IvritQuest", appName)
  }

  @Test
  fun `streak DataStore repository tracks consecutive daily study streaks`() = runTest {
    var simulatedToday = "2026-11-16"
    var simulatedYesterday = "2026-11-15"
    val testDataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { tempFolder.newFile("test_streak.preferences_pb") }
    )
    val repo = StreakDataStoreRepository(
      dataStore = testDataStore,
      todayKeyProvider = { simulatedToday },
      yesterdayKeyProvider = { simulatedYesterday }
    )

    val day1 = repo.recordDailyStudyActivity(xpEarned = 15, minutesPracticed = 5)
    assertEquals(1, day1.currentStreak)
    assertEquals(15, day1.todayXpEarned)
    assertEquals(5, day1.todayMinutesPracticed)
    assertTrue(day1.studiedToday)

    // Advance to next consecutive day
    simulatedYesterday = "2026-11-16"
    simulatedToday = "2026-11-17"
    val day2 = repo.recordDailyStudyActivity(xpEarned = 20, minutesPracticed = 10)
    assertEquals(2, day2.currentStreak)
    assertEquals(2, day2.longestStreak)
    assertEquals(20, day2.todayXpEarned)
    assertEquals(10, day2.todayMinutesPracticed)

    val emitted = repo.streakStateFlow.first()
    assertEquals(2, emitted.currentStreak)
    assertEquals(2, emitted.totalStudyDays)
    assertEquals(2, repo.currentStreakFlow.first())
    assertTrue(emitted.studiedToday)

    // Advance 1 day without studying -> streak is active but at risk
    simulatedYesterday = "2026-11-17"
    simulatedToday = "2026-11-18"
    val atRiskState = repo.streakStateFlow.first()
    assertEquals(2, atRiskState.currentStreak)
    assertTrue(atRiskState.streakAtRisk)

    // Skip a full day -> streak resets to 0 while longestStreak & totalStudyDays remain preserved
    simulatedYesterday = "2026-11-19"
    simulatedToday = "2026-11-20"
    repo.validateStreakForToday()
    val resetState = repo.streakStateFlow.first()
    assertEquals(0, resetState.currentStreak)
    assertEquals(2, resetState.longestStreak)
    assertEquals(2, resetState.totalStudyDays)
  }

  @Test
  fun `preferences DataStore persists selected daily practice minutes goal and reminder time`() = runTest {
    val testDataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { tempFolder.newFile("test_prefs.preferences_pb") }
    )
    val prefsRepo = ThemePreferencesRepository(testDataStore)
    val initial = prefsRepo.preferencesFlow.first()
    assertEquals(15, initial.dailyGoalMinutes)
    assertFalse(initial.reminderEnabled)

    prefsRepo.setDailyGoalMinutes(20)
    prefsRepo.setReminderSettings(enabled = true, hour = 18, minute = 30)
    val updated = prefsRepo.preferencesFlow.first()
    assertEquals(20, updated.dailyGoalMinutes)
    assertEquals(100, updated.dailyGoalXp)
    assertTrue(updated.reminderEnabled)
    assertEquals(18, updated.reminderHour)
    assertEquals(30, updated.reminderMinute)
  }

  @Test
  fun `daily reminder scheduler computes same-day future time and next-day rollover`() {
    val baseNow = Calendar.getInstance().apply {
      set(2026, Calendar.NOVEMBER, 30, 14, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }

    // Future time today (18:30) should stay on Nov 30
    val sameDayTrigger = DailyGoalReminderScheduler.computeNextTriggerTimeMillis(
      hour = 18,
      minute = 30,
      nowMillis = baseNow.timeInMillis
    )
    val sameDayCal = Calendar.getInstance().apply { timeInMillis = sameDayTrigger }
    assertEquals(30, sameDayCal.get(Calendar.DAY_OF_MONTH))
    assertEquals(18, sameDayCal.get(Calendar.HOUR_OF_DAY))
    assertEquals(30, sameDayCal.get(Calendar.MINUTE))

    // Already-passed time today (09:00) should roll over to Dec 1
    val nextDayTrigger = DailyGoalReminderScheduler.computeNextTriggerTimeMillis(
      hour = 9,
      minute = 0,
      nowMillis = baseNow.timeInMillis
    )
    val nextDayCal = Calendar.getInstance().apply { timeInMillis = nextDayTrigger }
    assertEquals(Calendar.DECEMBER, nextDayCal.get(Calendar.MONTH))
    assertEquals(1, nextDayCal.get(Calendar.DAY_OF_MONTH))
    assertEquals(9, nextDayCal.get(Calendar.HOUR_OF_DAY))
  }

  @Test
  fun `room vocabulary repository stores translations examples and mastery level`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, IvritDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = LocalCurriculumRepository(db.ivritDao())
      repo.ensureSeeded()

      val seededWords = repo.allWords.first()
      assertEquals(45, seededWords.size)

      repo.updateWordMasteryLevel("w01_shalom", 4)
      val custom = repo.addCustomVocabularyWord(
        hebrewWithNiqqud = "סַבְלָנוּת",
        transliteration = "Savlanut",
        englishTranslation = "Patience",
        exampleHebrew = "סַבְלָנוּת הִיא מַפְתֵּחַ לְהַצְלָחָה",
        exampleEnglish = "Patience is a key to success",
        masteryLevel = 3
      )

      val updatedWords = repo.allWords.first()
      assertEquals(46, updatedWords.size)
      val shalom = updatedWords.first { it.wordId == "w01_shalom" }
      assertEquals(4, shalom.masteryLevel)
      assertTrue(shalom.isMastered)

      val storedCustom = updatedWords.first { it.wordId == custom.wordId }
      assertEquals("Patience", storedCustom.translation)
      assertEquals("Patience is a key to success", storedCustom.exampleEnglish)
      assertEquals(3, storedCustom.masteryLevel)

      val newlyUnlocked = repo.evaluateAndUnlockAchievements(consecutiveLearningDays = 3)
      assertTrue(newlyUnlocked.any { it.badgeId == "badge_streak_1" && it.unlocked })
      assertTrue(newlyUnlocked.any { it.badgeId == "badge_streak_3" && it.unlocked })
      assertTrue(newlyUnlocked.any { it.badgeId == "badge_vocab_1" && it.unlocked })

      val allBadges = repo.achievements.first()
      assertEquals(12, allBadges.size)
      assertTrue(allBadges.first { it.badgeId == "badge_vocab_1" }.unlocked)

      // Verify real-time filtering by Hebrew term and English translation
      val termMatches = repo.searchVocabularyWords("סַבְלָנוּת").first()
      assertEquals(1, termMatches.size)
      assertEquals("Patience", termMatches.first().english)

      val translationMatches = repo.searchVocabularyWords("Patience").first()
      assertEquals(1, translationMatches.size)
      assertEquals(custom.wordId, translationMatches.first().wordId)

      val shalomMatches = repo.searchVocabularyWords("Shalom").first()
      assertTrue(shalomMatches.any { it.wordId == "w01_shalom" })
    } finally {
      db.close()
    }
  }

  @Test
  fun `daily challenge generator builds 5 multiple-choice questions prioritizing recently practiced words`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, IvritDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = LocalCurriculumRepository(db.ivritDao())
      repo.ensureSeeded()
      val words = repo.allWords.first()

      // Mark 3 specific words as recently practiced in Firestore progress
      val practicedIds = words.take(3).map { it.wordId }
      val progressMap = practicedIds.associateWithIndexed { idx, wordId ->
        WordProgressDoc(
          wordId = wordId,
          reviewCount = (idx + 2).toLong(),
          masteryLevel = 2L,
          lastReviewedDayKey = "2026-11-30"
        )
      }

      val challenge = DailyChallengeGenerator.buildFiveQuestionChallenge(
        allWords = words,
        wordProgressMap = progressMap,
        questionCount = 5,
        random = Random(42)
      )

      assertEquals(5, challenge.totalQuestions)
      assertEquals(3, challenge.usedRecentlyPracticedCount)
      assertEquals(5, challenge.questions.map { it.targetWord.wordId }.distinct().size)

      val challengeTargetIds = challenge.questions.map { it.targetWord.wordId }.toSet()
      practicedIds.forEach { expectedId ->
        assertTrue("Expected recently practiced word $expectedId in challenge", expectedId in challengeTargetIds)
      }

      challenge.questions.forEachIndexed { idx, q ->
        assertEquals(idx + 1, q.questionNumber)
        assertEquals(4, q.options.size)
        assertEquals(4, q.options.map { it.wordId }.distinct().size)
        assertTrue(q.options.any { it.wordId == q.targetWord.wordId })
        assertEquals(q.targetWord.wordId in practicedIds, q.wasRecentlyPracticed)
      }
    } finally {
      db.close()
    }
  }

  private fun <T, V> List<T>.associateWithIndexed(valueTransform: (Int, T) -> V): Map<T, V> {
    val result = LinkedHashMap<T, V>(size)
    forEachIndexed { index, element -> result[element] = valueTransform(index, element) }
    return result
  }

  @Test
  fun `streak DataStore persists daily minutes logs and builds 7-day weekly chart series`() = runTest {
    var simulatedToday = "2026-11-28"
    var simulatedYesterday = "2026-11-27"
    val testDataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { tempFolder.newFile("test_weekly_minutes.preferences_pb") }
    )
    val repo = StreakDataStoreRepository(
      dataStore = testDataStore,
      todayKeyProvider = { simulatedToday },
      yesterdayKeyProvider = { simulatedYesterday }
    )

    // Day 1: 12 minutes
    repo.recordDailyStudyActivity(xpEarned = 30, minutesPracticed = 12)
    // Day 2: 2 sessions accumulating 8 + 7 = 15 minutes
    simulatedYesterday = "2026-11-28"
    simulatedToday = "2026-11-29"
    repo.recordDailyStudyActivity(xpEarned = 20, minutesPracticed = 8)
    repo.logPracticeMinutesForDay(minutes = 7)
    // Day 3 (Today): 20 minutes
    simulatedYesterday = "2026-11-29"
    simulatedToday = "2026-11-30"
    repo.logPracticeMinutesForDay(minutes = 20)

    val weeklyLogs = repo.weeklyMinutesLogFlow.first()
    assertEquals(7, weeklyLogs.size)
    assertEquals("2026-11-24", weeklyLogs.first().dayKey)
    assertEquals("2026-11-30", weeklyLogs.last().dayKey)
    assertTrue(weeklyLogs.last().isToday)

    val byDay = weeklyLogs.associate { it.dayKey to it.minutes }
    assertEquals(0, byDay["2026-11-24"])
    assertEquals(12, byDay["2026-11-28"])
    assertEquals(15, byDay["2026-11-29"])
    assertEquals(20, byDay["2026-11-30"])
    assertEquals(47, weeklyLogs.sumOf { it.minutes })
  }

  @Test
  fun `digital badge system rewards 7-day streak 100 words learned and perfect pronunciation`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, IvritDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    val testDataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { tempFolder.newFile("test_perfect_pronunciation.preferences_pb") }
    )
    try {
      val repo = LocalCurriculumRepository(db.ivritDao())
      val streakRepo = StreakDataStoreRepository(testDataStore)
      repo.ensureSeeded()

      val perfectCount = streakRepo.recordPerfectPronunciation()
      assertEquals(1, perfectCount)
      assertEquals(1, streakRepo.streakStateFlow.first().perfectPronunciationCount)

      val simulatedCloudLearned = (1..100).map { "learned_word_$it" }.toSet()
      val newlyUnlocked = repo.evaluateAndUnlockAchievements(
        consecutiveLearningDays = 7,
        perfectPronunciationCount = perfectCount,
        cloudLearnedWordIds = simulatedCloudLearned
      )

      val unlockedIds = newlyUnlocked.map { it.badgeId }.toSet()
      assertTrue("7-Day Streak badge should unlock", "badge_streak_7" in unlockedIds)
      assertTrue("100 Words Learned badge should unlock", "badge_words_100" in unlockedIds)
      assertTrue("Perfect Pronunciation badge should unlock", "badge_perfect_pronunciation" in unlockedIds)

      val persistedBadges = repo.achievements.first().associateBy { it.badgeId }
      assertEquals("7-Day Streak", persistedBadges["badge_streak_7"]?.title)
      assertEquals("100 Words Learned", persistedBadges["badge_words_100"]?.title)
      assertEquals("Perfect Pronunciation", persistedBadges["badge_perfect_pronunciation"]?.title)
      assertTrue(persistedBadges["badge_streak_7"]?.unlocked == true)
      assertTrue(persistedBadges["badge_words_100"]?.unlocked == true)
      assertTrue(persistedBadges["badge_perfect_pronunciation"]?.unlocked == true)
      assertFalse(persistedBadges["badge_streak_14"]?.unlocked == true)
    } finally {
      db.close()
    }
  }

  @Test
  fun `workManager scheduler enqueues daily reminder work cancels cleanly and worker executes`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    WorkManagerTestInitHelper.initializeTestWorkManager(context)
    val workManager = WorkManager.getInstance(context)

    // 1. Schedule daily WorkManager periodic reminder
    DailyGoalReminderScheduler.scheduleDailyReminder(
      context = context,
      hour = 19,
      minute = 30,
      dailyGoalMinutes = 15
    )

    val scheduledInfos = workManager
      .getWorkInfosForUniqueWork(DailyGoalReminderScheduler.UNIQUE_DAILY_REMINDER_WORK)
      .get()
    assertEquals(1, scheduledInfos.size)
    assertEquals(WorkInfo.State.ENQUEUED, scheduledInfos.first().state)
    assertTrue(DailyGoalReminderScheduler.TAG_DAILY_REMINDER_WORK in scheduledInfos.first().tags)

    // 2. Verify streak-preserving reminder copy variants
    val atRiskCopy = DailyHebrewReminderWorker.buildReminderCopy(
      dailyGoalMinutes = 15,
      streakState = DailyStreakState(currentStreak = 6, studiedToday = false),
      isTestPreview = false
    )
    assertTrue(atRiskCopy.title.contains("6-day"))
    assertTrue(atRiskCopy.body.contains("15-min"))

    val completedCopy = DailyHebrewReminderWorker.buildReminderCopy(
      dailyGoalMinutes = 15,
      streakState = DailyStreakState(currentStreak = 6, studiedToday = true, todayMinutesPracticed = 15),
      isTestPreview = false
    )
    assertTrue(completedCopy.title.contains("Streak Safe"))

    // 3. Execute CoroutineWorker directly via TestListenableWorkerBuilder
    val worker = TestListenableWorkerBuilder<DailyHebrewReminderWorker>(context)
      .setInputData(
        workDataOf(
          DailyHebrewReminderWorker.KEY_GOAL_MINUTES to 15,
          DailyHebrewReminderWorker.KEY_IS_TEST_PREVIEW to true
        )
      )
      .build()
    val result = worker.doWork()
    assertEquals(ListenableWorker.Result.success(), result)

    // 4. Cancel unique periodic WorkManager reminder
    DailyGoalReminderScheduler.cancelDailyReminder(context)
    val cancelledInfos = workManager
      .getWorkInfosForUniqueWork(DailyGoalReminderScheduler.UNIQUE_DAILY_REMINDER_WORK)
      .get()
    assertEquals(1, cancelledInfos.size)
    assertEquals(WorkInfo.State.CANCELLED, cancelledInfos.first().state)
  }

  @Test
  fun `room caches all hebrew lessons with words grammar notes and offline completion progress`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, IvritDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = LocalCurriculumRepository(db.ivritDao())
      val cachedCount = repo.cacheAllLessonsForOffline()
      assertEquals(10, cachedCount)
      assertEquals(10, repo.offlineCachedLessonCount.first())

      val cachedRelations = repo.cachedLessonsWithWords.first()
      assertEquals(10, cachedRelations.size)
      assertTrue(cachedRelations.all { it.lesson.cachedOffline && it.lesson.grammarNote.isNotBlank() })
      assertTrue(cachedRelations.all { it.words.isNotEmpty() })

      val firstLesson = repo.getCachedLessonWithWords("u1_l1")
      assertNotNull(firstLesson)
      assertEquals(5, firstLesson?.words?.size)
      assertTrue(firstLesson?.lesson?.cachedAtEpochMs ?: 0L > 0L)

      // Complete lesson while offline -> cached locally with pendingCloudSync = true
      val savedProgress = repo.recordLocalLessonCompletion(
        lessonId = "u1_l1",
        scorePercent = 92,
        xpEarned = 35,
        pendingCloudSync = true
      )
      assertTrue(savedProgress.completed)
      assertEquals(92, savedProgress.bestScorePercent)
      assertTrue(savedProgress.pendingCloudSync)

      val updatedRelation = repo.getCachedLessonWithWords("u1_l1")
      assertEquals(92, updatedRelation?.progress?.bestScorePercent)
      assertTrue(updatedRelation?.progress?.pendingCloudSync == true)
    } finally {
      db.close()
    }
  }

  @Test
  fun `offline progress sync queue persists in Room and syncs to Firestore when connected`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    WorkManagerTestInitHelper.initializeTestWorkManager(context)
    val db = Room.inMemoryDatabaseBuilder(context, IvritDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = LocalCurriculumRepository(db.ivritDao())
      repo.ensureSeeded()

      val userA = "user_alpha"
      val userB = "user_beta"
      repo.recordLocalLessonCompletion("u1_l1", scorePercent = 88, xpEarned = 30, pendingCloudSync = true)
      repo.enqueueWordReviewSync(userA, "w01_shalom", "שלום", isCorrect = true, pronunciationScore = 96, xpAwarded = 10)
      repo.enqueueLessonCompletionSync(userA, "u1_l1", scorePercent = 88, xpEarned = 30)
      repo.enqueuePreferencesSync(userA, "DARK", 75)
      // Second preference update for same user should replace previous preference item
      repo.enqueuePreferencesSync(userA, "LIGHT", 100)
      // Item belonging to a different user must stay isolated
      repo.enqueueWordReviewSync(userB, "w03_toda", "תודה", isCorrect = true, pronunciationScore = null, xpAwarded = 5)

      assertEquals(3, repo.observePendingSyncCount(userA).first())
      assertEquals(1, repo.observePendingSyncCount(userB).first())

      // Verify WorkManager schedules connected sync with NetworkType.CONNECTED constraint
      ProgressSyncScheduler.scheduleSyncWhenConnected(context, userA)
      val workInfos = WorkManager.getInstance(context)
        .getWorkInfosForUniqueWork(ProgressSyncScheduler.UNIQUE_PROGRESS_SYNC_WORK)
        .get()
      assertEquals(1, workInfos.size)
      assertEquals(NetworkType.CONNECTED, workInfos.first().constraints.requiredNetworkType)

      // 1. Simulate partial failure first (e.g. lesson completion fails transiently)
      val failingGateway = object : ProgressRemoteSyncGateway {
        override suspend fun recordWordReview(
          userId: String,
          wordId: String,
          hebrewText: String,
          isCorrect: Boolean,
          pronunciationScore: Int?,
          xpAwarded: Int
        ) = Result.success(Unit)

        override suspend fun recordLessonCompletion(
          userId: String,
          lessonId: String,
          scorePercent: Int,
          xpEarned: Int
        ) = Result.failure<Unit>(IllegalStateException("Network interrupted"))

        override suspend fun updatePreferences(
          userId: String,
          themePreference: String,
          dailyGoalXp: Int
        ) = Result.success(Unit)
      }
      val partialSummary = OfflineProgressSyncEngine(repo, failingGateway).syncPendingForUser(userA)
      assertEquals(2, partialSummary.syncedCount)
      assertEquals(1, partialSummary.failedCount)
      assertEquals(1, partialSummary.remainingCount)
      val failedItem = repo.getPendingSyncsForUser(userA).single()
      assertEquals(SyncOperationType.LESSON_COMPLETION, failedItem.syncType)
      assertEquals(SyncQueueStatus.FAILED, failedItem.status)
      assertEquals(1, failedItem.retryCount)

      // 2. Restore connection -> remaining item syncs cleanly & marks CachedLessonProgressEntity synced
      val succeedingGateway = object : ProgressRemoteSyncGateway {
        override suspend fun recordWordReview(
          userId: String,
          wordId: String,
          hebrewText: String,
          isCorrect: Boolean,
          pronunciationScore: Int?,
          xpAwarded: Int
        ) = Result.success(Unit)

        override suspend fun recordLessonCompletion(
          userId: String,
          lessonId: String,
          scorePercent: Int,
          xpEarned: Int
        ) = Result.success(Unit)

        override suspend fun updatePreferences(
          userId: String,
          themePreference: String,
          dailyGoalXp: Int
        ) = Result.success(Unit)
      }
      val restoredSummary = OfflineProgressSyncEngine(repo, succeedingGateway).syncPendingForUser(userA)
      assertEquals(1, restoredSummary.syncedCount)
      assertEquals(0, restoredSummary.failedCount)
      assertEquals(0, restoredSummary.remainingCount)
      assertEquals(0, repo.observePendingSyncCount(userA).first())
      assertEquals(1, repo.observePendingSyncCount(userB).first())

      val updatedLesson = repo.getCachedLessonWithWords("u1_l1")
      assertFalse(updatedLesson?.progress?.pendingCloudSync == true)
      assertNotNull(updatedLesson?.lesson?.lastSyncedAtEpochMs)

      // 3. Running FirestoreProgressSyncWorker unauthenticated exits safely without touching Firestore
      val worker = TestListenableWorkerBuilder<FirestoreProgressSyncWorker>(context)
        .setInputData(workDataOf(FirestoreProgressSyncWorker.KEY_USER_ID to userA))
        .build()
      val workerResult = worker.doWork()
      assertEquals(
        ListenableWorker.Result.success(
          workDataOf(
            FirestoreProgressSyncWorker.KEY_SYNCED_COUNT to 0,
            FirestoreProgressSyncWorker.KEY_REMAINING_COUNT to 0
          )
        ),
        workerResult
      )
    } finally {
      db.close()
    }
  }

  @Test
  fun `hebrew phrase comparator scores exact partial close and missed speech accurately`() {
    val targetNiqqud = "שָׁלוֹם, מַה נִּשְׁמָע?"

    // 1. Exact spoken Hebrew without niqqud or punctuation
    val exact = HebrewPhraseComparator.compare(
      targetPhrase = targetNiqqud,
      spokenText = "שלום מה נשמע",
      isFinal = true
    )
    assertEquals(100, exact.accuracyPercent)
    assertTrue(exact.passed)
    assertEquals(3, exact.matchedWordCount)
    assertTrue(exact.wordFeedbacks.all { it.status == WordMatchStatus.EXACT_MATCH })

    // 2. Partial real-time match (first 2 words spoken while still listening)
    val partial = HebrewPhraseComparator.compare(
      targetPhrase = targetNiqqud,
      spokenText = "שלום מה",
      isFinal = false
    )
    assertTrue("Partial match accuracy should reflect matched spoken prefix", partial.accuracyPercent >= 80)
    assertFalse(partial.passed)
    assertEquals(WordMatchStatus.EXACT_MATCH, partial.wordFeedbacks[0].status)
    assertEquals(WordMatchStatus.EXACT_MATCH, partial.wordFeedbacks[1].status)
    assertEquals(WordMatchStatus.PENDING, partial.wordFeedbacks[2].status)

    // 3. Sofit final-letter normalization tolerance (שלומ vs שלום)
    val sofitScore = HebrewPhraseComparator.computeWordSimilarityPercent("שלום", "שלומ")
    assertTrue("Sofit variant should score very high (>=95), got $sofitScore", sofitScore >= 95)

    // 4. Missed final utterance flags mismatched words
    val missed = HebrewPhraseComparator.compare(
      targetPhrase = targetNiqqud,
      spokenText = "תודה",
      isFinal = true
    )
    assertFalse(missed.passed)
    assertTrue(missed.wordFeedbacks.any { it.status == WordMatchStatus.MISSED })

    // 5. Empty speech produces 0% and pending/missed appropriately
    val emptyLive = HebrewPhraseComparator.compare(
      targetPhrase = targetNiqqud,
      spokenText = "",
      isFinal = false
    )
    assertEquals(0, emptyLive.accuracyPercent)
    assertTrue(emptyLive.wordFeedbacks.all { it.status == WordMatchStatus.PENDING })
  }

  @Test
  fun `hebrew pronunciation activity is registered in manifest and launches cleanly with intent extras`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val launchIntent = HebrewPronunciationActivity.createIntent(
      context = context,
      hebrewWithNiqqud = "בֹּקֶר טוֹב לְכֻלָּם!",
      hebrewPlain = "בוקר טוב לכולם!",
      transliteration = "Boker tov lekulam!",
      english = "Good morning everyone!",
      wordId = "w02_boker_tov"
    )

    // Verify activity resolution & non-exported security posture in manifest
    val resolved = context.packageManager.resolveActivity(launchIntent, PackageManager.MATCH_DEFAULT_ONLY)
    assertNotNull("HebrewPronunciationActivity must be registered in AndroidManifest.xml", resolved)
    assertFalse("HebrewPronunciationActivity should not be exported", resolved!!.activityInfo.exported)

    // Launch via Robolectric ActivityController
    val controller = Robolectric.buildActivity(HebrewPronunciationActivity::class.java, launchIntent).setup()
    val activity = controller.get()
    assertNotNull(activity)
    assertFalse(activity.isFinishing)
    controller.pause().stop().destroy()
  }

  @Test
  fun `streak manager tracks consecutive app activity days and calculates current and longest streaks`() = runTest {
    var simulatedToday = "2026-12-29"
    val testDataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { tempFolder.newFile("test_streak_manager.preferences_pb") }
    )
    val streakManager = StreakManager(
      dataStore = testDataStore,
      todayDateProvider = { simulatedToday }
    )

    // Day 1: First app activity -> current 1, longest 1
    val s1 = streakManager.recordAppActivity()
    assertEquals(1, s1.currentStreak)
    assertEquals(1, s1.longestStreak)
    assertTrue(s1.isActiveToday)
    assertEquals(1, s1.totalActiveDays)

    // Same-day repeat launch stays idempotent at 1
    val s1Repeat = streakManager.recordAppActivity()
    assertEquals(1, s1Repeat.currentStreak)
    assertEquals(1, s1Repeat.longestStreak)
    assertEquals(1, s1Repeat.totalActiveDays)

    // Day 2 & Day 3 & Day 4 across year boundary (Dec 30 -> Dec 31 -> Jan 1)
    simulatedToday = "2026-12-30"
    assertEquals(2, streakManager.recordAppActivity().currentStreak)
    simulatedToday = "2026-12-31"
    assertEquals(3, streakManager.recordAppActivity().currentStreak)
    simulatedToday = "2027-01-01"
    val s4 = streakManager.recordAppActivity()
    assertEquals(4, s4.currentStreak)
    assertEquals(4, s4.longestStreak)
    assertEquals(4, s4.totalActiveDays)

    // Next day (Jan 2) before opening app: streak still alive via yesterday (Jan 1)
    simulatedToday = "2027-01-02"
    val graceSnapshot = streakManager.streakSnapshotFlow.first()
    assertEquals(4, graceSnapshot.currentStreak)
    assertEquals(4, graceSnapshot.longestStreak)
    assertFalse(graceSnapshot.isActiveToday)

    // Skip Jan 2 -> on Jan 3 current streak resets to 0 while longest streak remains 4
    simulatedToday = "2027-01-03"
    val afterGap = streakManager.refreshStreaks()
    assertEquals(0, afterGap.currentStreak)
    assertEquals(4, afterGap.longestStreak)
    assertEquals(0, streakManager.getCurrentStreak())
    assertEquals(4, streakManager.getLongestStreak())

    // Build a new 5-day streak from Jan 3..Jan 7 -> longest updates to 5
    streakManager.recordAppActivity("2027-01-03")
    simulatedToday = "2027-01-04"
    streakManager.recordAppActivity()
    simulatedToday = "2027-01-05"
    streakManager.recordAppActivity()
    simulatedToday = "2027-01-06"
    streakManager.recordAppActivity()
    simulatedToday = "2027-01-07"
    val s5 = streakManager.recordAppActivity()
    assertEquals(5, s5.currentStreak)
    assertEquals(5, s5.longestStreak)
    assertEquals(9, s5.totalActiveDays)
  }

  @Test
  fun `room offline dictionary looks up hebrew definitions translations and example sentences`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, IvritDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = LocalCurriculumRepository(db.ivritDao())
      repo.ensureSeeded()

      val totalCount = repo.dictionaryEntryCount.first()
      assertEquals(60, totalCount)

      // 1. Lookup by plain Hebrew word
      val shalomHits = repo.searchOfflineDictionary("שלום").first()
      assertTrue(shalomHits.isNotEmpty())
      val shalom = shalomHits.first { it.entryId == "dict_w01_shalom" }
      assertEquals("Hello / Goodbye / Peace", shalom.englishTranslation)
      assertTrue(shalom.definition.contains("peace", ignoreCase = true))
      assertEquals("שָׁלוֹם, מַה נִּשְׁמָע?", shalom.exampleHebrewNiqqud)
      assertEquals("Hello, how's it going?", shalom.exampleEnglish)

      // 2. Lookup by Niqqud Hebrew, transliteration, English definition, and example sentence
      val savlanutNiqqud = repo.searchOfflineDictionary("סַבְלָנוּת").first()
      assertEquals(1, savlanutNiqqud.size)
      assertEquals("Patience", savlanutNiqqud.first().englishTranslation)
      assertEquals("Patience is a key to success", savlanutNiqqud.first().exampleEnglish)

      val definitionHits = repo.searchOfflineDictionary("coffee beverage").first()
      assertTrue(definitionHits.any { it.entryId == "dict_w11_kafe" })

      val usageNoteHits = repo.searchOfflineDictionary("cappuccino").first()
      assertTrue(usageNoteHits.any { it.entryId == "dict_w11_kafe" })

      val exampleSentenceHits = repo.searchOfflineDictionary("train station").first()
      assertTrue(exampleSentenceHits.any { it.entryId == "dict_w21_eifo" })

      // 3. Part-of-speech filter
      val verbHits = repo.searchOfflineDictionary(query = "", partOfSpeechFilter = "Verb").first()
      assertTrue(verbHits.isNotEmpty())
      assertTrue(verbHits.all { it.partOfSpeech == "Verb" })
      assertTrue(verbHits.any { it.entryId == "dict_lilmod" })

      // 4. Bookmark persistence & favorites filter
      repo.toggleDictionaryBookmark("dict_savlanut", true)
      val favoriteHits = repo.searchOfflineDictionary(query = "", favoritesOnly = true).first()
      assertEquals(1, favoriteHits.size)
      assertEquals("dict_savlanut", favoriteHits.first().entryId)

      // 5. Adding a custom vocabulary word indexes it into offline dictionary too
      val added = repo.addCustomVocabularyWord(
        hebrewWithNiqqud = "תִּקְוָה",
        transliteration = "Tikva",
        englishTranslation = "Hope",
        exampleHebrew = "יֵשׁ תָּמִיד תִּקְוָה",
        exampleEnglish = "There is always hope"
      )
      val customLookup = repo.searchOfflineDictionary("Tikva").first()
      assertTrue(customLookup.any { it.wordId == added.wordId && it.englishTranslation == "Hope" })
    } finally {
      db.close()
    }
  }

  @Test
  fun `room schema stores user progress vocabulary lists and lesson status locally for offline access`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, IvritDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = LocalCurriculumRepository(db.ivritDao())
      repo.ensureSeeded()

      // 1. User Progress persistence offline
      val initialProgress = repo.recordUserProgressActivity(
        userId = "offline_user_1",
        displayName = "Noam",
        xpDelta = 40,
        minutesDelta = 12,
        currentStreakDays = 4,
        longestStreakDays = 7,
        currentUnitId = "u1_greetings",
        currentLessonId = "u1_l1",
        lessonsCompletedIncrement = 1,
        pendingCloudSync = true
      )
      assertEquals("offline_user_1", initialProgress.userId)
      assertEquals(40, initialProgress.totalXp)
      assertEquals(12, initialProgress.dailyMinutesPracticed)
      assertEquals(4, initialProgress.currentStreakDays)
      assertEquals(7, initialProgress.longestStreakDays)
      assertEquals(1, initialProgress.lessonsCompletedCount)
      assertTrue(initialProgress.pendingCloudSync)

      val observedUser = repo.observeUserProgress("offline_user_1").first()
      assertNotNull(observedUser)
      assertEquals("Noam", observedUser?.displayName)

      // 2. Lesson status lifecycle: NOT_STARTED -> IN_PROGRESS -> COMPLETED
      val inProgress = repo.recordLessonInProgress(
        lessonId = "u1_l2",
        currentExerciseIndex = 2,
        totalExercises = 5
      )
      assertEquals(com.example.data.local.LessonStatus.IN_PROGRESS, inProgress.status)
      assertFalse(inProgress.completed)
      assertEquals(2, inProgress.currentExerciseIndex)
      assertEquals(5, inProgress.totalExercises)
      assertEquals(1, repo.inProgressLessonsCount.first())
      assertEquals(1, repo.observeLessonProgressByStatus(com.example.data.local.LessonStatus.IN_PROGRESS).first().size)

      val completed = repo.recordLocalLessonCompletion(
        lessonId = "u1_l2",
        scorePercent = 95,
        xpEarned = 35,
        totalExercises = 5,
        pendingCloudSync = true
      )
      assertEquals(com.example.data.local.LessonStatus.COMPLETED, completed.status)
      assertTrue(completed.completed)
      assertEquals(0, repo.inProgressLessonsCount.first())
      assertEquals(1, repo.completedLessonsCount.first())

      // 3. Offline Vocabulary Lists + Word membership
      val seededLists = repo.vocabularyListsWithWords.first()
      assertEquals(4, seededLists.size)
      assertTrue(seededLists.any { it.list.listId == "list_essentials" && it.words.isNotEmpty() })

      val createdList = repo.createVocabularyList(
        title = "Market Phrases",
        hebrewTitle = "בַּשּׁוּק",
        description = "Shopping vocabulary for Carmel Market",
        initialWordIds = listOf("w01_shalom", "w03_toda")
      )
      repo.addWordToVocabularyList(createdList.listId, "w11_kafe")
      repo.toggleVocabularyListPinned(createdList.listId, true)

      val loadedList = repo.observeVocabularyListWithWords(createdList.listId).first()
      assertNotNull(loadedList)
      assertTrue(loadedList?.list?.isPinned == true)
      assertEquals(3, loadedList?.words?.size)

      repo.removeWordFromVocabularyList(createdList.listId, "w03_toda")
      val afterRemoval = repo.observeVocabularyListWithWords(createdList.listId).first()
      assertEquals(2, afterRemoval?.words?.size)
      assertFalse(afterRemoval?.words?.any { it.wordId == "w03_toda" } == true)
    } finally {
      db.close()
    }
  }
}




