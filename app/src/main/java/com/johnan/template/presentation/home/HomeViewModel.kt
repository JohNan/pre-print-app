package com.johnan.template.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.johnan.template.core.CoreItemSummary
import com.johnan.template.core.SampleCoreEngine
import com.johnan.template.domain.model.SampleItem
import com.johnan.template.domain.repository.SampleRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val items: List<SampleItem> = emptyList(),
    val averageScore: Double = 0.0,
)

class HomeViewModel(
    private val sampleRepository: SampleRepository,
) : ViewModel() {
    val uiState: StateFlow<HomeUiState> =
        sampleRepository.observeItems()
            .map { items ->
                val average =
                    SampleCoreEngine.summarize(
                        items.map { CoreItemSummary(id = it.id, title = it.title, score = it.score) },
                    )
                HomeUiState(items = items, averageScore = average)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = HomeUiState(),
            )

    fun addItem(
        title: String,
        score: Double = 1.0,
    ) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            sampleRepository.addItem(title = trimmed, score = score)
        }
    }

    fun deleteItem(id: Long) {
        viewModelScope.launch {
            sampleRepository.deleteItem(id)
        }
    }
}
