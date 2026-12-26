package com.johnan.preprint.presentation.onboarding

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.johnan.preprint.R
import com.johnan.preprint.service.PrintServiceState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    isReplay: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.markNotificationPermissionRequested()
            viewModel.refreshStatuses()
        }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshStatuses()
    }

    BackHandler(enabled = uiState.currentStep != OnboardingStep.WELCOME) {
        viewModel.previousStep()
    }

    val finishAction = {
        if (isReplay) {
            onFinished()
        } else {
            viewModel.completeOnboarding(onFinished)
        }
    }

    val isPermanentlyDenied =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            uiState.hasRequestedNotificationPermission &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)

    val requestNotificationsAction: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isPermanentlyDenied) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            runCatching { context.startActivity(viewModel.notificationSettingsIntent()) }
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = (uiState.currentStep.ordinal + 1).toFloat() / OnboardingStep.entries.size.toFloat(),
        label = "onboarding_progress",
    )

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text =
                            stringResource(
                                R.string.onboarding_step_format,
                                uiState.currentStep.ordinal + 1,
                                OnboardingStep.entries.size,
                            ),
                    )
                },
                actions = {
                    TextButton(onClick = finishAction) {
                        Text(
                            text =
                                stringResource(
                                    if (isReplay) R.string.onboarding_close else R.string.onboarding_skip,
                                ),
                        )
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 2.dp) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (uiState.currentStep) {
                        OnboardingStep.WELCOME -> {
                            Button(
                                onClick = viewModel::nextStep,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(text = stringResource(R.string.onboarding_get_started))
                            }
                        }

                        OnboardingStep.PRINT_SERVICE -> {
                            OutlinedButton(onClick = viewModel::previousStep) {
                                Text(text = stringResource(R.string.action_back))
                            }
                            Button(
                                onClick = viewModel::nextStep,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(text = stringResource(R.string.onboarding_continue))
                            }
                        }

                        OnboardingStep.PERMISSIONS -> {
                            OutlinedButton(onClick = viewModel::previousStep) {
                                Text(text = stringResource(R.string.action_back))
                            }
                            Button(
                                onClick = finishAction,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(text = stringResource(R.string.onboarding_finish))
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
        ) {
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth(),
            )

            AnimatedContent(
                targetState = uiState.currentStep,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val enterOffset = { fullWidth: Int -> if (forward) fullWidth / 4 else -fullWidth / 4 }
                    val exitOffset = { fullWidth: Int -> if (forward) -fullWidth / 4 else fullWidth / 4 }
                    (slideInHorizontally(initialOffsetX = enterOffset) + fadeIn())
                        .togetherWith(slideOutHorizontally(targetOffsetX = exitOffset) + fadeOut())
                },
                modifier = Modifier.weight(1f),
                label = "onboarding_step",
            ) { step ->
                when (step) {
                    OnboardingStep.WELCOME -> WelcomeStep()
                    OnboardingStep.PRINT_SERVICE ->
                        PrintServiceStep(
                            printServiceState = uiState.printServiceState,
                            onOpenPrintSettings = {
                                runCatching { context.startActivity(viewModel.printSettingsIntent()) }
                            },
                        )

                    OnboardingStep.PERMISSIONS ->
                        PermissionsStep(
                            areNotificationsEnabled = uiState.areNotificationsEnabled,
                            canDrawOverlays = uiState.canDrawOverlays,
                            openNotificationSettingsInstead =
                                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || isPermanentlyDenied,
                            onRequestNotifications = requestNotificationsAction,
                            onEnableOverlay = {
                                runCatching { context.startActivity(viewModel.overlayPermissionIntent()) }
                            },
                        )
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Surface(
            modifier = Modifier.size(96.dp),
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 4.dp,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_background),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = stringResource(R.string.brand_name),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_welcome_title),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.onboarding_welcome_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HighlightRow(
                icon = Icons.Outlined.Straighten,
                title = stringResource(R.string.onboarding_highlight_exact_title),
                description = stringResource(R.string.onboarding_highlight_exact_desc),
            )
            HighlightRow(
                icon = Icons.Outlined.Print,
                title = stringResource(R.string.onboarding_highlight_printer_title),
                description = stringResource(R.string.onboarding_highlight_printer_desc),
            )
            HighlightRow(
                icon = Icons.Outlined.PictureAsPdf,
                title = stringResource(R.string.onboarding_highlight_pdf_title),
                description = stringResource(R.string.onboarding_highlight_pdf_desc),
            )
        }
    }
}

