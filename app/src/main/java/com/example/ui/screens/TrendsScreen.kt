package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BloodPressureReadingEntity
import com.example.ui.components.BloodPressureTrendChart
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryFilter(val label: String) {
    ALL("All"),
    SYNCED("Synced to HC"),
    PENDING("Pending Sync"),
    VERIFIED("Fingerprint Verified")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrendsScreen(
    readings: List<BloodPressureReadingEntity>,
    isBusy: Boolean,
    onSyncPending: () -> Unit,
    onImportFromHealthConnect: () -> Unit,
    onSyncWithSamsungHealth: () -> Unit,
    onDeleteReading: (BloodPressureReadingEntity) -> Unit,
    onGoToScan: () -> Unit
) {
    var activeFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var selectedChartIdx by remember { mutableStateOf<Int?>(null) }

    val filteredReadings = remember(readings, activeFilter) {
        when (activeFilter) {
            HistoryFilter.ALL -> readings
            HistoryFilter.SYNCED -> readings.filter { it.syncedToHealthConnect }
            HistoryFilter.PENDING -> readings.filter { !it.syncedToHealthConnect }
            HistoryFilter.VERIFIED -> readings.filter { it.fingerprintVerified }
        }
    }

    val chartReadings = remember(filteredReadings) {
        filteredReadings.take(14)
    }

    val latest = readings.firstOrNull()
    val unsyncedCount = remember(readings) { readings.count { !it.syncedToHealthConnect } }
    val avgSys = remember(readings) {
        if (readings.isEmpty()) null else readings.map { it.systolicMmHg }.average().toInt()
    }
    val avgDia = remember(readings) {
        if (readings.isEmpty()) null else readings.map { it.diastolicMmHg }.average().toInt()
    }
    val avgPulse = remember(readings) {
        val pulses = readings.mapNotNull { it.pulseBpm }
        if (pulses.isEmpty()) null else pulses.average().toInt()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                modifier = Modifier.widthIn(max = 620.dp),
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
                            text = stringResource(R.string.trends_header_title),
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "${readings.size} logged • $unsyncedCount pending sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedButton(
                        onClick = onSyncWithSamsungHealth,
                        enabled = !isBusy,
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("trends_sync_samsung_health_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Samsung Health")
                    }
                }

                // Sync pending banner if any local readings haven't synced
                if (unsyncedCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$unsyncedCount reading${if (unsyncedCount == 1) "" else "s"} waiting to sync",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Button(
                                onClick = onSyncPending,
                                enabled = !isBusy,
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("sync_pending_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.sync_pending_cta))
                            }
                        }
                    }
                }

                // Empty State vs Hero + Chart
                if (readings.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MonitorHeart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = stringResource(R.string.empty_readings_title),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = stringResource(R.string.empty_readings_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Button(
                                    onClick = onGoToScan,
                                    modifier = Modifier.testTag("empty_go_scan_button")
                                ) {
                                    Text("Log Reading")
                                }
                                OutlinedButton(
                                    onClick = onImportFromHealthConnect,
                                    modifier = Modifier.testTag("empty_import_hc_button")
                                ) {
                                    Text("Import HC")
                                }
                            }
                        }
                    }
                } else {
                    // Summary Metrics Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryStatCard(
                            title = "AVERAGE BP",
                            value = if (avgSys != null && avgDia != null) "$avgSys/$avgDia" else "--",
                            subtitle = "mmHg",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStatCard(
                            title = "AVG PULSE",
                            value = avgPulse?.toString() ?: "--",
                            subtitle = "BPM",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStatCard(
                            title = "LATEST MAP",
                            value = latest?.meanArterialPressureMmHg?.toString() ?: "--",
                            subtitle = "mmHg",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Dual-Line Chart Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Systolic & Diastolic Trend",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Normal zone shaded",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }

                            BloodPressureTrendChart(
                                readings = chartReadings,
                                selectedIndex = selectedChartIdx,
                                onSelectIndex = { idx ->
                                    selectedChartIdx = if (selectedChartIdx == idx) null else idx
                                }
                            )

                            val inspected = selectedChartIdx?.let { idx ->
                                chartReadings.reversed().getOrNull(idx)
                            } ?: latest

                            if (inspected != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${inspected.systolicMmHg}/${inspected.diastolicMmHg} mmHg" +
                                            (inspected.pulseBpm?.let { " • $it BPM" } ?: ""),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = MonoFontFamily
                                        )
                                    )
                                    Text(
                                        text = formatTimestamp(inspected.timestampMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Filter Chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HistoryFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = {
                                    activeFilter = filter
                                    selectedChartIdx = null
                                },
                                label = { Text(filter.label) },
                                modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        items(
            items = filteredReadings,
            key = { it.id }
        ) { reading ->
            Box(
                modifier = Modifier.widthIn(max = 620.dp)
            ) {
                ReadingHistoryCard(
                    reading = reading,
                    onDelete = { onDeleteReading(reading) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SummaryStatCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReadingHistoryCard(
    reading: BloodPressureReadingEntity,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reading_card_${reading.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${reading.systolicMmHg}/${reading.diastolicMmHg}",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = MonoFontFamily
                        ),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "mmHg",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = reading.category.color.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = reading.category.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = reading.category.color,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_reading_${reading.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete reading",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                reading.pulseBpm?.let { bpm ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$bpm BPM",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily
                            )
                        )
                    }
                }

                Text(
                    text = "${reading.bodyPositionOption.label} • ${reading.measurementLocationOption.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (reading.notes.isNotBlank()) {
                Text(
                    text = reading.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (reading.fingerprintVerified) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = "Fingerprint verified",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Icon(
                        imageVector = if (reading.syncedToHealthConnect) {
                            Icons.Default.CloudDone
                        } else {
                            Icons.Default.CloudUpload
                        },
                        contentDescription = if (reading.syncedToHealthConnect) {
                            "Synced to Health Connect"
                        } else {
                            "Pending Health Connect sync"
                        },
                        tint = if (reading.syncedToHealthConnect) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = reading.sourceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = formatTimestamp(reading.timestampMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatTimestamp(millis: Long): String {
    val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    return formatter.format(Date(millis))
}
