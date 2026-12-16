package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyEntryDao {
    @Query("SELECT * FROM daily_entries ORDER BY date DESC")
    fun getAllEntries(): Flow<List<DailyEntry>>

    @Query("SELECT * FROM daily_entries WHERE date = :date LIMIT 1")
    suspend fun getEntryByDate(date: String): DailyEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(entry: DailyEntry)

    @Delete
    suspend fun delete(entry: DailyEntry)

    @Query("""
        SELECT * FROM daily_entries 
        WHERE date LIKE :searchQuery 
           OR journal LIKE :searchQuery 
           OR quranStart LIKE :searchQuery 
           OR quranEnd LIKE :searchQuery 
           OR tags LIKE :searchQuery
        ORDER BY date DESC
    """)
    fun searchEntries(searchQuery: String): Flow<List<DailyEntry>>
}
