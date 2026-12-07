package com.example.speech

import com.example.data.local.CurriculumSeed
import kotlin.math.max
import kotlin.math.roundToInt

enum class WordMatchStatus {
    PENDING,
    EXACT_MATCH,
    CLOSE_MATCH,
    MISSED
}

data class PhraseWordFeedback(
    val index: Int,
    val displayWord: String,
    val normalizedTarget: String,
    val matchedSpokenWord: String? = null,
    val similarityScore: Int = 0,
    val status: WordMatchStatus = WordMatchStatus.PENDING
)

data class LivePronunciationFeedback(
    val accuracyPercent: Int = 0,
    val matchedWordCount: Int = 0,
    val totalWordCount: Int = 0,
    val wordFeedbacks: List<PhraseWordFeedback> = emptyList(),
    val normalizedTarget: String = "",
    val normalizedSpoken: String = "",
    val rawSpokenText: String = "",
    val feedbackHeadline: String = "Tap the mic and speak clearly",
    val feedbackTip: String = "Words highlight in real time as your Hebrew speech matches the target phrase.",
    val isFinal: Boolean = false,
    val passed: Boolean = false
)

data class PracticeHebrewPhrase(
    val id: String,
    val hebrewWithNiqqud: String,
    val hebrewPlain: String,
    val transliteration: String,
    val english: String,
    val tip: String,
    val wordId: String? = null
) {
    fun displayHebrew(showNiqqud: Boolean): String =
        if (showNiqqud) hebrewWithNiqqud else hebrewPlain
}

object HebrewPhraseComparator {

    val defaultPhrases: List<PracticeHebrewPhrase> by lazy {
        listOf(
            PracticeHebrewPhrase(
                id = "phrase_shalom_ma_nishma",
                hebrewWithNiqqud = "שָׁלוֹם, מַה נִּשְׁמָע?",
                hebrewPlain = "שלום, מה נשמע?",
                transliteration = "Shalom, ma nishma?",
                english = "Hello, how's it going?",
                tip = "Stress 'LOM' in Shalom and finish cleanly on 'MA' in nishma.",
                wordId = "w01_shalom"
            ),
            PracticeHebrewPhrase(
                id = "phrase_boker_tov",
                hebrewWithNiqqud = "בֹּקֶר טוֹב לְכֻלָּם!",
                hebrewPlain = "בוקר טוב לכולם!",
                transliteration = "Boker tov lekulam!",
                english = "Good morning everyone!",
                tip = "Keep 'o' vowels rounded in Boker and tov, then stress 'LAM'.",
                wordId = "w02_boker_tov"
            ),
            PracticeHebrewPhrase(
                id = "phrase_kafe_bevakasha",
                hebrewWithNiqqud = "אֶפְשָׁר קָפֶה בְּבַקָּשָׁה?",
                hebrewPlain = "אפשר קפה בבקשה?",
                transliteration = "Efshar kafe bevakasha?",
                english = "May I have coffee, please?",
                tip = "Accentuate 'SHAR', 'FE', and final 'SHA' cleanly.",
                wordId = "w11_kafe"
            ),
            PracticeHebrewPhrase(
                id = "phrase_toda_raba",
                hebrewWithNiqqud = "תּוֹדָה רַבָּה עַל הָעֶזְרָה",
                hebrewPlain = "תודה רבה על העזרה",
                transliteration = "Toda raba al ha'ezra",
                english = "Thank you very much for the help",
                tip = "Roll 'r' gently in raba and pause slightly before 'ezra'.",
                wordId = "w03_toda"
            ),
            PracticeHebrewPhrase(
                id = "phrase_naim_meod",
                hebrewWithNiqqud = "שָׁלוֹם, נָעִים מְאֹד לְהַכִּיר",
                hebrewPlain = "שלום, נעים מאוד להכיר",
                transliteration = "Shalom, na'im me'od lehakir",
                english = "Hello, very nice to meet you",
                tip = "Keep the glottal vowel break between 'na-im' and 'me-od'.",
                wordId = "w10_naim_meod"
            )
        ) + CurriculumSeed.words.take(12).map { w ->
            PracticeHebrewPhrase(
                id = "word_${w.wordId}",
                hebrewWithNiqqud = w.exampleHebrewNiqqud,
                hebrewPlain = w.exampleHebrewPlain,
                transliteration = w.exampleTransliteration,
                english = w.exampleEnglish,
                tip = w.pronunciationTip,
                wordId = w.wordId
            )
        }.distinctBy { normalizeHebrew(it.hebrewPlain) }
    }

