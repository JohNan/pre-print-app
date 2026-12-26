package com.johnan.preprint

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.johnan.preprint.presentation.editor.EditorViewModel
import com.johnan.preprint.presentation.navigation.AppNavHost
import com.johnan.preprint.presentation.settings.SettingsViewModel
import com.johnan.preprint.presentation.theme.AppTheme
import com.johnan.preprint.service.InAppUpdateController
import com.johnan.preprint.service.PrePrintService
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.io.File

class MainActivity : ComponentActivity() {
    private val editorViewModel: EditorViewModel by viewModel()
    private val settingsViewModel: SettingsViewModel by viewModel()
    private val updateController: InAppUpdateController by inject()

    private val updateFlowLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            updateController.onUpdateFlowResult(result.resultCode)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        window.isNavigationBarContrastEnforced = false

        if (intent?.hasExtra(PrePrintService.EXTRA_INCOMING_PDF_PATH) == true) {
            handleIncomingIntent(intent)
        } else if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                updateController.checkForUpdates(isManual = false)
            }
        }

        setContent {
            val userSettings by settingsViewModel.userSettings.collectAsStateWithLifecycle()
            val updateState by updateController.updateState.collectAsStateWithLifecycle()

            LaunchedEffect(
                updateState.isUpdateAvailable,
                updateState.isDeveloperTriggeredInProgress,
                updateState.hasPromptedUpdate,
                updateState.isFlexibleUpdateDownloaded,
            ) {
                val shouldForceResume = updateState.isDeveloperTriggeredInProgress
                val shouldAutoPrompt =
                    updateState.isUpdateAvailable &&
                        !updateState.isFlexibleUpdateDownloaded &&
                        !updateState.hasPromptedUpdate
                if (shouldForceResume || shouldAutoPrompt) {
                    updateController.startUpdate(
                        launcher = updateFlowLauncher,
                        forcePrompt = shouldForceResume,
                    )
                }
            }

            AppTheme(
                themeMode = userSettings.themeMode,
                dynamicColor = userSettings.dynamicColor,
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavHost(
                        editorViewModel = editorViewModel,
                        settingsViewModel = settingsViewModel,
                    )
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
        if (intent.hasExtra(PrePrintService.EXTRA_INCOMING_PDF_PATH)) {
            val pdfPath = intent.getStringExtra(PrePrintService.EXTRA_INCOMING_PDF_PATH)
            intent.removeExtra(PrePrintService.EXTRA_INCOMING_PDF_PATH)
            if (!pdfPath.isNullOrBlank()) {
                val allowedDir = File(cacheDir, PrePrintService.INCOMING_DIR_NAME).canonicalFile
                val candidate = File(pdfPath).canonicalFile
                if (candidate.path.startsWith(allowedDir.path + File.separator) && candidate.isFile) {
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
