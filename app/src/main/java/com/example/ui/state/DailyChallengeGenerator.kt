package com.example.ui.state

import com.example.data.local.HebrewWordEntity
import com.example.data.remote.WordProgressDoc
import kotlin.random.Random

object DailyChallengeGenerator {

    /**
     * Builds a 5-question multiple-choice challenge prioritizing the user's recently practiced
     * vocabulary (from Firestore recency timestamps + Room review counts) and topping up with
     * curriculum words if fewer than 5 words have been practiced yet.
     */
    fun buildFiveQuestionChallenge(
        allWords: List<HebrewWordEntity>,
        wordProgressMap: Map<String, WordProgressDoc> = emptyMap(),
        questionCount: Int = 5,
        random: Random = Random.Default
    ): DailyChallengeState {
        if (allWords.isEmpty()) return DailyChallengeState()

        val targetCount = questionCount.coerceAtMost(allWords.size)

        val practicedWords = allWords
            .filter { word ->
                val doc = wordProgressMap[word.wordId]
                word.reviewCount > 0 ||
                    (doc?.reviewCount ?: 0L) > 0L ||
                    !doc?.lastReviewedDayKey.isNullOrBlank()
            }
            .sortedWith(
                compareByDescending<HebrewWordEntity> { word ->
                    wordProgressMap[word.wordId]?.updatedAt?.toDate()?.time ?: 0L
                }
                    .thenByDescending { word ->
                        wordProgressMap[word.wordId]?.lastReviewedDayKey.orEmpty()
                    }
                    .thenByDescending { word ->
                        maxOf(word.reviewCount.toLong(), wordProgressMap[word.wordId]?.reviewCount ?: 0L)
                    }
                    .thenBy { word ->
                        maxOf(word.masteryLevel.toLong(), wordProgressMap[word.wordId]?.masteryLevel ?: 0L)
                    }
            )

        val selectedPracticed = practicedWords.take(targetCount)
        val practicedIds = selectedPracticed.map { it.wordId }.toSet()

        val fallbackWords = if (selectedPracticed.size < targetCount) {
            allWords
                .filter { it.wordId !in practicedIds }
                .shuffled(random)
                .take(targetCount - selectedPracticed.size)
        } else {
            emptyList()
        }

        val chosenTargets = (selectedPracticed + fallbackWords).shuffled(random)

        val questions = chosenTargets.mapIndexed { idx, target ->
            val distractors = allWords
                .filter { candidate ->
                    candidate.wordId != target.wordId &&
                        !candidate.english.equals(target.english, ignoreCase = true)
                }
                .shuffled(random)
                .take(3)

            val options = (distractors + target).shuffled(random)
            val mode = when (idx % 3) {
                0 -> DailyChallengePromptMode.HEBREW_TO_ENGLISH
                1 -> DailyChallengePromptMode.ENGLISH_TO_HEBREW
                else -> DailyChallengePromptMode.EXAMPLE_CONTEXT
            }

            DailyChallengeQuestion(
                id = "dc_q_${idx + 1}_${target.wordId}",
                questionNumber = idx + 1,
                mode = mode,
                targetWord = target,
                options = options,
                wasRecentlyPracticed = target.wordId in practicedIds
            )
        }

        return DailyChallengeState(
            questions = questions,
            currentIndex = 0,
            usedRecentlyPracticedCount = selectedPracticed.size
        )
    }
}
