package com.johnan.toscale.data.media

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MediaImporterSecurityTest {
    @Test
    fun `importImageUri rejects file scheme URIs`() =
        runTest {
            val context = ApplicationProvider.getApplicationContext<Application>()
            val importer = AndroidMediaImporter(context)

            val result = importer.importImageUri(Uri.parse("file:///etc/hosts"))
            assertTrue(result.isFailure)
        }

    @Test
    fun `importImageUri rejects self-owned FileProvider authority`() =
        runTest {
            val context = ApplicationProvider.getApplicationContext<Application>()
            val importer = AndroidMediaImporter(context)
            val selfUri = Uri.parse("content://${context.packageName}.fileprovider/exports/secret.pdf")

            val result = importer.importImageUri(selfUri)
            assertTrue(result.isFailure)
        }

    @Test
    fun `copyWithLimit succeeds at exact limit`() {
        val payload = ByteArray(1024) { it.toByte() }
        val output = ByteArrayOutputStream()

        val copied = copyWithLimit(ByteArrayInputStream(payload), output, maxBytes = 1024L)
        assertEquals(1024L, copied)
        assertEquals(1024, output.size())
    }

    @Test(expected = IOException::class)
    fun `copyWithLimit throws when input exceeds maxBytes by one byte`() {
        val payload = ByteArray(1025) { it.toByte() }
        val output = ByteArrayOutputStream()

        copyWithLimit(ByteArrayInputStream(payload), output, maxBytes = 1024L)
    }
}
