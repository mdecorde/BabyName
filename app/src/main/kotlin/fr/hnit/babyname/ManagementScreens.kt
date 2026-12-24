/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    nextOnRating: Boolean,
    judgmentMode: ReviewJudgmentMode,
    onJudgmentModeChanged: (ReviewJudgmentMode) -> Unit,
    onNextOnRatingChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    onDatabase: () -> Unit,
    onBackup: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.menu_settings)) },
                navigationIcon = { BackButton(onClick = onBack) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            AppSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.settings_judgment_mode),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = stringResource(R.string.settings_judgment_mode_summary),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ReviewJudgmentMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(
                                    selected = judgmentMode == mode,
                                    role = Role.RadioButton,
                                    onClick = { onJudgmentModeChanged(mode) }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = judgmentMode == mode, onClick = null)
                            Text(stringResource(
                                if (mode == ReviewJudgmentMode.STARS) R.string.settings_stars
                                else R.string.settings_reactions
                            ))
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                    Text(
                        text = stringResource(R.string.settings_next_on_rating),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .toggleable(
                                value = nextOnRating,
                                role = Role.Switch,
                                onValueChange = onNextOnRatingChanged
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_next_on_rating_summary),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(
                                    if (nextOnRating) R.string.enabled else R.string.disabled
                                ),
                                modifier = Modifier.padding(top = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Switch(
                            checked = nextOnRating,
                            onCheckedChange = null
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                    Text(
                        text = stringResource(R.string.settings_review_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = onDatabase,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(13.dp)
            ) {
                Text(stringResource(R.string.menu_database))
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onBackup,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.backup_title))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatabaseScreen(
    busy: Boolean,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onReplace: () -> Unit,
    onExport: () -> Unit,
    onReset: () -> Unit
) {
    var showResetConfirmation by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.menu_database)) },
                navigationIcon = { BackButton(onClick = onBack) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.database_summary_title),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(R.string.database_summary_description),
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (busy) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            AppSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.database_import_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    DatabaseAction(
                        title = stringResource(R.string.database_add_title),
                        description = stringResource(R.string.database_add_description),
                        buttonText = stringResource(R.string.button_add),
                        enabled = !busy,
                        onClick = onAdd
                    )
                    DatabaseAction(
                        title = stringResource(R.string.database_replace_title),
                        description = stringResource(R.string.database_replace_description),
                        buttonText = stringResource(R.string.button_replace),
                        enabled = !busy,
                        onClick = onReplace
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            AppSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.database_export_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    DatabaseAction(
                        title = stringResource(R.string.database_export_action),
                        description = stringResource(R.string.database_export_description),
                        buttonText = stringResource(R.string.button_export),
                        enabled = !busy,
                        onClick = onExport
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            AppSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.database_restore_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    DatabaseAction(
                        title = stringResource(R.string.database_reset_action),
                        description = stringResource(R.string.database_reset_description),
                        buttonText = stringResource(R.string.button_reset),
                        enabled = !busy,
                        onClick = { showResetConfirmation = true },
                        destructive = true
                    )
                }
            }
        }
    }

    if (showResetConfirmation) {
        AlertDialog(
            onDismissRequest = { showResetConfirmation = false },
            title = { Text(stringResource(R.string.database_reset_confirmation_title)) },
            text = { Text(stringResource(R.string.database_reset_confirmation_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirmation = false
                        onReset()
                    }
                ) {
                    Text(stringResource(R.string.button_reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmation = false }) {
                    Text(stringResource(R.string.button_abort))
                }
            }
        )
    }
}

@Composable
private fun DatabaseAction(
    title: String,
    description: String,
    buttonText: String,
    enabled: Boolean,
    onClick: () -> Unit,
    destructive: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                description,
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (destructive) {
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(13.dp)
            ) {
                Text(buttonText, color = MaterialTheme.colorScheme.error)
            }
        } else {
            Button(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(13.dp)
            ) {
                Text(buttonText)
            }
        }
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    val backDescription = stringResource(R.string.navigate_back)
    androidx.compose.material3.IconButton(
        onClick = onClick,
        modifier = Modifier.semantics {
            contentDescription = backDescription
        }
    ) {
        Text("‹", style = MaterialTheme.typography.headlineMedium)
    }
}
