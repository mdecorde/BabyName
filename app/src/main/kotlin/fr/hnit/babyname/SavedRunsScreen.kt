/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SavedRunsLightColors = lightColorScheme(
    primary = Color(0xFF514B8A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8E4FF),
    onPrimaryContainer = Color(0xFF302B60),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B20),
    surfaceVariant = Color(0xFFF7F6FA),
    onSurfaceVariant = Color(0xFF666471),
    outline = Color(0xFFC8C5D1),
    outlineVariant = Color(0xFFE5E2EB),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1C1B20)
)

private val SavedRunsDarkColors = darkColorScheme(
    primary = Color(0xFFC8C1FF),
    onPrimary = Color(0xFF2A245D),
    primaryContainer = Color(0xFF3D376E),
    onPrimaryContainer = Color(0xFFE8E4FF),
    surface = Color(0xFF1C1B20),
    onSurface = Color(0xFFE6E1E9),
    surfaceVariant = Color(0xFF2D2B33),
    onSurfaceVariant = Color(0xFFC8C5D1),
    outline = Color(0xFF918E9A),
    outlineVariant = Color(0xFF4B4852),
    background = Color(0xFF1C1B20),
    onBackground = Color(0xFFE6E1E9)
)

internal enum class NameReviewMode {
    SCROLL,
    FLIP
}

