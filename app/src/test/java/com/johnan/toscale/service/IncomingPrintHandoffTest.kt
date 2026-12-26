package com.johnan.toscale.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class IncomingPrintHandoffTest {
    @Test
    fun `offer generates unique tokens and consume is single-use`() {
        val file = File("sample.pdf")
        val token1 = IncomingPrintHandoff.offer(file)
        val token2 = IncomingPrintHandoff.offer(file)

        assertTrue(token1.isNotBlank())
        assertNotEquals(token1, token2)
        assertEquals(file, IncomingPrintHandoff.consume(token1))
        assertNull(IncomingPrintHandoff.consume(token1))
        assertNotNull(IncomingPrintHandoff.consume(token2))
    }

    @Test
    fun `consume returns null for blank or unknown tokens`() {
        assertNull(IncomingPrintHandoff.consume(null))
        assertNull(IncomingPrintHandoff.consume(""))
        assertNull(IncomingPrintHandoff.consume("non-existent-token"))
    }
}
