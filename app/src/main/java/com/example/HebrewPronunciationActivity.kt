package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.AudioRecorderHelper
import com.example.data.ai.GeminiTutorService
import com.example.data.ai.HebrewAudioPlayer
import com.example.data.local.StudyPreferences
import com.example.data.local.ThemePreferencesRepository
import com.example.speech.HebrewPhraseComparator
import com.example.speech.LivePronunciationFeedback
import com.example.speech.PhraseWordFeedback
import com.example.speech.PracticeHebrewPhrase
import com.example.speech.WordMatchStatus
import com.example.ui.theme.FrankRuhlLibreFontFamily
import com.example.ui.theme.IvritQuestTheme
import com.example.ui.theme.isAppInDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "HebrewPronunciationAct"

class HebrewPronunciationActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val extraHebrew = intent.getStringExtra(EXTRA_TARGET_HEBREW).orEmpty()
        val extraPlain = intent.getStringExtra(EXTRA_TARGET_PLAIN).orEmpty()
        val extraTranslit = intent.getStringExtra(EXTRA_TARGET_TRANSLITERATION).orEmpty()
        val extraEnglish = intent.getStringExtra(EXTRA_TARGET_ENGLISH).orEmpty()
        val extraWordId = intent.getStringExtra(EXTRA_WORD_ID)

        val initialCustomPhrase = if (extraHebrew.isNotBlank() || extraPlain.isNotBlank()) {
            PracticeHebrewPhrase(
                id = "intent_${extraWordId ?: "custom"}",
                hebrewWithNiqqud = extraHebrew.ifBlank { extraPlain },
                hebrewPlain = extraPlain.ifBlank { HebrewPhraseComparator.normalizeHebrew(extraHebrew) },
                transliteration = extraTranslit.ifBlank { "Speak the Hebrew phrase" },
                english = extraEnglish.ifBlank { "Target Hebrew phrase" },
                tip = "Speak smoothly into your microphone for live word-by-word accuracy.",
                wordId = extraWordId
            )
        } else {
            null
        }

        setContent {
            val prefsRepo = remember(applicationContext) {
                ThemePreferencesRepository(applicationContext)
            }
            val preferences by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = StudyPreferences()
            )
            val isDark = isAppInDarkTheme(preferences.themeMode)

            IvritQuestTheme(
                themeMode = preferences.themeMode,
                darkTheme = isDark,
                dynamicColor = preferences.dynamicColor
            ) {
                HebrewPronunciationScreen(
                    initialPhrase = initialCustomPhrase,
                    initialShowNiqqud = preferences.showNiqqud,
                    onResultCaptured = { phrase, feedback ->
                        val resultIntent = Intent().apply {
                            putExtra(EXTRA_WORD_ID, phrase.wordId)
                            putExtra(EXTRA_TARGET_HEBREW, phrase.hebrewWithNiqqud)
                            putExtra(EXTRA_ACCURACY_SCORE, feedback.accuracyPercent)
                            putExtra(EXTRA_PASSED, feedback.passed)
                            putExtra(EXTRA_RECOGNIZED_TEXT, feedback.rawSpokenText)
                        }
                        setResult(Activity.RESULT_OK, resultIntent)
                    },
                    onClose = { finish() }
                )
            }
        }
    }

    companion object {
        const val EXTRA_TARGET_HEBREW = "extra_target_hebrew"
        const val EXTRA_TARGET_PLAIN = "extra_target_plain"
        const val EXTRA_TARGET_TRANSLITERATION = "extra_target_transliteration"
        const val EXTRA_TARGET_ENGLISH = "extra_target_english"
        const val EXTRA_WORD_ID = "extra_word_id"
        const val EXTRA_ACCURACY_SCORE = "extra_accuracy_score"
        const val EXTRA_PASSED = "extra_passed"
        const val EXTRA_RECOGNIZED_TEXT = "extra_recognized_text"

        fun createIntent(
            context: Context,
            hebrewWithNiqqud: String,
            hebrewPlain: String,
            transliteration: String,
            english: String,
            wordId: String? = null
        ): Intent = Intent(context, HebrewPronunciationActivity::class.java).apply {
            putExtra(EXTRA_TARGET_HEBREW, hebrewWithNiqqud)
            putExtra(EXTRA_TARGET_PLAIN, hebrewPlain)
            putExtra(EXTRA_TARGET_TRANSLITERATION, transliteration)
            putExtra(EXTRA_TARGET_ENGLISH, english)
            if (!wordId.isNullOrBlank()) {
                putExtra(EXTRA_WORD_ID, wordId)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HebrewPronunciationScreen(
    initialPhrase: PracticeHebrewPhrase?,
    initialShowNiqqud: Boolean,
    onResultCaptured: (PracticeHebrewPhrase, LivePronunciationFeedback) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val phraseList = remember(initialPhrase) {
        if (initialPhrase != null) {
            listOf(initialPhrase) + HebrewPhraseComparator.defaultPhrases.filterNot {
                HebrewPhraseComparator.normalizeHebrew(it.hebrewPlain) ==
                    HebrewPhraseComparator.normalizeHebrew(initialPhrase.hebrewPlain)
            }
        } else {
            HebrewPhraseComparator.defaultPhrases
        }
    }

    var selectedPhraseIndex by remember { mutableIntStateOf(0) }
    val activePhrase = phraseList.getOrElse(selectedPhraseIndex) { phraseList.first() }
    var showNiqqud by remember(initialShowNiqqud) { mutableStateOf(initialShowNiqqud) }

    var isListening by remember { mutableStateOf(false) }
    var isAnalyzingFallback by remember { mutableStateOf(false) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var permissionError by remember { mutableStateOf<String?>(null) }
    var recognizerStatusNote by remember { mutableStateOf<String?>(null) }
    var currentTranscript by remember { mutableStateOf("") }
    var currentRmsLevel by remember { mutableFloatStateOf(0f) }
    var aiCoachingNote by remember { mutableStateOf<String?>(null) }

    val waveformSamples = remember {
        mutableStateListOf<Float>().apply { repeat(22) { add(0.08f) } }
    }

    var feedback by remember(activePhrase) {
        mutableStateOf(
            HebrewPhraseComparator.compare(
                targetPhrase = activePhrase.displayHebrew(showNiqqud),
                spokenText = "",
                isFinal = false
            )
        )
    }

    val audioPlayer = remember(context) { HebrewAudioPlayer(context) }
    val geminiService = remember { GeminiTutorService() }
    val fallbackRecorder = remember { AudioRecorderHelper() }
    val fallbackAmplitude by fallbackRecorder.amplitudeFlow.collectAsStateWithLifecycle()

    val speechRecognizerAvailable = remember(context) {
        runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
    }
    val speechRecognizer = remember(context, speechRecognizerAvailable) {
        if (speechRecognizerAvailable) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        } else {
            null
        }
    }

    fun pushWaveformSample(level: Float) {
        val clamped = level.coerceIn(0.06f, 1f)
        currentRmsLevel = clamped
        if (waveformSamples.size >= 22) {
            waveformSamples.removeAt(0)
        }
        waveformSamples.add(clamped)
    }

    LaunchedEffect(fallbackAmplitude, isListening, speechRecognizer) {
        if (isListening && speechRecognizer == null) {
            pushWaveformSample(fallbackAmplitude)
        }
    }

    DisposableEffect(speechRecognizer, audioPlayer) {
        onDispose {
            runCatching { speechRecognizer?.destroy() }
            runCatching { fallbackRecorder.stopAndBuildWav() }
            audioPlayer.release()
        }
    }

    fun finalizeComparison(spoken: String, phraseSnapshot: PracticeHebrewPhrase) {
        val result = HebrewPhraseComparator.compare(
            targetPhrase = phraseSnapshot.displayHebrew(showNiqqud),
            spokenText = spoken,
            isFinal = true
        )
        feedback = result
        currentTranscript = spoken
        isListening = false
        currentRmsLevel = 0f
        onResultCaptured(phraseSnapshot, result)
    }

    fun startSpeechCapture() {
        permissionError = null
        recognizerStatusNote = null
        aiCoachingNote = null
        currentTranscript = ""
        val phraseSnapshot = activePhrase
        feedback = HebrewPhraseComparator.compare(
            targetPhrase = phraseSnapshot.displayHebrew(showNiqqud),
            spokenText = "",
            isFinal = false
        )

        if (speechRecognizer != null) {
            try {
                speechRecognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        recognizerStatusNote = "Microphone live — speak Hebrew now"
                    }

                    override fun onBeginningOfSpeech() {
                        isListening = true
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 11f).coerceIn(0.08f, 1f)
                        pushWaveformSample(normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        recognizerStatusNote = "Finalizing Hebrew match..."
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        currentRmsLevel = 0f
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH ->
                                "Didn't catch a clear Hebrew phrase — tap the mic and try again."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                "Listening timed out. Tap the mic when ready to speak."
                            SpeechRecognizer.ERROR_AUDIO ->
                                "Audio capture error. Check your microphone and retry."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                "Microphone permission is required."
                            else ->
                                "Speech recognition paused (code $error). Try again."
                        }
                        if (currentTranscript.isNotBlank()) {
                            finalizeComparison(currentTranscript, phraseSnapshot)
                        } else {
                            recognizerStatusNote = msg
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val partial = matches?.firstOrNull().orEmpty()
                        if (partial.isNotBlank()) {
                            currentTranscript = partial
                            feedback = HebrewPhraseComparator.compare(
                                targetPhrase = phraseSnapshot.displayHebrew(showNiqqud),
                                spokenText = partial,
                                isFinal = false
                            )
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val finalSpoken = matches?.firstOrNull().orEmpty().ifBlank { currentTranscript }
                        finalizeComparison(finalSpoken, phraseSnapshot)
                        recognizerStatusNote = null
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "he-IL")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "he-IL")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                isListening = true
                speechRecognizer.startListening(intent)
            } catch (e: Exception) {
                Log.w(TAG, "SpeechRecognizer start failed, falling back to AudioRecord: ${e.message}")
                isListening = false
                if (fallbackRecorder.startRecording()) {
                    isListening = true
                    recognizerStatusNote = "Recording audio for AI Hebrew comparison..."
                } else {
                    permissionError = "Unable to access microphone on this device."
                }
            }
        } else {
            if (fallbackRecorder.startRecording()) {
                isListening = true
                recognizerStatusNote = "Capturing microphone audio — tap Stop to score."
            } else {
                permissionError = "Unable to open microphone on this device."
            }
        }
    }

    fun stopSpeechCapture() {
        if (speechRecognizer != null && isListening) {
            runCatching { speechRecognizer.stopListening() }
            if (currentTranscript.isNotBlank()) {
                finalizeComparison(currentTranscript, activePhrase)
            } else {
                isListening = false
            }
        } else if (isListening) {
            val wavBytes = fallbackRecorder.stopAndBuildWav()
            isListening = false
            isAnalyzingFallback = true
            recognizerStatusNote = "Comparing spoken audio with target Hebrew phrase..."
            val phraseSnapshot = activePhrase
            scope.launch {
                try {
                    val eval = withTimeout(45_000L) {
                        geminiService.evaluatePronunciation(
                            wavBytes = wavBytes,
                            targetHebrew = phraseSnapshot.hebrewWithNiqqud,
                            transliteration = phraseSnapshot.transliteration,
                            english = phraseSnapshot.english,
                            recognizedTranscript = null
                        )
                    }
                    val spoken = eval.heardHebrew
                    val cmp = HebrewPhraseComparator.compare(
                        targetPhrase = phraseSnapshot.displayHebrew(showNiqqud),
                        spokenText = spoken,
                        isFinal = true
                    )
                    // Blend acoustic evaluation score with phrase comparison score
                    val blendedScore = if (eval.score > 0 && cmp.accuracyPercent > 0) {
                        ((eval.score + cmp.accuracyPercent) / 2).coerceIn(0, 100)
                    } else {
                        maxOf(eval.score, cmp.accuracyPercent)
                    }
                    feedback = cmp.copy(
                        accuracyPercent = blendedScore,
                        passed = blendedScore >= 70,
                        feedbackTip = eval.improvementTip.ifBlank { cmp.feedbackTip }
                    )
                    aiCoachingNote = eval.accurateSounds
                    currentTranscript = spoken
                    recognizerStatusNote = null
                    onResultCaptured(phraseSnapshot, feedback)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Fallback audio evaluation failed", e)
                    recognizerStatusNote = e.localizedMessage ?: "Audio comparison failed; please retry."
                } finally {
                    isAnalyzingFallback = false
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionError = null
            startSpeechCapture()
        } else {
            permissionError = "Microphone permission is required to analyze your Hebrew pronunciation."
        }
    }

    fun playTargetAudio() {
        if (isAudioPlaying) return
        scope.launch {
            isAudioPlaying = true
            try {
                val pcm = withTimeout(15_000L) {
                    geminiService.synthesizeHebrewSpeech(activePhrase.hebrewWithNiqqud)
                }
                audioPlayer.playPcm24k(pcm)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                audioPlayer.speakOfflineFallback(activePhrase.hebrewPlain)
            } finally {
                isAudioPlaying = false
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Hebrew Speech Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (speechRecognizer != null) "Real-time he-IL speech match" else "Microphone acoustic match",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("pronunciation_activity_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    FilterChip(
                        selected = showNiqqud,
                        onClick = {
                            showNiqqud = !showNiqqud
                            feedback = HebrewPhraseComparator.compare(
                                targetPhrase = activePhrase.displayHebrew(showNiqqud),
                                spokenText = currentTranscript,
                                isFinal = feedback.isFinal
                            )
                        },
                        label = { Text(if (showNiqqud) "נִקּוּד On" else "Niqqud Off") },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("pronunciation_niqqud_toggle")
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 660.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Phrase Selector Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    phraseList.forEachIndexed { idx, phrase ->
                        FilterChip(
                            selected = idx == selectedPhraseIndex,
                            enabled = !isListening && !isAnalyzingFallback,
                            onClick = {
                                selectedPhraseIndex = idx
                                currentTranscript = ""
                                aiCoachingNote = null
                                recognizerStatusNote = null
                                feedback = HebrewPhraseComparator.compare(
                                    targetPhrase = phrase.displayHebrew(showNiqqud),
                                    spokenText = "",
                                    isFinal = false
                                )
                            },
                            label = {
                                Text(
                                    text = phrase.transliteration,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("phrase_chip_$idx")
                        )
                    }
                }

                // 1. Target Hebrew Phrase & Word-by-Word Live Highlight Card
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("target_phrase_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TARGET HEBREW PHRASE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                onClick = ::playTargetAudio,
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.testTag("listen_target_phrase_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Listen to target Hebrew phrase",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isAudioPlaying) "Speaking..." else "Listen",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        // Word-by-word wrapped visual match chips
                        WordChipWrapLayout(
                            horizontalGap = 8.dp,
                            verticalGap = 8.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            feedback.wordFeedbacks.forEach { wordItem ->
                                HebrewWordFeedbackChip(item = wordItem)
                            }
                        }

                        Text(
                            text = activePhrase.transliteration,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = activePhrase.english,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = activePhrase.tip,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // 2. Real-Time Accuracy Gauge & Live Mic Waveform Card
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.5.dp,
                        when {
                            feedback.passed -> MaterialTheme.colorScheme.secondary
                            isListening -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("realtime_accuracy_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            LiveAccuracyGauge(
                                accuracyPercent = feedback.accuracyPercent,
                                isListening = isListening,
                                isFinal = feedback.isFinal
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = feedback.feedbackHeadline,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("live_feedback_headline")
                                )
                                Text(
                                    text = "${feedback.matchedWordCount} of ${feedback.totalWordCount} words matched",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (feedback.passed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = feedback.feedbackTip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Live Microphone Audio Waveform Visualizer
                        LiveMicrophoneWaveform(
                            samples = waveformSamples,
                            isListening = isListening,
                            currentRms = currentRmsLevel
                        )

                        // Real-time Transcript Output
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isListening) "HEARING LIVE (he-IL)" else "CAPTURED SPEECH",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = currentTranscript.ifBlank {
                                        if (isListening) "Speak the Hebrew phrase now..." else "Your recognized Hebrew words will appear here live."
                                    },
                                    fontFamily = if (currentTranscript.isNotBlank()) FrankRuhlLibreFontFamily else null,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (currentTranscript.isNotBlank()) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.testTag("live_heard_transcript")
                                )
                            }
                        }

                        if (!aiCoachingNote.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = aiCoachingNote.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Microphone Capture Controls
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val pulseScale = if (isListening) {
                            val pulseTransition = rememberInfiniteTransition(label = "activity_mic_pulse")
                            val animatedScale by pulseTransition.animateFloat(
                                initialValue = 1f,
                                targetValue = 1.12f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(600),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "pulse_scale"
                            )
                            animatedScale
                        } else {
                            1f
                        }

                        Box(
                            modifier = Modifier
                                .scale(pulseScale)
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isAnalyzingFallback -> MaterialTheme.colorScheme.surfaceVariant
                                        isListening -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.secondary
                                    }
                                )
                                .clickable(enabled = !isAnalyzingFallback) {
                                    if (isListening) {
                                        stopSpeechCapture()
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            startSpeechCapture()
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                }
                                .testTag("activity_mic_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                isAnalyzingFallback -> CircularProgressIndicator(
                                    modifier = Modifier.size(30.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                isListening -> Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "Stop listening",
                                    tint = MaterialTheme.colorScheme.onError,
                                    modifier = Modifier.size(34.dp)
                                )
                                else -> Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Start speaking Hebrew",
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        Text(
                            text = when {
                                isAnalyzingFallback -> "Comparing Hebrew audio..."
                                isListening -> "Listening live — tap to finish"
                                else -> "Tap mic to speak & check pronunciation"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        recognizerStatusNote?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                        }

                        permissionError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (feedback.isFinal) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        currentTranscript = ""
                                        aiCoachingNote = null
                                        feedback = HebrewPhraseComparator.compare(
                                            targetPhrase = activePhrase.displayHebrew(showNiqqud),
                                            spokenText = "",
                                            isFinal = false
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry")
                                }
                                Button(
                                    onClick = onClose,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("activity_done_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save & Done")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HebrewWordFeedbackChip(item: PhraseWordFeedback) {
    val containerColor by animateColorAsState(
        targetValue = when (item.status) {
            WordMatchStatus.EXACT_MATCH -> MaterialTheme.colorScheme.secondaryContainer
            WordMatchStatus.CLOSE_MATCH -> MaterialTheme.colorScheme.tertiaryContainer
            WordMatchStatus.MISSED -> MaterialTheme.colorScheme.errorContainer
            WordMatchStatus.PENDING -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        },
        animationSpec = tween(250),
        label = "word_bg_${item.index}"
    )
    val contentColor by animateColorAsState(
        targetValue = when (item.status) {
            WordMatchStatus.EXACT_MATCH -> MaterialTheme.colorScheme.onSecondaryContainer
            WordMatchStatus.CLOSE_MATCH -> MaterialTheme.colorScheme.onTertiaryContainer
            WordMatchStatus.MISSED -> MaterialTheme.colorScheme.onErrorContainer
            WordMatchStatus.PENDING -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(250),
        label = "word_fg_${item.index}"
    )
    val borderColor = when (item.status) {
        WordMatchStatus.EXACT_MATCH -> MaterialTheme.colorScheme.secondary
        WordMatchStatus.CLOSE_MATCH -> MaterialTheme.colorScheme.tertiary
        WordMatchStatus.MISSED -> MaterialTheme.colorScheme.error
        WordMatchStatus.PENDING -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.5.dp, borderColor),
        modifier = Modifier.testTag("word_feedback_chip_${item.index}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = item.displayWord,
                fontFamily = FrankRuhlLibreFontFamily,
                style = MaterialTheme.typography.headlineMedium,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
            if (item.status != WordMatchStatus.PENDING) {
                Text(
                    text = when (item.status) {
                        WordMatchStatus.EXACT_MATCH -> "${item.similarityScore}% match"
                        WordMatchStatus.CLOSE_MATCH -> "${item.similarityScore}% close"
                        WordMatchStatus.MISSED -> "Retry"
                        WordMatchStatus.PENDING -> ""
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
        }
    }
}

@Composable
private fun LiveAccuracyGauge(
    accuracyPercent: Int,
    isListening: Boolean,
    isFinal: Boolean
) {
    val animatedSweep by animateFloatAsState(
        targetValue = (accuracyPercent.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = tween(durationMillis = 320),
        label = "accuracy_gauge_sweep"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = when {
        accuracyPercent >= 80 -> MaterialTheme.colorScheme.secondary
        accuracyPercent >= 50 -> MaterialTheme.colorScheme.tertiary
        isListening -> MaterialTheme.colorScheme.primary
        isFinal -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    Box(
        modifier = Modifier
            .size(94.dp)
            .testTag("live_accuracy_gauge"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 9.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$accuracyPercent%",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = activeColor
            )
            Text(
                text = if (isFinal) "Final" else "Live",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LiveMicrophoneWaveform(
    samples: List<Float>,
    isListening: Boolean,
    currentRms: Float
) {
    val barColor = if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val highlightColor = MaterialTheme.colorScheme.secondary

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = barColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isListening) "Live Microphone Input" else "Audio Input Meter",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (isListening) "${(currentRms * 100).toInt()}% level" else "Idle",
                style = MaterialTheme.typography.labelSmall,
                color = barColor
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .testTag("live_mic_waveform")
        ) {
            val count = samples.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.56f).coerceAtLeast(3.dp.toPx())
            samples.forEachIndexed { idx, rawAmp ->
                val amp = if (isListening) rawAmp.coerceIn(0.10f, 1f) else 0.12f
                val barHeight = size.height * amp
                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                val y = (size.height - barHeight) / 2f
                drawRoundRect(
                    color = if (amp > 0.65f && isListening) highlightColor else barColor,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}

@Composable
private fun WordChipWrapLayout(
    horizontalGap: androidx.compose.ui.unit.Dp,
    verticalGap: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val hGapPx = horizontalGap.roundToPx()
        val vGapPx = verticalGap.roundToPx()
        val maxWidth = constraints.maxWidth
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(childConstraints) }

        val rows = mutableListOf<List<androidx.compose.ui.layout.Placeable>>()
        var currentRow = mutableListOf<androidx.compose.ui.layout.Placeable>()
        var currentRowWidth = 0

        for (placeable in placeables) {
            val neededWidth = if (currentRow.isEmpty()) placeable.width else currentRowWidth + hGapPx + placeable.width
            if (currentRow.isNotEmpty() && neededWidth > maxWidth) {
                rows.add(currentRow)
                currentRow = mutableListOf(placeable)
                currentRowWidth = placeable.width
            } else {
                currentRow.add(placeable)
                currentRowWidth = neededWidth
            }
        }
        if (currentRow.isNotEmpty()) {
            rows.add(currentRow)
        }

        val rowHeights = rows.map { row -> row.maxOfOrNull { it.height } ?: 0 }
        val totalHeight = if (rows.isEmpty()) {
            0
        } else {
            rowHeights.sum() + vGapPx * (rows.size - 1)
        }
        val layoutWidth = if (constraints.hasBoundedWidth) maxWidth else {
            rows.maxOfOrNull { row ->
                row.sumOf { it.width } + hGapPx * (row.size - 1).coerceAtLeast(0)
            } ?: 0
        }

        layout(layoutWidth, totalHeight.coerceAtLeast(constraints.minHeight)) {
            var y = 0
            rows.forEachIndexed { rowIdx, row ->
                val rowWidth = row.sumOf { it.width } + hGapPx * (row.size - 1).coerceAtLeast(0)
                var x = ((layoutWidth - rowWidth) / 2).coerceAtLeast(0)
                val rowHeight = rowHeights[rowIdx]
                row.forEach { placeable ->
                    val childY = y + (rowHeight - placeable.height) / 2
                    placeable.placeRelative(x, childY)
                    x += placeable.width + hGapPx
                }
                y += rowHeight + vGapPx
            }
        }
    }
}
