package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailyEntry
import com.example.data.QuranData
import com.example.data.QuranProgressSummary
import com.example.ui.theme.AccentGold
import com.example.ui.theme.DisplaySerifFont
import com.example.ui.theme.MonoMetricsFont
import com.example.ui.theme.WarmStreakFlame
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun TodayScreen(
    selectedDate: String,
    todayDateStr: String,
    activeEntry: DailyEntry,
    progressSummary: QuranProgressSummary,
    currentStreak: Int,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToToday: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onOpenQuranPicker: () -> Unit,
    onStartNextKhatamClick: () -> Unit,
    onJournalChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onToggleFavorite: () -> Unit
) {
    val context = LocalContext.current
    val isToday = selectedDate == todayDateStr

    val displayFormat = remember { SimpleDateFormat("EEE, d MMM yyyy", Locale.US) }
    val sqlFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val formattedDate = remember(selectedDate) {
        try {
            sqlFormat.parse(selectedDate)?.let { displayFormat.format(it) } ?: selectedDate
        } catch (_: Exception) {
            selectedDate
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = (progressSummary.currentCyclePercentage / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "khatam_progress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // HERO KHATAM TRACKER CARD
        HeroKhatamCard(
            progressSummary = progressSummary,
            animatedProgress = animatedProgress,
            currentStreak = currentStreak,
            onContinueReadingWeb = {
                val url = QuranData.getQuranWebUrl(progressSummary.nextStartRef, progressSummary.nextStartRef)
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: Exception) {
                    Toast.makeText(context, "Could not open Quran.com", Toast.LENGTH_SHORT).show()
                }
            },
            onLogNextClick = onStartNextKhatamClick
        )

        // DATE NAVIGATOR STRIP
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onPreviousDay,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Previous day"
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenDatePicker() }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Pick date",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isToday) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedVisibility(visible = !isToday) {
                        TextButton(
                            onClick = onJumpToToday,
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("Today", fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(
                        onClick = onNextDay,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next day"
                        )
                    }
                }
            }
        }

        // SELECTED DAY'S QURAN READING CARD
        val dayAyahs = remember(activeEntry.quranStart, activeEntry.quranEnd) {
            QuranData.calculateAyahsRead(activeEntry.quranStart, activeEntry.quranEnd)
        }
        val hasQuranLogged = dayAyahs > 0

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.dp,
                color = if (hasQuranLogged) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable { onOpenQuranPicker() }
                .testTag("today_quran_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (hasQuranLogged) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = "Quran session",
                        tint = if (hasQuranLogged) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isToday) "TODAY'S RECITATION" else "RECITATION LOG",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (hasQuranLogged) {
                            QuranData.formatRangeReadable(activeEntry.quranStart, activeEntry.quranEnd)
                        } else {
                            "No verses logged yet"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (hasQuranLogged) {
                            "$dayAyahs ayahs read • Tap to edit"
                        } else {
                            "Tap to log from ${QuranData.formatRefWithSurah(progressSummary.nextStartRef)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (hasQuranLogged) {
                    IconButton(
                        onClick = {
                            val url = QuranData.getQuranWebUrl(activeEntry.quranStart, activeEntry.quranEnd)
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            } catch (_: Exception) {
                                Toast.makeText(context, "Could not open Quran.com", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open passage on Quran.com",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Default.AddCircleOutline,
                        contentDescription = "Log verses",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // DAILY REFLECTION JOURNAL CARD
        ReflectionEditorCard(
            selectedDate = selectedDate,
            isToday = isToday,
            activeEntry = activeEntry,
            onJournalChange = onJournalChange,
            onTagsChange = onTagsChange,
            onToggleFavorite = onToggleFavorite
        )
    }
}

@Composable
private fun HeroKhatamCard(
    progressSummary: QuranProgressSummary,
    animatedProgress: Float,
    currentStreak: Int,
    onContinueReadingWeb: () -> Unit,
    onLogNextClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val heroBrush = Brush.linearGradient(
        colors = listOf(
            primary,
            primary.copy(alpha = 0.86f)
        )
    )
    val onHero = MaterialTheme.colorScheme.onPrimary

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroBrush)
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Top Badges Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = onHero.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "KHATAM #${progressSummary.currentKhatamNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = onHero,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = onHero.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Juz ${progressSummary.currentJuz}/30",
                                style = MaterialTheme.typography.labelSmall,
                                color = onHero,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (progressSummary.completedKhatams > 0) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = secondary.copy(alpha = 0.25f),
                                border = BorderStroke(1.dp, onHero.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.EmojiEvents,
                                        contentDescription = "Completed Khatams",
                                        tint = AccentGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${progressSummary.completedKhatams}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = onHero,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = onHero.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = "Reading streak",
                                    tint = if (currentStreak > 0) WarmStreakFlame else onHero.copy(alpha = 0.6f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${currentStreak}d",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onHero,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Celebration banner right when a Khatam finishes
                AnimatedVisibility(visible = progressSummary.justCompletedKhatam) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = onHero.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Khatam completed",
                                tint = AccentGold,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Khatam #${progressSummary.completedKhatams} Complete!",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = onHero,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Your tracker has restarted for Khatam #${progressSummary.currentKhatamNumber} from Al-Fatihah 1:1.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onHero.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }

                // Progress Ring + Next Reading Details
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Circular Progress Ring
                    Box(
                        modifier = Modifier.size(78.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 7.dp.toPx()
                            drawArc(
                                color = onHero.copy(alpha = 0.22f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = AccentGold,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "%.0f%%", progressSummary.currentCyclePercentage),
                            fontFamily = MonoMetricsFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = onHero
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (progressSummary.justCompletedKhatam) {
                                "Ready for Khatam #${progressSummary.currentKhatamNumber}"
                            } else {
                                "Continue at ${QuranData.formatRefWithSurah(progressSummary.nextStartRef)}"
                            },
                            fontFamily = DisplaySerifFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            lineHeight = 24.sp,
                            color = onHero
                        )
                        Text(
                            text = "${progressSummary.currentCycleAyahsRead} / ${progressSummary.totalAyahsInQuran} ayahs in current cycle",
                            style = MaterialTheme.typography.bodySmall,
                            color = onHero.copy(alpha = 0.85f)
                        )
                    }
                }

                // Actions Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onLogNextClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = onHero,
                            contentColor = primary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hero_log_reading_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditNote,
                            contentDescription = "Log reading",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (progressSummary.justCompletedKhatam) "Start New Khatam" else "Log Reading",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onContinueReadingWeb,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = onHero
                        ),
                        border = BorderStroke(1.dp, onHero.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open Quran.com",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Quran.com", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReflectionEditorCard(
    selectedDate: String,
    isToday: Boolean,
    activeEntry: DailyEntry,
    onJournalChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onToggleFavorite: () -> Unit
) {
    // Key localText strictly on selectedDate so database updates never reset cursor while typing
    var localText by remember(selectedDate) { mutableStateOf(activeEntry.journal) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(selectedDate, activeEntry.journal) {
        if (!isFocused && localText != activeEntry.journal) {
            localText = activeEntry.journal
        }
    }

    val suggestedTags = remember { listOf("#Gratitude", "#Tadabbur", "#Dua", "#Memorization", "#Patience") }
    val currentTags = remember(activeEntry.tags) {
        activeEntry.tags.split(" ", ",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isToday) "Daily Reflection" else "Journal Entry",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (localText.isBlank()) "Auto-saves as you write" else "${localText.length} characters • Saved",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("favorite_toggle_button")
                ) {
                    Icon(
                        imageVector = if (activeEntry.favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (activeEntry.favorite) "Remove from favorites" else "Add to favorites",
                        tint = if (activeEntry.favorite) AccentGold else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .border(
                        width = 1.dp,
                        color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(14.dp)
            ) {
                BasicTextField(
                    value = localText,
                    onValueChange = { newVal ->
                        localText = newVal
                        onJournalChange(newVal)
                    },
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        lineHeight = 23.sp,
                        fontFamily = MaterialTheme.typography.bodyLarge.fontFamily
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions.Default.copy(
                        capitalization = KeyboardCapitalization.Sentences
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 132.dp)
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag("journal_editor_input"),
                    decorationBox = { innerTextField ->
                        if (localText.isEmpty()) {
                            Text(
                                text = "Capture verses that moved you, reflections, prayers, or moments of gratitude...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        }
                        innerTextField()
                    }
                )
            }

            // Quick Reflection Tags
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestedTags.forEach { tag ->
                    val selected = currentTags.contains(tag)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val updated = if (selected) {
                                currentTags - tag
                            } else {
                                currentTags + tag
                            }
                            onTagsChange(updated.joinToString(" "))
                        },
                        label = { Text(tag, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }
}
