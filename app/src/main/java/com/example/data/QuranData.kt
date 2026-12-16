package com.example.data

data class QuranProgressSummary(
    val completedKhatams: Int = 0,
    val currentKhatamNumber: Int = 1,
    val currentCycleAyahsRead: Int = 0,
    val totalAyahsInQuran: Int = QuranData.TOTAL_AYAHS,
    val currentCyclePercentage: Float = 0f,
    val totalLifetimeAyahsRead: Int = 0,
    val nextStartRef: String = "1:1",
    val lastReadRef: String? = null,
    val justCompletedKhatam: Boolean = false,
    val currentJuz: Int = 1
)

object QuranData {
    const val TOTAL_AYAHS = 6236

    val SURAH_NAMES = listOf(
        "Al-Fatihah", "Al-Baqarah", "Ali 'Imran", "An-Nisa'", "Al-Ma'idah", "Al-An'am", "Al-A'raf", "Al-Anfal", "At-Tawbah", "Yunus",
        "Hud", "Yusuf", "Ar-Ra'd", "Ibrahim", "Al-Hijr", "An-Nahl", "Al-Isra'", "Al-Kahf", "Maryam", "Taha",
        "Al-Anbiya'", "Al-Hajj", "Al-Mu'minun", "An-Nur", "Al-Furqan", "Ash-Shu'ara'", "An-Naml", "Al-Qasas", "Al-Ankabut", "Ar-Rum",
        "Luqman", "As-Sajdah", "Al-Ahzab", "Saba'", "Fatir", "Yasin", "As-Saffat", "Sad", "Az-Zumar", "Ghafir",
        "Fussilat", "Ash-Shura", "Az-Zukhruf", "Ad-Dukhan", "Al-Jathiyah", "Al-Ahqaf", "Muhammad", "Al-Fath", "Al-Hujurat", "Qaf",
        "Adh-Dhariyat", "At-Tur", "An-Najm", "Al-Qamar", "Ar-Rahman", "Al-Waqi'ah", "Al-Hadid", "Al-Mujadilah", "Al-Hashr", "Al-Mumtahanah",
        "As-Saff", "Al-Jumu'ah", "Al-Munafiqun", "At-Taghabun", "At-Talaq", "At-Tahrim", "Al-Mulk", "Al-Qalam", "Al-Haqqah", "Al-Ma'arij",
        "Nuh", "Al-Jinn", "Al-Muzzammil", "Al-Muddaththir", "Al-Qiyamah", "Al-Insan", "Al-Mursalat", "An-Naba'", "An-Nazi'at", "Abasa",
        "At-Takwir", "Al-Infitar", "Al-Mutaffifin", "Al-Inshiqaq", "Al-Buruj", "At-Tariq", "Al-A'la", "Al-Ghashiyah", "Al-Fajr", "Al-Balad",
        "Ash-Shams", "Al-Layl", "Ad-Duha", "Ash-Sharh", "At-Tin", "Al-Alaq", "Al-Qadr", "Al-Bayyinah", "Az-Zalzalah", "Al-Adiyat",
        "Al-Qari'ah", "At-Takathur", "Al-Asr", "Al-Humazah", "Al-Fil", "Quraysh", "Al-Ma'un", "Al-Kauthar", "Al-Kafirun", "An-Nasr",
        "Al-Masad", "Al-Ikhlas", "Al-Falaq", "An-Nas"
    )

    val SURAH_VERSES = intArrayOf(
        7, 286, 200, 176, 120, 165, 206, 75, 129, 109,
        123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
        112, 78, 118, 64, 77, 227, 93, 88, 69, 60,
        34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
        54, 53, 89, 59, 37, 35, 38, 29, 18, 45,
        60, 49, 62, 55, 78, 96, 29, 22, 24, 13,
        14, 11, 11, 18, 12, 12, 30, 52, 52, 44,
        28, 28, 20, 56, 40, 31, 50, 40, 46, 42,
        29, 19, 36, 25, 22, 17, 19, 26, 30, 20,
        15, 21, 11, 8, 8, 19, 5, 8, 8, 11,
        11, 8, 3, 9, 5, 4, 7, 3, 6, 3,
        5, 4, 5, 6
    )

    // Precomputed cumulative verse offsets before each Surah (0-indexed: Surah 1 starts at offset 0)
    private val SURAH_OFFSETS: IntArray by lazy {
        val offsets = IntArray(SURAH_VERSES.size)
        var running = 0
        for (i in SURAH_VERSES.indices) {
            offsets[i] = running
            running += SURAH_VERSES[i]
        }
        offsets
    }