private data class SavedRunItem(
    val project: BabyNameProject,
    val summary: SavedRunSummary
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SavedRunsScreen(
    projects: List<BabyNameProject>,
    projectRevision: Int,
    projectsLoaded: Boolean,
    onReviewNames: (BabyNameProject, NameReviewMode) -> Unit,
    onEditFilters: (BabyNameProject) -> Unit,
    onClone: (BabyNameProject) -> Unit,
    onResetScores: (BabyNameProject) -> Unit,
    onDelete: (BabyNameProject) -> Unit,
    onShowTopNames: (BabyNameProject) -> Unit,
    onNewRun: () -> Unit,
    onSettings: () -> Unit,
    onDatabase: () -> Unit,
    onAbout: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = isSystemInDarkTheme()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterName by rememberSaveable { mutableStateOf(SavedRunFilter.ALL.name) }
    var appMenuExpanded by remember { mutableStateOf(false) }
    val selectedFilter = SavedRunFilter.valueOf(selectedFilterName)

    val runs = remember(projectRevision, projectsLoaded, context) {
        projects.map { project ->
            SavedRunItem(project, project.toSavedRunSummary(context))
        }
    }
    val visibleRuns = remember(runs, searchQuery, selectedFilter) {
        runs.filter { it.summary.matches(searchQuery, selectedFilter) }
    }

    MaterialTheme(
        colorScheme = if (isDarkTheme) SavedRunsDarkColors else SavedRunsLightColors
    ) {
        Scaffold(
            modifier = Modifier.imePadding(),
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.saved_runs_title),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = stringResource(R.string.saved_runs_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        Box {
                            IconButton(
                                onClick = { appMenuExpanded = true },
                                modifier = Modifier.semantics {
                                    contentDescription =
                                        context.getString(R.string.saved_runs_app_menu)
                                }
                            ) {
                                Text(
                                    text = "⋮",
                                    fontSize = 24.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                            DropdownMenu(
                                expanded = appMenuExpanded,
                                onDismissRequest = { appMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.saved_runs_new_run)) },
                                    onClick = {
                                        appMenuExpanded = false
                                        onNewRun()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_settings)) },
                                    onClick = {
                                        appMenuExpanded = false
                                        onSettings()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_database)) },
                                    onClick = {
                                        appMenuExpanded = false
                                        onDatabase()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_about)) },
                                    onClick = {
                                        appMenuExpanded = false
                                        onAbout()
                                    }
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                Button(
                    onClick = onNewRun,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(17.dp)
                ) {
                    Text(stringResource(R.string.saved_runs_new_run))
                }
            }
        ) { contentPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(horizontal = 18.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .semantics {
                            contentDescription =
                                context.getString(R.string.saved_runs_search)
                        },
                    placeholder = {
                        Text(stringResource(R.string.saved_runs_search))
                    },
                    leadingIcon = {
                        Text(
                            text = "⌕",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 22.sp
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SavedRunFilter.entries.forEach { filter ->
                        val count = when (filter) {
                            SavedRunFilter.ALL -> runs.size
                            SavedRunFilter.IN_PROGRESS -> runs.count { !it.summary.isRated }
                            SavedRunFilter.RATED -> runs.count { it.summary.isRated }
                        }
                        FilterChip(
                            selected = filter == selectedFilter,
                            onClick = { selectedFilterName = filter.name },
                            label = {
                                Text("${stringResource(filter.labelResource)} $count")
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.saved_runs_section_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.saved_runs_run_count,
                            visibleRuns.size,
                            visibleRuns.size
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                when {
                    !projectsLoaded -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(stringResource(R.string.loading))
                        }
                    }

                    runs.isEmpty() -> {
                        EmptyRunsMessage(
                            message = stringResource(R.string.saved_runs_empty),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    visibleRuns.isEmpty() -> {
                        EmptyRunsMessage(
                            message = stringResource(R.string.saved_runs_no_match),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(visibleRuns, key = { it.project.iD }) { run ->
                                SavedRunCard(
                                    run = run,
                                    onReviewNames = onReviewNames,
                                    onEditFilters = onEditFilters,
                                    onClone = onClone,
                                    onResetScores = onResetScores,
                                    onDelete = onDelete,
                                    onShowTopNames = onShowTopNames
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
private fun SavedRunCard(
    run: SavedRunItem,
    onReviewNames: (BabyNameProject, NameReviewMode) -> Unit,
    onEditFilters: (BabyNameProject) -> Unit,
    onClone: (BabyNameProject) -> Unit,
    onResetScores: (BabyNameProject) -> Unit,
    onDelete: (BabyNameProject) -> Unit,
    onShowTopNames: (BabyNameProject) -> Unit
) {
    val context = LocalContext.current
    var runMenuExpanded by remember(run.project.iD) { mutableStateOf(false) }
    val project = run.project
    val summary = run.summary

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (summary.criteria.isNotEmpty()) {
                        Text(
                            text = summary.criteria,
                            modifier = Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box {
                    IconButton(
                        onClick = { runMenuExpanded = true },
                        modifier = Modifier.semantics {
                            contentDescription = context.getString(
                                R.string.saved_runs_run_menu,
                                summary.title
                            )
                        }
                    ) {
                        Text(
                            text = "⋮",
                            fontSize = 22.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = runMenuExpanded,
                        onDismissRequest = { runMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.saved_runs_clone)) },
                            onClick = {
                                runMenuExpanded = false
                                onClone(project)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.saved_runs_reset_scores)) },
                            onClick = {
                                runMenuExpanded = false
                                onResetScores(project)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.saved_runs_top_names)) },
                            onClick = {
                                runMenuExpanded = false
                                onShowTopNames(project)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.saved_runs_delete)) },
                            onClick = {
                                runMenuExpanded = false
                                onDelete(project)
                            }
                        )
                    }
                }
            }

            Text(
                text = pluralStringResource(
                    R.plurals.saved_runs_name_count,
                    summary.totalNames,
                    summary.totalNames
                ),
                modifier = Modifier.padding(top = 12.dp, bottom = 7.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            LinearProgressIndicator(
                progress = { summary.ratedPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outlineVariant
            )
            Text(
                text = if (summary.isRated) {
                    stringResource(R.string.saved_runs_all_rated)
                } else {
                    stringResource(R.string.saved_runs_rated_percent, summary.ratedPercent)
                },
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (summary.bestName != null) {
                Text(
                    text = stringResource(
                        R.string.saved_runs_best_match,
                        summary.bestName
                    ),
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                if (maxWidth < 330.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReviewNamesButton(
                            project = project,
                            onReviewNames = onReviewNames,
                            modifier = Modifier.fillMaxWidth()
                        )
                        EditFiltersButton(
                            project = project,
                            onEditFilters = onEditFilters,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReviewNamesButton(
                            project = project,
                            onReviewNames = onReviewNames,
                            modifier = Modifier.weight(1f)
                        )
                        EditFiltersButton(
                            project = project,
                            onEditFilters = onEditFilters,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewNamesButton(
    project: BabyNameProject,
    onReviewNames: (BabyNameProject, NameReviewMode) -> Unit,
    modifier: Modifier
) {
    var reviewMenuExpanded by remember(project.iD) { mutableStateOf(false) }

    Box(modifier = modifier) {
        Button(
            onClick = { reviewMenuExpanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
            shape = RoundedCornerShape(13.dp)
        ) {
            Text(
                text = stringResource(R.string.saved_runs_review_names),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        DropdownMenu(
            expanded = reviewMenuExpanded,
            onDismissRequest = { reviewMenuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.saved_runs_review_scroll)) },
                onClick = {
                    reviewMenuExpanded = false
                    onReviewNames(project, NameReviewMode.SCROLL)
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.saved_runs_review_flip)) },
                onClick = {
                    reviewMenuExpanded = false
                    onReviewNames(project, NameReviewMode.FLIP)
                }
            )
        }
    }
}

@Composable
private fun EditFiltersButton(
    project: BabyNameProject,
    onEditFilters: (BabyNameProject) -> Unit,
    modifier: Modifier
) {
    OutlinedButton(
        onClick = { onEditFilters(project) },
        modifier = modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        shape = RoundedCornerShape(13.dp)
    ) {
        Text(
            text = stringResource(R.string.saved_runs_edit_filters),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyRunsMessage(message: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private val SavedRunFilter.labelResource: Int
    get() = when (this) {
        SavedRunFilter.ALL -> R.string.saved_runs_filter_all
        SavedRunFilter.IN_PROGRESS -> R.string.saved_runs_filter_in_progress
        SavedRunFilter.RATED -> R.string.saved_runs_filter_rated
    }

private fun BabyNameProject.toSavedRunSummary(context: android.content.Context): SavedRunSummary {
    val title = getDisplayTitle(context)
    val criteria = if (this.title.isNullOrBlank()) {
        ""
    } else {
        BabyNameProject.buildRunTitle(
            context,
            genderSelection,
            originsSelection,
            originsSelectionLogic,
            pattern.toString(),
            includeNeutralNames
        )
    }

    return SavedRunSummary(
        title = title,
        criteria = criteria,
        totalNames = nexts.size,
        ratedNames = scores.size,
        bestName = if (MainActivity.database.isLoaded) getBest()?.name else null
    )
}
