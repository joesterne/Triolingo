package com.example

import com.example.data.local.CurriculumSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun curriculumSeed_hasExpectedUnitsLessonsAndWords() {
    assertEquals(5, CurriculumSeed.units.size)
    assertEquals(10, CurriculumSeed.lessons.size)
    assertEquals(45, CurriculumSeed.words.size)
    assertTrue(CurriculumSeed.words.all {
      it.hebrewWithNiqqud.isNotBlank() &&
        it.hebrewPlain.isNotBlank() &&
        it.transliteration.isNotBlank() &&
        it.english.isNotBlank()
    })
    val shalom = CurriculumSeed.words.first()
    assertEquals(shalom.hebrewWithNiqqud, shalom.displayHebrew(true))
    assertEquals(shalom.hebrewPlain, shalom.displayHebrew(false))
  }
}
