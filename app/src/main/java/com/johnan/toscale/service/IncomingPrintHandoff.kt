package com.johnan.toscale.service

import java.io.File
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

object IncomingPrintHandoff {
    private val secureRandom = SecureRandom()
    private val pendingFiles = ConcurrentHashMap<String, File>()

    fun offer(file: File): String {
        if (pendingFiles.size >= MAX_PENDING_ENTRIES) {
            pendingFiles.clear()
        }
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        pendingFiles[token] = file
        return token
    }

    fun consume(token: String?): File? {
        if (token.isNullOrBlank()) return null
        return pendingFiles.remove(token)
    }

    private const val MAX_PENDING_ENTRIES = 32
}
