package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.HebrewRecorderButton
import com.example.ui.components.SpeakHebrewButton
import com.example.ui.components.TactilePrimaryButton
import com.example.ui.state.ExerciseType
import com.example.ui.state.LessonSessionState
import com.example.ui.theme.FrankRuhlLibreFontFamily

@Composable
fun LessonSessionOverlay(
    session: LessonSessionState,
    showNiqqud: Boolean,
    isAudioPlaying: Boolean,
    onSpeakHebrew: (String) -> Unit,
    onSelectOption: (String) -> Unit,
    onCheckAnswer: () -> Unit,
    onLoadQuickHint: () -> Unit,
    onStartSpeech: () -> Unit,
    onStopSpeech: (String?) -> Unit,
    onContinue: () -> Unit,
    onExit: () -> Unit
) {
    BackHandler(onBack = onExit)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter
        ) {
            if (session.isCompleted) {
                LessonCompleteView(
                    session = session,
                    onDone = onExit
                )
            } else {
                val ex = session.currentExercise ?: return@Box
                val progress = (session.currentIndex + 1).toFloat() / session.exercises.size.coerceAtLeast(1)
                var isRecordingSpeech by remember(ex.id) { mutableStateOf(false) }

                Column(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize()
                ) {
                    // Header Progress + Hearts
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = onExit,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("close_lesson_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Exit lesson"
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .weight(1f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(50)),
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "${session.heartsRemaining} hearts remaining",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${session.heartsRemaining}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Scrollable Exercise Body
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = ex.type.badge,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = ex.promptText,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        // Prompt Stimulus Card
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                when (ex.type) {
                                    ExerciseType.MEANING_PICK, ExerciseType.SPEAK_PRONOUNCE -> {
                                        Text(
                                            text = ex.targetWord.displayHebrew(showNiqqud),
                                            fontFamily = FrankRuhlLibreFontFamily,
                                            style = MaterialTheme.typography.displayLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = ex.targetWord.transliteration,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (ex.type == ExerciseType.SPEAK_PRONOUNCE) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "\"${ex.targetWord.english}\"",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        SpeakHebrewButton(
                                            onClick = { onSpeakHebrew(ex.targetWord.hebrewWithNiqqud) },
                                            isPlaying = isAudioPlaying,
                                            label = "Hear Native Voice"
                                        )
                                    }

                                    ExerciseType.LISTEN_AND_PICK -> {
                                        Text(
                                            text = "Tap to replay the spoken Hebrew phrase",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        SpeakHebrewButton(
                                            onClick = { onSpeakHebrew(ex.targetWord.hebrewWithNiqqud) },
                                            isPlaying = isAudioPlaying,
                                            label = "Play Hebrew Audio"
                                        )
                                    }

                                    ExerciseType.HEBREW_SCRIPT_PICK -> {
                                        Text(
                                            text = ex.targetWord.english,
                                            style = MaterialTheme.typography.displaySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = ex.targetWord.partOfSpeech,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Low-Latency Quick Root Hint (gemini-3.1-flash-lite)
                        if (session.quickHintText != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = session.quickHintText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = onLoadQuickHint,
                                enabled = !session.isLoadingHint,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("quick_hint_button")
                            ) {
                                if (session.isLoadingHint) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("Fetching Shoresh Tip...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Instant Root & Memory Tip")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        if (ex.type == ExerciseType.SPEAK_PRONOUNCE) {
                            HebrewRecorderButton(
                                isRecording = isRecordingSpeech,
                                isEvaluating = session.isEvaluatingSpeech,
                                onStartRecording = {
                                    isRecordingSpeech = true
                                    onStartSpeech()
                                },
                                onStopRecording = { transcript ->
                                    isRecordingSpeech = false
                                    onStopSpeech(transcript)
                                }
                            )

                            session.pronunciationEval?.let { eval ->
                                Spacer(modifier = Modifier.height(16.dp))
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (eval.passed) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = "Accent Score: ${eval.score}%",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (eval.heardHebrew.isNotBlank()) {
                                            Text(
                                                text = "Heard: ${eval.heardHebrew}",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${eval.accurateSounds} • ${eval.improvementTip}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        } else {
                            // Options Grid
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ex.options.forEach { opt ->
                                    val isSelected = session.selectedWordId == opt.wordId
                                    val isCorrectTarget = opt.wordId == ex.targetWord.wordId
                                    val borderColor = when {
                                        session.answerChecked && isCorrectTarget -> MaterialTheme.colorScheme.secondary
                                        session.answerChecked && isSelected && !isCorrectTarget -> MaterialTheme.colorScheme.error
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                    val bgColor = when {
                                        session.answerChecked && isCorrectTarget -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                                        session.answerChecked && isSelected && !isCorrectTarget -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        else -> MaterialTheme.colorScheme.surface
                                    }

                                    Surface(
                                        onClick = { onSelectOption(opt.wordId) },
                                        enabled = !session.answerChecked,
                                        shape = RoundedCornerShape(18.dp),
                                        color = bgColor,
                                        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("lesson_option_${opt.wordId}")
                                    ) {
                                        val labelText = when (ex.type) {
                                            ExerciseType.HEBREW_SCRIPT_PICK ->
                                                "${opt.displayHebrew(showNiqqud)}  (${opt.transliteration})"
                                            else -> opt.english
                                        }
                                        Text(
                                            text = labelText,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Action Bar
                    Surface(
                        color = when {
                            !session.answerChecked -> MaterialTheme.colorScheme.surface
                            session.lastAnswerCorrect -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.errorContainer
                        },
                        tonalElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            if (session.answerChecked) {
                                Text(
                                    text = if (session.lastAnswerCorrect) {
                                        "יֹפִי! (Yofi!) Spot on!"
                                    } else {
                                        "Answer: ${ex.targetWord.displayHebrew(showNiqqud)} — ${ex.targetWord.english}"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (session.lastAnswerCorrect) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                TactilePrimaryButton(
                                    text = if (session.currentIndex == session.exercises.lastIndex) "Finish Lesson" else "Continue",
                                    onClick = onContinue,
                                    containerColor = if (session.lastAnswerCorrect) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    modifier = Modifier.testTag("lesson_continue_button")
                                )
                            } else if (ex.type != ExerciseType.SPEAK_PRONOUNCE) {
                                TactilePrimaryButton(
                                    text = "Check Answer",
                                    onClick = onCheckAnswer,
                                    enabled = session.selectedWordId != null,
                                    modifier = Modifier.testTag("lesson_check_button")
                                )
                            } else {
                                Text(
                                    text = "Record your pronunciation above to continue",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonCompleteView(
    session: LessonSessionState,
    onDone: () -> Unit
) {
    val total = session.exercises.size.coerceAtLeast(1)
    val accuracy = ((session.correctCount * 100) / total).coerceIn(0, 100)

    Column(
        modifier = Modifier
            .widthIn(max = 500.dp)
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_mascot_guide),
            contentDescription = "Celebration mascot",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(40.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "כָּל הַכָּבוֹד! (Kol Hakavod!)",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "You completed ${session.lesson.title}",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SummaryChipCard(
                label = "XP Earned",
                value = "+${session.xpEarned}",
                modifier = Modifier.weight(1f)
            )
            SummaryChipCard(
                label = "Accuracy",
                value = "$accuracy%",
                modifier = Modifier.weight(1f)
            )
        }

        if (session.lesson.grammarNote.isNotBlank()) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Hebrew Grammar Takeaway",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = session.lesson.grammarNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        TactilePrimaryButton(
            text = "Back to Path",
            onClick = onDone,
            modifier = Modifier.testTag("lesson_complete_done_button")
        )
    }
}

@Composable
private fun SummaryChipCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
