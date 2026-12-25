package com.johnan.template.domain.model

data class SampleItem(
    val id: Long = 0L,
    val title: String,
    val score: Double = 1.0,
    val createdAtEpochMs: Long,
)
