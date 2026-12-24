/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Slider
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class ReviewMenuAction {
    SHUFFLE,
    DROP_UNRATED,
    DROP_WORST,
    RESTORE_REMOVED,
    JUMP_START,
    JUMP_END,
    ABORT,
    EDIT_FILTERS,
    SETTINGS,
    TOP_NAMES
}

internal fun reviewMenuActions(mode: NameReviewMode): List<ReviewMenuAction> = when (mode) {
    NameReviewMode.FLIP -> listOf(
        ReviewMenuAction.SHUFFLE,
        ReviewMenuAction.DROP_UNRATED,
        ReviewMenuAction.DROP_WORST,
        ReviewMenuAction.RESTORE_REMOVED,
        ReviewMenuAction.JUMP_START,
        ReviewMenuAction.JUMP_END,
        ReviewMenuAction.ABORT,
        ReviewMenuAction.EDIT_FILTERS,
        ReviewMenuAction.SETTINGS,
        ReviewMenuAction.TOP_NAMES
    )
    NameReviewMode.SCROLL -> listOf(
        ReviewMenuAction.DROP_UNRATED,
        ReviewMenuAction.DROP_WORST,
        ReviewMenuAction.RESTORE_REMOVED,
        ReviewMenuAction.ABORT,
        ReviewMenuAction.EDIT_FILTERS,
        ReviewMenuAction.SETTINGS,
        ReviewMenuAction.TOP_NAMES
    )
}

internal data class ReviewListItem(
    val id: Int,
    val name: String,
    val origins: String,
    val details: String,
    val score: Float,
    val matchRanges: List<ReviewMatch>,
    val reaction: Reaction? = null
)

