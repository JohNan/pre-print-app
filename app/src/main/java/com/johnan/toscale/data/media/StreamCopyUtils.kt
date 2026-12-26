package com.johnan.toscale.data.media

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

internal fun copyWithLimit(
    input: InputStream,
    output: OutputStream,
    maxBytes: Long,
): Long {
    require(maxBytes >= 0L) { "maxBytes must be non-negative: $maxBytes" }
    val buffer = ByteArray(DEFAULT_COPY_BUFFER_BYTES)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > maxBytes) {
            throw IOException("Input exceeds maximum allowed size of $maxBytes bytes")
        }
        output.write(buffer, 0, read)
    }
    return total
}

private const val DEFAULT_COPY_BUFFER_BYTES = 16 * 1024
