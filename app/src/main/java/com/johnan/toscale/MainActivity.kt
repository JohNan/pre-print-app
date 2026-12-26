package com.johnan.toscale

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.johnan.toscale.presentation.editor.EditorViewModel
import com.johnan.toscale.presentation.navigation.AppNavHost
import com.johnan.toscale.presentation.navigation.NavRoutes
import com.johnan.toscale.presentation.settings.OnboardingGateState
import com.johnan.toscale.presentation.settings.SettingsViewModel
import com.johnan.toscale.presentation.theme.AppTheme
import com.johnan.toscale.service.IncomingPrintHandoff
import com.johnan.toscale.service.ToScalePrintService
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.io.File

class MainActivity : ComponentActivity() {
    private val editorViewModel: EditorViewModel by viewModel()
    private val settingsViewModel: SettingsViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        window.isNavigationBarContrastEnforced = false

        if (intent?.hasExtra(ToScalePrintService.EXTRA_INCOMING_JOB_TOKEN) == true) {
            handleIncomingIntent(intent)
        } else if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        setContent {
            val userSettings by settingsViewModel.userSettings.collectAsStateWithLifecycle()
            val onboardingGateState by settingsViewModel.onboardingGateState.collectAsStateWithLifecycle()
            var resolvedStartDestination by rememberSaveable { mutableStateOf<String?>(null) }

            LaunchedEffect(onboardingGateState) {
                if (resolvedStartDestination == null && onboardingGateState != OnboardingGateState.LOADING) {
                    resolvedStartDestination =
                        when (onboardingGateState) {
                            OnboardingGateState.REQUIRED -> NavRoutes.ONBOARDING
                            OnboardingGateState.COMPLETED -> NavRoutes.EDITOR
                            OnboardingGateState.LOADING -> return@LaunchedEffect
                        }
                }
            }

            AppTheme(
                themeMode = userSettings.themeMode,
                dynamicColor = userSettings.dynamicColor,
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val startDestination = resolvedStartDestination
                    if (startDestination != null) {
                        AppNavHost(
                            editorViewModel = editorViewModel,
                            settingsViewModel = settingsViewModel,
                            startDestination = startDestination,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.hasExtra(ToScalePrintService.EXTRA_INCOMING_JOB_TOKEN)) {
            val token = intent.getStringExtra(ToScalePrintService.EXTRA_INCOMING_JOB_TOKEN)
            intent.removeExtra(ToScalePrintService.EXTRA_INCOMING_JOB_TOKEN)
            val handedOff = IncomingPrintHandoff.consume(token)
            if (handedOff != null) {
                val allowedDir = File(cacheDir, ToScalePrintService.INCOMING_DIR_NAME).canonicalFile
                val candidate = runCatching { handedOff.canonicalFile }.getOrNull()
                if (candidate != null && candidate.parentFile == allowedDir && candidate.isFile) {
                    editorViewModel.loadIncomingPdf(candidate)
                }
            }
        } else if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { uri ->
                editorViewModel.loadImageUri(uri)
            }
        } else if (intent.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                editorViewModel.loadImageUri(uri)
            }
        }
    }
}
