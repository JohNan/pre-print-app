package com.johnan.template

import android.os.Build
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.johnan.template.presentation.navigation.AppNavHost
import com.johnan.template.presentation.settings.SettingsViewModel
import com.johnan.template.presentation.theme.AppTheme
import com.johnan.template.service.InAppUpdateController
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private val settingsViewModel: SettingsViewModel by viewModel()
    private val updateController: InAppUpdateController by inject()

    private val updateFlowLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            updateController.onUpdateFlowResult(result.resultCode)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                updateController.checkForUpdates(isManual = false)
            }
        }

        setContent {
            val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()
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

            AppTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavHost()
                }
            }
        }
    }
}
