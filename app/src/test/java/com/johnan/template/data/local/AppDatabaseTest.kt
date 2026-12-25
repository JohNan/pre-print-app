package com.johnan.template.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35])
class AppDatabaseTest {
    private lateinit var database: AppDatabase
    private lateinit var dao: SampleItemDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        dao = database.sampleItemDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `insert observe and delete sample item`() =
        runTest {
            val id =
                dao.insert(
                    SampleItemEntity(
                        title = "Sample",
                        score = 3.0,
                        createdAtEpochMs = 1_000L,
                    ),
                )

            val afterInsert = dao.observeAll().first()
            assertEquals(1, afterInsert.size)
            assertEquals("Sample", afterInsert.first().title)

            dao.deleteById(id)
            val afterDelete = dao.observeAll().first()
            assertEquals(0, afterDelete.size)
        }
}
