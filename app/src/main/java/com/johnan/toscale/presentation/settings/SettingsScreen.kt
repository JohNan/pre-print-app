package com.johnan.toscale.presentation.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.johnan.toscale.BuildConfig
import com.johnan.toscale.R
import com.johnan.toscale.core.MeasurementUnit
import com.johnan.toscale.core.OutputDpi
import com.johnan.toscale.core.PaperOrientation
import com.johnan.toscale.core.PaperSize
import com.johnan.toscale.domain.model.AppThemeMode
import com.johnan.toscale.service.PrintServiceState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenSetupWizard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
    val printServiceState by viewModel.printServiceState.collectAsStateWithLifecycle()
    val canDrawOverlays by viewModel.canDrawOverlays.collectAsStateWithLifecycle()
    val areNotificationsEnabled by viewModel.areNotificationsEnabled.collectAsStateWithLifecycle()
    val donateUrl = stringResource(R.string.donate_url)
    val context = LocalContext.current
    val activity = context as? Activity
    var hasRequestedNotificationPermission by remember { mutableStateOf(false) }

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            hasRequestedNotificationPermission = true
            viewModel.refreshServiceStatus()
        }

    val isNotificationsPermanentlyDenied =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            hasRequestedNotificationPermission &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshServiceStatus()
    }

    Scaffold(
        modifier = modifier,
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
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_section_appearance),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            item {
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
                                    selected = userSettings.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(text = stringResource(labelRes)) },
                                )
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_dynamic_color_title),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_dynamic_color_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = userSettings.dynamicColor,
                                    onCheckedChange = viewModel::setDynamicColor,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.settings_section_defaults),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_default_paper_size),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PaperSize.entries.forEach { size ->
                                FilterChip(
                                    selected = userSettings.paperSize == size,
                                    onClick = { viewModel.setDefaultPaperSize(size) },
                                    label = { Text(text = size.displayName) },
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.settings_default_orientation),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val orientations = PaperOrientation.entries
                            orientations.forEachIndexed { index, orientation ->
                                val labelRes =
                                    when (orientation) {
                                        PaperOrientation.PORTRAIT -> R.string.editor_orientation_portrait
                                        PaperOrientation.LANDSCAPE -> R.string.editor_orientation_landscape
                                    }
                                SegmentedButton(
                                    selected = userSettings.paperOrientation == orientation,
                                    onClick = { viewModel.setDefaultPaperOrientation(orientation) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = orientations.size),
                                ) {
                                    Text(text = stringResource(labelRes))
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.settings_default_unit),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val units = MeasurementUnit.entries
                            units.forEachIndexed { index, unit ->
                                SegmentedButton(
                                    selected = userSettings.measurementUnit == unit,
                                    onClick = { viewModel.setDefaultMeasurementUnit(unit) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = units.size),
                                ) {
                                    Text(text = unit.suffix)
                                }
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.settings_default_safe_margin,
                                        String.format(Locale.US, "%.1f", userSettings.safeMarginMm),
                                    ),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Slider(
                                value = userSettings.safeMarginMm,
                                onValueChange = viewModel::setDefaultSafeMarginMm,
                                valueRange = 0f..20f,
                            )
                        }

                        Text(
                            text = stringResource(R.string.settings_default_dpi),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val dpis = OutputDpi.entries
                            dpis.forEachIndexed { index, dpi ->
                                SegmentedButton(
                                    selected = userSettings.outputDpi == dpi,
                                    onClick = { viewModel.setDefaultOutputDpi(dpi) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = dpis.size),
                                ) {
                                    Text(text = stringResource(R.string.editor_dpi_format, dpi.dpi))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_auto_trim_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.settings_auto_trim_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = userSettings.autoTrimIncomingPdf,
                                onCheckedChange = viewModel::setAutoTrimIncomingPdf,
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.settings_section_virtual_printer),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_printer_help_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_print_service_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text =
                                        stringResource(
                                            when (printServiceState) {
                                                PrintServiceState.ENABLED -> R.string.settings_print_service_enabled
                                                PrintServiceState.DISABLED -> R.string.settings_print_service_disabled
                                                PrintServiceState.UNKNOWN -> R.string.settings_print_service_unknown
                                            },
                                        ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    runCatching { context.startActivity(viewModel.printSettingsIntent()) }
                                },
                            ) {
                                Text(text = stringResource(R.string.action_open_print_settings))
                            }
                            OutlinedButton(onClick = onOpenSetupWizard) {
                                Text(text = stringResource(R.string.action_run_setup_wizard))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_notifications_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text =
                                        stringResource(
                                            if (areNotificationsEnabled) {
                                                R.string.settings_notifications_enabled
                                            } else {
                                                R.string.settings_notifications_disabled
                                            },
                                        ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!areNotificationsEnabled) {
                                val openSettingsInstead =
                                    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                                        isNotificationsPermanentlyDenied
                                TextButton(
                                    onClick = {
                                        if (openSettingsInstead) {
                                            runCatching {
                                                context.startActivity(viewModel.notificationSettingsIntent())
                                            }
                                        } else {
                                            notificationPermissionLauncher.launch(
                                                Manifest.permission.POST_NOTIFICATIONS,
                                            )
                                        }
                                    },
                                ) {
                                    Text(
                                        text =
                                            stringResource(
                                                if (openSettingsInstead) {
                                                    R.string.action_open_settings
                                                } else {
                                                    R.string.action_grant_permission
                                                },
                                            ),
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_overlay_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text =
                                        stringResource(
                                            if (canDrawOverlays) {
                                                R.string.settings_overlay_enabled
                                            } else {
                                                R.string.settings_overlay_disabled
                                            },
                                        ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!canDrawOverlays) {
                                TextButton(
                                    onClick = {
                                        runCatching { context.startActivity(viewModel.overlayPermissionIntent()) }
                                    },
                                ) {
                                    Text(text = stringResource(R.string.action_enable))
                                }
                            }
                        }
                    }
                }
            }

            if (BuildConfig.ALLOW_EXTERNAL_DONATIONS) {
                item {
                    Text(
                        text = stringResource(R.string.settings_section_support),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                item {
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
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_donate_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.settings_donate_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = {
                                    runCatching {
                                        val intent =
                                            Intent(Intent.ACTION_VIEW, donateUrl.toUri())
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    }
                                },
                                modifier = Modifier.testTag("settings_donate_button"),
                            ) {
                                Text(text = stringResource(R.string.settings_donate_action))
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.settings_section_about),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            item {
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
}
