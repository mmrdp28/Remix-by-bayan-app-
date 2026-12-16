package com.example

import com.example.data.DailyEntry
import com.example.data.DailyEntryDao
import com.example.data.DailyEntryRepository
import com.example.data.QuranData
import com.example.ui.QuranJournalViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuranTrackerTest {

    @Test
    fun `total quran verses equal 6236`() {
        assertEquals(114, QuranData.SURAH_VERSES.size)
        assertEquals(114, QuranData.SURAH_NAMES.size)
        assertEquals(6236, QuranData.SURAH_VERSES.sum())
    }

    @Test
    fun `global ayah roundtrip conversion is exact`() {
        assertEquals(1, QuranData.toGlobalAyahIndex("1:1"))
        assertEquals(7, QuranData.toGlobalAyahIndex("1:7"))
        assertEquals(8, QuranData.toGlobalAyahIndex("2:1"))
        assertEquals(6236, QuranData.toGlobalAyahIndex("114:6"))

        assertEquals("1:1", QuranData.fromGlobalAyahIndex(1))
        assertEquals("2:1", QuranData.fromGlobalAyahIndex(8))
        assertEquals("114:6", QuranData.fromGlobalAyahIndex(6236))
    }

    @Test
    fun `next ayah suggestion advances across surahs and restarts after 114_6`() {
        assertEquals("1:2", QuranData.getNextAyahSuggestion("1:1"))
        assertEquals("2:1", QuranData.getNextAyahSuggestion("1:7"))
        assertEquals("114:6", QuranData.getNextAyahSuggestion("114:5"))
        assertEquals("1:1", QuranData.getNextAyahSuggestion("114:6"))
    }

    @Test
    fun `completing quran restarts khatam tracker cleanly for khatam 2`() {
        val entries = listOf(
            DailyEntry(date = "2026-10-01", quranStart = "1:1", quranEnd = "50:45"),
            DailyEntry(date = "2026-10-02", quranStart = "51:1", quranEnd = "114:6")
        )

        val summaryAfterKhatam1 = QuranData.calculateProgressSummary(entries)
        assertEquals(1, summaryAfterKhatam1.completedKhatams)
        assertEquals(2, summaryAfterKhatam1.currentKhatamNumber)
        assertEquals(0, summaryAfterKhatam1.currentCycleAyahsRead)
        assertEquals(0f, summaryAfterKhatam1.currentCyclePercentage, 0.01f)
        assertEquals("1:1", summaryAfterKhatam1.nextStartRef)
        assertTrue(summaryAfterKhatam1.justCompletedKhatam)
        assertEquals(6236, summaryAfterKhatam1.totalLifetimeAyahsRead)

        // Now user continues reading Khatam #2
        val entriesKhatam2 = entries + DailyEntry(date = "2026-10-03", quranStart = "1:1", quranEnd = "2:10")
        val summaryKhatam2 = QuranData.calculateProgressSummary(entriesKhatam2)
        assertEquals(1, summaryKhatam2.completedKhatams)
        assertEquals(2, summaryKhatam2.currentKhatamNumber)
        assertEquals(17, summaryKhatam2.currentCycleAyahsRead)
        assertFalse(summaryKhatam2.justCompletedKhatam)
        assertEquals("2:11", summaryKhatam2.nextStartRef)
        assertEquals(6236 + 17, summaryKhatam2.totalLifetimeAyahsRead)
    }

    @Test
    fun `overlapping verses in same cycle are not double counted toward completion`() {
        val entries = listOf(
            DailyEntry(date = "2026-10-01", quranStart = "1:1", quranEnd = "2:5"), // 12 ayahs
            DailyEntry(date = "2026-10-02", quranStart = "2:5", quranEnd = "2:10") // overlaps 2:5, adds 5 new
        )
        val summary = QuranData.calculateProgressSummary(entries)
        assertEquals(0, summary.completedKhatams)
        assertEquals(17, summary.currentCycleAyahsRead)
        assertEquals("2:11", summary.nextStartRef)
    }

    @Test
    fun `multiple khatams increment and restart properly`() {
        val entries = listOf(
            DailyEntry(date = "2026-10-01", quranStart = "1:1", quranEnd = "114:6"),
            DailyEntry(date = "2026-10-02", quranStart = "1:1", quranEnd = "114:6"),
            DailyEntry(date = "2026-10-03", quranStart = "1:1", quranEnd = "1:7")
        )
        val summary = QuranData.calculateProgressSummary(entries)
        assertEquals(2, summary.completedKhatams)
        assertEquals(3, summary.currentKhatamNumber)
        assertEquals(7, summary.currentCycleAyahsRead)
        assertEquals("2:1", summary.nextStartRef)
        assertEquals(6236 * 2 + 7, summary.totalLifetimeAyahsRead)
    }

    @Test
    fun `streaks ignore empty unlogged entries and handle consecutive days`() {
        val fakeDao = object : DailyEntryDao {
            private val flow = MutableStateFlow<List<DailyEntry>>(emptyList())
            override fun getAllEntries(): Flow<List<DailyEntry>> = flow
            override suspend fun getEntryByDate(date: String): DailyEntry? = null
            override suspend fun insertOrUpdate(entry: DailyEntry) {}
            override suspend fun delete(entry: DailyEntry) {}
            override fun searchEntries(searchQuery: String): Flow<List<DailyEntry>> = flow
        }
        val vm = QuranJournalViewModel(DailyEntryRepository(fakeDao))

        val entries = listOf(
            DailyEntry(date = "2026-12-09", quranStart = "1:1", quranEnd = "1:7"),
            DailyEntry(date = "2026-12-10", quranStart = "2:1", quranEnd = "2:10"),
            DailyEntry(date = "2026-12-11", journal = "Only journal, no Quran"),
            DailyEntry(date = "2026-12-12", quranStart = "2:11", quranEnd = "2:20")
        )

        assertEquals(1, vm.calculateQuranStreak(entries, referenceTodayStr = "2026-12-12"))
        assertEquals(2, vm.calculateLongestStreak(entries))
    }

    @Test
    fun `csv parser handles multiline notes and escaped quotes`() {
        val fakeDao = object : DailyEntryDao {
            private val flow = MutableStateFlow<List<DailyEntry>>(emptyList())
            override fun getAllEntries(): Flow<List<DailyEntry>> = flow
            override suspend fun getEntryByDate(date: String): DailyEntry? = null
            override suspend fun insertOrUpdate(entry: DailyEntry) {}
            override suspend fun delete(entry: DailyEntry) {}
            override fun searchEntries(searchQuery: String): Flow<List<DailyEntry>> = flow
        }
        val vm = QuranJournalViewModel(DailyEntryRepository(fakeDao))

        val csv = """
            Date,Journal,Quran_Start,Quran_End,Favorite,Tags
            "2026-12-12","Line 1
            Line ""quoted"", here","1:1","1:7","true","#Gratitude"
        """.trimIndent()

        val rows = vm.parseCsvRecords(csv)
        assertEquals(2, rows.size)
        assertEquals("2026-12-12", rows[1][0])
        assertTrue(rows[1][1].contains("Line \"quoted\", here"))
        assertTrue(rows[1][1].contains("\n"))
        assertEquals("1:1", rows[1][2])
        assertEquals("1:7", rows[1][3])
        assertEquals("true", rows[1][4])
        assertEquals("#Gratitude", rows[1][5])
    }
}
