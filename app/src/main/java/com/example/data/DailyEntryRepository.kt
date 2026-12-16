package com.example.data

import kotlinx.coroutines.flow.Flow

class DailyEntryRepository(private val dailyEntryDao: DailyEntryDao) {
    val allEntries: Flow<List<DailyEntry>> = dailyEntryDao.getAllEntries()

    suspend fun getEntryByDate(date: String): DailyEntry? {
        return dailyEntryDao.getEntryByDate(date)
    }

    suspend fun insertOrUpdate(entry: DailyEntry) {
        dailyEntryDao.insertOrUpdate(entry)
    }

    suspend fun delete(entry: DailyEntry) {
        dailyEntryDao.delete(entry)
    }

    fun searchEntries(query: String): Flow<List<DailyEntry>> {
        val formattedQuery = "%$query%"
        return dailyEntryDao.searchEntries(formattedQuery)
    }
}
