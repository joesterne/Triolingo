package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.PlaylistAddCheck
import com.example.data.local.DictionaryEntryEntity
import com.example.data.local.HebrewWordEntity
import com.example.data.local.VocabularyListWithWords
import com.example.data.remote.WordProgressDoc
import com.example.ui.components.OfflineHebrewDictionaryComponent
import com.example.ui.components.SpeakHebrewButton
import com.example.ui.theme.FrankRuhlLibreFontFamily
import kotlin.math.roundToInt

enum class VocabSearchScope(val label: String) {
    ALL("Term & Translation"),
    TERM("Hebrew Term"),
    TRANSLATION("Translation")
}

private enum class VocabMasteryFilter(val label: String) {
    ALL("All Words"),
    MASTERED("Mastered (4-5★)"),
    LEARNING("Learning (1-3★)"),
    NEW("New (0★)")
}

@Composable
fun VocabularyScreen(
    allWords: List<HebrewWordEntity>,
    wordProgressMap: Map<String, WordProgressDoc>,
    showNiqqud: Boolean,
    isAudioPlaying: Boolean,
    onSpeakHebrew: (String) -> Unit,
    onUpdateMasteryLevel: (wordId: String, newLevel: Int) -> Unit,
    onAddCustomWord: (
        hebrew: String,
        transliteration: String,
        translation: String,
        exampleHebrew: String,
        exampleEnglish: String,
        masteryLevel: Int
    ) -> Unit,
    onPracticeWordPronunciation: (HebrewWordEntity) -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String? = null,
    onSearchQueryChange: ((String) -> Unit)? = null,
    dictionaryEntries: List<DictionaryEntryEntity> = emptyList(),
    dictionaryTotalCount: Int = 0,
    dictionaryPartsOfSpeech: List<String> = emptyList(),
    dictionaryQuery: String = "",
    dictionaryPosFilter: String = "",
    dictionaryFavoritesOnly: Boolean = false,
    selectedDictionaryEntryId: String? = null,
    onDictionaryQueryChange: (String) -> Unit = {},
    onDictionaryPosFilterSelect: (String) -> Unit = {},
    onDictionaryToggleFavorites: () -> Unit = {},
    onDictionarySelectEntry: (DictionaryEntryEntity?) -> Unit = {},
    onDictionaryToggleBookmark: (DictionaryEntryEntity) -> Unit = {},
    vocabularyLists: List<VocabularyListWithWords> = emptyList(),
    selectedVocabularyListId: String? = null,
    onSelectVocabularyList: (String?) -> Unit = {},
    onCreateVocabularyList: (title: String, hebrewTitle: String, description: String) -> Unit = { _, _, _ -> },
    onAddWordToVocabularyList: (listId: String, wordId: String) -> Unit = { _, _ -> }
) {
    var showOfflineDictionary by remember { mutableStateOf(false) }
    var localSearchQuery by remember { mutableStateOf("") }
    val activeSearchQuery = searchQuery ?: localSearchQuery
    val updateSearchQuery: (String) -> Unit = { newQuery ->
        localSearchQuery = newQuery
        onSearchQueryChange?.invoke(newQuery)
    }

    var searchScope by remember { mutableStateOf(VocabSearchScope.ALL) }
    var selectedFilter by remember { mutableStateOf(VocabMasteryFilter.ALL) }
    var showAddWordDialog by remember { mutableStateOf(false) }
    var showCreateListDialog by remember { mutableStateOf(false) }
    var wordForListAssignment by remember { mutableStateOf<HebrewWordEntity?>(null) }

    fun effectiveMastery(word: HebrewWordEntity): Int {
        val cloudMastery = (wordProgressMap[word.wordId]?.masteryLevel ?: 0L).toInt()
        return maxOf(word.masteryLevel, cloudMastery).coerceIn(0, 5)
    }

    fun effectiveReviews(word: HebrewWordEntity): Int {
        val cloudReviews = (wordProgressMap[word.wordId]?.reviewCount ?: 0L).toInt()
        return maxOf(word.reviewCount, cloudReviews)
    }

    val masteredTotal = remember(allWords, wordProgressMap) {
        allWords.count { effectiveMastery(it) >= 4 }
    }
    val learningTotal = remember(allWords, wordProgressMap) {
        allWords.count { effectiveMastery(it) in 1..3 }
    }

    val activeListWordIds = remember(vocabularyLists, selectedVocabularyListId) {
        selectedVocabularyListId?.let { id ->
            vocabularyLists.firstOrNull { it.list.listId == id }?.words?.map { it.wordId }?.toSet()
        }
    }

    val filteredWords = remember(allWords, wordProgressMap, activeSearchQuery, searchScope, selectedFilter, activeListWordIds) {
        val query = activeSearchQuery.trim().lowercase()
        allWords
            .filter { word ->
                val matchesList = activeListWordIds == null || word.wordId in activeListWordIds
                val matchesTerm = word.hebrewWithNiqqud.lowercase().contains(query) ||
                    word.hebrewPlain.lowercase().contains(query) ||
                    word.transliteration.lowercase().contains(query) ||
                    word.exampleHebrewPlain.lowercase().contains(query)

                val matchesTranslation = word.english.lowercase().contains(query) ||
                    word.exampleEnglish.lowercase().contains(query)

                val matchesQuery = query.isEmpty() || when (searchScope) {
                    VocabSearchScope.ALL -> matchesTerm || matchesTranslation
                    VocabSearchScope.TERM -> matchesTerm
                    VocabSearchScope.TRANSLATION -> matchesTranslation
                }

                val mastery = effectiveMastery(word)
                val matchesFilter = when (selectedFilter) {
                    VocabMasteryFilter.ALL -> true
                    VocabMasteryFilter.MASTERED -> mastery >= 4
                    VocabMasteryFilter.LEARNING -> mastery in 1..3
                    VocabMasteryFilter.NEW -> mastery == 0
                }
                matchesList && matchesQuery && matchesFilter
            }
            .sortedWith(
                compareByDescending<HebrewWordEntity> { effectiveMastery(it) }
                    .thenBy { it.wordId }
            )
    }

    if (showAddWordDialog) {
        AddVocabularyWordDialog(
            onDismiss = { showAddWordDialog = false },
            onSaveWord = { hebrew, translit, translation, exHeb, exEng, mastery ->
                onAddCustomWord(hebrew, translit, translation, exHeb, exEng, mastery)
                showAddWordDialog = false
            }
        )
    }

    if (showCreateListDialog) {
        CreateVocabularyListDialog(
            onDismiss = { showCreateListDialog = false },
            onCreateList = { title, hebrewTitle, description ->
                onCreateVocabularyList(title, hebrewTitle, description)
                showCreateListDialog = false
            }
        )
    }

    wordForListAssignment?.let { targetWord ->
        AssignWordToListDialog(
            word = targetWord,
            lists = vocabularyLists,
            onDismiss = { wordForListAssignment = null },
            onSelectList = { listId ->
                onAddWordToVocabularyList(listId, targetWord.wordId)
                wordForListAssignment = null
            }
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Mode Switcher: Study Deck vs Room-backed Offline Dictionary
        Row(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !showOfflineDictionary,
                onClick = { showOfflineDictionary = false },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Study Deck (${allWords.size})") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("vocab_mode_study_deck")
            )
            FilterChip(
                selected = showOfflineDictionary,
                onClick = { showOfflineDictionary = true },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    val countSuffix = if (dictionaryTotalCount > 0) " ($dictionaryTotalCount)" else ""
                    Text("Offline Dictionary$countSuffix")
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("vocab_mode_offline_dictionary")
            )
        }

        if (showOfflineDictionary) {
            OfflineHebrewDictionaryComponent(
                entries = dictionaryEntries,
                totalEntryCount = dictionaryTotalCount,
                partsOfSpeech = dictionaryPartsOfSpeech,
                query = dictionaryQuery,
                selectedPosFilter = dictionaryPosFilter,
                favoritesOnly = dictionaryFavoritesOnly,
                selectedEntryId = selectedDictionaryEntryId,
                showNiqqud = showNiqqud,
                isAudioPlaying = isAudioPlaying,
                onQueryChange = onDictionaryQueryChange,
                onPosFilterSelect = onDictionaryPosFilterSelect,
                onToggleFavoritesOnly = onDictionaryToggleFavorites,
                onSelectEntry = onDictionarySelectEntry,
                onToggleBookmark = onDictionaryToggleBookmark,
                onSpeakHebrew = onSpeakHebrew,
                onPracticeWordId = { wordId ->
                    allWords.firstOrNull { it.wordId == wordId }?.let(onPracticeWordPronunciation)
                },
                modifier = Modifier.weight(1f)
            )
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize()
                        .testTag("vocabulary_word_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.MenuBook,
                                            contentDescription = "Hebrew Vocabulary Lexicon",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Hebrew Vocabulary Bank",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${allWords.size} words • $masteredTotal mastered • $learningTotal in progress",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Button(
                                onClick = { showAddWordDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("add_vocab_word_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add Hebrew vocabulary word",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Word")
                            }
                        }

                        VocabularySearchBar(
                            query = activeSearchQuery,
                            onQueryChange = updateSearchQuery,
                            selectedScope = searchScope,
                            onScopeChange = { searchScope = it },
                            matchedCount = filteredWords.size,
                            totalCount = allWords.size
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            VocabMasteryFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    label = {
                                        Text(
                                            text = filter.label,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("vocab_filter_${filter.name.lowercase()}")
                                )
                            }
                        }

                        if (vocabularyLists.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .testTag("vocab_lists_strip")
                            ) {
                                FilterChip(
                                    selected = selectedVocabularyListId == null,
                                    onClick = { onSelectVocabularyList(null) },
                                    label = {
                                        Text(
                                            text = "All Lists",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("vocab_list_chip_all")
                                )
                                vocabularyLists.forEach { listWithWords ->
                                    val listId = listWithWords.list.listId
                                    FilterChip(
                                        selected = selectedVocabularyListId == listId,
                                        onClick = { onSelectVocabularyList(listId) },
                                        label = {
                                            Text(
                                                text = "${listWithWords.list.title} (${listWithWords.words.size})",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.testTag("vocab_list_chip_$listId")
                                    )
                                }
                                TextButton(
                                    onClick = { showCreateListDialog = true },
                                    modifier = Modifier.testTag("create_vocab_list_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlaylistAdd,
                                        contentDescription = "Create offline vocabulary list",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("New List")
                                }
                            }
                        }
                    }
                }
            }

            if (filteredWords.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No vocabulary words match your current filter. Try clearing the search or adding a new Hebrew word!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(filteredWords, key = { it.wordId }) { word ->
                    VocabularyWordCard(
                        word = word,
                        masteryLevel = effectiveMastery(word),
                        reviewCount = effectiveReviews(word),
                        showNiqqud = showNiqqud,
                        isAudioPlaying = isAudioPlaying,
                        onSpeakWord = { onSpeakHebrew(word.hebrewWithNiqqud) },
                        onSpeakExample = { onSpeakHebrew(word.exampleHebrewNiqqud) },
                        onUpdateMasteryLevel = { level -> onUpdateMasteryLevel(word.wordId, level) },
                        onPracticePronunciation = { onPracticeWordPronunciation(word) },
                        onSaveToListClick = if (vocabularyLists.isNotEmpty()) {
                            { wordForListAssignment = word }
                        } else null
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
                }
            }
        }
    }
}

@Composable
private fun VocabularySearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedScope: VocabSearchScope,
    onScopeChange: (VocabSearchScope) -> Unit,
    matchedCount: Int,
    totalCount: Int
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vocab_search_bar_container")
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    when (selectedScope) {
                        VocabSearchScope.ALL -> "Filter saved words by Hebrew term or translation..."
                        VocabSearchScope.TERM -> "Filter by Hebrew script or transliteration..."
                        VocabSearchScope.TRANSLATION -> "Filter by English translation or meaning..."
                    }
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search vocabulary"
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vocab_search_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear search query"
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vocab_search_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VocabSearchScope.entries.forEach { scope ->
                    FilterChip(
                        selected = selectedScope == scope,
                        onClick = { onScopeChange(scope) },
                        label = {
                            Text(
                                text = scope.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("vocab_search_scope_${scope.name.lowercase()}")
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (query.isNotBlank()) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    text = "Showing $matchedCount of $totalCount",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (query.isNotBlank()) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("vocab_search_result_count")
                )
            }
        }
    }
}

@Composable
private fun VocabularyWordCard(
    word: HebrewWordEntity,
    masteryLevel: Int,
    reviewCount: Int,
    showNiqqud: Boolean,
    isAudioPlaying: Boolean,
    onSpeakWord: () -> Unit,
    onSpeakExample: () -> Unit,
    onUpdateMasteryLevel: (Int) -> Unit,
    onPracticePronunciation: () -> Unit,
    onSaveToListClick: (() -> Unit)? = null
) {
    val isMastered = masteryLevel >= 4

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isMastered) 1.5.dp else 1.dp,
            color = if (isMastered) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vocab_word_card_${word.wordId}")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Row: Hebrew Script + Transliteration + Part of Speech + Audio
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = word.partOfSpeech,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${word.transliteration} • ${word.translation}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onSaveToListClick != null) {
                        IconButton(
                            onClick = onSaveToListClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("save_word_to_list_${word.wordId}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlaylistAdd,
                                contentDescription = "Save to vocabulary list",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    SpeakHebrewButton(
                        onClick = onSpeakWord,
                        isPlaying = isAudioPlaying,
                        label = "Word"
                    )
                }
            }

            // Usage Example Box
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Usage Example",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = word.displayExample(showNiqqud),
                            fontFamily = FrankRuhlLibreFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = word.exampleTransliteration,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "\"${word.exampleEnglish}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onSpeakExample,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Listen to Hebrew usage example",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Mastery Level & Practice Controls
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = if (isMastered) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Mastery Level: $masteryLevel / 5",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isMastered) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                    Text(
                        text = if (isMastered) "Mastered • Reviewed ${reviewCount}x" else "Reviewed ${reviewCount}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LinearProgressIndicator(
                    progress = { masteryLevel / 5f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (isMastered) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        (0..5).forEach { level ->
                            FilterChip(
                                selected = masteryLevel == level,
                                onClick = { onUpdateMasteryLevel(level) },
                                label = {
                                    Text(
                                        text = "${level}★",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("mastery_chip_${word.wordId}_$level")
                            )
                        }
                    }

                    TextButton(
                        onClick = onPracticePronunciation,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("practice_vocab_word_${word.wordId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Speak")
                    }
                }
            }
        }
    }
}

