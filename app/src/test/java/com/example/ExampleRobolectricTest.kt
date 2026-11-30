package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.IvritDatabase
import com.example.data.local.LocalCurriculumRepository
import com.example.data.local.StreakDataStoreRepository
import com.example.data.local.ThemePreferencesRepository
import com.example.data.remote.WordProgressDoc
import com.example.notifications.DailyGoalReminderScheduler
import com.example.ui.state.DailyChallengeGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}




