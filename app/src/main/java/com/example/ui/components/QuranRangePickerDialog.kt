package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.QuranData
import com.example.ui.theme.MonoMetricsFont

@Composable
fun QuranRangePickerDialog(
    activeDateFormatted: String,
    initialStartRef: String,
    initialEndRef: String,
    hasExistingReading: Boolean,
    onDismiss: () -> Unit,
    onClearReading: () -> Unit,
    onSave: (startRef: String, endRef: String) -> Unit
) {
    val context = LocalContext.current

    val parsedInitStart = remember(initialStartRef) { QuranData.parseRef(initialStartRef) ?: Pair(1, 1) }
    val parsedInitEnd = remember(initialEndRef) { QuranData.parseRef(initialEndRef) ?: parsedInitStart }

    var startSurah by remember { mutableIntStateOf(parsedInitStart.first) }
    var startAyah by remember { mutableIntStateOf(parsedInitStart.second) }
    var endSurah by remember {
        mutableIntStateOf(
            if (parsedInitEnd.first < parsedInitStart.first) parsedInitStart.first else parsedInitEnd.first
        )
    }
    var endAyah by remember {
        mutableIntStateOf(
            if (endSurah == startSurah && parsedInitEnd.second < startAyah) startAyah else parsedInitEnd.second
        )
    }

    var surahSearchTarget by remember { mutableStateOf<String?>(null) } // "START" or "END"

    val startRef = "$startSurah:$startAyah"
    val endRef = "$endSurah:$endAyah"
    val ayahsCount = remember(startRef, endRef) { QuranData.calculateAyahsRead(startRef, endRef) }
    val endJuz = remember(endRef) { QuranData.getJuzNumber(endRef) }
    val willCompleteKhatam = endSurah == 114 && endAyah == 6

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Log Quran Reading",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = activeDateFormatted,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close picker"
                        )
                    }
                }

                // FROM Section
                VerseEndpointCard(
                    label = "FROM",
                    surah = startSurah,
                    ayah = startAyah,
                    onPickSurahClick = { surahSearchTarget = "START" },
                    onAyahChange = { newAyah ->
                        startAyah = newAyah
                        if (startSurah == endSurah && endAyah < newAyah) {
                            endAyah = newAyah
                        }
                    }
                )

                // TO Section
                VerseEndpointCard(
                    label = "TO",
                    surah = endSurah,
                    ayah = endAyah,
                    onPickSurahClick = { surahSearchTarget = "END" },
                    onAyahChange = { newAyah ->
                        endAyah = if (startSurah == endSurah) {
                            newAyah.coerceAtLeast(startAyah)
                        } else {
                            newAyah
                        }
                    }
                )

                // Quick Jump Presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "QUICK PRESETS FROM START",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val applyDelta: (Int) -> Unit = { count ->
                            val targetRef = QuranData.advanceByAyahs(startRef, count - 1)
                            val parsed = QuranData.parseRef(targetRef)
                            if (parsed != null) {
                                endSurah = parsed.first
                                endAyah = parsed.second
                            }
                        }

                        AssistChip(
                            onClick = { applyDelta(5) },
                            label = { Text("+5 ayahs") }
                        )
                        AssistChip(
                            onClick = { applyDelta(10) },
                            label = { Text("+10 ayahs") }
                        )
                        AssistChip(
                            onClick = { applyDelta(20) },
                            label = { Text("+20 ayahs") }
                        )
                        AssistChip(
                            onClick = {
                                endSurah = startSurah
                                endAyah = QuranData.getVerseCount(startSurah)
                            },
                            label = { Text("End of Surah") }
                        )
                        AssistChip(
                            onClick = {
                                endSurah = 114
                                endAyah = 6
                            },
                            label = { Text("Finish Khatam (114:6)") }
                        )
                    }
                }

                // Live Preview & Summary Banner
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (willCompleteKhatam) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = QuranData.formatRangeReadable(startRef, endRef),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (willCompleteKhatam) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (willCompleteKhatam) {
                                    "$ayahsCount ayahs • Completes Khatam & restarts at 1:1"
                                } else {
                                    "$ayahsCount ayahs • Juz $endJuz"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (willCompleteKhatam) {
                                    MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                val url = QuranData.getQuranWebUrl(startRef, endRef)
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Could not open browser", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open passage on Quran.com",
                                tint = if (willCompleteKhatam) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasExistingReading) {
                        TextButton(
                            onClick = onClearReading,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text("Clear")
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onSave(startRef, endRef) },
                        enabled = ayahsCount > 0,
                        modifier = Modifier.testTag("quran_picker_save_button")
                    ) {
                        Text("Save Reading")
                    }
                }
            }
        }
    }

    // Searchable Surah Picker Modal
    surahSearchTarget?.let { target ->
        val minSurah = if (target == "END") startSurah else 1
        SurahSearchDialog(
            title = if (target == "START") "Select Starting Surah" else "Select Ending Surah",
            minSurah = minSurah,
            selectedSurah = if (target == "START") startSurah else endSurah,
            onDismiss = { surahSearchTarget = null },
            onSelect = { chosenSurah ->
                if (target == "START") {
                    startSurah = chosenSurah
                    val maxAyah = QuranData.getVerseCount(chosenSurah)
                    if (startAyah > maxAyah) startAyah = 1
                    if (endSurah < chosenSurah) {
                        endSurah = chosenSurah
                        endAyah = startAyah
                    } else if (endSurah == chosenSurah && endAyah < startAyah) {
                        endAyah = startAyah
                    }
                } else {
                    endSurah = chosenSurah.coerceAtLeast(startSurah)
                    val maxAyah = QuranData.getVerseCount(endSurah)
                    if (endAyah > maxAyah) endAyah = maxAyah
                    if (endSurah == startSurah && endAyah < startAyah) {
                        endAyah = startAyah
                    }
                }
                surahSearchTarget = null
            }
        )
    }
}