    /**
     * Strips Unicode Hebrew niqqud/cantillation marks (U+0591..U+05C7), punctuation,
     * and extra whitespace so spoken ASR output compares fairly against Niqqud-annotated targets.
     */
    fun normalizeHebrew(input: String): String {
        val sb = StringBuilder(input.length)
        var lastWasSpace = true
        for (ch in input) {
            val code = ch.code
            when {
                // Hebrew cantillation & niqqud vowel points
                code in 0x0591..0x05C7 -> Unit
                // Standard Hebrew letters (alef..tav) or ASCII alphanumerics
                code in 0x05D0..0x05EA || ch.isLetterOrDigit() -> {
                    sb.append(ch.lowercaseChar())
                    lastWasSpace = false
                }
                else -> {
                    if (!lastWasSpace) {
                        sb.append(' ')
                        lastWasSpace = true
                    }
                }
            }
        }
        return sb.toString().trim()
    }

    /**
     * Converts Hebrew final-form letters (ם, ן, ץ, ף, ך) to base forms for phonetic tolerance.
     */
    fun canonicalizeSofitForms(word: String): String {
        return word.map { ch ->
            when (ch) {
                'ך' -> 'כ'
                'ם' -> 'מ'
                'ן' -> 'נ'
                'ף' -> 'פ'
                'ץ' -> 'צ'
                else -> ch
            }
        }.joinToString("")
    }

    fun tokenizeDisplayWords(targetPhrase: String): List<String> {
        return targetPhrase.trim()
            .split(Regex("\\s+"))
            .filter { token -> normalizeHebrew(token).isNotEmpty() }
    }

