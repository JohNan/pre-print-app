package com.johnan.toscale.service

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.core.app.NotificationManagerCompat
import com.johnan.toscale.MainActivity
import java.io.File

class IncomingPrintRouterActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pdfPath = intent?.getStringExtra(ToScalePrintService.EXTRA_INCOMING_PDF_PATH)
        if (!pdfPath.isNullOrBlank()) {
            val allowedDir = File(cacheDir, ToScalePrintService.INCOMING_DIR_NAME).canonicalFile
            val candidate = runCatching { File(pdfPath).canonicalFile }.getOrNull()
            if (
                candidate != null &&
                candidate.parentFile == allowedDir &&
                candidate.isFile &&
                candidate.extension.equals("pdf", ignoreCase = true)
            ) {
                val token = IncomingPrintHandoff.offer(candidate)
                NotificationManagerCompat.from(this).cancel(ToScalePrintService.NOTIFICATION_ID)
                val mainIntent =
                    Intent(this, MainActivity::class.java).apply {
                        putExtra(ToScalePrintService.EXTRA_INCOMING_JOB_TOKEN, token)
                        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                startActivity(mainIntent)
            }
        }
        finish()
    }
}
