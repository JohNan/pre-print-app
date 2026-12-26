package com.johnan.preprint.service

import android.app.Activity
import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class UpdateMode {
    NONE,
    FLEXIBLE,
    IMMEDIATE,
}

enum class UpdateCheckResult {
    IDLE,
    UP_TO_DATE,
    AVAILABLE,
    DOWNLOADED,
    ERROR,
}

data class InAppUpdateState(
    val isChecking: Boolean = false,
    val isUpdateAvailable: Boolean = false,
    val availableVersionCode: Int = 0,
    val updatePriority: Int = 0,
    val clientVersionStalenessDays: Int = 0,
    val mode: UpdateMode = UpdateMode.NONE,
    val isDownloading: Boolean = false,
    val bytesDownloaded: Long = 0L,
    val totalBytesToDownload: Long = 0L,
    val isFlexibleUpdateDownloaded: Boolean = false,
    val isDownloadedBannerDismissed: Boolean = false,
    val isDeveloperTriggeredInProgress: Boolean = false,
    val hasPromptedUpdate: Boolean = false,
    val lastCheckResult: UpdateCheckResult = UpdateCheckResult.IDLE,
)

interface InAppUpdateController {
    val updateState: StateFlow<InAppUpdateState>

    suspend fun checkForUpdates(isManual: Boolean = false): InAppUpdateState

    fun startUpdate(
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        forcePrompt: Boolean = false,
    ): Boolean

    suspend fun completeUpdate(): Boolean

    fun dismissDownloadedBanner()

    fun onUpdateFlowResult(resultCode: Int)
}

object NoOpInAppUpdateController : InAppUpdateController {
    override val updateState: StateFlow<InAppUpdateState> =
        MutableStateFlow(InAppUpdateState()).asStateFlow()

    override suspend fun checkForUpdates(isManual: Boolean): InAppUpdateState = InAppUpdateState()

    override fun startUpdate(
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        forcePrompt: Boolean,
    ): Boolean = false

    override suspend fun completeUpdate(): Boolean = false

    override fun dismissDownloadedBanner() {}

    override fun onUpdateFlowResult(resultCode: Int) {}
}

