/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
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
    val reaction: Reaction? = null,
    val meaning: NameMeaningMatch? = null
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
        subtitle = stringResource(R.string.review_visible_count, if (name == null) 0 else 1, total),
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = name,
                                    modifier = Modifier.weight(1f, fill = false),
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                SpeakNameButton(name = name, onSpeak = onSpeak)
                            }
                            meaning?.let { MeaningText(it) }
                            if (meaning == null) {
                                TextButton(
                                    onClick = { onSearchWiktionary(name) },
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Text(stringResource(R.string.review_search_wiktionary), textAlign = TextAlign.Center)
                                }
                            }
                            if (details.isNotBlank()) {
                                Text(
                                    text = details.trimEnd(),
                                    modifier = Modifier.padding(top = 12.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (origins.isNotBlank()) {
                                Text(
                                    text = origins,
                                    modifier = Modifier.padding(top = 8.dp),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (judgmentMode == ReviewJudgmentMode.STARS) {
                    Text(
                        text = stringResource(R.string.review_rating_label),
                        modifier = Modifier.padding(top = 20.dp),
                        style = MaterialTheme.typography.titleMedium
                    )
                    FlipRatingControl(
                        rating = rating,
                        revision = revision,
                        enabled = name != null,
                        name = name.orEmpty(),
                        onRatingChange = onRatingChange
                    )
                } else {
                    Spacer(Modifier.height(20.dp))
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

@Composable
internal fun FlipRatingControl(
    rating: Float,
    revision: Int,
    enabled: Boolean,
    name: String = "",
    onRatingChange: (Float) -> Unit
) {
    var draft by remember(revision, rating) { mutableFloatStateOf(rating) }
    val description = stringResource(R.string.review_rating_accessibility, name)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(draft, 0f..7f, 13)
                if (!enabled) disabled()
                else setProgress { value ->
                    val next = (value.coerceIn(0f, 7f) * 2).roundToInt() / 2f
                    draft = next
                    onRatingChange(next)
                    true
                }
            }
            .pointerInput(enabled, revision, rtl) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dragging = false
                    var cancelled = down.isConsumed
                    var finished = false
                    while (!finished && !cancelled) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || change.isConsumed) {
                            cancelled = true
                        } else {
                            val position = change.position
                            val delta = position - down.position
                            if (!dragging && abs(delta.y) > viewConfiguration.touchSlop &&
                                abs(delta.y) > abs(delta.x)
                            ) {
                                cancelled = true
                            } else {
                                if (!dragging && abs(delta.x) > viewConfiguration.touchSlop) dragging = true
                                if (dragging) {
                                    change.consume()
                                    draft = ratingForPosition(position.x, size.width.toFloat(), rtl)
                                }
                                if (!change.pressed) {
                                    change.consume()
                                    draft = ratingForPosition(position.x, size.width.toFloat(), rtl)
                                    onRatingChange(draft)
                                    finished = true
                                }
                            }
                        }
                    }
                    if (cancelled) draft = rating
                }
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (star in 1..7) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                RatingStar((draft - (star - 1)).coerceIn(0f, 1f), enabled)
            }
        }
    }
    Text(
        text = stringResource(R.string.review_rating_draft, draft),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

internal fun ratingForPosition(x: Float, width: Float, rtl: Boolean): Float {
    if (width <= 0f) return 0f
    val fraction = (x / width).coerceIn(0f, 1f).let { if (rtl) 1f - it else it }
    return (fraction * 14).roundToInt() / 2f
}

@Composable
private fun RatingStar(fill: Float, enabled: Boolean) {
    val activeColor = MaterialTheme.colorScheme.primary
    val outlineColor = MaterialTheme.colorScheme.onSurfaceVariant
    val alpha = if (enabled) 1f else 0.38f
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.fillMaxWidth().height(28.dp)) {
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
        val left = center.x - outerRadius
        val right = center.x + outerRadius
        clipRect(
            left = if (rtl) right - 2 * outerRadius * fill else left,
            right = if (rtl) right else left + 2 * outerRadius * fill
        ) {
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
        subtitle = stringResource(R.string.review_visible_count, items.size, total),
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
        LaunchedEffect(scrollTarget) {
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
            Spacer(Modifier.height(8.dp))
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
                    ReviewSwipeContainer(
                        reactionMode = judgmentMode == ReviewJudgmentMode.REACTIONS,
                        onReaction = { onReactionChange(item.id, it) },
                        onRemove = {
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
                        }
                    ) {
                        AppSurfaceCard(modifier = Modifier.fillMaxWidth()) {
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
                                    SpeakNameButton(name = item.name, onSpeak = onSpeak)
                                    if (judgmentMode == ReviewJudgmentMode.STARS) {
                                        Text(
                                            text = stringResource(R.string.review_rating_value, item.score),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                                item.meaning?.let { MeaningText(it) }
                                if (item.details.isNotBlank()) {
                                    Text(
                                        text = item.details.trimEnd(),
                                        modifier = Modifier.fillMaxWidth()
                                            .clickable { onDetails(item.name, item.details) }
                                            .padding(top = 8.dp),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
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
                                    FlipRatingControl(item.score, item.id, true, item.name) {
                                        onRatingChange(item.id, it)
                                    }
                                } else {
                                    Spacer(Modifier.height(8.dp))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewSwipeContainer(
    reactionMode: Boolean,
    onReaction: (Reaction) -> Unit,
    onRemove: () -> Unit,
    content: @Composable () -> Unit
) {
    if (!reactionMode) {
        val dismissState = rememberSwipeToDismissBoxState()
        val currentRemove by rememberUpdatedState(onRemove)
        LaunchedEffect(dismissState.currentValue) {
            if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
                currentRemove()
                dismissState.reset()
            }
        }
        val removing = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = false,
            backgroundContent = {
                Box(
                    Modifier.fillMaxSize()
                        .background(
                            if (removing) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(20.dp)
                        ).padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    if (removing) Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        ) { content() }
    } else {
        var width by remember { mutableIntStateOf(0) }
        var offset by remember { mutableFloatStateOf(0f) }
        val currentReaction by rememberUpdatedState(onReaction)
        val currentRemove by rememberUpdatedState(onRemove)
        val action = swipeReactionAction(offset, width.toFloat())
        Box(
            Modifier.fillMaxWidth().testTag("reactionSwipe").onSizeChanged { width = it.width }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            offset = (offset + amount).coerceIn(-size.width.toFloat(), size.width.toFloat())
                        },
                        onDragCancel = { offset = 0f },
                        onDragEnd = {
                            when (swipeReactionAction(offset, width.toFloat())) {
                                ReviewSwipeAction.LOVE -> currentReaction(Reaction.LOVE)
                                ReviewSwipeAction.PASS -> currentReaction(Reaction.PASS)
                                ReviewSwipeAction.REMOVE -> currentRemove()
                                null -> Unit
                            }
                            offset = 0f
                        }
                    )
                }
        ) {
            if (offset != 0f) {
                val removing = action == ReviewSwipeAction.REMOVE
                Box(
                    Modifier.matchParentSize()
                        .background(
                            if (removing) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.secondaryContainer,
                            RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 20.dp),
                    contentAlignment = if (offset > 0) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight
                ) {
                    Text(
                        text = stringResource(
                            when (action) {
                                ReviewSwipeAction.REMOVE -> R.string.remove
                                ReviewSwipeAction.LOVE -> R.string.reaction_love
                                ReviewSwipeAction.PASS -> R.string.reaction_pass
                                null -> if (offset > 0) R.string.reaction_love else R.string.reaction_pass
                            }
                        ),
                        color = if (removing) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            Box(Modifier.offset { IntOffset(offset.roundToInt(), 0) }) { content() }
        }
    }
}

internal enum class ReviewSwipeAction { LOVE, PASS, REMOVE }

internal fun swipeReactionAction(offset: Float, width: Float): ReviewSwipeAction? {
    if (width <= 0f) return null
    val distance = abs(offset) / width
    return when {
        distance >= 0.75f -> ReviewSwipeAction.REMOVE
        distance >= 0.25f -> if (offset > 0) ReviewSwipeAction.LOVE else ReviewSwipeAction.PASS
        else -> null
    }
}

@Composable
internal fun ReactionControl(
    name: String,
    reaction: Reaction?,
    enabled: Boolean,
    onChange: (Reaction) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Reaction.PASS, Reaction.MAYBE, Reaction.LOVE).forEach { value ->
            val label = stringResource(reactionLabel(value))
            val description = stringResource(R.string.reaction_accessibility, label, name)
            FilterChip(
                selected = reaction == value,
                onClick = { onChange(value) },
                enabled = enabled,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                    contentDescription = description
                },
                label = {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Icon(painterResource(when (value) {
                            Reaction.PASS -> R.drawable.ic_review_pass
                            Reaction.MAYBE -> R.drawable.ic_review_maybe
                            Reaction.LOVE -> R.drawable.ic_review_love
                        }), contentDescription = null)
                    }
                }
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
    IconButton(
        onClick = { onSpeak(name) },
        modifier = Modifier.semantics { contentDescription = description }
    ) {
        Icon(painterResource(R.drawable.ic_review_speak), contentDescription = null)
    }
}

@Composable
private fun MeaningText(match: NameMeaningMatch) {
    val text = if (match.matchType == NameMeaningMatchType.VARIANT) {
        stringResource(R.string.review_name_meaning_variant, match.sourceName.replaceFirstChar { it.titlecase() }, match.meaning)
    } else {
        stringResource(R.string.review_name_meaning, match.meaning)
    }
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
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
    subtitle: String,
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
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            subtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                    IconButton(onClick = { searchOpen = true }) {
                        Icon(painterResource(R.drawable.ic_review_search), contentDescription = stringResource(R.string.review_search_action))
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
