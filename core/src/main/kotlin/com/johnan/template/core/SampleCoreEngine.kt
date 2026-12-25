package com.johnan.template.core

import kotlinx.serialization.Serializable

@Serializable
data class CoreItemSummary(
    val id: Long,
    val title: String,
    val score: Double,
)

object SampleCoreEngine {
    fun summarize(items: List<CoreItemSummary>): Double {
        if (items.isEmpty()) return 0.0
        return items.sumOf { it.score } / items.size
    }
}