class PlayInAppUpdateCoordinator(
    context: Context,
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context),
) : InAppUpdateController {
    private val checkMutex = Mutex()

    @Volatile
    private var isListenerRegistered = false

    @Volatile
    private var hasPromptedInSession = false

    private val _updateState = MutableStateFlow(InAppUpdateState())
    override val updateState: StateFlow<InAppUpdateState> = _updateState.asStateFlow()

    private var cachedAppUpdateInfo: AppUpdateInfo? = null

    private val installStateListener =
        InstallStateUpdatedListener { state ->
            when (state.installStatus()) {
                InstallStatus.PENDING,
                InstallStatus.DOWNLOADING -> {
                    _updateState.value =
                        _updateState.value.copy(
                            isDownloading = true,
                            bytesDownloaded = state.bytesDownloaded(),
                            totalBytesToDownload = state.totalBytesToDownload(),
                        )
                }
                InstallStatus.DOWNLOADED -> {
                    _updateState.value =
                        _updateState.value.copy(
                            isDownloading = false,
                            isFlexibleUpdateDownloaded = true,
                            isDownloadedBannerDismissed = false,
                            lastCheckResult = UpdateCheckResult.DOWNLOADED,
                        )
                }
                InstallStatus.INSTALLED -> {
                    _updateState.value =
                        _updateState.value.copy(
                            isDownloading = false,
                            isFlexibleUpdateDownloaded = false,
                            isUpdateAvailable = false,
                            lastCheckResult = UpdateCheckResult.UP_TO_DATE,
                        )
                }
                InstallStatus.CANCELED -> {
                    _updateState.value =
                        _updateState.value.copy(
                            isDownloading = false,
                        )
                }
                InstallStatus.FAILED -> {
                    _updateState.value =
                        _updateState.value.copy(
                            isDownloading = false,
                            lastCheckResult = UpdateCheckResult.ERROR,
                        )
                }
                else -> Unit
            }
        }

    init {
        ensureListenerRegistered()
    }

    private fun ensureListenerRegistered() {
        if (!isListenerRegistered) {
            try {
                appUpdateManager.registerListener(installStateListener)
                isListenerRegistered = true
            } catch (_: Exception) {
                // Gracefully ignore in non-Play Store environments or unit tests
            }
        }
    }

    override suspend fun checkForUpdates(isManual: Boolean): InAppUpdateState =
        checkMutex.withLock {
            ensureListenerRegistered()
            _updateState.value = _updateState.value.copy(isChecking = true)
            try {
                val info = fetchAppUpdateInfo()
                cachedAppUpdateInfo = info

                val availability = info.updateAvailability()
                val inProgress =
                    availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                val isAvailable =
                    availability == UpdateAvailability.UPDATE_AVAILABLE || inProgress

                val priority = info.updatePriority()
                val staleness = info.clientVersionStalenessDays() ?: 0
                val mode = if (isAvailable) resolveUpdateMode(priority, staleness) else UpdateMode.NONE
                val installStatus = info.installStatus()
                val isDownloaded =
                    installStatus == InstallStatus.DOWNLOADED ||
                        (
                            isAvailable &&
                                installStatus != InstallStatus.INSTALLED &&
                                _updateState.value.isFlexibleUpdateDownloaded
                        )
                val isDownloading =
                    installStatus == InstallStatus.PENDING ||
                        installStatus == InstallStatus.DOWNLOADING

                val lastCheck = when {
                    isDownloaded -> UpdateCheckResult.DOWNLOADED
                    isAvailable -> UpdateCheckResult.AVAILABLE
                    else -> UpdateCheckResult.UP_TO_DATE
                }

                val state =
                    InAppUpdateState(
                        isChecking = false,
                        isUpdateAvailable = isAvailable,
                        availableVersionCode = info.availableVersionCode(),
                        updatePriority = priority,
                        clientVersionStalenessDays = staleness,
                        mode = mode,
                        isDownloading = isDownloading,
                        bytesDownloaded = _updateState.value.bytesDownloaded,
                        totalBytesToDownload = _updateState.value.totalBytesToDownload,
                        isFlexibleUpdateDownloaded = isDownloaded,
                        isDownloadedBannerDismissed = _updateState.value.isDownloadedBannerDismissed,
                        isDeveloperTriggeredInProgress = inProgress,
                        hasPromptedUpdate = hasPromptedInSession,
                        lastCheckResult = lastCheck,
                    )
                _updateState.value = state
                state
            } catch (e: CancellationException) {
                _updateState.value = _updateState.value.copy(isChecking = false)
                throw e
            } catch (_: Exception) {
                val nextResult =
                    if (isManual) UpdateCheckResult.ERROR else _updateState.value.lastCheckResult
                val fallbackState =
                    _updateState.value.copy(
                        isChecking = false,
                        lastCheckResult = nextResult,
                    )
                _updateState.value = fallbackState
                fallbackState
            }
        }

    override fun startUpdate(
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        forcePrompt: Boolean,
    ): Boolean {
        ensureListenerRegistered()
        val info = cachedAppUpdateInfo ?: return false
        val inProgress =
            info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
        if (!forcePrompt && !inProgress && hasPromptedInSession) {
            return false
        }

        val state = _updateState.value
        if (!((state.isUpdateAvailable || inProgress) && !state.isFlexibleUpdateDownloaded)) {
            return false
        }

        if (!inProgress) {
            val installStatus = info.installStatus()
            if (installStatus == InstallStatus.PENDING ||
                installStatus == InstallStatus.DOWNLOADING ||
                installStatus == InstallStatus.INSTALLING ||
                installStatus == InstallStatus.DOWNLOADED ||
                installStatus == InstallStatus.INSTALLED
            ) {
                return false
            }
        }

        val desiredType =
            if (inProgress || state.mode == UpdateMode.IMMEDIATE) {
                AppUpdateType.IMMEDIATE
            } else {
                AppUpdateType.FLEXIBLE
            }

        val resolvedType = when {
            info.isUpdateTypeAllowed(desiredType) -> desiredType
            desiredType == AppUpdateType.IMMEDIATE &&
                info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
            else -> return false
        }

        val previouslyPrompted = hasPromptedInSession
        hasPromptedInSession = true
        _updateState.value = _updateState.value.copy(hasPromptedUpdate = true)

        val started =
            try {
                appUpdateManager.startUpdateFlowForResult(
                    info,
                    launcher,
                    AppUpdateOptions.newBuilder(resolvedType).build(),
                )
            } catch (_: Exception) {
                false
            }

        if (!started) {
            hasPromptedInSession = previouslyPrompted
            _updateState.value = _updateState.value.copy(hasPromptedUpdate = previouslyPrompted)
            return false
        }
        return true
    }

    override suspend fun completeUpdate(): Boolean =
        try {
            appUpdateManager.completeUpdate()
            true
        } catch (_: Exception) {
            false
        }

    override fun dismissDownloadedBanner() {
        _updateState.value = _updateState.value.copy(isDownloadedBannerDismissed = true)
    }

    override fun onUpdateFlowResult(resultCode: Int) {
        if (resultCode != Activity.RESULT_OK) {
            hasPromptedInSession = true
            _updateState.value = _updateState.value.copy(isDeveloperTriggeredInProgress = false)
        }
    }

    private suspend fun fetchAppUpdateInfo(): AppUpdateInfo =
        suspendCancellableCoroutine { continuation ->
            val directExecutor = Executor { runnable -> runnable.run() }
            appUpdateManager.appUpdateInfo
                .addOnSuccessListener(directExecutor) { info ->
                    if (continuation.isActive) {
                        continuation.resume(info)
                    }
                }
                .addOnFailureListener(directExecutor) { error ->
                    if (continuation.isActive) {
                        continuation.resumeWithException(error)
                    }
                }
        }

    companion object {
        fun resolveUpdateMode(
            updatePriority: Int,
            stalenessDays: Int,
        ): UpdateMode =
            if (updatePriority >= 4 || stalenessDays > 30) {
                UpdateMode.IMMEDIATE
            } else {
                UpdateMode.FLEXIBLE
            }
    }
}