@Composable
private fun HighlightRow(
    icon: ImageVector,
    title: String,
    description: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier =
                    Modifier
                        .padding(10.dp)
                        .size(24.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PrintServiceStep(
    printServiceState: PrintServiceState,
    onOpenPrintSettings: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(20.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Print,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier =
                    Modifier
                        .padding(16.dp)
                        .size(36.dp),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_printer_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.onboarding_printer_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        PrintServiceStatusCard(printServiceState = printServiceState)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NumberedStepRow(
                    number = 1,
                    text = stringResource(R.string.onboarding_printer_step_1),
                )
                NumberedStepRow(
                    number = 2,
                    text = stringResource(R.string.onboarding_printer_step_2),
                )
                NumberedStepRow(
                    number = 3,
                    text = stringResource(R.string.onboarding_printer_step_3),
                )
            }
        }

        FilledTonalButton(
            onClick = onOpenPrintSettings,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Outlined.Print,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.action_open_print_settings))
        }
    }
}

@Composable
private fun PrintServiceStatusCard(printServiceState: PrintServiceState) {
    val (containerColor, contentColor, icon, textRes) =
        when (printServiceState) {
            PrintServiceState.ENABLED ->
                StatusPresentation(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    icon = Icons.Outlined.CheckCircle,
                    textRes = R.string.print_service_status_enabled,
                )

            PrintServiceState.DISABLED ->
                StatusPresentation(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    icon = Icons.Outlined.Info,
                    textRes = R.string.print_service_status_disabled,
                )

            PrintServiceState.UNKNOWN ->
                StatusPresentation(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = Icons.Outlined.Info,
                    textRes = R.string.print_service_status_unknown,
                )
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
            )
            Text(
                text = stringResource(textRes),
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
            )
        }
    }
}

private data class StatusPresentation(
    val containerColor: Color,
    val contentColor: Color,
    val icon: ImageVector,
    val textRes: Int,
)

@Composable
private fun NumberedStepRow(
    number: Int,
    text: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.size(28.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PermissionsStep(
    areNotificationsEnabled: Boolean,
    canDrawOverlays: Boolean,
    openNotificationSettingsInstead: Boolean,
    onRequestNotifications: () -> Unit,
    onEnableOverlay: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(20.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier =
                    Modifier
                        .padding(16.dp)
                        .size(36.dp),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_permissions_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.onboarding_permissions_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        PermissionCard(
            title = stringResource(R.string.settings_notifications_title),
            description = stringResource(R.string.onboarding_notifications_desc),
            badgeText = null,
            statusText =
                stringResource(
                    if (areNotificationsEnabled) {
                        R.string.onboarding_status_allowed
                    } else {
                        R.string.onboarding_status_not_allowed
                    },
                ),
            isGranted = areNotificationsEnabled,
            actionLabel =
                if (openNotificationSettingsInstead) {
                    stringResource(R.string.action_open_settings)
                } else {
                    stringResource(R.string.action_grant_permission)
                },
            onAction = onRequestNotifications,
        )

        PermissionCard(
            title = stringResource(R.string.settings_overlay_title),
            description = stringResource(R.string.onboarding_overlay_desc),
            badgeText = stringResource(R.string.onboarding_optional_badge),
            statusText =
                stringResource(
                    if (canDrawOverlays) {
                        R.string.onboarding_status_allowed
                    } else {
                        R.string.onboarding_status_optional
                    },
                ),
            isGranted = canDrawOverlays,
            actionLabel = stringResource(R.string.action_enable),
            onAction = onEnableOverlay,
        )

        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    badgeText: String?,
    statusText: String,
    isGranted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (badgeText != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                StatusPill(
                    text = statusText,
                    isPositive = isGranted,
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!isGranted) {
                FilledTonalButton(onClick = onAction) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    isPositive: Boolean,
) {
    val containerColor =
        if (isPositive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
    val contentColor =
        if (isPositive) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