    // Standard 30 Juz starting global verse indices (1-based)
    private val JUZ_START_REFS = arrayOf(
        "1:1", "2:142", "2:253", "3:93", "4:24", "4:148", "5:82", "6:111", "7:88", "8:41",
        "9:93", "11:6", "12:53", "15:1", "17:1", "18:75", "21:1", "23:1", "25:21", "27:56",
        "29:46", "33:31", "36:28", "39:32", "41:47", "46:1", "51:31", "58:1", "67:1", "78:1"
    )

    private val JUZ_START_GLOBALS: IntArray by lazy {
        JUZ_START_REFS.map { toGlobalAyahIndex(it) ?: 1 }.toIntArray()
    }

    fun parseRef(ref: String): Pair<Int, Int>? {
        val trimmed = ref.trim()
        if (trimmed.isBlank()) return null
        val parts = trimmed.split(":")
        if (parts.size != 2) return null
        val surah = parts[0].trim().toIntOrNull() ?: return null
        val ayah = parts[1].trim().toIntOrNull() ?: return null
        if (surah !in 1..114) return null
        val maxAyah = getVerseCount(surah)
        if (ayah !in 1..maxAyah) return null
        return Pair(surah, ayah)
    }

    /**
     * Converts "Surah:Ayah" into a 1-based global ayah index in 1..6236.
     */
    fun toGlobalAyahIndex(ref: String): Int? {
        val (surah, ayah) = parseRef(ref) ?: return null
        return SURAH_OFFSETS[surah - 1] + ayah
    }

    /**
     * Converts a 1-based global ayah index (1..6236) back to "Surah:Ayah".
     */
    fun fromGlobalAyahIndex(globalIndex: Int): String {
        val clamped = globalIndex.coerceIn(1, TOTAL_AYAHS)
        for (i in 113 downTo 0) {
            if (clamped > SURAH_OFFSETS[i]) {
                val surah = i + 1
                val ayah = clamped - SURAH_OFFSETS[i]
                return "$surah:$ayah"
            }
        }
        return "1:1"
    }

    /**
     * Returns the Juz number (1..30) for a given "Surah:Ayah" reference.
     */
    fun getJuzNumber(ref: String): Int {
        val global = toGlobalAyahIndex(ref) ?: return 1
        for (i in JUZ_START_GLOBALS.indices.reversed()) {
            if (global >= JUZ_START_GLOBALS[i]) {
                return i + 1
            }
        }
        return 1
    }

    /**
     * Given a current ayah ref of format "Surah:Ayah", returns the next suggested ref "Surah:Ayah".
     * Wraps from 114:6 cleanly back to 1:1.
     */
    fun getNextAyahSuggestion(ref: String): String {
        val (surah, ayah) = parseRef(ref) ?: return "1:1"
        val currentSurahVerses = getVerseCount(surah)
        return if (ayah < currentSurahVerses) {
            "$surah:${ayah + 1}"
        } else if (surah < 114) {
            "${surah + 1}:1"
        } else {
            "1:1"
        }
    }

    /**
     * Advances a reference forward by N verses (clamped to 114:6 unless wrapping).
     */
    fun advanceByAyahs(ref: String, deltaAyahs: Int, wrapAround: Boolean = false): String {
        val currentGlobal = toGlobalAyahIndex(ref) ?: 1
        val target = currentGlobal + deltaAyahs
        return if (target <= TOTAL_AYAHS) {
            fromGlobalAyahIndex(target.coerceAtLeast(1))
        } else if (wrapAround) {
            val wrapped = ((target - 1) % TOTAL_AYAHS) + 1
            fromGlobalAyahIndex(wrapped)
        } else {
            "114:6"
        }
    }

    fun getVerseCount(surahNumber: Int): Int {
        if (surahNumber in 1..114) {
            return SURAH_VERSES[surahNumber - 1]
        }
        return 7
    }

    fun getSurahName(surahNumber: Int): String {
        if (surahNumber in 1..114) {
            return SURAH_NAMES[surahNumber - 1]
        }
        return "Unknown"
    }

    fun formatRefWithSurah(ref: String): String {
        val (surah, ayah) = parseRef(ref) ?: return ref
        return "${getSurahName(surah)} $surah:$ayah"
    }

