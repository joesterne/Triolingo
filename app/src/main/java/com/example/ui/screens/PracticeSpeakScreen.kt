package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.HebrewPronunciationActivity
import com.example.data.ai.PronunciationEvaluation
import com.example.data.ai.SyllableFeedback
import com.example.data.local.HebrewWordEntity
import com.example.data.remote.WordProgressDoc
import com.example.ui.components.HebrewRecorderButton
import com.example.ui.components.SpeakHebrewButton
import com.example.ui.state.LiveVoiceState
import com.example.ui.state.PracticePronunciationState
import com.example.ui.state.PronunciationAttempt
import com.example.ui.theme.FrankRuhlLibreFontFamily
import java.util.Locale
import kotlin.math.sin

@Composable
fun PracticeSpeakScreen(
    allWords: List<HebrewWordEntity>,
    wordProgressMap: Map<String, WordProgressDoc>,
    practiceState: PracticePronunciationState,
    liveVoiceState: LiveVoiceState,
    showNiqqud: Boolean,
    isAudioPlaying: Boolean,
    onSelectWord: (HebrewWordEntity) -> Unit,
    onSpeakHebrew: (String) -> Unit,
    onStartPracticeRecording: () -> Unit,
    onStopPracticeRecording: (String?) -> Unit,
    onStartLiveCall: (String) -> Unit,
    onEndLiveCall: () -> Unit,
    modifier: Modifier = Modifier,
    onNextWord: () -> Unit = {},
    onPreviousWord: () -> Unit = {},
    onReplayUserRecording: () -> Unit = {},
    onPronunciationActivityResult: (wordId: String?, targetHebrew: String, accuracyScore: Int, passed: Boolean) -> Unit = { _, _, _, _ -> }
) {
    val context = LocalContext.current
    val activeWord = practiceState.selectedWord ?: allWords.firstOrNull()
    var searchQuery by remember { mutableStateOf("") }
    var selectedScenario by remember { mutableStateOf("Ordering Coffee in Tel Aviv") }
    var micPermissionError by remember { mutableStateOf<String?>(null) }

    val scenarios = remember {
        listOf(
            "Ordering Coffee in Tel Aviv",
            "Meeting New Friends",
            "Asking for Directions"
        )
    }

    val liveMicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionError = null
            onStartLiveCall(selectedScenario)
        } else {
            micPermissionError = "Microphone permission is required for Live Hebrew voice calls."
        }
    }

    val speechActivityLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data ?: return@rememberLauncherForActivityResult
            val score = data.getIntExtra(HebrewPronunciationActivity.EXTRA_ACCURACY_SCORE, 0)
            val passed = data.getBooleanExtra(HebrewPronunciationActivity.EXTRA_PASSED, false)
            val targetHebrew = data.getStringExtra(HebrewPronunciationActivity.EXTRA_TARGET_HEBREW).orEmpty()
            val wordId = data.getStringExtra(HebrewPronunciationActivity.EXTRA_WORD_ID)
            onPronunciationActivityResult(wordId, targetHebrew, score, passed)
        }
    }

    val filteredWords = remember(allWords, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allWords
        else allWords.filter {
            it.english.lowercase().contains(q) ||
                it.transliteration.lowercase().contains(q) ||
                it.hebrewPlain.contains(q) ||
                it.hebrewWithNiqqud.contains(q)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .testTag("practice_speak_screen"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Primary Feature: Hebrew Microphone Pronunciation & Firebase AI Real-Time Feedback Studio
            if (activeWord != null) {
                item {
                    PronunciationStudioCard(
                        activeWord = activeWord,
                        wordIndex = allWords.indexOfFirst { it.wordId == activeWord.wordId }.coerceAtLeast(0),
                        totalWords = allWords.size,
                        showNiqqud = showNiqqud,
                        isAudioPlaying = isAudioPlaying,
                        practiceState = practiceState,
                        onSpeakHebrew = onSpeakHebrew,
                        onStartPracticeRecording = onStartPracticeRecording,
                        onStopPracticeRecording = onStopPracticeRecording,
                        onPreviousWord = onPreviousWord,
                        onNextWord = onNextWord,
                        onRandomWord = {
                            if (allWords.size > 1) {
                                val candidates = allWords.filter { it.wordId != activeWord.wordId }
                                candidates.randomOrNull()?.let(onSelectWord)
                            }
                        },
                        onReplayUserRecording = onReplayUserRecording
                    )
                }
            }

            // 1B. Dedicated Real-Time Phrase Speech Comparison Activity
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = "Real-time phrase comparison",
                                        tint = MaterialTheme.colorScheme.onSecondary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Live Phrase Pronunciation Lab",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Dedicated activity comparing your live microphone speech word-by-word against Hebrew phrases.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val intent = if (activeWord != null && activeWord.exampleHebrewNiqqud.isNotBlank()) {
                                    HebrewPronunciationActivity.createIntent(
                                        context = context,
                                        hebrewWithNiqqud = activeWord.exampleHebrewNiqqud,
                                        hebrewPlain = activeWord.exampleHebrewPlain,
                                        transliteration = activeWord.exampleTransliteration,
                                        english = activeWord.exampleEnglish,
                                        wordId = activeWord.wordId
                                    )
                                } else {
                                    android.content.Intent(context, HebrewPronunciationActivity::class.java)
                                }
                                speechActivityLauncher.launch(intent)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("open_speech_studio_activity_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Real-Time Phrase Check")
                        }
                    }
                }
            }

            // 2. Live Voice Conversation Card (Gemini Live API)
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.GraphicEq,
                                        contentDescription = "Live voice conversation",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Live Hebrew Voice Call",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Real-time spoken dialogue with Morah Tamar",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            scenarios.forEach { scenario ->
                                FilterChip(
                                    selected = selectedScenario == scenario,
                                    onClick = { selectedScenario = scenario },
                                    enabled = liveVoiceState is LiveVoiceState.Idle || liveVoiceState is LiveVoiceState.Error,
                                    label = { Text(scenario) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        when (liveVoiceState) {
                            is LiveVoiceState.Idle -> {
                                Button(
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            micPermissionError = null
                                            onStartLiveCall(selectedScenario)
                                        } else {
                                            liveMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("start_live_call_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Call,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Start Live Voice Session")
                                }
                            }

                            is LiveVoiceState.Connecting -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Connecting live Hebrew audio...",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            is LiveVoiceState.Active -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    liveVoiceState.transcript.takeLast(4).forEach { turn ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (turn.isUser) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = turn.speaker,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = turn.text,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = onEndLiveCall,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("end_live_call_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CallEnd,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("End Live Call")
                                    }
                                }
                            }

                            is LiveVoiceState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = liveVoiceState.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = { onStartLiveCall(selectedScenario) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Retry Live Call")
                                }
                            }
                        }

                        if (micPermissionError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = micPermissionError ?: "",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // 3. Offline Vocabulary & Phrase Deck to select words for Pronunciation Practice
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Select a Hebrew Word to Practice (${allWords.size} words)",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search Hebrew, transliteration, or English") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("practice_word_search_input")
                    )
                }
            }

            items(filteredWords, key = { it.wordId }) { word ->
                val wp = wordProgressMap[word.wordId]
                val isSelected = activeWord?.wordId == word.wordId
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectWord(word) }
                        .testTag("vocab_item_${word.wordId}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = word.displayHebrew(showNiqqud),
                                    fontFamily = FrankRuhlLibreFontFamily,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = word.transliteration,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = word.english,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (wp != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Reviewed ${wp.reviewCount}x • Best accent ${wp.pronunciationBestScore}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (wp.mastered) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { onSpeakHebrew(word.hebrewWithNiqqud) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Listen to ${word.english}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun PronunciationStudioCard(
    activeWord: HebrewWordEntity,
    wordIndex: Int,
    totalWords: Int,
    showNiqqud: Boolean,
    isAudioPlaying: Boolean,
    practiceState: PracticePronunciationState,
    onSpeakHebrew: (String) -> Unit,
    onStartPracticeRecording: () -> Unit,
    onStopPracticeRecording: (String?) -> Unit,
    onPreviousWord: () -> Unit,
    onNextWord: () -> Unit,
    onRandomWord: () -> Unit,
    onReplayUserRecording: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pronunciation_studio_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Word Navigation Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onPreviousWord,
                    enabled = !practiceState.isRecording && !practiceState.isEvaluating,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("prev_practice_word_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Previous Hebrew word",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "AI PRONUNCIATION STUDIO",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (totalWords > 0) {
                        Text(
                            text = "Word ${wordIndex + 1} of $totalWords • ${activeWord.partOfSpeech}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRandomWord,
                        enabled = !practiceState.isRecording && !practiceState.isEvaluating,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("random_practice_word_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Random Hebrew word",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(
                        onClick = onNextWord,
                        enabled = !practiceState.isRecording && !practiceState.isEvaluating,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("next_practice_word_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next Hebrew word",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Target Hebrew Word Display
            Text(
                text = activeWord.displayHebrew(showNiqqud),
                fontFamily = FrankRuhlLibreFontFamily,
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("target_hebrew_word_text")
            )
            Text(
                text = "${activeWord.transliteration} • ${activeWord.english}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Text(
                text = activeWord.pronunciationTip,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            // Usage Example Pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeWord.displayExample(showNiqqud),
                            fontFamily = FrankRuhlLibreFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${activeWord.exampleTransliteration} — \"${activeWord.exampleEnglish}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onSpeakHebrew(activeWord.exampleHebrewNiqqud) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Hear example sentence",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Audio Comparison Controls: Native Reference vs. User Recording
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpeakHebrewButton(
                    onClick = { onSpeakHebrew(activeWord.hebrewWithNiqqud) },
                    isPlaying = isAudioPlaying,
                    label = "Hear Native"
                )

                if (practiceState.hasRecordedAudio) {
                    OutlinedButton(
                        onClick = onReplayUserRecording,
                        enabled = !practiceState.isRecording && !practiceState.isPlayingUserRecording,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("replay_user_recording_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Replay your recorded pronunciation",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (practiceState.isPlayingUserRecording) "Playing Yours..." else "Replay My Voice"
                        )
                    }
                }
            }

            // Live Microphone Recorder Button
            HebrewRecorderButton(
                isRecording = practiceState.isRecording,
                isEvaluating = practiceState.isEvaluating,
                onStartRecording = onStartPracticeRecording,
                onStopRecording = onStopPracticeRecording
            )

            // Real-Time Microphone Waveform & Timer while recording
            AnimatedVisibility(visible = practiceState.isRecording) {
                LiveMicrophoneWaveform(
                    amplitude = practiceState.liveAmplitude,
                    durationMs = practiceState.recordingDurationMs
                )
            }

            // Real-Time Streaming Feedback Banner from Firebase AI SDK
            AnimatedVisibility(
                visible = practiceState.isEvaluating || practiceState.streamingFeedback.isNotBlank()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("streaming_ai_feedback_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Firebase AI Live Coach",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (practiceState.isEvaluating) {
                                    "Firebase AI Real-Time Coach (Analyzing audio...)"
                                } else {
                                    "Firebase AI Coach Summary"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = practiceState.streamingFeedback.ifBlank {
                                "Listening to your Hebrew vowels, gutturals, and syllable stress..."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("streaming_ai_feedback_text")
                        )
                    }
                }
            }

            // Structured Accuracy Breakdown Card from Firebase AI SDK
            practiceState.evaluation?.let { eval ->
                PronunciationFeedbackBreakdownCard(
                    evaluation = eval,
                    targetHebrew = activeWord.displayHebrew(showNiqqud),
                    targetTransliteration = activeWord.transliteration,
                    onTryAgain = onStartPracticeRecording,
                    onNextWord = onNextWord
                )
            }

            // Recent Session Attempts Strip
            if (practiceState.attemptHistory.isNotEmpty()) {
                RecentPronunciationAttemptsStrip(attempts = practiceState.attemptHistory)
            }

            // Transparent Error Propagation
            practiceState.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pronunciation_error_banner")
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveMicrophoneWaveform(
    amplitude: Float,
    durationMs: Long
) {
    val barCount = 18
    val seconds = durationMs / 1000.0
    val formattedDuration = String.format(Locale.US, "%.1fs", seconds)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_microphone_waveform")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recording Microphone Audio (16kHz PCM)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = formattedDuration,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (index in 0 until barCount) {
                    val waveFactor = (0.35f + 0.65f * kotlin.math.abs(sin((index * 0.55f + seconds * 6.0).toFloat())))
                    val targetFraction = (0.18f + amplitude.coerceIn(0.08f, 1f) * waveFactor).coerceIn(0.15f, 1f)
                    val animatedFraction by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = tween(durationMillis = 90),
                        label = "wave_bar_$index"
                    )
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height((34 * animatedFraction).dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.error)
                    )
                }
            }
        }
    }
}

@Composable
private fun PronunciationFeedbackBreakdownCard(
    evaluation: PronunciationEvaluation,
    targetHebrew: String,
    targetTransliteration: String,
    onTryAgain: () -> Unit,
    onNextWord: () -> Unit
) {
    val containerColor = if (evaluation.passed) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
    }
    val accentColor = if (evaluation.passed) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.tertiary
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pronunciation_feedback_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Row: Overall Accuracy Score & Pass Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Accent Accuracy: ${evaluation.score}%",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("pronunciation_accuracy_score")
                    )
                    Text(
                        text = if (evaluation.passed) {
                            "Great Hebrew pronunciation! Ready for the next word."
                        } else {
                            "Close! Focus on the tip below and try speaking once more."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (evaluation.passed) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = if (evaluation.passed) "Accurate" else "Keep Practicing",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (evaluation.passed) {
                                MaterialTheme.colorScheme.onSecondary
                            } else {
                                MaterialTheme.colorScheme.onTertiary
                            }
                        )
                    }
                }
            }

            // Sub-Metric Bars: Vowel Clarity, Consonants & Gutturals, Syllable Stress
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccuracySubMetricBar(
                    label = "Vowel Clarity (Niqqud)",
                    score = evaluation.vowelAccuracy
                )
                AccuracySubMetricBar(
                    label = "Consonants & Gutturals (ח/ע/ר/צ)",
                    score = evaluation.consonantAccuracy
                )
                AccuracySubMetricBar(
                    label = "Syllable Stress (Milra / Milel)",
                    score = evaluation.stressAccuracy
                )
            }

            // Heard vs Target Comparison
            if (evaluation.heardHebrew.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Target",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$targetHebrew ($targetTransliteration)",
                                fontFamily = FrankRuhlLibreFontFamily,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Recognized by AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = buildString {
                                    append(evaluation.heardHebrew)
                                    if (evaluation.heardTransliteration.isNotBlank()) {
                                        append(" (${evaluation.heardTransliteration})")
                                    }
                                },
                                fontFamily = FrankRuhlLibreFontFamily,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Syllable-by-Syllable Breakdown
            if (evaluation.syllableBreakdown.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Syllable Breakdown",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        evaluation.syllableBreakdown.forEach { item ->
                            SyllableBreakdownChip(item = item)
                        }
                    }
                }
            }

            // Strengths & Actionable Improvement Tip
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Strength: ${evaluation.accurateSounds}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Coaching Tip: ${evaluation.improvementTip}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Action Buttons: Practice Again or Next Word
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onTryAgain,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("retry_pronunciation_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Speak Again")
                }

                Button(
                    onClick = onNextWord,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("next_word_after_eval_button")
                ) {
                    Text("Next Word")
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AccuracySubMetricBar(
    label: String,
    score: Int
) {
    val clamped = score.coerceIn(0, 100)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$clamped%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        LinearProgressIndicator(
            progress = { clamped / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50)),
            color = if (clamped >= 70) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.primary
            },
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun SyllableBreakdownChip(item: SyllableFeedback) {
    val isAccurate = item.status.equals("ACCURATE", ignoreCase = true)
    val chipColor = if (isAccurate) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = chipColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (isAccurate) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.syllable,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (item.note.isNotBlank()) {
                Text(
                    text = item.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RecentPronunciationAttemptsStrip(
    attempts: List<PronunciationAttempt>
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Recent Session Attempts",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            attempts.forEach { att ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (att.passed) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = att.hebrewWord,
                            fontFamily = FrankRuhlLibreFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${att.score}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (att.passed) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            }
                        )
                    }
                }
            }
        }
    }
}
