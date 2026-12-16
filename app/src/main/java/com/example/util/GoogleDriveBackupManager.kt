package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.data.DailyEntry
import com.example.data.DailyEntryRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

class GoogleDriveBackupManager private constructor(private val context: Context) {

    companion object {
        private const val TAG = "GoogleDriveBackup"
        
        @Volatile
        private var INSTANCE: GoogleDriveBackupManager? = null

        fun getInstance(context: Context): GoogleDriveBackupManager {
            return INSTANCE ?: synchronized(this) {
                val instance = GoogleDriveBackupManager(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }

    private val httpClient = OkHttpClient.Builder().build()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var repository: DailyEntryRepository? = null

    // UI state flows
    val isAutoBackupEnabled = MutableStateFlow(true)
    val isBackupInProgress = MutableStateFlow(false)
    val lastBackupTime = MutableStateFlow<String?>("Never")
    val backupStatus = MutableStateFlow("Automatic backup is active")
    val isDriveSignedIn = MutableStateFlow(false)
    val accessToken = MutableStateFlow<String>("")

    // Local file representation for queued offline backups
    private val pendingBackupFile: File by lazy {
        File(context.filesDir, "pending_backup_queue.csv")
    }

    // Debounce job reference
    private var debounceJob: Job? = null
    private var lastSnapshotCsv: String? = null

    init {
        loadLocalSettings()
        observeNetworkConnectivity()
    }

    fun initialize(repo: DailyEntryRepository) {
        this.repository = repo

        scope.launch {
            var isFirstEmission = true
            repo.allEntries.collect { entries ->
                val snapshot = entriesToCsv(entries)
                if (isFirstEmission) {
                    isFirstEmission = false
                    lastSnapshotCsv = snapshot
                    return@collect
                }
                if (snapshot == lastSnapshotCsv) return@collect
                lastSnapshotCsv = snapshot

                if (isAutoBackupEnabled.value && isDriveSignedIn.value) {
                    scheduleBackupDebounced(entries)
                }
            }
        }
    }

    /**
     * Debounce schedule for 2 minutes (120 seconds).
     */
    private fun scheduleBackupDebounced(entries: List<DailyEntry>) {
        debounceJob?.cancel()
        backupStatus.value = "Changes detected. Backup in 2 minutes..."
        debounceJob = scope.launch {
            delay(120_000) // 2 minutes debounce
            performBackup(entries)
        }
    }

    /**
     * Manual force backup trigger
     */
    fun forceBackupNow() {
        debounceJob?.cancel()
        scope.launch {
            repository?.let { repo ->
                val entries = withContext(Dispatchers.IO) {
                    try {
                        val flow = repo.allEntries
                        // take the first emission
                        var data: List<DailyEntry>? = null
                        withTimeoutOrNull(2000) {
                            data = flow.first()
                        }
                        data ?: emptyList()
                    } catch (e: Exception) {
                        emptyList()
                    }
                }
                performBackup(entries)
            }
        }
    }

    private fun loadLocalSettings() {
        val sharedPrefs = context.getSharedPreferences("google_drive_prefs", Context.MODE_PRIVATE)
        val token = sharedPrefs.getString("access_token", "") ?: ""
        accessToken.value = token
        isDriveSignedIn.value = token.isNotEmpty()
        isAutoBackupEnabled.value = sharedPrefs.getBoolean("auto_backup", true)
        lastBackupTime.value = sharedPrefs.getString("last_backup", "Never")
    }

    fun saveAccessToken(token: String) {
        accessToken.value = token
        isDriveSignedIn.value = token.isNotEmpty()
        val sharedPrefs = context.getSharedPreferences("google_drive_prefs", Context.MODE_PRIVATE)
        sharedPrefs.edit().putString("access_token", token).apply()
        
        if (token.isNotEmpty()) {
            backupStatus.value = "Google Drive Authenticated. Checking queue..."
            // Try pending queue upload immediately
            checkAndSyncPendingQueue()
        }
    }

    fun logout() {
        accessToken.value = ""
        isDriveSignedIn.value = false
        val sharedPrefs = context.getSharedPreferences("google_drive_prefs", Context.MODE_PRIVATE)
        sharedPrefs.edit().remove("access_token").apply()
        backupStatus.value = "Google Drive disconnected. Local changes queued."
    }

    fun setAutoBackup(enabled: Boolean) {
        isAutoBackupEnabled.value = enabled
        val sharedPrefs = context.getSharedPreferences("google_drive_prefs", Context.MODE_PRIVATE)
        sharedPrefs.edit().putBoolean("auto_backup", enabled).apply()
        if (!enabled) {
            debounceJob?.cancel()
            backupStatus.value = "Auto backup disabled"
        } else {
            backupStatus.value = "Auto backup active"
        }
    }

    /**
     * core backup logic
     */
    private suspend fun performBackup(entries: List<DailyEntry>) {
        if (entries.isEmpty()) return
        
        isBackupInProgress.value = true
        backupStatus.value = "Generating backup files..."
        
        val csvString = entriesToCsv(entries)
        
        if (!isNetworkAvailable()) {
            // Offline - Save to pending file queue
            try {
                pendingBackupFile.writeText(csvString)
                backupStatus.value = "Offline: Backups are queued in local memory"
                Log.d(TAG, "Offline. Backup written to pending queue.")
            } catch (e: Exception) {
                backupStatus.value = "Error queuing: ${e.localizedMessage}"
            } finally {
                isBackupInProgress.value = false
            }
            return
        }

        // Online - Try syncing
        syncToGoogleDrive(csvString)
    }

    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to inspect network state", e)
            false
        }
    }

    /**
     * Check offline pending queue and clear it by uploading
     */
    fun checkAndSyncPendingQueue() {
        if (pendingBackupFile.exists() && isNetworkAvailable() && isDriveSignedIn.value) {
            scope.launch {
                isBackupInProgress.value = true
                backupStatus.value = "Syncing local queued backup..."
                try {
                    val csvString = pendingBackupFile.readText()
                    val success = uploadToDriveEndpoints(csvString)
                    if (success) {
                        pendingBackupFile.delete()
                        val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                        lastBackupTime.value = nowStr
                        context.getSharedPreferences("google_drive_prefs", Context.MODE_PRIVATE)
                            .edit().putString("last_backup", nowStr).apply()
                        backupStatus.value = "Succeed: Backups completed successfully!"
                    }
                } catch (e: Exception) {
                    backupStatus.value = "Queued sync error: ${e.localizedMessage}"
                } finally {
                    isBackupInProgress.value = false
                }
            }
        }
    }

    private suspend fun syncToGoogleDrive(csvString: String) {
        if (!isDriveSignedIn.value) {
            // Queue locally for when user signs in
            try {
                pendingBackupFile.writeText(csvString)
                backupStatus.value = "Backup queued. Log in to Drive to sync."
            } catch (e: Exception) {
                backupStatus.value = "Failed to queue locally"
            } finally {
                isBackupInProgress.value = false
            }
            return
        }

        val success = uploadToDriveEndpoints(csvString)
        isBackupInProgress.value = false
        if (success) {
            val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            lastBackupTime.value = nowStr
            context.getSharedPreferences("google_drive_prefs", Context.MODE_PRIVATE)
                .edit().putString("last_backup", nowStr).apply()
            backupStatus.value = "Succeed: Backups completed successfully!"
        }
    }

    /**
     * Actual Google Drive API operations:
     * - Search for named files: journal_backup_latest.csv and journal_backup_previous.csv.
     * - If latest exists:
     *   - Delete previous if it exists.
     *   - Rename latest to previous.
     * - Upload new latest.
     */
    private suspend fun uploadToDriveEndpoints(csvString: String): Boolean {
        val token = accessToken.value
        if (token.isBlank()) {
            backupStatus.value = "Drive upload error: Access Token required"
            return false
        }

        return withContext(Dispatchers.IO) {
            try {
                // 1. Search for existing structures in Google Drive
                val searchUrl = "https://www.googleapis.com/drive/v3/files?q=trashed%3Dfalse+and+(name%3D'journal_backup_latest.csv'+or+name%3D'journal_backup_previous.csv')&fields=files(id,name)"
                
                val searchRequest = Request.Builder()
                    .url(searchUrl)
                    .addHeader("Authorization", "Bearer $token")
                    .get()
                    .build()

                httpClient.newCall(searchRequest).execute().use { response ->
                    if (!response.isSuccessful) {
                        val body = response.body?.string() ?: ""
                        Log.e(TAG, "Search files failed: ${response.code} / $body")
                        if (response.code == 401) {
                            Handler(Looper.getMainLooper()).post { logout() }
                            backupStatus.value = "Session expired. Sign back in."
                        } else {
                            backupStatus.value = "Search error: ${response.code}"
                        }
                        return@withContext false
                    }

                    val json = JSONObject(response.body?.string() ?: "{}")
                    val filesArray = json.optJSONArray("files") ?: JSONArray()
                    
                    var latestId: String? = null
                    var previousId: String? = null
                    
                    for (i in 0 until filesArray.length()) {
                        val f = filesArray.getJSONObject(i)
                        val name = f.getString("name")
                        val id = f.getString("id")
                        if (name == "journal_backup_latest.csv") {
                            latestId = id
                        } else if (name == "journal_backup_previous.csv") {
                            previousId = id
                        }
                    }

                    // 2. Perform rotation mechanics
                    if (latestId != null) {
                        backupStatus.value = "Rotating: latest -> previous..."
                        
                        // If we already have previous, delete it first to avoid duplicates
                        if (previousId != null) {
                            val deleteRequest = Request.Builder()
                                .url("https://www.googleapis.com/drive/v3/files/$previousId")
                                .addHeader("Authorization", "Bearer $token")
                                .delete()
                                .build()
                            httpClient.newCall(deleteRequest).execute().use { dRes ->
                                if (!dRes.isSuccessful) Log.w(TAG, "Could not delete old previous backup")
                            }
                        }

                        // Rename the existing latest to previous
                        val renameBody = JSONObject().put("name", "journal_backup_previous.csv").toString()
                            .toRequestBody("application/json".toMediaTypeOrNull())
                        
                        val renameRequest = Request.Builder()
                            .url("https://www.googleapis.com/drive/v3/files/$latestId")
                            .addHeader("Authorization", "Bearer $token")
                            .patch(renameBody)
                            .build()
                        httpClient.newCall(renameRequest).execute().use { rRes ->
                            if (!rRes.isSuccessful) {
                                Log.e(TAG, "Failed to rename latest to previous: ${rRes.code}")
                            }
                        }
                    }

                    // 3. Upload new latest.csv file
                    backupStatus.value = "Uploading new journal_backup_latest.csv..."
                    
                    // Create empty file metadata
                    val metadataJson = JSONObject()
                        .put("name", "journal_backup_latest.csv")
                        .put("mimeType", "text/csv")
                        .toString()
                        .toRequestBody("application/json".toMediaTypeOrNull())

                    val createRequest = Request.Builder()
                        .url("https://www.googleapis.com/drive/v3/files")
                        .addHeader("Authorization", "Bearer $token")
                        .post(metadataJson)
                        .build()

                    httpClient.newCall(createRequest).execute().use { createRes ->
                        if (!createRes.isSuccessful) {
                            val err = createRes.body?.string() ?: ""
                            Log.e(TAG, "Create file metadata failed: ${createRes.code} / $err")
                            backupStatus.value = "Metadata Create Error: ${createRes.code}"
                            return@withContext false
                        }

                        val createJson = JSONObject(createRes.body?.string() ?: "{}")
                        val newFileId = createJson.getString("id")

                        // Upload the content/media payload bytes to newly created fileId
                        val mediaBody = csvString.toRequestBody("text/csv".toMediaTypeOrNull())
                        val uploadRequest = Request.Builder()
                            .url("https://www.googleapis.com/upload/drive/v3/files/$newFileId?uploadType=media")
                            .addHeader("Authorization", "Bearer $token")
                            .patch(mediaBody)
                            .build()

                        httpClient.newCall(uploadRequest).execute().use { uploadRes ->
                            if (!uploadRes.isSuccessful) {
                                Log.e(TAG, "Content upload failed: ${uploadRes.code}")
                                backupStatus.value = "Cloud Sync Error: ${uploadRes.code}"
                                return@withContext false
                            }
                            return@withContext true
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Upload failed with network/coroutine exception", e)
                backupStatus.value = e.localizedMessage ?: "Connection error"
                return@withContext false
            }
        }
    }

    private fun entriesToCsv(entries: List<DailyEntry>): String {
        val csvBuilder = StringBuilder()
        csvBuilder.append("Date,Journal,Quran_Start,Quran_End,Favorite,Tags\n")
        for (entry in entries) {
            val escapedLog = entry.journal.replace("\"", "\"\"")
            val escapedTags = entry.tags.replace("\"", "\"\"")
            csvBuilder.append("\"${entry.date}\",\"$escapedLog\",\"${entry.quranStart}\",\"${entry.quranEnd}\",\"${entry.favorite}\",\"$escapedTags\"\n")
        }
        return csvBuilder.toString()
    }

    private fun observeNetworkConnectivity() {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()

            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    super.onAvailable(network)
                    Log.d(TAG, "Network becomes available. Triggering queued sync...")
                    checkAndSyncPendingQueue()
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register network callback", e)
        }
    }
}
