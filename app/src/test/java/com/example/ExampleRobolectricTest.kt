package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.IvritDatabase
import com.example.data.local.LocalCurriculumRepository
import com.example.data.local.StreakDataStoreRepository
import com.example.data.local.ThemePreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
    assertTrue(emitted.studiedToday)
  }

  @Test
  fun `preferences DataStore persists selected daily practice minutes goal`() = runTest {
    val testDataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { tempFolder.newFile("test_prefs.preferences_pb") }
    )
    val prefsRepo = ThemePreferencesRepository(testDataStore)
    assertEquals(15, prefsRepo.preferencesFlow.first().dailyGoalMinutes)

    prefsRepo.setDailyGoalMinutes(20)
    val updated = prefsRepo.preferencesFlow.first()
    assertEquals(20, updated.dailyGoalMinutes)
    assertEquals(100, updated.dailyGoalXp)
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
      assertEquals(8, allBadges.size)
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
}