internal fun findReviewCandidates(candidates: List<Pair<Int, String>>, query: String): List<Pair<Int, String>> {
    val trimmed = query.trim()
    return if (trimmed.isEmpty()) emptyList()
    else candidates.filter { it.second.contains(trimmed, ignoreCase = true) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FlipReviewScreen(
    title: String,
    name: String?,
    origins: String,
    details: String,
    meaning: NameMeaningMatch?,
    position: Int,
    total: Int,
    revision: Int,
    rating: Float,
    judgmentMode: ReviewJudgmentMode,
    reaction: Reaction?,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    candidates: List<Pair<Int, String>>,
    onSelectCandidate: (Int) -> Unit,
    onAddCandidate: (String) -> Boolean,
    onBack: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRemove: () -> (() -> Unit),
    onSpeak: (String) -> Unit,
    onSearchWiktionary: (String) -> Unit,
    onRatingChange: (Float) -> Unit,
    onReactionChange: (Reaction) -> Unit,
    onMenuAction: (ReviewMenuAction) -> Unit
) {
    ReviewSurface(
        title = title,
        onBack = onBack,
        menuActions = reviewMenuActions(NameReviewMode.FLIP),
        onMenuAction = onMenuAction,
        candidates = candidates,
        onSelectCandidate = onSelectCandidate,
        onAddCandidate = onAddCandidate
    ) { snackbarHostState ->
        val scope = rememberCoroutineScope()
        val removedMessage = stringResource(R.string.name_was_removed)
        val undoLabel = stringResource(R.string.undo)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.review_name_progress, position, total),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(
                            R.string.review_percent_complete,
                            if (total == 0) 0 else (100 * position) / total
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { if (total == 0) 0f else position.toFloat() / total },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                Spacer(Modifier.height(20.dp))
                AppSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 320.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (name == null) {
                            Text(
                                text = stringResource(R.string.review_empty_restore_hint),
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            SpeakNameButton(name = name, onSpeak = onSpeak)
                            if (origins.isNotBlank()) {
                                Text(
                                    text = origins,
                                    modifier = Modifier.padding(top = 8.dp),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (details.isNotBlank()) {
                                Text(
                                    text = details,
                                    modifier = Modifier.padding(top = 12.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                            meaning?.let { match ->
                                val meaningText = if (match.matchType == NameMeaningMatchType.VARIANT) {
                                    stringResource(
                                        R.string.review_name_meaning_variant,
                                        match.sourceName.replaceFirstChar { it.titlecase() },
                                        match.meaning
                                    )
                                } else {
                                    stringResource(R.string.review_name_meaning, match.meaning)
                                }
                                Text(
                                    text = meaningText,
                                    modifier = Modifier.padding(top = 12.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (meaning == null) {
                                TextButton(
                                    onClick = { onSearchWiktionary(name) },
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.review_search_wiktionary),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(
                        if (judgmentMode == ReviewJudgmentMode.STARS) R.string.review_rating_label
                        else R.string.settings_reactions
                    ),
                    modifier = Modifier.padding(top = 20.dp),
                    style = MaterialTheme.typography.titleMedium
                )
                if (judgmentMode == ReviewJudgmentMode.STARS) {
                    FlipRatingControl(
                        rating = rating,
                        revision = revision,
                        enabled = name != null,
                        onRatingChange = onRatingChange
                    )
                } else {
                    ReactionControl(name.orEmpty(), reaction, name != null, onReactionChange)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPrevious,
                        enabled = canGoPrevious,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text(stringResource(R.string.previous))
                    }
                    OutlinedButton(
                        onClick = {
                            val undo = onRemove()
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = removedMessage,
                                    actionLabel = undoLabel
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    undo()
                                }
                            }
                        },
                        enabled = name != null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text(stringResource(R.string.remove))
                    }
                    Button(
                        onClick = onNext,
                        enabled = canGoNext,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text(stringResource(R.string.next))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FlipRatingControl(
    rating: Float,
    revision: Int,
    enabled: Boolean,
    onRatingChange: (Float) -> Unit
) {
    var draft by remember(revision, rating) { mutableFloatStateOf(rating) }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 7
    ) {
        for (star in 1..7) {
            val label = stringResource(R.string.review_rating_select_star, star)
            IconButton(
                onClick = { draft = star.toFloat() },
                enabled = enabled,
                modifier = Modifier
                    .size(48.dp)
                    .semantics {
                        contentDescription = label
                        selected = draft == star.toFloat()
                    }
            ) {
                RatingStar(
                    fill = (draft - (star - 1)).coerceIn(0f, 1f),
                    enabled = enabled
                )
            }
        }
    }
    Text(
        text = stringResource(R.string.review_rating_draft, draft),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val decreaseLabel = stringResource(R.string.review_rating_decrease)
        val increaseLabel = stringResource(R.string.review_rating_increase)
        OutlinedButton(
            onClick = { draft = (draft - 0.5f).coerceAtLeast(0f) },
            enabled = enabled && draft > 0f,
            modifier = Modifier.semantics { contentDescription = decreaseLabel }
        ) {
            Text(stringResource(R.string.review_rating_decrease_short))
        }
        OutlinedButton(
            onClick = { draft = (draft + 0.5f).coerceAtMost(7f) },
            enabled = enabled && draft < 7f,
            modifier = Modifier.semantics { contentDescription = increaseLabel }
        ) {
            Text(stringResource(R.string.review_rating_increase_short))
        }
    }
    Button(
        onClick = { onRatingChange(draft) },
        enabled = enabled,
        modifier = Modifier.padding(top = 8.dp)
    ) {
        Text(stringResource(R.string.review_rating_save))
    }
}

@Composable
private fun RatingStar(fill: Float, enabled: Boolean) {
    val activeColor = MaterialTheme.colorScheme.primary
    val outlineColor = MaterialTheme.colorScheme.onSurfaceVariant
    val alpha = if (enabled) 1f else 0.38f
    Canvas(Modifier.size(28.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerRadius = size.minDimension / 2f - 1.dp.toPx()
        val innerRadius = outerRadius * 0.4f
        val path = Path().apply {
            for (point in 0 until 10) {
                val angle = -PI / 2 + point * PI / 5
                val radius = if (point % 2 == 0) outerRadius else innerRadius
                val x = center.x + (cos(angle) * radius).toFloat()
                val y = center.y + (sin(angle) * radius).toFloat()
                if (point == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        clipRect(right = size.width * fill) {
            drawPath(path, activeColor, alpha = alpha)
        }
        drawPath(path, outlineColor, alpha = alpha, style = Stroke(width = 1.5.dp.toPx()))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ListReviewScreen(
    title: String,
    filters: ReviewFilters,
    origins: List<String>,
    matchCount: Int,
    total: Int,
    sortRevision: Int,
    items: List<ReviewListItem>,
    judgmentMode: ReviewJudgmentMode,
    candidates: List<Pair<Int, String>>,
    scrollTarget: Pair<Int, Int>?,
    onSelectCandidate: (Int) -> Unit,
    onAddCandidate: (String) -> Boolean,
    onBack: () -> Unit,
    onFiltersChange: (ReviewFilters) -> Unit,
    onRatingChange: (Int, Float) -> Unit,
    onReactionChange: (Int, Reaction) -> Unit,
    onDetails: (String, String) -> Unit,
    onSpeak: (String) -> Unit,
    onRemove: (Int) -> (() -> Unit)?,
    onMenuAction: (ReviewMenuAction) -> Unit
) {
    ReviewSurface(
        title = title,
        onBack = onBack,
        menuActions = reviewMenuActions(NameReviewMode.SCROLL),
        onMenuAction = onMenuAction,
        candidates = candidates,
        onSelectCandidate = onSelectCandidate,
        onAddCandidate = onAddCandidate
    ) { snackbarHostState ->
        val scope = rememberCoroutineScope()
        val listState = rememberLazyListState()
        LaunchedEffect(sortRevision) {
            listState.scrollToItem(0)
        }
        LaunchedEffect(scrollTarget, items) {
            val index = items.indexOfFirst { it.id == scrollTarget?.first }
            if (index >= 0) listState.scrollToItem(index)
        }
        val removedMessage = stringResource(R.string.name_was_removed)
        val undoLabel = stringResource(R.string.undo)
        var showFilters by rememberSaveable { mutableStateOf(false) }
        if (showFilters) {
            ReviewFilterSheet(
                filters = filters,
                origins = origins,
                judgmentMode = judgmentMode,
                onChange = onFiltersChange,
                onDismiss = { showFilters = false }
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            OutlinedButton(
                onClick = { showFilters = true },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(if (filters.hasChanges()) R.string.review_filters_active else R.string.review_filters))
            }
            Text(
                text = stringResource(R.string.review_visible_count, items.size, total),
                modifier = Modifier.padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (total == 0) {
                Text(
                    text = stringResource(R.string.review_empty_restore_hint),
                    modifier = Modifier.padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (filters.pattern.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.review_pattern_count, matchCount, items.size),
                    modifier = Modifier.padding(bottom = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (items.isEmpty() && total > 0) {
                Text(
                    text = stringResource(R.string.review_no_filter_results),
                    modifier = Modifier.padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(items = items, key = { _, item -> item.id }) { index, item ->
                    val dismissState = rememberSwipeToDismissBoxState()
                    val showRemoveBackground =
                        dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
                    LaunchedEffect(dismissState.currentValue, item.id) {
                        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
                            val undo = onRemove(item.id)
                            if (undo != null) {
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = removedMessage,
                                        actionLabel = undoLabel
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        undo()
                                    }
                                }
                            }
                            dismissState.reset()
                        }
                    }
                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        color = if (showRemoveBackground) {
                                            MaterialTheme.colorScheme.errorContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                if (showRemoveBackground) {
                                    Text(
                                        text = stringResource(R.string.remove),
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    ) {
                        AppSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            val ratingDescription = stringResource(
                                R.string.review_rating_accessibility,
                                item.name
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}.",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = highlightedName(item.name, item.matchRanges),
                                        modifier = Modifier
                                            .weight(1f)
                                                .clickable {
                                                    onDetails(item.name, item.details)
                                                }
                                            .padding(horizontal = 12.dp),
                                        style = MaterialTheme.typography.titleLarge,
                                        textAlign = TextAlign.Center
                                    )
                                    if (judgmentMode == ReviewJudgmentMode.STARS) {
                                        Text(
                                            text = stringResource(R.string.review_rating_value, item.score),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                                SpeakNameButton(name = item.name, onSpeak = onSpeak)
                                if (item.origins.isNotBlank()) {
                                    Text(
                                        text = item.origins,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onDetails(item.name, item.details)
                                            }
                                            .padding(top = 4.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                if (judgmentMode == ReviewJudgmentMode.STARS) {
                                    var sliderValue by remember(item.id, item.score) {
                                        mutableFloatStateOf(item.score)
                                    }
                                    Slider(
                                        value = sliderValue,
                                        onValueChange = { sliderValue = it },
                                        onValueChangeFinished = {
                                            onRatingChange(item.id, sliderValue)
                                        },
                                        valueRange = 0f..7f,
                                        steps = 13,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(40.dp)
                                            .semantics {
                                                contentDescription = ratingDescription
                                            }
                                    )
                                } else {
                                    ReactionControl(item.name, item.reaction, true) {
                                        onReactionChange(item.id, it)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReactionControl(
    name: String,
    reaction: Reaction?,
    enabled: Boolean,
    onChange: (Reaction) -> Unit
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Reaction.LOVE, Reaction.MAYBE, Reaction.PASS).forEach { value ->
            val label = stringResource(reactionLabel(value))
            val description = stringResource(R.string.reaction_accessibility, label, name)
            FilterChip(
                selected = reaction == value,
                onClick = { onChange(value) },
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp).semantics {
                    contentDescription = description
                },
                label = { Text(label) }
            )
        }
    }
}

internal fun reactionLabel(reaction: Reaction): Int = when (reaction) {
    Reaction.LOVE -> R.string.reaction_love
    Reaction.MAYBE -> R.string.reaction_maybe
    Reaction.PASS -> R.string.reaction_pass
}

@Composable
private fun SpeakNameButton(name: String, onSpeak: (String) -> Unit) {
    val description = stringResource(R.string.speak_name_accessibility, name)
    TextButton(
        onClick = { onSpeak(name) },
        modifier = Modifier.semantics { contentDescription = description }
    ) {
        Text(stringResource(R.string.speak_name))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewFilterSheet(
    filters: ReviewFilters,
    origins: List<String>,
    judgmentMode: ReviewJudgmentMode,
    onChange: (ReviewFilters) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.review_filters), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.review_filter_scope), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onChange(ReviewFilters()) }) {
                    Text(stringResource(R.string.review_clear_filters))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.ok))
                }
            }
            OutlinedTextField(
                value = filters.pattern,
                onValueChange = { onChange(filters.copy(pattern = it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.pattern)) },
                supportingText = { Text(stringResource(R.string.review_pattern_help)) },
                singleLine = true
            )
            Text(stringResource(R.string.genre), style = MaterialTheme.typography.titleMedium)
            val genders = listOf(
                BabyNameProject.GenderSelection.ALL to R.string.gender_all,
                BabyNameProject.GenderSelection.MALE to R.string.gender_male,
                BabyNameProject.GenderSelection.FEMALE to R.string.gender_female,
                BabyNameProject.GenderSelection.NEUTRAL to R.string.gender_neutral
            )
            genders.forEach { (gender, label) ->
                Row(
                    Modifier.fillMaxWidth().selectable(
                        selected = filters.gender == gender,
                        role = Role.RadioButton,
                        onClick = {
                            onChange(filters.copy(
                                gender = gender,
                                includeNeutral = filters.includeNeutral &&
                                    gender != BabyNameProject.GenderSelection.ALL &&
                                    gender != BabyNameProject.GenderSelection.NEUTRAL
                            ))
                        }
                    ).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = filters.gender == gender, onClick = null)
                    Text(stringResource(label), modifier = Modifier.padding(start = 8.dp))
                }
            }
            if (filters.gender == BabyNameProject.GenderSelection.MALE ||
                filters.gender == BabyNameProject.GenderSelection.FEMALE
            ) {
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = filters.includeNeutral,
                        role = Role.Checkbox,
                        onValueChange = { onChange(filters.copy(includeNeutral = it)) }
                    ).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = filters.includeNeutral, onCheckedChange = null)
                    Text(stringResource(R.string.include_neutral_names), modifier = Modifier.padding(start = 8.dp))
                }
            }
            Text(stringResource(R.string.origins), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.origins_logic_description), style = MaterialTheme.typography.bodySmall)
            Text(
                stringResource(R.string.review_origin_count, filters.origins.size),
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BabyNameProject.OriginsLogic.entries.forEach { logic ->
                    FilterChip(
                        selected = filters.originsLogic == logic,
                        onClick = { onChange(filters.copy(originsLogic = logic)) },
                        label = {
                            Text(stringResource(if (logic == BabyNameProject.OriginsLogic.OR) {
                                R.string.review_origin_any
                            } else {
                                R.string.review_origin_all
                            }))
                        }
                    )
                }
            }
            Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                origins.forEach { origin ->
                    val checked = origin in filters.origins
                    Row(
                        Modifier.fillMaxWidth().toggleable(
                            value = checked,
                            role = Role.Checkbox,
                            onValueChange = { selected ->
                                onChange(filters.copy(origins = if (selected) filters.origins + origin else filters.origins - origin))
                            }
                        ).heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Text(Origins.getLocaleOriginName(context, origin), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            Text(stringResource(R.string.button_sort), style = MaterialTheme.typography.titleMedium)
            ReviewSort.entries.forEach { sort ->
                val label = when (sort) {
                    ReviewSort.RELEVANCE -> R.string.review_sort_relevance
                    ReviewSort.NAME_ASCENDING -> R.string.review_sort_name_ascending
                    ReviewSort.NAME_DESCENDING -> R.string.review_sort_name_descending
                    ReviewSort.RATING_DESCENDING -> if (judgmentMode == ReviewJudgmentMode.STARS)
                        R.string.review_sort_rating_descending else R.string.review_sort_reactions_descending
                    ReviewSort.RATING_ASCENDING -> if (judgmentMode == ReviewJudgmentMode.STARS)
                        R.string.review_sort_rating_ascending else R.string.review_sort_reactions_ascending
                }
                Row(
                    Modifier.fillMaxWidth().selectable(
                        selected = filters.sort == sort,
                        role = Role.RadioButton,
                        onClick = { onChange(filters.copy(sort = sort)) }
                    ).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = filters.sort == sort, onClick = null)
                    Text(stringResource(label), modifier = Modifier.padding(start = 8.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onChange(ReviewFilters()) }) {
                    Text(stringResource(R.string.review_clear_filters))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.ok))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewSurface(
    title: String,
    onBack: () -> Unit,
    menuActions: List<ReviewMenuAction>,
    onMenuAction: (ReviewMenuAction) -> Unit,
    candidates: List<Pair<Int, String>>,
    onSelectCandidate: (Int) -> Unit,
    onAddCandidate: (String) -> Boolean,
    content: @Composable (SnackbarHostState) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val menuDescription = stringResource(R.string.review_more_actions)
    val backDescription = stringResource(R.string.navigate_back)
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(title, maxLines = 1)
                        Text(
                            stringResource(R.string.review_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.semantics {
                            contentDescription = backDescription
                        }
                    ) {
                        Text(
                            text = "‹",
                            modifier = Modifier.size(32.dp),
                            textAlign = TextAlign.Center,
                            fontSize = 28.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    androidx.compose.material3.TextButton(onClick = { searchOpen = true }) {
                        Text(stringResource(R.string.review_search_action))
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.semantics {
                                contentDescription = menuDescription
                            }
                        ) {
                            Text("⋮", fontSize = 24.sp)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            menuActions.forEachIndexed { index, action ->
                                if (index == menuActions.indexOf(ReviewMenuAction.SETTINGS)) {
                                    HorizontalDivider()
                                }
                                DropdownMenuItem(
                                    text = { Text(reviewActionLabel(action)) },
                                    onClick = {
                                        menuExpanded = false
                                        onMenuAction(action)
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            content(snackbarHostState)
        }
    }
    if (searchOpen) {
        ReviewSearchDialog(
            candidates = candidates,
            onDismiss = { searchOpen = false },
            onSelect = { id -> onSelectCandidate(id); searchOpen = false },
            onAdd = { name -> if (onAddCandidate(name)) searchOpen = false }
        )
    }
}

@Composable
private fun ReviewSearchDialog(
    candidates: List<Pair<Int, String>>,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
    onAdd: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val trimmed = query.trim()
    val matches = remember(candidates, trimmed) {
        findReviewCandidates(candidates, trimmed)
    }
    val exactMatch = matches.any { it.second.equals(trimmed, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.review_search_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.review_search_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (trimmed.isNotEmpty()) {
                    if (matches.isEmpty()) {
                        Text(
                            stringResource(R.string.review_search_no_matches),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                            items(matches, key = { it.first }) { candidate ->
                                Text(
                                    text = candidate.second,
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable { onSelect(candidate.first) }
                                        .padding(vertical = 12.dp),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(trimmed) },
                enabled = BabyNameDatabase.isValidCustomName(trimmed) && !exactMatch
            ) { Text(stringResource(R.string.review_add_name)) }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun reviewActionLabel(action: ReviewMenuAction): String = when (action) {
    ReviewMenuAction.SHUFFLE -> stringResource(R.string.menu_shuffle)
    ReviewMenuAction.DROP_UNRATED -> stringResource(R.string.menu_drop_unrated)
    ReviewMenuAction.DROP_WORST -> stringResource(R.string.menu_drop_worst_20pc)
    ReviewMenuAction.RESTORE_REMOVED -> stringResource(R.string.restore_removed_names)
    ReviewMenuAction.JUMP_START -> stringResource(R.string.menu_jump_start)
    ReviewMenuAction.JUMP_END -> stringResource(R.string.menu_jump_end)
    ReviewMenuAction.ABORT -> stringResource(R.string.menu_abort)
    ReviewMenuAction.EDIT_FILTERS -> stringResource(R.string.saved_runs_edit_filters)
    ReviewMenuAction.SETTINGS -> stringResource(R.string.menu_settings)
    ReviewMenuAction.TOP_NAMES -> stringResource(R.string.saved_runs_top_names)
}

@Composable
internal fun highlightedName(
    value: String,
    matches: List<ReviewMatch>
): androidx.compose.ui.text.AnnotatedString = androidx.compose.ui.text.buildAnnotatedString {
    var cursor = 0
    for (match in matches) {
        val start = match.begin.coerceIn(cursor, value.length)
        val end = (match.begin + match.length).coerceIn(start, value.length)
        append(value.substring(cursor, start))
        pushStyle(
            SpanStyle(
                background = MaterialTheme.colorScheme.primaryContainer,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        )
        append(value.substring(start, end))
        pop()
        cursor = end
    }
    append(value.substring(cursor))
}
