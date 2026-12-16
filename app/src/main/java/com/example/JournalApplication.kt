package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.DailyEntryRepository
import com.example.util.GoogleDriveBackupManager

class JournalApplication : Application() {
    val database by lazy { AppDatabase.getDatabase(this) }
    val repository by lazy { DailyEntryRepository(database.dailyEntryDao()) }

    override fun onCreate() {
        super.onCreate()
        // Initialize automatic background backup to Google Drive
        GoogleDriveBackupManager.getInstance(this).initialize(repository)
    }
}
