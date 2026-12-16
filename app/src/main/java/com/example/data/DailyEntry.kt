package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_entries")
data class DailyEntry(
    @PrimaryKey
    val date: String, // Format: "yyyy-MM-dd" E.g., "2026-06-18"
    val journal: String = "",
    val quranStart: String = "",
    val quranEnd: String = "",
    val favorite: Boolean = false,
    val tags: String = "" // Space/Comma separated hashtags or tags e.g. "#Work #Personal"
)
