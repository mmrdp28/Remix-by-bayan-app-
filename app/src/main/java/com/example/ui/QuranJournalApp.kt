package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DailyEntry
import com.example.data.QuranData
import com.example.ui.components.QuranRangePickerDialog
import com.example.ui.screens.JournalLogScreen
import com.example.ui.screens.StatsAndBackupScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.DisplaySerifFont
import com.example.util.GoogleDriveBackupManager
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranJournalApp(viewModel: QuranJournalViewModel) {
    val context = LocalContext.current

    val allEntries by viewModel.allEntries.collectAsStateWithLifecycle()
    val filteredEntries by viewModel.entries.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val progressSummary by viewModel.progressSummary.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeFilter by viewModel.activeLogFilter.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(0) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showHowToUseDialog by remember { mutableStateOf(false) }

    // Quran Picker dialog state
    var quranPickerDate by remember { mutableStateOf<String?>(null) }
    var quranPickerInitStart by remember { mutableStateOf("1:1") }
    var quranPickerInitEnd by remember { mutableStateOf("1:1") }
    var quranPickerHasExisting by remember { mutableStateOf(false) }

    // Return to Today tab on system back when viewing secondary tabs
    BackHandler(enabled = activeTab != 0) {
        activeTab = 0
    }

    val exportCSVLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let {
            viewModel.exportToCSV(
                contentResolver = context.contentResolver,
                uri = it,
                onSuccess = {
                    Toast.makeText(context, "Journal exported successfully", Toast.LENGTH_SHORT).show()
                },
                onError = { error ->
                    Toast.makeText(context, "Export error: $error", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    val importCSVLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            viewModel.importFromCSV(
                contentResolver = context.contentResolver,
                uri = it,
                onSuccess = { count ->
                    Toast.makeText(context, "Imported $count entries", Toast.LENGTH_SHORT).show()
                },
                onError = { error ->
                    Toast.makeText(context, "Import error: $error", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    val todayDateStr = viewModel.getTodayDateStr()
    val activeEntry = remember(allEntries, selectedDate) {
        allEntries.find { it.date == selectedDate } ?: DailyEntry(date = selectedDate)
    }

    // Unfiltered metrics for accurate dashboard & analytics
    val totalEntries = allEntries.size
    val journalDaysCount = remember(allEntries) { allEntries.count { it.journal.isNotBlank() } }
    val quranSessionsCount = remember(allEntries) {
        allEntries.count { QuranData.calculateAyahsRead(it.quranStart, it.quranEnd) > 0 }
    }
    val currentStreak = remember(allEntries, todayDateStr) {
        viewModel.calculateQuranStreak(allEntries, todayDateStr)
    }
    val longestStreak = remember(allEntries) {
        viewModel.calculateLongestStreak(allEntries)
    }

    val backupManager = remember { GoogleDriveBackupManager.getInstance(context) }

    val openQuranPickerForEntry: (DailyEntry, Boolean) -> Unit = { entry, forceSuggestion ->
        val hasExisting = QuranData.calculateAyahsRead(entry.quranStart, entry.quranEnd) > 0
        val suggestedStart = if (entry.date == todayDateStr) {
            progressSummary.nextStartRef
        } else {
            viewModel.getSuggestedStartForDate(entry.date)
        }

        quranPickerDate = entry.date
        quranPickerHasExisting = hasExisting

        if (hasExisting && !forceSuggestion) {
            quranPickerInitStart = entry.quranStart
            quranPickerInitEnd = entry.quranEnd
        } else {
            quranPickerInitStart = suggestedStart
            // Default suggestion end = start (user can tap +5, +10, etc. or adjust)
            quranPickerInitEnd = suggestedStart
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        val navItems = listOf(
            Triple("Today", Icons.Filled.EditNote, Icons.Outlined.EditNote),
            Triple("Journal Log", Icons.Filled.HistoryEdu, Icons.Outlined.HistoryEdu),
            Triple("Stats", Icons.Filled.Analytics, Icons.Outlined.Analytics)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.statusBarsPadding().navigationBarsPadding()
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    navItems.forEachIndexed { index, (label, filledIcon, outlinedIcon) ->
                        NavigationRailItem(
                            selected = activeTab == index,
                            onClick = { activeTab = index },
                            icon = {
                                Icon(
                                    imageVector = if (activeTab == index) filledIcon else outlinedIcon,
                                    contentDescription = label
                                )
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.statusBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = "Bayan emblem",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Bayan",
                                        fontFamily = DisplaySerifFont,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Quran Tracker & Daily Journal",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            IconButton(
                                onClick = { showHowToUseDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("help_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                    contentDescription = "Using Bayan",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            navItems.forEachIndexed { index, (label, filledIcon, outlinedIcon) ->
                                NavigationBarItem(
                                    selected = activeTab == index,
                                    onClick = { activeTab = index },
                                    icon = {
                                        Icon(
                                            imageVector = if (activeTab == index) filledIcon else outlinedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                            .padding(horizontal = 16.dp)
                    ) {
                        Crossfade(targetState = activeTab, label = "tab_crossfade") { tab ->
                            when (tab) {
                                0 -> TodayScreen(
                                    selectedDate = selectedDate,
                                    todayDateStr = todayDateStr,
                                    activeEntry = activeEntry,
                                    progressSummary = progressSummary,
                                    currentStreak = currentStreak,
                                    onPreviousDay = { viewModel.selectPreviousDay() },
                                    onNextDay = { viewModel.selectNextDay() },
                                    onJumpToToday = { viewModel.selectDate(todayDateStr) },
                                    onOpenDatePicker = { showDatePicker = true },
                                    onOpenQuranPicker = { openQuranPickerForEntry(activeEntry, false) },
                                    onStartNextKhatamClick = {
                                        // If viewing a past day, jump to today before logging the next suggested reading
                                        if (selectedDate != todayDateStr) {
                                            viewModel.selectDate(todayDateStr)
                                            val todayEntry = allEntries.find { it.date == todayDateStr }
                                                ?: DailyEntry(date = todayDateStr)
                                            openQuranPickerForEntry(todayEntry, progressSummary.justCompletedKhatam)
                                        } else {
                                            openQuranPickerForEntry(activeEntry, progressSummary.justCompletedKhatam)
                                        }
                                    },
                                    onJournalChange = { newText ->
                                        viewModel.updateJournal(selectedDate, newText)
                                    },
                                    onTagsChange = { newTags ->
                                        viewModel.updateTags(selectedDate, newTags)
                                    },
                                    onToggleFavorite = {
                                        viewModel.toggleFavorite(activeEntry)
                                    }
                                )

                                1 -> JournalLogScreen(
                                    entries = filteredEntries,
                                    selectedDate = selectedDate,
                                    todayDateStr = todayDateStr,
                                    searchQuery = searchQuery,
                                    activeFilter = activeFilter,
                                    onSearchChange = { viewModel.searchQuery.value = it },
                                    onFilterChange = { viewModel.activeLogFilter.value = it },
                                    onOpenEntry = { entry ->
                                        viewModel.selectDate(entry.date)
                                        activeTab = 0
                                    },
                                    onEditQuran = { entry ->
                                        openQuranPickerForEntry(entry, false)
                                    },
                                    onToggleFavorite = { entry ->
                                        viewModel.toggleFavorite(entry)
                                    },
                                    onDeleteEntry = { entry ->
                                        viewModel.deleteEntry(entry)
                                    }
                                )

                                2 -> StatsAndBackupScreen(
                                    progressSummary = progressSummary,
                                    totalEntries = totalEntries,
                                    journalDaysCount = journalDaysCount,
                                    quranSessionsCount = quranSessionsCount,
                                    currentStreak = currentStreak,
                                    longestStreak = longestStreak,
                                    backupManager = backupManager,
                                    onExportCsvClick = {
                                        val sdf = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US)
                                        exportCSVLauncher.launch("bayan_journal_${sdf.format(Date())}.csv")
                                    },
                                    onImportCsvClick = {
                                        importCSVLauncher.launch("text/*")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Material 3 DatePickerDialog (UTC-aligned so dates never shift by -1 day in negative timezones)
    if (showDatePicker) {
        val utcSqlFormat = remember {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = try {
                utcSqlFormat.parse(selectedDate)?.time
            } catch (_: Exception) {
                System.currentTimeMillis()
            }
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            viewModel.selectDate(utcSqlFormat.format(Date(millis)))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Select", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Quran Range Picker Dialog
    quranPickerDate?.let { targetDate ->
        val displayFormat = remember { SimpleDateFormat("EEE, d MMM yyyy", Locale.US) }
        val sqlFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
        val formattedDate = remember(targetDate) {
            try {
                sqlFormat.parse(targetDate)?.let { displayFormat.format(it) } ?: targetDate
            } catch (_: Exception) {
                targetDate
            }
        }

        QuranRangePickerDialog(
            activeDateFormatted = formattedDate,
            initialStartRef = quranPickerInitStart,
            initialEndRef = quranPickerInitEnd,
            hasExistingReading = quranPickerHasExisting,
            onDismiss = { quranPickerDate = null },
            onClearReading = {
                viewModel.clearQuranForDate(targetDate)
                quranPickerDate = null
            },
            onSave = { startRef, endRef ->
                viewModel.updateQuran(targetDate, startRef, endRef)
                if (endRef == "114:6") {
                    Toast.makeText(
                        context,
                        "Khatam completed! Tracker restarted at Al-Fatihah 1:1.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                quranPickerDate = null
            }
        )
    }

    // Clean How To Use Dialog (properly styled, zero raw markdown asterisks)
    if (showHowToUseDialog) {
        AlertDialog(
            onDismissRequest = { showHowToUseDialog = false },
            title = {
                Text(
                    text = "Using Bayan",
                    fontFamily = DisplaySerifFont,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HelpBulletItem(
                        title = "Cycle-Aware Khatam Tracker",
                        body = "Log your daily recitation range. When you reach An-Nas 114:6 or finish all 6,236 ayahs, your Khatam count increments and the progress tracker automatically restarts from Al-Fatihah 1:1."
                    )
                    HelpBulletItem(
                        title = "Flexible Daily Logging",
                        body = "Use the date switcher or calendar to log today's reading or backfill any missed day. Your reflection notes auto-save as you type."
                    )
                    HelpBulletItem(
                        title = "Searchable Journal Ledger",
                        body = "Browse, search, and filter past readings and reflections by Surah, date, tag, or favorites."
                    )
                    HelpBulletItem(
                        title = "Offline-First Privacy & Backups",
                        body = "All entries are stored locally on your device. Export or restore portable CSV backups anytime from the Stats tab."
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHowToUseDialog = false }) {
                    Text("Got it", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun HelpBulletItem(title: String, body: String) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                append("$title: ")
            }
            append(body)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
