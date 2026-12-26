package com.johnan.toscale.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.print.PrintManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri

enum class PrintServiceState {
    ENABLED,
    DISABLED,
    UNKNOWN,
}

open class PrintServiceStatusHelper(
    private val context: Context,
) {
    open fun getPrintServiceState(): PrintServiceState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return PrintServiceState.UNKNOWN
        }
        val printManager = context.getSystemService(PrintManager::class.java) ?: return PrintServiceState.UNKNOWN
        val serviceComponent = ComponentName(context, ToScalePrintService::class.java)
        return runCatching {
            if (printManager.isPrintServiceEnabled(serviceComponent)) {
                PrintServiceState.ENABLED
            } else {
                PrintServiceState.DISABLED
            }
        }.getOrDefault(PrintServiceState.UNKNOWN)
    }

    open fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    open fun areNotificationsEnabled(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    open fun createPrintSettingsIntent(): Intent =
        Intent(Settings.ACTION_PRINT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    open fun createOverlayPermissionIntent(): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    open fun createNotificationSettingsIntent(): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
