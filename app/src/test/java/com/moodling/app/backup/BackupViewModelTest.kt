package com.moodling.app.backup

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moodling.app.data.MoodEntry
import com.moodling.app.data.MoodlingDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: MoodlingDatabase
    private lateinit var repository: BackupRepository
    private val today = LocalDate.of(2026, 6, 15)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, MoodlingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BackupRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun failed_export_is_reported_and_sheet_is_visible_in_new_viewmodel() = runBlocking {
        val viewModel = BackupViewModel(repository)
        // Uri to a file that does not exist / cannot be opened -> openOutputStream fails.
        val badUri = Uri.fromFile(File(context.cacheDir, "missing-folder/backup.json"))

        viewModel.exportToUri(context.contentResolver, badUri)

        val state = withTimeoutOrNull(2_000) {
            viewModel.uiState.first { !it.isBusy && it.message != null }
        }
        assertNotNull(state)
        assertTrue(state!!.isSheetVisible)
        assertEquals(BackupMessage.ExportError, state.message)
    }

    @Test
    fun import_does_not_write_before_confirmation_or_when_cancelled_and_sheet_is_visible() = runBlocking {
        val tempFile = File.createTempFile("moodling-import-", ".json", context.cacheDir)
        try {
            val json = BackupCodec.encode(
                entries = listOf(MoodEntry("2026-06-10", 5, "Imported note", 10L)),
                goals = emptyList(),
                exportedAt = 100L,
            )
            tempFile.writeText(json, Charsets.UTF_8)

            // Simulate a new ViewModel after process death (isSheetVisible is initially false).
            val viewModel = BackupViewModel(repository)
            viewModel.inspectImportUri(context.contentResolver, Uri.fromFile(tempFile), today = today)

            val previewState = withTimeoutOrNull(2_000) {
                viewModel.uiState.first { !it.isBusy && it.pendingImport != null }
            }
            assertNotNull(previewState)
            assertTrue(previewState!!.isSheetVisible)
            assertEquals(1, previewState.pendingImport?.preview?.newEntriesCount)
            // Must not write to the database before confirmation.
            assertNull(database.moodEntryDao().getByDate("2026-06-10"))

            // Cancel the confirmation -> still nothing is written.
            viewModel.dismissImportConfirm()
            assertNull(viewModel.uiState.value.pendingImport)
            assertNull(database.moodEntryDao().getByDate("2026-06-10"))
        } finally {
            tempFile.delete()
        }
    }
}
