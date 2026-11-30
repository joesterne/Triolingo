package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.HebrewWordEntity
import com.example.ui.components.SpeakHebrewButton
import com.example.ui.state.DailyChallengePromptMode
import com.example.ui.state.DailyChallengeQuestion
import com.example.ui.state.DailyChallengeState
import com.example.ui.theme.FrankRuhlLibreFontFamily

private val OPTION_LABELS = listOf("A", "B", "C", "D")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyChallengeScreen(
    state: DailyChallengeState,
    showNiqqud: Boolean,
    isAudioPlaying: Boolean,
    onSpeakHebrew: (String) -> Unit,
    onSelectAndSubmitAnswer: (selectedWordId: String) -> Unit,
    onNextQuestion: () -> Unit,
    onRestartChallenge: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onExit)

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("daily_challenge_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Daily 5-Word Challenge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.usedRecentlyPracticedCount > 0) {
                                "Built from ${state.usedRecentlyPracticedCount} recently practiced words"
                            } else {
                                "5 quick multiple-choice vocabulary questions"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onExit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("daily_challenge_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Exit Daily Challenge"
                        )
                    }
                },
                actions = {
                    if (state.currentCombo >= 2 && !state.isCompleted) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = "Combo streak",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${state.currentCombo}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "XP earned",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "+${state.xpEarned} XP",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.testTag("daily_challenge_xp_text")
                            )
                        }
                    }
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
            if (state.isCompleted) {
                DailyChallengeSummaryContent(
                    state = state,
                    showNiqqud = showNiqqud,
                    onSpeakHebrew = onSpeakHebrew,
                    onRestartChallenge = onRestartChallenge,
                    onExit = onExit
                )
            } else {
                val question = state.currentQuestion
                if (question != null) {
                    DailyChallengeQuestionContent(
                        state = state,
                        question = question,
                        showNiqqud = showNiqqud,
                        isAudioPlaying = isAudioPlaying,
                        onSpeakHebrew = onSpeakHebrew,
                        onSelectAndSubmitAnswer = onSelectAndSubmitAnswer,
                        onNextQuestion = onNextQuestion
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyChallengeQuestionContent(
    state: DailyChallengeState,
    question: DailyChallengeQuestion,
    showNiqqud: Boolean,
    isAudioPlaying: Boolean,
    onSpeakHebrew: (String) -> Unit,
    onSelectAndSubmitAnswer: (String) -> Unit,
    onNextQuestion: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Segmented 5-Step Progress Indicator
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.questions.forEachIndexed { idx, _ ->
                        val record = state.answerHistory.getOrNull(idx)
                        val barColor = when {
                            record != null && record.isCorrect -> MaterialTheme.colorScheme.secondary
                            record != null && !record.isCorrect -> MaterialTheme.colorScheme.error
                            idx == state.currentIndex -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(barColor)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Question ${question.questionNumber} of ${state.totalQuestions}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("daily_challenge_question_counter")
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (question.wasRecentlyPracticed) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (question.wasRecentlyPracticed) Icons.Default.History else Icons.Default.Star,
                                contentDescription = null,
                                tint = if (question.wasRecentlyPracticed) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (question.wasRecentlyPracticed) "Recently Practiced" else "Core Vocabulary",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (question.wasRecentlyPracticed) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }

        // Question Prompt Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_challenge_prompt_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = question.mode.instruction,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )

                    when (question.mode) {
                        DailyChallengePromptMode.HEBREW_TO_ENGLISH -> {
                            Text(
                                text = question.targetWord.displayHebrew(showNiqqud),
                                fontFamily = FrankRuhlLibreFontFamily,
                                style = MaterialTheme.typography.displayLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${question.targetWord.transliteration} • ${question.targetWord.partOfSpeech}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SpeakHebrewButton(
                                onClick = { onSpeakHebrew(question.targetWord.hebrewWithNiqqud) },
                                isPlaying = isAudioPlaying,
                                label = "Listen"
                            )
                        }

                        DailyChallengePromptMode.ENGLISH_TO_HEBREW -> {
                            Text(
                                text = "\"${question.targetWord.english}\"",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Part of speech: ${question.targetWord.partOfSpeech}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DailyChallengePromptMode.EXAMPLE_CONTEXT -> {
                            Text(
                                text = question.targetWord.displayHebrew(showNiqqud),
                                fontFamily = FrankRuhlLibreFontFamily,
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = question.targetWord.displayExample(showNiqqud),
                                        fontFamily = FrankRuhlLibreFontFamily,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = question.targetWord.exampleTransliteration,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            SpeakHebrewButton(
                                onClick = { onSpeakHebrew(question.targetWord.exampleHebrewNiqqud) },
                                isPlaying = isAudioPlaying,
                                label = "Hear Sentence"
                            )
                        }
                    }
                }
            }
        }

        // 4 Multiple-Choice Options with Immediate Evaluation
        items(question.options.size) { optionIndex ->
            val option = question.options[optionIndex]
            val optionLetter = OPTION_LABELS.getOrElse(optionIndex) { "${optionIndex + 1}" }
            val isTarget = option.wordId == question.targetWord.wordId
            val isSelected = state.selectedOptionWordId == option.wordId

            val containerColor = when {
                !state.isAnswered -> MaterialTheme.colorScheme.surface
                isTarget -> MaterialTheme.colorScheme.secondaryContainer
                isSelected && !isTarget -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
            val borderColor = when {
                !state.isAnswered -> MaterialTheme.colorScheme.outline
                isTarget -> MaterialTheme.colorScheme.secondary
                isSelected && !isTarget -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            }
            val borderWidth = if (state.isAnswered && (isTarget || isSelected)) 2.dp else 1.dp

            Surface(
                onClick = { onSelectAndSubmitAnswer(option.wordId) },
                enabled = !state.isAnswered,
                shape = RoundedCornerShape(18.dp),
                color = containerColor,
                border = BorderStroke(borderWidth, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("daily_challenge_option_$optionIndex")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = when {
                                state.isAnswered && isTarget -> MaterialTheme.colorScheme.secondary
                                state.isAnswered && isSelected && !isTarget -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.primaryContainer
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = optionLetter,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        state.isAnswered && isTarget -> MaterialTheme.colorScheme.onSecondary
                                        state.isAnswered && isSelected && !isTarget -> MaterialTheme.colorScheme.onError
                                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                            }
                        }

                        if (question.mode == DailyChallengePromptMode.ENGLISH_TO_HEBREW) {
                            Column {
                                Text(
                                    text = option.displayHebrew(showNiqqud),
                                    fontFamily = FrankRuhlLibreFontFamily,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = option.transliteration,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                text = option.english,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (state.isAnswered) {
                        when {
                            isTarget -> Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Correct answer",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(24.dp)
                            )

                            isSelected && !isTarget -> Icon(
                                imageVector = Icons.Default.Cancel,
                                contentDescription = "Incorrect choice",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // Immediate Feedback Card right after selecting an option
        item {
            AnimatedVisibility(
                visible = state.isAnswered,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it / 3 })
            ) {
                ImmediateFeedbackPanel(
                    isCorrect = state.lastAnswerCorrect,
                    targetWord = question.targetWord,
                    showNiqqud = showNiqqud,
                    isLastQuestion = state.currentIndex >= state.totalQuestions - 1,
                    onSpeakHebrew = onSpeakHebrew,
                    onNextQuestion = onNextQuestion
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ImmediateFeedbackPanel(
    isCorrect: Boolean,
    targetWord: HebrewWordEntity,
    showNiqqud: Boolean,
    isLastQuestion: Boolean,
    onSpeakHebrew: (String) -> Unit,
    onNextQuestion: () -> Unit
) {
    val containerColor = if (isCorrect) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
    }
    val accentColor = if (isCorrect) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.error
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_challenge_feedback_panel")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isCorrect) Icons.Default.CheckCircle else Icons.Default.Cancel,
                        contentDescription = if (isCorrect) "Correct" else "Incorrect",
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = if (isCorrect) "נָכוֹן! Correct!" else "Not quite — Review this word:",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("daily_challenge_feedback_verdict")
                    )
                }

                IconButton(
                    onClick = { onSpeakHebrew(targetWord.hebrewWithNiqqud) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Hear pronunciation of ${targetWord.english}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${targetWord.displayHebrew(showNiqqud)} (${targetWord.transliteration}) = ${targetWord.english}",
                        fontFamily = FrankRuhlLibreFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Example: ${targetWord.displayExample(showNiqqud)} — \"${targetWord.exampleEnglish}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Tip: ${targetWord.pronunciationTip}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Button(
                onClick = onNextQuestion,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("daily_challenge_next_button")
            ) {
                Text(
                    text = if (isLastQuestion) "See Challenge Summary" else "Next Question",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun DailyChallengeSummaryContent(
    state: DailyChallengeState,
    showNiqqud: Boolean,
    onSpeakHebrew: (String) -> Unit,
    onRestartChallenge: () -> Unit,
    onExit: () -> Unit
) {
    val accuracy = if (state.totalQuestions > 0) {
        (state.correctCount * 100) / state.totalQuestions
    } else 0

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .testTag("daily_challenge_summary"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = "Daily Challenge Complete",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    Text(
                        text = "כָּל הַכָּבוֹד! Challenge Complete!",
                        fontFamily = FrankRuhlLibreFontFamily,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "You scored ${state.correctCount} out of ${state.totalQuestions} ($accuracy% accuracy).",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("daily_challenge_final_score")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryStatBox(
                            value = "${state.correctCount}/${state.totalQuestions}",
                            label = "Score",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStatBox(
                            value = "+${state.xpEarned} XP",
                            label = "Earned",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStatBox(
                            value = "${state.bestCombo}x",
                            label = "Best Combo",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Question-by-Question Review",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(state.answerHistory, key = { "${it.questionNumber}_${it.targetWord.wordId}" }) { record ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (record.isCorrect) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (record.isCorrect) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = if (record.isCorrect) "Correct" else "Missed",
                            tint = if (record.isCorrect) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "${record.targetWord.displayHebrew(showNiqqud)} • ${record.targetWord.transliteration}",
                                fontFamily = FrankRuhlLibreFontFamily,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = record.targetWord.english,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = { onSpeakHebrew(record.targetWord.hebrewWithNiqqud) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Listen to ${record.targetWord.english}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRestartChallenge,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("daily_challenge_play_again_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Round")
                }

                Button(
                    onClick = onExit,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("daily_challenge_done_button")
                ) {
                    Text("Done")
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SummaryStatBox(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
