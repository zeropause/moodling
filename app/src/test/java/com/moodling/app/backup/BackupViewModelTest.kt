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
    fun ekspor_gagal_dilaporkan_gagal_dan_panel_terlihat_di_viewmodel_baru() = runBlocking {
        val viewModel = BackupViewModel(repository)
        // Uri ke berkas yang tidak ada / tidak bisa dibuka -> openOutputStream gagal.
        val badUri = Uri.fromFile(File(context.cacheDir, "folder-tidak-ada/backup.json"))

        viewModel.exportToUri(context.contentResolver, badUri)

        val state = withTimeoutOrNull(2_000) {
            viewModel.uiState.first { !it.isBusy && it.message != null }
        }
        assertNotNull(state)
        assertTrue(state!!.isSheetVisible)
        assertEquals(BackupMessage.ExportError, state.message)
    }

    @Test
    fun impor_tidak_menulis_sebelum_dikonfirmasi_atau_saat_dibatalkan_dan_panel_terlihat() = runBlocking {
        val tempFile = File.createTempFile("moodling-import-", ".json", context.cacheDir)
        try {
            val json = BackupCodec.encode(
                entries = listOf(MoodEntry("2026-06-10", 5, "Catatan impor", 10L)),
                goals = emptyList(),
                exportedAt = 100L,
            )
            tempFile.writeText(json, Charsets.UTF_8)

            // Simulasi ViewModel baru setelah proses mati (isSheetVisible awalnya false).
            val viewModel = BackupViewModel(repository)
            viewModel.inspectImportUri(context.contentResolver, Uri.fromFile(tempFile), today = today)

            val previewState = withTimeoutOrNull(2_000) {
                viewModel.uiState.first { !it.isBusy && it.pendingImport != null }
            }
            assertNotNull(previewState)
            assertTrue(previewState!!.isSheetVisible)
            assertEquals(1, previewState.pendingImport?.preview?.newEntriesCount)
            // Belum boleh menulis ke database sebelum konfirmasi.
            assertNull(database.moodEntryDao().getByDate("2026-06-10"))

            // Batalkan konfirmasi -> tetap tidak ada penulisan.
            viewModel.dismissImportConfirm()
            assertNull(viewModel.uiState.value.pendingImport)
            assertNull(database.moodEntryDao().getByDate("2026-06-10"))
        } finally {
            tempFile.delete()
        }
    }
}
