package com.example.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DailyEntry
import com.example.data.DailyEntryRepository
import com.example.data.QuranData
import com.example.data.QuranProgressSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

enum class LogFilter {
    ALL,
    FAVORITES,
    QURAN_ONLY,
    JOURNAL_ONLY
}

@OptIn(ExperimentalCoroutinesApi::class)
class QuranJournalViewModel(private val repository: DailyEntryRepository) : ViewModel() {

    val searchQuery = MutableStateFlow("")
    val activeLogFilter = MutableStateFlow(LogFilter.ALL)

    fun getTodayDateStr(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    val selectedDate = MutableStateFlow(getTodayDateStr())

    // Unfiltered entries for accurate stats, streaks, and Khatam progress
    val allEntries: StateFlow<List<DailyEntry>> = repository.allEntries
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Cycle-aware Khatam progress computed across all entries
    val progressSummary: StateFlow<QuranProgressSummary> = allEntries
        .map { QuranData.calculateProgressSummary(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = QuranProgressSummary()
        )

    // Filtered entries for the Journal Ledger tab
    val entries: StateFlow<List<DailyEntry>> = combine(
        searchQuery,
        activeLogFilter,
        allEntries
    ) { query, filter, list ->
        val trimmed = query.trim().lowercase(Locale.US)
        list.filter { entry ->
            val hasContent = entry.journal.isNotBlank() ||
                QuranData.calculateAyahsRead(entry.quranStart, entry.quranEnd) > 0 ||
                entry.favorite ||
                entry.tags.isNotBlank()
            if (!hasContent) return@filter false

            val matchesFilter = when (filter) {
                LogFilter.ALL -> true
                LogFilter.FAVORITES -> entry.favorite
                LogFilter.QURAN_ONLY -> QuranData.calculateAyahsRead(entry.quranStart, entry.quranEnd) > 0
                LogFilter.JOURNAL_ONLY -> entry.journal.isNotBlank()
            }
            if (!matchesFilter) return@filter false

            if (trimmed.isEmpty()) return@filter true

            val readableQuran = if (entry.quranStart.isNotBlank() && entry.quranEnd.isNotBlank()) {
                QuranData.formatRangeReadable(entry.quranStart, entry.quranEnd).lowercase(Locale.US)
            } else ""

            entry.date.lowercase(Locale.US).contains(trimmed) ||
                entry.journal.lowercase(Locale.US).contains(trimmed) ||
                entry.quranStart.lowercase(Locale.US).contains(trimmed) ||
                entry.quranEnd.lowercase(Locale.US).contains(trimmed) ||
                entry.tags.lowercase(Locale.US).contains(trimmed) ||
                readableQuran.contains(trimmed)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Next suggested Quran reading pair ("Surah:Ayah", "Surah:Ayah")
    val quranSuggestion: StateFlow<Pair<String, String>> = progressSummary
        .map { Pair(it.nextStartRef, it.nextStartRef) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = Pair("1:1", "1:1")
        )

    /**
     * Returns the suggested starting Surah:Ayah for a specific date based on entries logged strictly before that date.
     */
    fun getSuggestedStartForDate(targetDateStr: String): String {
        val previousEntries = allEntries.value
            .filter { it.date < targetDateStr && QuranData.calculateAyahsRead(it.quranStart, it.quranEnd) > 0 }
        if (previousEntries.isEmpty()) return "1:1"
        val prevSummary = QuranData.calculateProgressSummary(previousEntries)
        return prevSummary.nextStartRef
    }

    fun selectDate(dateStr: String) {
        selectedDate.value = dateStr
    }

    fun selectPreviousDay() {
        shiftSelectedDate(-1)
    }

    fun selectNextDay() {
        shiftSelectedDate(1)
    }

    private fun shiftSelectedDate(deltaDays: Int) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        try {
            val current = sdf.parse(selectedDate.value)
            if (current != null) {
                cal.time = current
            }
        } catch (_: Exception) {
        }
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        selectedDate.value = sdf.format(cal.time)
    }

    fun updateJournal(dateStr: String, text: String) {
        viewModelScope.launch {
            val existing = repository.getEntryByDate(dateStr)
            val updated = existing?.copy(journal = text) ?: DailyEntry(date = dateStr, journal = text)
            persistOrCleanEntry(updated)
        }
    }

    fun updateTags(dateStr: String, tags: String) {
        viewModelScope.launch {
            val existing = repository.getEntryByDate(dateStr)
            val updated = existing?.copy(tags = tags) ?: DailyEntry(date = dateStr, tags = tags)
            persistOrCleanEntry(updated)
        }
    }

    fun updateQuran(dateStr: String, startRef: String, endRef: String) {
        viewModelScope.launch {
            val existing = repository.getEntryByDate(dateStr)
            val updated = existing?.copy(quranStart = startRef, quranEnd = endRef)
                ?: DailyEntry(date = dateStr, quranStart = startRef, quranEnd = endRef)
            persistOrCleanEntry(updated)
        }
    }

    fun clearQuranForDate(dateStr: String) {
        viewModelScope.launch {
            val existing = repository.getEntryByDate(dateStr) ?: return@launch
            val updated = existing.copy(quranStart = "", quranEnd = "")
            persistOrCleanEntry(updated)
        }
    }

    fun toggleFavorite(entry: DailyEntry) {
        viewModelScope.launch {
            val existing = repository.getEntryByDate(entry.date) ?: entry
            val updated = existing.copy(favorite = !existing.favorite)
            persistOrCleanEntry(updated)
        }
    }

    fun deleteEntry(entry: DailyEntry) {
        viewModelScope.launch {
            repository.delete(entry)
        }
    }

    private suspend fun persistOrCleanEntry(entry: DailyEntry) {
        val isEmpty = entry.journal.isBlank() &&
            entry.quranStart.isBlank() &&
            entry.quranEnd.isBlank() &&
            !entry.favorite &&
            entry.tags.isBlank()
        if (isEmpty) {
            val existing = repository.getEntryByDate(entry.date)
            if (existing != null) {
                repository.delete(existing)
            }
        } else {
            repository.insertOrUpdate(entry)
        }
    }

    // Export to RFC-4180 CSV
    fun exportToCSV(contentResolver: ContentResolver, uri: Uri, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val data = repository.allEntries.first()
                val csvBuilder = StringBuilder()
                csvBuilder.append("Date,Journal,Quran_Start,Quran_End,Favorite,Tags\n")
                for (entry in data) {
                    csvBuilder.append(escapeCsvField(entry.date)).append(',')
                    csvBuilder.append(escapeCsvField(entry.journal)).append(',')
                    csvBuilder.append(escapeCsvField(entry.quranStart)).append(',')
                    csvBuilder.append(escapeCsvField(entry.quranEnd)).append(',')
                    csvBuilder.append(escapeCsvField(entry.favorite.toString())).append(',')
                    csvBuilder.append(escapeCsvField(entry.tags)).append('\n')
                }

                val os: OutputStream? = contentResolver.openOutputStream(uri)
                if (os != null) {
                    os.use {
                        it.write(csvBuilder.toString().toByteArray(Charsets.UTF_8))
                        it.flush()
                    }
                    onSuccess()
                } else {
                    onError("Failed to open output stream.")
                }
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Unknown error")
            }
        }
    }

    // Import from RFC-4180 CSV (supports multiline quoted journals & escaped quotes)
    fun importFromCSV(contentResolver: ContentResolver, uri: Uri, onSuccess: (Int) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val inputStream = contentResolver.openInputStream(uri)
                if (inputStream == null) {
                    onError("Failed to load file.")
                    return@launch
                }
                val content = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { it.readText() }
                val rows = parseCsvRecords(content)
                var count = 0
                for ((index, tokens) in rows.withIndex()) {
                    // Skip header row
                    if (index == 0 && tokens.firstOrNull()?.trim()?.equals("Date", ignoreCase = true) == true) {
                        continue
                    }
                    if (tokens.size >= 4) {
                        val date = tokens[0].trim()
                        val journal = tokens[1]
                        val quranStart = tokens[2].trim()
                        val quranEnd = tokens[3].trim()
                        val favorite = tokens.getOrNull(4)?.trim()?.toBooleanStrictOrNull() ?: false
                        val tags = tokens.getOrNull(5)?.trim() ?: ""

                        if (date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                            val newEntry = DailyEntry(
                                date = date,
                                journal = journal,
                                quranStart = quranStart,
                                quranEnd = quranEnd,
                                favorite = favorite,
                                tags = tags
                            )
                            repository.insertOrUpdate(newEntry)
                            count++
                        }
                    }
                }
                onSuccess(count)
            } catch (e: Exception) {
                onError("Parse error: ${e.localizedMessage}")
            }
        }
    }

    private fun escapeCsvField(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    /**
     * Parses RFC-4180 CSV content handling multiline quoted fields and "" escaped quotes.
     */
    fun parseCsvRecords(csvContent: String): List<List<String>> {
        val records = mutableListOf<List<String>>()
        val currentRecord = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0
        val len = csvContent.length

        while (i < len) {
            val ch = csvContent[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < len && csvContent[i + 1] == '"') {
                        currentField.append('"')
                        i++ // skip second quote
                    } else {
                        inQuotes = false
                    }
                } else {
                    currentField.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRecord.add(currentField.toString())
                        currentField.clear()
                    }
                    '\r' -> {
                        if (i + 1 < len && csvContent[i + 1] == '\n') {
                            i++
                        }
                        currentRecord.add(currentField.toString())
                        currentField.clear()
                        if (currentRecord.any { it.isNotEmpty() }) {
                            records.add(currentRecord.toList())
                        }
                        currentRecord.clear()
                    }
                    '\n' -> {
                        currentRecord.add(currentField.toString())
                        currentField.clear()
                        if (currentRecord.any { it.isNotEmpty() }) {
                            records.add(currentRecord.toList())
                        }
                        currentRecord.clear()
                    }
                    else -> currentField.append(ch)
                }
            }
            i++
        }

        if (currentField.isNotEmpty() || currentRecord.isNotEmpty()) {
            currentRecord.add(currentField.toString())
            if (currentRecord.any { it.isNotEmpty() }) {
                records.add(currentRecord.toList())
            }
        }
        return records
    }

    /**
     * Calculates the current continuous Quran tracker reading streak in calendar days (DST-safe).
     */
    fun calculateQuranStreak(entries: List<DailyEntry>, referenceTodayStr: String = getTodayDateStr()): Int {
        if (entries.isEmpty()) return 0
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val readDates = entries
            .filter { it.date <= referenceTodayStr && QuranData.calculateAyahsRead(it.quranStart, it.quranEnd) > 0 }
            .map { it.date }
            .toSet()

        if (readDates.isEmpty()) return 0

        val todayCal = parseNoonCalendar(referenceTodayStr, sdf) ?: return 0
        val yesterdayCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayStr = sdf.format(yesterdayCal.time)

        val currentCal = when {
            readDates.contains(referenceTodayStr) -> todayCal
            readDates.contains(yesterdayStr) -> yesterdayCal
            else -> return 0
        }

        var streak = 0
        while (true) {
            val dateStr = sdf.format(currentCal.time)
            if (readDates.contains(dateStr)) {
                streak++
                currentCal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    /**
     * Calculates the longest historic reading streak in continuous calendar days (DST-safe).
     */
    fun calculateLongestStreak(entries: List<DailyEntry>): Int {
        if (entries.isEmpty()) return 0
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val readDates = entries
            .filter { QuranData.calculateAyahsRead(it.quranStart, it.quranEnd) > 0 }
            .map { it.date }
            .distinct()
            .sorted()

        if (readDates.isEmpty()) return 0

        var maxStreak = 0
        var currentStreak = 0
        var lastCalendar: Calendar? = null

        for (dateStr in readDates) {
            val currentCalendar = parseNoonCalendar(dateStr, sdf) ?: continue
            if (lastCalendar == null) {
                currentStreak = 1
            } else {
                val diffMillis = currentCalendar.timeInMillis - lastCalendar.timeInMillis
                val diffDays = (diffMillis / 86_400_000.0).roundToInt()
                currentStreak = if (diffDays == 1) currentStreak + 1 else 1
            }
            if (currentStreak > maxStreak) {
                maxStreak = currentStreak
            }
            lastCalendar = currentCalendar
        }
        return maxStreak
    }

    private fun parseNoonCalendar(dateStr: String, sdf: SimpleDateFormat): Calendar? {
        return try {
            val d = sdf.parse(dateStr) ?: return null
            Calendar.getInstance().apply {
                time = d
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        } catch (_: Exception) {
            null
        }
    }
}

class QuranJournalViewModelFactory(private val repository: DailyEntryRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(QuranJournalViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return QuranJournalViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
