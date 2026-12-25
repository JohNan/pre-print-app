package com.johnan.template.core

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class SampleCoreEngineTest {
    @Test
    fun `summarize computes average score`() {
        val items = listOf(
            CoreItemSummary(id = 1L, title = "Alpha", score = 10.0),
            CoreItemSummary(id = 2L, title = "Beta", score = 20.0),
        )
        assertEquals(15.0, SampleCoreEngine.summarize(items), 1e-6)
    }

    @Test
    fun `summarize returns zero for empty list`() {
        assertEquals(0.0, SampleCoreEngine.summarize(emptyList()), 1e-6)
    }

    @Test
    fun `summary round-trips through kotlinx serialization`() {
        val original = CoreItemSummary(id = 42L, title = "Test", score = 3.5)
        val encoded = Json.encodeToString(original)
        val decoded = Json.decodeFromString<CoreItemSummary>(encoded)
        assertEquals(original, decoded)
    }
}
