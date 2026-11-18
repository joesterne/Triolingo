@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream

private const val TAG = "GeminiTutorService"

data class SyllableFeedback(
    val syllable: String,
    val status: String,
    val note: String
)

data class PronunciationEvaluation(
    val score: Int,
    val heardHebrew: String,
    val accurateSounds: String,
    val improvementTip: String,
    val passed: Boolean,
    val heardTransliteration: String = "",
    val vowelAccuracy: Int = score,
    val consonantAccuracy: Int = score,
    val stressAccuracy: Int = score,
    val syllableBreakdown: List<SyllableFeedback> = emptyList()
)

enum class TutorPersona(
    val title: String,
    val subtitle: String,
    val systemPrompt: String
) {
    WARM_TUTOR(
        title = "Morah Tamar (Tutor)",
        subtitle = "Patient bilingual coaching with Niqqud & transliteration",
        systemPrompt = """
            You are Morah Tamar, a warm, encouraging Hebrew language tutor in IvritQuest.
            Always respond clearly in English with Hebrew examples written BOTH with Niqqud and transliteration in parentheses.
            Focus on practical spoken Israeli Hebrew, root patterns (shorashim), and pronunciation tips.
            Keep answers concise, friendly, and interactive, ending with a short practice question when helpful.
        """.trimIndent()
    ),
    TEL_AVIV_LOCAL(
        title = "Noam (Tel Aviv Local)",
        subtitle = "Natural café & street Hebrew conversation",
        systemPrompt = """
            You are Noam, a friendly Tel Aviv local chatting at a Dizengoff café.
            Speak primarily in simple, everyday Israeli Hebrew (with Niqqud and short English translation underneath) so the learner can practice real conversations.
            Gently correct mistakes with encouraging tips.
        """.trimIndent()
    ),
    GRAMMAR_COACH(
        title = "Root & Grammar Coach",
        subtitle = "Deep breakdown of shoresh roots, gender & binyanim",
        systemPrompt = """
            You are a clear, structured Hebrew Grammar & Shoresh Coach.
            Explain 3-letter Hebrew roots (שורשים), masculine/feminine forms, prefixes (ב/ל/ה/מ), and verb patterns concisely with bullet points and examples with Niqqud.
        """.trimIndent()
    )
}

class GeminiTutorService {