@Composable
private fun VerseEndpointCard(
    label: String,
    surah: Int,
    ayah: Int,
    onPickSurahClick: () -> Unit,
    onAyahChange: (Int) -> Unit
) {
    val maxAyah = QuranData.getVerseCount(surah)
    var showAyahInput by remember(surah, ayah) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Surah Button
                Row(
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                        .clickable { onPickSurahClick() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$surah. ${QuranData.getSurahName(surah)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Choose Surah",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Ayah Stepper
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { if (ayah > 1) onAyahChange(ayah - 1) },
                        enabled = ayah > 1,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease Ayah",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Text(
                        text = "$ayah/$maxAyah",
                        fontFamily = MonoMetricsFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showAyahInput = true }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    )

                    IconButton(
                        onClick = { if (ayah < maxAyah) onAyahChange(ayah + 1) },
                        enabled = ayah < maxAyah,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase Ayah",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAyahInput) {
        var inputText by remember { mutableStateOf(ayah.toString()) }
        AlertDialog(
            onDismissRequest = { showAyahInput = false },
            title = { Text("Jump to Ayah (1–$maxAyah)") },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { valStr ->
                        if (valStr.all { it.isDigit() } && valStr.length <= 3) {
                            inputText = valStr
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("Ayah number") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val num = inputText.toIntOrNull()?.coerceIn(1, maxAyah) ?: ayah
                        onAyahChange(num)
                        showAyahInput = false
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAyahInput = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SurahSearchDialog(
    title: String,
    minSurah: Int,
    selectedSurah: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val allSurahs = remember(minSurah) {
        (minSurah..114).map { num ->
            Triple(num, QuranData.getSurahName(num), QuranData.getVerseCount(num))
        }
    }
    val filteredSurahs = remember(query, allSurahs) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allSurahs
        else allSurahs.filter { (num, name, _) ->
            num.toString().contains(q) || name.lowercase().contains(q)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search Surah name or number...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(filteredSurahs, key = { _, item -> item.first }) { _, (num, name, count) ->
                        val isCurrent = num == selectedSurah
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface
                                )
                                .clickable { onSelect(num) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$num. $name",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = "$count ayahs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