@Composable
private fun AddVocabularyWordDialog(
    onDismiss: () -> Unit,
    onSaveWord: (
        hebrew: String,
        transliteration: String,
        translation: String,
        exampleHebrew: String,
        exampleEnglish: String,
        masteryLevel: Int
    ) -> Unit
) {
    var hebrew by remember { mutableStateOf("") }
    var transliteration by remember { mutableStateOf("") }
    var translation by remember { mutableStateOf("") }
    var exampleHebrew by remember { mutableStateOf("") }
    var exampleEnglish by remember { mutableStateOf("") }
    var masterySlider by remember { mutableFloatStateOf(1f) }
    val masteryInt = masterySlider.roundToInt().coerceIn(0, 5)

    val canSave = hebrew.isNotBlank() && translation.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add Hebrew Vocabulary Word",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("add_vocab_word_dialog")
            ) {
                OutlinedTextField(
                    value = hebrew,
                    onValueChange = { hebrew = it },
                    label = { Text("Hebrew Word (e.g. סַבְלָנוּת)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_vocab_hebrew")
                )
                OutlinedTextField(
                    value = transliteration,
                    onValueChange = { transliteration = it },
                    label = { Text("Transliteration (e.g. Savlanut)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_vocab_transliteration")
                )
                OutlinedTextField(
                    value = translation,
                    onValueChange = { translation = it },
                    label = { Text("English Translation (e.g. Patience)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_vocab_translation")
                )
                OutlinedTextField(
                    value = exampleHebrew,
                    onValueChange = { exampleHebrew = it },
                    label = { Text("Usage Example in Hebrew") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_vocab_example_hebrew")
                )
                OutlinedTextField(
                    value = exampleEnglish,
                    onValueChange = { exampleEnglish = it },
                    label = { Text("Example Translation in English") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_vocab_example_english")
                )
                Column {
                    Text(
                        text = "Initial Mastery Level: $masteryInt / 5",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = masterySlider,
                        onValueChange = { masterySlider = it },
                        valueRange = 0f..5f,
                        steps = 4,
                        modifier = Modifier.testTag("input_vocab_mastery_slider")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveWord(
                        hebrew,
                        transliteration,
                        translation,
                        exampleHebrew,
                        exampleEnglish,
                        masteryInt
                    )
                },
                enabled = canSave,
                modifier = Modifier.testTag("confirm_add_vocab_word_button")
            ) {
                Text("Save to Vocabulary")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CreateVocabularyListDialog(
    onDismiss: () -> Unit,
    onCreateList: (title: String, hebrewTitle: String, description: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var hebrewTitle by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Create Offline Vocabulary List",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("List Title (e.g. Market Phrases)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hebrewTitle,
                    onValueChange = { hebrewTitle = it },
                    label = { Text("Hebrew Label (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreateList(title, hebrewTitle, description) },
                enabled = title.isNotBlank()
            ) {
                Text("Create List")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AssignWordToListDialog(
    word: HebrewWordEntity,
    lists: List<VocabularyListWithWords>,
    onDismiss: () -> Unit,
    onSelectList: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Save \"${word.english}\" to List",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lists.forEach { item ->
                    val alreadyInList = item.words.any { it.wordId == word.wordId }
                    Surface(
                        onClick = { onSelectList(item.list.listId) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.list.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${item.words.size} words",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (alreadyInList) Icons.Default.PlaylistAddCheck else Icons.Default.PlaylistAdd,
                                contentDescription = if (alreadyInList) "Already in list" else "Add to list",
                                tint = if (alreadyInList) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