    fun formatRangeReadable(startRef: String, endRef: String): String {
        val start = parseRef(startRef) ?: return "Not logged"
        val end = parseRef(endRef) ?: return "Not logged"
        return if (start.first == end.first) {
            if (start.second == end.second) {
                "${getSurahName(start.first)} ${start.first}:${start.second}"
            } else {
                "${getSurahName(start.first)} ${start.first}:${start.second}–${end.second}"
            }
        } else {
            "${getSurahName(start.first)} ${start.first}:${start.second} → ${getSurahName(end.first)} ${end.first}:${end.second}"
        }
    }

    fun getQuranWebUrl(startRef: String, endRef: String): String {
        val start = parseRef(startRef) ?: return "https://quran.com"
        val end = parseRef(endRef)
        if (end != null && start.first == end.first) {
            return if (start.second == end.second) {
                "https://quran.com/${start.first}/${start.second}"
            } else {
                "https://quran.com/${start.first}/${start.second}-${end.second}"
            }
        }
        return "https://quran.com/${start.first}/${start.second}"
    }

    /**
     * Calculates the exact number of verses read between startRef and endRef (inclusive).
     * Returns 0 if either reference is blank/invalid or if end is before start.
     */
    fun calculateAyahsRead(startRef: String, endRef: String): Int {
        val startGlobal = toGlobalAyahIndex(startRef) ?: return 0
        val endGlobal = toGlobalAyahIndex(endRef) ?: return 0
        return if (endGlobal >= startGlobal) endGlobal - startGlobal + 1 else 0
    }

    /**
     * Computes accurate cycle-aware Khatam progress across chronological entries.
     * - Prevents double-counting overlapping verses within the same Khatam cycle.
     * - Automatically completes a Khatam when reaching 114:6 (end of Quran) or covering all 6236 ayahs.
     * - Automatically restarts the next Khatam cycle at 0% and suggests 1:1.
     */
    fun calculateProgressSummary(entries: List<DailyEntry>): QuranProgressSummary {
        val validEntries = entries
            .filter { calculateAyahsRead(it.quranStart, it.quranEnd) > 0 }
            .sortedBy { it.date }

        if (validEntries.isEmpty()) {
            return QuranProgressSummary()
        }

        val cycleRead = BooleanArray(TOTAL_AYAHS + 1)
        var cycleUniqueCount = 0
        var completedKhatams = 0
        var totalLifetimeAyahs = 0
        var lastReadRef: String? = null
        var justCompletedKhatam = false

        for (entry in validEntries) {
            val startGlobal = toGlobalAyahIndex(entry.quranStart) ?: continue
            val endGlobal = toGlobalAyahIndex(entry.quranEnd) ?: continue
            if (endGlobal < startGlobal) continue

            totalLifetimeAyahs += (endGlobal - startGlobal + 1)
            lastReadRef = "${parseRef(entry.quranEnd)!!.first}:${parseRef(entry.quranEnd)!!.second}"
            justCompletedKhatam = false

            for (g in startGlobal..endGlobal) {
                if (!cycleRead[g]) {
                    cycleRead[g] = true
                    cycleUniqueCount++
                }
            }

            // Reaching Surah 114:6 (global 6236) OR reading all 6236 unique ayahs completes the Khatam!
            if (endGlobal == TOTAL_AYAHS || cycleUniqueCount >= TOTAL_AYAHS) {
                completedKhatams++
                cycleRead.fill(false)
                cycleUniqueCount = 0
                justCompletedKhatam = true
            }
        }

        val nextStartRef = if (justCompletedKhatam || lastReadRef == null) {
            "1:1"
        } else {
            getNextAyahSuggestion(lastReadRef)
        }

        val currentCyclePercentage = ((cycleUniqueCount.toFloat() / TOTAL_AYAHS.toFloat()) * 100f)
            .coerceIn(0f, 100f)

        return QuranProgressSummary(
            completedKhatams = completedKhatams,
            currentKhatamNumber = completedKhatams + 1,
            currentCycleAyahsRead = cycleUniqueCount,
            totalAyahsInQuran = TOTAL_AYAHS,
            currentCyclePercentage = currentCyclePercentage,
            totalLifetimeAyahsRead = totalLifetimeAyahs,
            nextStartRef = nextStartRef,
            lastReadRef = lastReadRef,
            justCompletedKhatam = justCompletedKhatam,
            currentJuz = getJuzNumber(nextStartRef)
        )
    }
}