    fun compare(
        targetPhrase: String,
        spokenText: String,
        isFinal: Boolean
    ): LivePronunciationFeedback {
        val displayTokens = tokenizeDisplayWords(targetPhrase)
        val normalizedTargetFull = normalizeHebrew(targetPhrase)
        val normalizedSpokenFull = normalizeHebrew(spokenText)
        val spokenTokens = if (normalizedSpokenFull.isEmpty()) {
            emptyList()
        } else {
            normalizedSpokenFull.split(' ').filter { it.isNotEmpty() }
        }

        if (displayTokens.isEmpty()) {
            return LivePronunciationFeedback(isFinal = isFinal)
        }

        if (spokenTokens.isEmpty()) {
            val pendingWords = displayTokens.mapIndexed { idx, token ->
                PhraseWordFeedback(
                    index = idx,
                    displayWord = token,
                    normalizedTarget = normalizeHebrew(token),
                    status = if (isFinal) WordMatchStatus.MISSED else WordMatchStatus.PENDING
                )
            }
            return LivePronunciationFeedback(
                accuracyPercent = 0,
                matchedWordCount = 0,
                totalWordCount = displayTokens.size,
                wordFeedbacks = pendingWords,
                normalizedTarget = normalizedTargetFull,
                normalizedSpoken = "",
                rawSpokenText = spokenText,
                feedbackHeadline = if (isFinal) "No Hebrew speech detected" else "Listening for Hebrew...",
                feedbackTip = if (isFinal) {
                    "Speak closer to the microphone and try the phrase again."
                } else {
                    "Start speaking — words turn green as soon as they are recognized."
                },
                isFinal = isFinal,
                passed = false
            )
        }

        // Order-aware greedy matching over spoken tokens so partial utterances align naturally
        var searchStartIdx = 0
        val wordFeedbacks = displayTokens.mapIndexed { idx, displayToken ->
            val targetNorm = normalizeHebrew(displayToken)
            var bestScore = 0
            var bestSpoken: String? = null
            var bestSpokenIdx = -1

            // Search ahead from current cursor first, then check earlier tokens with slight penalty
            for (sIdx in spokenTokens.indices) {
                val candidate = spokenTokens[sIdx]
                val rawSim = computeWordSimilarityPercent(targetNorm, candidate)
                val orderAdjusted = if (sIdx >= searchStartIdx) rawSim else (rawSim - 8).coerceAtLeast(0)
                if (orderAdjusted > bestScore) {
                    bestScore = orderAdjusted
                    bestSpoken = candidate
                    bestSpokenIdx = sIdx
                }
            }

            if (bestSpokenIdx >= searchStartIdx && bestScore >= 60) {
                searchStartIdx = bestSpokenIdx + 1
            }

            val status = when {
                bestScore >= 88 -> WordMatchStatus.EXACT_MATCH
                bestScore >= 60 -> WordMatchStatus.CLOSE_MATCH
                isFinal -> WordMatchStatus.MISSED
                idx < spokenTokens.size -> WordMatchStatus.MISSED
                else -> WordMatchStatus.PENDING
            }

            PhraseWordFeedback(
                index = idx,
                displayWord = displayToken,
                normalizedTarget = targetNorm,
                matchedSpokenWord = bestSpoken,
                similarityScore = bestScore,
                status = status
            )
        }

        val wordScoreAverage = wordFeedbacks.map { it.similarityScore }.average()
        val phraseCharScore = computeWordSimilarityPercent(normalizedTargetFull, normalizedSpokenFull)

        // While speaking partial results, evaluate progress against words reached so far OR full phrase at finish
        val accuracyPercent = if (isFinal) {
            ((wordScoreAverage * 0.72) + (phraseCharScore * 0.28)).roundToInt().coerceIn(0, 100)
        } else {
            val evaluatedSlice = wordFeedbacks.take(max(spokenTokens.size, 1).coerceAtMost(wordFeedbacks.size))
            val partialAvg = evaluatedSlice.map { it.similarityScore }.average()
            max(partialAvg.roundToInt(), phraseCharScore).coerceIn(0, 100)
        }

        val matchedCount = wordFeedbacks.count {
            it.status == WordMatchStatus.EXACT_MATCH || it.status == WordMatchStatus.CLOSE_MATCH
        }
        val passed = isFinal && accuracyPercent >= 70

        val (headline, tip) = when {
            !isFinal && accuracyPercent >= 85 ->
                "Great match so far!" to "Keep going smoothly to finish the phrase."
            !isFinal && accuracyPercent >= 55 ->
                "Good Hebrew sounds detected" to "Articulate vowels clearly as you finish."
            !isFinal ->
                "Listening live..." to "Speak clearly at a steady pace."
            accuracyPercent >= 90 ->
                "מצוין! Native-level Hebrew match" to "Every syllable and word matched accurately."
            accuracyPercent >= 70 ->
                "כָּל הַכָּבוֹד! Strong pronunciation" to "Good clarity — listen once more to polish the final syllables."
            accuracyPercent >= 45 ->
                "Almost there — polish highlighted words" to buildMissedWordsTip(wordFeedbacks)
            else ->
                "Keep practicing — listen & repeat" to buildMissedWordsTip(wordFeedbacks)
        }

        return LivePronunciationFeedback(
            accuracyPercent = accuracyPercent,
            matchedWordCount = matchedCount,
            totalWordCount = displayTokens.size,
            wordFeedbacks = wordFeedbacks,
            normalizedTarget = normalizedTargetFull,
            normalizedSpoken = normalizedSpokenFull,
            rawSpokenText = spokenText,
            feedbackHeadline = headline,
            feedbackTip = tip,
            isFinal = isFinal,
            passed = passed
        )
    }

    private fun buildMissedWordsTip(feedbacks: List<PhraseWordFeedback>): String {
        val weak = feedbacks.filter { it.status == WordMatchStatus.MISSED || it.status == WordMatchStatus.CLOSE_MATCH }
        return if (weak.isEmpty()) {
            "Try speaking slightly slower and emphasize each Hebrew vowel."
        } else {
            val preview = weak.take(2).joinToString(", ") { it.displayWord }
            "Focus closely on: $preview — tap Listen to hear the cadence."
        }
    }

    fun computeWordSimilarityPercent(targetNorm: String, spokenNorm: String): Int {
        if (targetNorm.isEmpty() || spokenNorm.isEmpty()) return 0
        if (targetNorm == spokenNorm) return 100
        val canonTarget = canonicalizeSofitForms(targetNorm)
        val canonSpoken = canonicalizeSofitForms(spokenNorm)
        if (canonTarget == canonSpoken) return 96

        val dist = levenshteinDistance(canonTarget, canonSpoken)
        val maxLen = max(canonTarget.length, canonSpoken.length).coerceAtLeast(1)
        val ratio = (1.0 - dist.toDouble() / maxLen.toDouble()).coerceIn(0.0, 1.0)
        return (ratio * 100.0).roundToInt().coerceIn(0, 100)
    }

    private fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)

        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
