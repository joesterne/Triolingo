package com.example.ui.state

import com.example.data.ai.PronunciationEvaluation
import com.example.data.ai.TutorPersona
import com.example.data.local.HebrewLessonEntity
import com.example.data.local.HebrewWordEntity

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ExerciseType(val badge: String) {
    MEANING_PICK("Tap the meaning"),
    LISTEN_AND_PICK("Listen & choose"),
    HEBREW_SCRIPT_PICK("Choose the Hebrew"),
    SPEAK_PRONOUNCE("Speak to verify accent")
}

data class LessonExercise(
    val id: String,
    val type: ExerciseType,
    val targetWord: HebrewWordEntity,
    val options: List<HebrewWordEntity> = emptyList(),
    val promptText: String
)

data class LessonSessionState(
    val lesson: HebrewLessonEntity,
    val exercises: List<LessonExercise>,
    val currentIndex: Int = 0,
    val heartsRemaining: Int = 5,
    val correctCount: Int = 0,
    val selectedWordId: String? = null,
    val answerChecked: Boolean = false,
    val lastAnswerCorrect: Boolean = false,
    val pronunciationEval: PronunciationEvaluation? = null,
    val isEvaluatingSpeech: Boolean = false,
    val quickHintText: String? = null,
    val isLoadingHint: Boolean = false,
    val isCompleted: Boolean = false,
    val xpEarned: Int = 0
) {
    val currentExercise: LessonExercise?
        get() = exercises.getOrNull(currentIndex)
}

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

data class LiveTranscriptTurn(
    val id: String,
    val speaker: String,
    val text: String,
    val isUser: Boolean
)

sealed interface LiveVoiceState {
    data object Idle : LiveVoiceState
    data class Connecting(val scenario: String) : LiveVoiceState
    data class Active(
        val scenario: String,
        val transcript: List<LiveTranscriptTurn>
    ) : LiveVoiceState
    data class Error(val message: String) : LiveVoiceState
}

data class PronunciationAttempt(
    val id: String,
    val wordId: String,
    val hebrewWord: String,
    val transliteration: String,
    val score: Int,
    val passed: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

data class PracticePronunciationState(
    val selectedWord: HebrewWordEntity? = null,
    val isRecording: Boolean = false,
    val isEvaluating: Boolean = false,
    val liveAmplitude: Float = 0f,
    val recordingDurationMs: Long = 0L,
    val recognizedTranscript: String? = null,
    val streamingFeedback: String = "",
    val evaluation: PronunciationEvaluation? = null,
    val hasRecordedAudio: Boolean = false,
    val isPlayingUserRecording: Boolean = false,
    val attemptHistory: List<PronunciationAttempt> = emptyList(),
    val errorMessage: String? = null
)

data class TutorChatState(
    val persona: TutorPersona = TutorPersona.WARM_TUTOR,
    val messages: List<ChatMessage> = emptyList(),
    val isStreaming: Boolean = false,
    val errorMessage: String? = null
)
