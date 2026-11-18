@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiTutorService
import com.example.data.ai.TutorPersona
import com.example.ui.state.ChatMessage
import com.example.ui.state.LiveTranscriptTurn
import com.example.ui.state.LiveVoiceState
import com.example.ui.state.TutorChatState
import com.google.firebase.ai.Chat
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.Transcription
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "AiStudioViewModel"

class AiStudioViewModel(
    private val geminiService: GeminiTutorService
) : ViewModel() {

    private var activeChat: Chat = geminiService.createTutorChat(TutorPersona.WARM_TUTOR)
    private var liveSession: LiveSession? = null

    private val _chatState = MutableStateFlow(
        TutorChatState(
            persona = TutorPersona.WARM_TUTOR,
            messages = listOf(
                ChatMessage(
                    id = "welcome_1",
                    isUser = false,
                    text = "שָׁלוֹם! (Shalom!) I'm Morah Tamar, your Hebrew tutor. Ask me about any word, root (shoresh), Tel Aviv café phrases, or start a mini roleplay!"
                )
            )
        )
    )
    val chatState: StateFlow<TutorChatState> = _chatState.asStateFlow()

    private val _liveState = MutableStateFlow<LiveVoiceState>(LiveVoiceState.Idle)
    val liveState: StateFlow<LiveVoiceState> = _liveState.asStateFlow()

    fun switchPersona(persona: TutorPersona) {
        if (_chatState.value.persona == persona) return
        activeChat = geminiService.createTutorChat(persona)
        val greeting = when (persona) {
            TutorPersona.WARM_TUTOR ->
                "שָׁלוֹם! (Shalom!) Ready to practice Hebrew step by step with Niqqud and pronunciation tips."
            TutorPersona.TEL_AVIV_LOCAL ->
                "הֵיי! מַה נִּשְׁמָע? (Hey! Ma nishma? — Hey, what's up?) Let's grab a virtual coffee in Tel Aviv. How would you order?"
            TutorPersona.GRAMMAR_COACH ->
                "שָׁלוֹם! Ask me any Hebrew verb or noun and I'll break down its 3-letter root (שֹׁרֶשׁ) and pattern."
        }
        _chatState.value = TutorChatState(
            persona = persona,
            messages = listOf(
                ChatMessage(
                    id = "persona_${System.currentTimeMillis()}",
                    isUser = false,
                    text = greeting
                )
            )
        )
    }

    fun sendChatMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _chatState.value.isStreaming) return

        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = text
        )
        val botId = "b_${System.currentTimeMillis() + 1}"
        val placeholderBot = ChatMessage(
            id = botId,
            isUser = false,
            text = "",
            isStreaming = true
        )

        _chatState.update {
            it.copy(
                messages = it.messages + userMsg + placeholderBot,
                isStreaming = true,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            val sb = StringBuilder()
            try {
                withTimeout(60_000L) {
                    geminiService.streamChatReply(activeChat, text).collect { chunk ->
                        sb.append(chunk)
                        val updatedText = sb.toString()
                        _chatState.update { state ->
                            state.copy(
                                messages = state.messages.map { msg ->
                                    if (msg.id == botId) msg.copy(text = updatedText) else msg
                                }
                            )
                        }
                    }
                }
                val finalText = sb.toString().ifBlank { "Let's try that again — could you rephrase?" }
                _chatState.update { state ->
                    state.copy(
                        isStreaming = false,
                        messages = state.messages.map { msg ->
                            if (msg.id == botId) msg.copy(text = finalText, isStreaming = false) else msg
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor chat streaming failed", e)
                _chatState.update { state ->
                    state.copy(
                        isStreaming = false,
                        errorMessage = e.localizedMessage ?: "Tutor response failed.",
                        messages = state.messages.filterNot { it.id == botId && it.text.isBlank() }
                    )
                }
            }
        }
    }

    fun startLiveConversation(scenario: String) {
        if (_liveState.value is LiveVoiceState.Connecting || _liveState.value is LiveVoiceState.Active) {
            return
        }
        viewModelScope.launch {
            _liveState.value = LiveVoiceState.Connecting(scenario)
            try {
                val session = geminiService.connectLiveSession(scenario)
                liveSession = session
                _liveState.value = LiveVoiceState.Active(
                    scenario = scenario,
                    transcript = listOf(
                        LiveTranscriptTurn(
                            id = "sys_0",
                            speaker = "Morah Tamar",
                            text = "Live session connected for \"$scenario\". Say \"Shalom\" to begin!",
                            isUser = false
                        )
                    )
                )
                session.startAudioConversation(
                    null,
                    { input: Transcription?, output: Transcription? ->
                        handleLiveTranscription(input, output)
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live API session failed", e)
                endLiveConversation(keepError = e.localizedMessage ?: "Could not start Live Voice session.")
            }
        }
    }

    private fun handleLiveTranscription(input: Transcription?, output: Transcription?) {
        val current = _liveState.value
        if (current !is LiveVoiceState.Active) return

        val inText = input?.text?.trim().orEmpty()
        val outText = output?.text?.trim().orEmpty()
        if (inText.isEmpty() && outText.isEmpty()) return

        _liveState.update { state ->
            if (state !is LiveVoiceState.Active) return@update state
            val updated = state.transcript.toMutableList()
            if (inText.isNotEmpty()) {
                updated.add(
                    LiveTranscriptTurn(
                        id = "in_${System.nanoTime()}",
                        speaker = "You",
                        text = inText,
                        isUser = true
                    )
                )
            }
            if (outText.isNotEmpty()) {
                updated.add(
                    LiveTranscriptTurn(
                        id = "out_${System.nanoTime()}",
                        speaker = "Morah Tamar",
                        text = outText,
                        isUser = false
                    )
                )
            }
            state.copy(transcript = updated.takeLast(30))
        }
    }

    fun endLiveConversation(keepError: String? = null) {
        val session = liveSession
        liveSession = null
        viewModelScope.launch {
            try {
                session?.stopAudioConversation()
            } catch (_: Exception) {
            }
            try {
                session?.close()
            } catch (_: Exception) {
            }
        }
        _liveState.value = if (keepError != null) {
            LiveVoiceState.Error(keepError)
        } else {
            LiveVoiceState.Idle
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            liveSession?.stopAudioConversation()
        } catch (_: Exception) {
        }
        liveSession = null
    }
}
