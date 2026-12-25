package com.johnan.template.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.johnan.template.BuildConfig
import com.johnan.template.R
import com.johnan.template.domain.model.AppThemeMode
import com.johnan.template.service.UpdateCheckResult
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_section_appearance),
                style = MaterialTheme.typography.titleMedium,
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_theme_label),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            val labelRes =
                                when (mode) {
                                    AppThemeMode.SYSTEM -> R.string.settings_theme_system
                                    AppThemeMode.LIGHT -> R.string.settings_theme_light
                                    AppThemeMode.DARK -> R.string.settings_theme_dark
                                }
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(text = stringResource(labelRes)) },
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.settings_section_updates),
                style = MaterialTheme.typography.titleMedium,
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_app_updates_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        val statusText =
                            when {
                                updateState.isChecking ->
                                    stringResource(R.string.settings_app_updates_checking)
                                updateState.isFlexibleUpdateDownloaded ->
                                    stringResource(R.string.settings_app_updates_ready)
                                updateState.isDownloading ->
                                    stringResource(R.string.settings_app_updates_downloading)
                                updateState.isUpdateAvailable ->
                                    stringResource(
                                        R.string.settings_app_updates_available,
                                        updateState.availableVersionCode,
                                    )
                                updateState.lastCheckResult == UpdateCheckResult.UP_TO_DATE ->
                                    stringResource(R.string.settings_app_updates_up_to_date)
                                updateState.lastCheckResult == UpdateCheckResult.ERROR ->
                                    stringResource(R.string.settings_app_updates_error)
                                else ->
                                    stringResource(R.string.settings_app_updates_desc_idle)
                            }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (updateState.isFlexibleUpdateDownloaded) {
                        TextButton(onClick = viewModel::installDownloadedUpdate) {
                            Text(text = stringResource(R.string.settings_app_updates_restart_action))
                        }
                    } else {
                        TextButton(
                            onClick = viewModel::checkForUpdates,
                            enabled = !updateState.isChecking,
                        ) {
                            Text(text = stringResource(R.string.settings_app_updates_check_action))
                        }
                    }
                }
            }

            Text(
                text =
                    stringResource(
                        R.string.settings_version_format,
                        BuildConfig.VERSION_NAME,
                        BuildConfig.VERSION_CODE,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