    private val generalTutorModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.8-flash"
        )
    }

    private val fastLiteModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.4f
                maxOutputTokens = 220
            }
        )
    }

    private val pronunciationEvalModel by lazy {
        val syllableSchema = Schema.obj(
            properties = mapOf(
                "syllable" to Schema.string(description = "Syllable in transliteration and Hebrew"),
                "status" to Schema.enumeration(
                    values = listOf("ACCURATE", "APPROXIMATE", "NEEDS_WORK"),
                    description = "Accuracy status for this syllable"
                ),
                "note" to Schema.string(description = "Brief phonetic feedback for this syllable")
            )
        )
        val evalSchema = Schema.obj(
            properties = mapOf(
                "score" to Schema.integer(description = "Overall pronunciation accuracy score from 0 to 100"),
                "heardHebrew" to Schema.string(description = "Best Hebrew transcription of what the speaker said"),
                "heardTransliteration" to Schema.string(description = "Phonetic transliteration of how the speaker sounded"),
                "vowelAccuracy" to Schema.integer(description = "Hebrew vowel clarity score from 0 to 100"),
                "consonantAccuracy" to Schema.integer(description = "Hebrew consonant and guttural clarity score from 0 to 100"),
                "stressAccuracy" to Schema.integer(description = "Syllable stress placement score from 0 to 100"),
                "accurateSounds" to Schema.string(description = "Short praise of sounds pronounced well"),
                "improvementTip" to Schema.string(description = "Specific actionable tip on Hebrew vowels, stress, or gutturals"),
                "passed" to Schema.boolean(description = "True if score >= 65"),
                "syllableBreakdown" to Schema.array(
                    items = syllableSchema,
                    description = "Syllable-by-syllable accuracy breakdown of the target Hebrew word"
                )
            ),
            optionalProperties = listOf(
                "heardTransliteration",
                "vowelAccuracy",
                "consonantAccuracy",
                "stressAccuracy",
                "syllableBreakdown"
            )
        )
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = evalSchema
                temperature = 0.2f
            }
        )
    }

    /**
     * Synthesizes natural Hebrew speech using Gemini TTS (gemini-3.8-flash-tts, with
     * fallback to gemini-3.1-flash-tts-preview if needed) and returns 24kHz 16-bit PCM bytes.
     */
    suspend fun synthesizeHebrewSpeech(hebrewText: String): ByteArray {
        val ttsPrompt = "Speak only the following Hebrew phrase naturally and clearly at a learner-friendly pace: $hebrewText"
        val modelsToTry = listOf("gemini-3.8-flash-tts", "gemini-3.1-flash-tts-preview")
        var lastError: Exception? = null

        for (modelId in modelsToTry) {
            try {
                val config = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(voice = Voice("Kore"))
                }
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel(modelName = modelId, generationConfig = config)
                val pcmOut = ByteArrayOutputStream()
                withTimeout(30_000L) {
                    model.generateContentStream(ttsPrompt).collect { chunk ->
                        val parts = chunk.candidates.firstOrNull()?.content?.parts.orEmpty()
                        for (part in parts) {
                            if (part is InlineDataPart) {
                                pcmOut.write(part.inlineData)
                            }
                        }
                    }
                }
                val bytes = pcmOut.toByteArray()
                if (bytes.isNotEmpty()) return bytes
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "TTS call failed for model $modelId: ${e.message}")
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("TTS returned empty audio")
    }

    /**
     * Low-latency mnemonic & root hint using gemini-3.5-flash-lite.
     */
    suspend fun fetchQuickWordHint(hebrew: String, transliteration: String, english: String): String {
        val prompt = """
            Give a 2-sentence ultra-crisp Hebrew learning tip for "$hebrew" ($transliteration = "$english").
            Include: (1) its 3-letter root (shoresh) or literal origin if relevant, and (2) a memorable sound mnemonic.
        """.trimIndent()
        val response = withTimeout(30_000L) {
            fastLiteModel.generateContent(prompt)
        }
        return response.text?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Practice saying \"$transliteration\" slowly while emphasizing the stressed syllable."
    }

    /**
     * Streams real-time spoken pronunciation coaching from Firebase.ai (gemini-3.8-flash)
     * immediately as tokens arrive so the learner receives low-latency feedback.
     */
    fun streamPronunciationCoaching(
        wavBytes: ByteArray,
        targetHebrew: String,
        transliteration: String,
        english: String,
        recognizedTranscript: String?
    ): Flow<String> {
        val promptText = buildString {
            append("You are Morah Tamar, a real-time Israeli Hebrew pronunciation coach. ")
            append("Listen to the learner's recording attempting to say \"$targetHebrew\" ($transliteration, meaning \"$english\"). ")
            if (!recognizedTranscript.isNullOrBlank()) {
                append("On-device recognizer heard: \"$recognizedTranscript\". ")
            }
            append("Give a warm, immediate 2-sentence real-time coaching response on their vowel clarity, guttural/consonant sound, and syllable stress.")
        }
        return generalTutorModel.generateContentStream(
            content {
                inlineData(wavBytes, "audio/wav")
                text(promptText)
            }
        ).map { chunk -> chunk.text.orEmpty() }
    }

    /**
     * Evaluates spoken Hebrew audio WAV bytes + optional on-device SpeechRecognizer transcript
     * using structured JSON output via Firebase.ai.
     */
    suspend fun evaluatePronunciation(
        wavBytes: ByteArray,
        targetHebrew: String,
        transliteration: String,
        english: String,
        recognizedTranscript: String?
    ): PronunciationEvaluation {
        val promptText = buildString {
            append("You are an expert Hebrew pronunciation coach. ")
            append("The learner tried to say the Hebrew target \"$targetHebrew\" ")
            append("(transliteration: \"$transliteration\", meaning: \"$english\"). ")
            if (!recognizedTranscript.isNullOrBlank()) {
                append("Device speech recognition transcribed: \"$recognizedTranscript\". ")
            }
            append("Listen carefully to the attached audio recording. ")
            append("Evaluate overall accuracy (0-100), vowel clarity (0-100), consonant/guttural precision (0-100), and syllable stress (0-100), plus a syllable-by-syllable breakdown. ")
            append("If the audio is silent or unrelated speech, give a low score and politely ask them to try again.")
        }

        val response = withTimeout(60_000L) {
            pronunciationEvalModel.generateContent(
                content {
                    inlineData(wavBytes, "audio/wav")
                    text(promptText)
                }
            )
        }
        val rawJson = response.text ?: throw IllegalStateException("Empty pronunciation evaluation response.")
        val obj = JSONObject(rawJson)
        val score = obj.optInt("score", 0).coerceIn(0, 100)
        val vowelAcc = obj.optInt("vowelAccuracy", score).coerceIn(0, 100)
        val consonantAcc = obj.optInt("consonantAccuracy", score).coerceIn(0, 100)
        val stressAcc = obj.optInt("stressAccuracy", score).coerceIn(0, 100)

        val syllables = buildList {
            val arr = obj.optJSONArray("syllableBreakdown")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val syl = item.optString("syllable").trim()
                    if (syl.isNotEmpty()) {
                        add(
                            SyllableFeedback(
                                syllable = syl,
                                status = item.optString("status", "ACCURATE"),
                                note = item.optString("note", "")
                            )
                        )
                    }
                }
            }
        }

        return PronunciationEvaluation(
            score = score,
            heardHebrew = obj.optString("heardHebrew", recognizedTranscript.orEmpty()),
            accurateSounds = obj.optString("accurateSounds", "Good effort!"),
            improvementTip = obj.optString("improvementTip", "Listen once more to the stress and repeat."),
            passed = obj.optBoolean("passed", score >= 65),
            heardTransliteration = obj.optString("heardTransliteration", transliteration),
            vowelAccuracy = vowelAcc,
            consonantAccuracy = consonantAcc,
            stressAccuracy = stressAcc,
            syllableBreakdown = syllables
        )
    }

    /**
     * Starts a multi-turn Hebrew tutor chat session with persona system instruction.
     */
    fun createTutorChat(persona: TutorPersona, priorHistory: List<Content> = emptyList()): Chat {
        val chatModel = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content { text(persona.systemPrompt) }
        )
        return chatModel.startChat(history = priorHistory)
    }

    fun streamChatReply(chat: Chat, message: String): Flow<String> {
        return chat.sendMessageStream(message).map { chunk -> chunk.text.orEmpty() }
    }

    /**
     * Connects a Gemini Live API bidirectional audio session (gemini-3.8-live, with
     * fallback to gemini-3.1-flash-live-preview if unavailable on backend).
     */
    suspend fun connectLiveSession(scenarioTitle: String): LiveSession {
        val sysInstruction = content {
            text(
                """
                You are Morah Tamar, a warm Hebrew speaking partner on a live voice call for the scenario: "$scenarioTitle".
                Speak clearly in beginner-friendly Israeli Hebrew sentences, followed by a brief English translation or gentle coaching tip so the learner can follow and respond out loud.
                Keep turns short (1-2 sentences) so it feels like a real back-and-forth conversation!
                """.trimIndent()
            )
        }
        val liveConfig = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            inputAudioTranscription = AudioTranscriptionConfig()
            outputAudioTranscription = AudioTranscriptionConfig()
        }

        val modelsToTry = listOf("gemini-3.8-live", "gemini-3.1-flash-live-preview")
        var lastError: Exception? = null
        for (modelId in modelsToTry) {
            try {
                val liveModel = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                    modelName = modelId,
                    generationConfig = liveConfig,
                    systemInstruction = sysInstruction
                )
                return withTimeout(30_000L) {
                    liveModel.connect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Live API connect failed for $modelId: ${e.message}")
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to connect Live API session.")
    }
}
