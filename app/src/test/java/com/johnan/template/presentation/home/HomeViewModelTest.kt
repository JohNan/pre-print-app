package com.johnan.template.presentation.home

import app.cash.turbine.test
import com.johnan.template.domain.model.SampleItem
import com.johnan.template.domain.repository.SampleRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val itemsFlow = MutableStateFlow<List<SampleItem>>(emptyList())
    private val repository = mockk<SampleRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { repository.observeItems() } returns itemsFlow
        coEvery { repository.addItem(any(), any()) } returns 1L
        coEvery { repository.deleteItem(any()) } returns Unit
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `uiState reflects repository items and average score`() =
        runTest(testDispatcher) {
            val viewModel = HomeViewModel(repository)
            viewModel.uiState.test {
                assertEquals(HomeUiState(), awaitItem())

                itemsFlow.value =
                    listOf(
                        SampleItem(id = 1L, title = "First", score = 4.0, createdAtEpochMs = 100L),
                        SampleItem(id = 2L, title = "Second", score = 6.0, createdAtEpochMs = 200L),
                    )
                val updated = awaitItem()
                assertEquals(2, updated.items.size)
                assertEquals(5.0, updated.averageScore, 1e-6)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `addItem trims input and skips blank titles`() =
        runTest(testDispatcher) {
            val viewModel = HomeViewModel(repository)
            viewModel.addItem("   ")
            viewModel.addItem("  Kitchen  ", score = 2.5)
            advanceUntilIdle()

            coVerify(exactly = 1) { repository.addItem("Kitchen", 2.5) }
        }
}
