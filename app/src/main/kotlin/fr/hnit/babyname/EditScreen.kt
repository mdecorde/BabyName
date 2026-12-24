/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

internal data class EditFormState(
    val title: String,
    val genderSelection: BabyNameProject.GenderSelection,
    val includeNeutralNames: Boolean,
    val selectedOrigins: List<String>,
    val originsLogic: BabyNameProject.OriginsLogic,
    val pattern: String,
    val keepExistingNames: Boolean
)

private data class PatternInput(
    val pattern: Pattern?,
    val error: String?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditScreen(
    project: BabyNameProject,
    isNewProject: Boolean,
    origins: List<String>,
    existingNexts: List<Int>,
    existingScores: Map<Int, Float>,
    onCancel: () -> Unit,
    onSave: (EditFormState) -> Unit
) {
    val context = LocalContext.current
    var title by remember(project.iD) { mutableStateOf(project.getDisplayTitle(context)) }
    var hasCustomTitle by remember(project.iD) { mutableStateOf(!project.title.isNullOrBlank()) }
    var genderSelection by remember(project.iD) { mutableStateOf(project.genderSelection) }
    var includeNeutralNames by remember(project.iD) { mutableStateOf(project.includeNeutralNames) }
    var selectedOrigins by remember(project.iD) { mutableStateOf(project.originsSelection.toSet()) }
    var originsLogic by remember(project.iD) { mutableStateOf(project.originsSelectionLogic) }
    var patternText by remember(project.iD) { mutableStateOf(project.pattern.toString()) }
    var keepExistingNames by remember(project.iD) { mutableStateOf(true) }

    fun refreshGeneratedTitle() {
        if (!hasCustomTitle) {
            title = BabyNameProject.buildRunTitle(
                context,
                genderSelection,
                selectedOrigins.toList(),
                originsLogic,
                patternText.trim(),
                includeNeutralNames
            )
        }
    }

    val patternInput = remember(patternText) {
        try {
            PatternInput(Pattern.compile(patternText.trim()), null)
        } catch (e: PatternSyntaxException) {
            PatternInput(null, e.description)
        }
    }
    val matchingNameIds = remember(
        genderSelection,
        includeNeutralNames,
        selectedOrigins,
        originsLogic,
        patternInput.pattern
    ) {
        patternInput.pattern?.let {
            findMatchingNameIds(
                genderSelection,
                includeNeutralNames,
                selectedOrigins,
                originsLogic,
                it
            )
        }
    }
    val matchingCount = matchingNameIds?.let { matches ->
        if (keepExistingNames) {
            (matches + existingNexts + existingScores.keys).distinct().size
        } else {
            matches.distinct().size
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (isNewProject) R.string.create_run_title
                            else R.string.edit_run_title
                        )
                    )
                }
            )
        },
        bottomBar = {
            Surface(shadowElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                    Button(
                        onClick = {
                            onSave(
                                EditFormState(
                                    title = title,
                                    genderSelection = genderSelection,
                                    includeNeutralNames = includeNeutralNames,
                                    selectedOrigins = origins.filter { it in selectedOrigins },
                                    originsLogic = originsLogic,
                                    pattern = patternText,
                                    keepExistingNames = keepExistingNames
                                )
                            )
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Text(stringResource(R.string.save_changes))
                    }
                }
            }
        }
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                stringResource(
                    if (isNewProject) R.string.create_run_intro
                    else R.string.edit_run_intro
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        hasCustomTitle = true
                    },
                    label = { Text(stringResource(R.string.run_name)) },
                    singleLine = true,
                    isError = title.isBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (title.isBlank()) {
                    Text(
                        stringResource(R.string.run_name_required),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    matchingCount?.let { context.getString(R.string.names_counter, it) } ?: "???",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle(stringResource(R.string.genre))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GenderChoice.entries.forEach { choice ->
                        FilterChip(
                            selected = genderSelection == choice.selection,
                            onClick = {
                                genderSelection = choice.selection
                                if (choice.selection == BabyNameProject.GenderSelection.ALL ||
                                    choice.selection == BabyNameProject.GenderSelection.NEUTRAL
                                ) {
                                    includeNeutralNames = false
                                }
                                refreshGeneratedTitle()
                            },
                            label = { Text(stringResource(choice.label)) }
                        )
                    }
                }
                if (genderSelection == BabyNameProject.GenderSelection.MALE ||
                    genderSelection == BabyNameProject.GenderSelection.FEMALE
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = includeNeutralNames,
                                role = Role.Checkbox,
                                onValueChange = {
                                    includeNeutralNames = it
                                    refreshGeneratedTitle()
                                }
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = includeNeutralNames, onCheckedChange = null)
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(
                                stringResource(R.string.include_neutral_names),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                stringResource(R.string.include_neutral_names_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle(stringResource(R.string.origins))
                Text(
                    stringResource(R.string.origins_logic_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OriginLogicChoice(
                        label = stringResource(R.string.separator_or).uppercase(),
                        selected = originsLogic == BabyNameProject.OriginsLogic.OR,
                        onClick = {
                            originsLogic = BabyNameProject.OriginsLogic.OR
                            refreshGeneratedTitle()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OriginLogicChoice(
                        label = stringResource(R.string.separator_and).uppercase(),
                        selected = originsLogic == BabyNameProject.OriginsLogic.AND,
                        onClick = {
                            originsLogic = BabyNameProject.OriginsLogic.AND
                            refreshGeneratedTitle()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            RoundedCornerShape(12.dp)
                        ),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(origins, key = { it }) { origin ->
                        val checked = origin in selectedOrigins
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = checked,
                                    role = Role.Checkbox,
                                    onValueChange = { selected ->
                                        selectedOrigins = if (selected) {
                                            selectedOrigins + origin
                                        } else {
                                            selectedOrigins - origin
                                        }
                                        refreshGeneratedTitle()
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Text(
                                Origins.getLocaleOriginName(context, origin),
                                modifier = Modifier.padding(start = 8.dp),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = patternText,
                    onValueChange = {
                        patternText = it
                        refreshGeneratedTitle()
                    },
                    label = { Text(stringResource(R.string.pattern)) },
                    singleLine = true,
                    isError = patternInput.error != null,
                    supportingText = patternInput.error?.let { description ->
                        {
                            Text(
                                stringResource(R.string.name_pattern_malformed, description),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                PatternHelp()
            }

            if (existingNexts.isNotEmpty()) {
                KeepNamesChoice(
                    existingCount = existingNexts.size,
                    keepExistingNames = keepExistingNames,
                    onCheckedChange = { keepExistingNames = it }
                )
            }
        }
    }
}

private enum class GenderChoice(
    val selection: BabyNameProject.GenderSelection,
    val label: Int
) {
    ALL(BabyNameProject.GenderSelection.ALL, R.string.gender_all),
    MALE(BabyNameProject.GenderSelection.MALE, R.string.gender_male),
    FEMALE(BabyNameProject.GenderSelection.FEMALE, R.string.gender_female),
    NEUTRAL(BabyNameProject.GenderSelection.NEUTRAL, R.string.gender_neutral)
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun OriginLogicChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun KeepNamesChoice(
    existingCount: Int,
    keepExistingNames: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = keepExistingNames,
                    role = Role.Checkbox,
                    onValueChange = onCheckedChange
                )
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    stringResource(R.string.keep_existing_names, existingCount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.keep_existing_names_description),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    stringResource(
                        if (keepExistingNames) R.string.keep_existing_names_status
                        else R.string.reset_existing_names_status
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium
                )
            }
            Checkbox(checked = keepExistingNames, onCheckedChange = null)
        }
    }
}

@Composable
private fun PatternHelp() {
    val text = stringResource(R.string.pattern_help)
    val linkColor = MaterialTheme.colorScheme.primary
    val annotatedText = remember(text, linkColor) {
        val urlMatch = Regex("https?://\\S+").find(text)
        buildAnnotatedString {
            if (urlMatch == null) {
                append(text)
            } else {
                append(text.substring(0, urlMatch.range.first))
                withLink(
                    LinkAnnotation.Url(
                        url = urlMatch.value,
                        styles = TextLinkStyles(
                            style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
                        )
                    )
                ) {
                    append(urlMatch.value)
                }
                append(text.substring(urlMatch.range.last + 1))
            }
        }
    }
    Text(
        text = annotatedText,
        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    )
}

private fun findMatchingNameIds(
    genderSelection: BabyNameProject.GenderSelection,
    includeNeutralNames: Boolean,
    selectedOrigins: Set<String>,
    originsLogic: BabyNameProject.OriginsLogic,
    pattern: Pattern
): List<Int> {
    val filters = BabyNameProject().apply {
        this.genderSelection = genderSelection
        this.includeNeutralNames = includeNeutralNames
        this.originsSelection = ArrayList(selectedOrigins)
        this.originsSelectionLogic = originsLogic
        this.pattern = pattern
    }
    return buildList {
        for (i in 0 until MainActivity.database.size()) {
            if (filters.isNameValid(MainActivity.database.getName(i))) {
                add(i)
            }
        }
    }
}
