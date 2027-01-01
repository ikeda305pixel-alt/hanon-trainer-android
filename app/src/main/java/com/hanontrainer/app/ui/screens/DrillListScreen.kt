package com.hanontrainer.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanontrainer.app.data.db.AudioMappingEntity
import com.hanontrainer.app.data.db.StumblePinEntity
import com.hanontrainer.app.domain.model.DrillProgressSnapshot
import com.hanontrainer.app.domain.model.DrillRating
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.HanonDrill
import com.hanontrainer.app.domain.model.HanonPart
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.ui.theme.AmberFair
import com.hanontrainer.app.ui.theme.EmeraldGood
import com.hanontrainer.app.ui.theme.RosePoor

private enum class DrillFilter(val label: String) {
    ALL("すべて"),
    WEAK("△ / ×"),
    PINNED("📍ピンあり"),
    UNRATED("未評価"),
}

@Composable
fun DrillListScreen(
    audioMappings: Map<Pair<String, SpeedMode>, AudioMappingEntity>,
    progressMap: Map<String, DrillProgressSnapshot>,
    allPins: List<StumblePinEntity>,
    transcribedTrackKeys: Set<Pair<String, SpeedMode>>,
    isAsrModelInstalled: Boolean,
    onPlayDrill: (drillId: String, mode: SpeedMode) -> Unit,
    onBatchTranscribeUnit: (unitNumber: Int) -> Unit,
) {
    var selectedPart by remember { mutableStateOf<HanonPart?>(null) }
    var selectedFilter by remember { mutableStateOf(DrillFilter.ALL) }
    val expandedUnits = remember { mutableStateMapOf(0 to false, 1 to true) }
    val pinCounts = remember(allPins) { allPins.groupingBy { it.drillId }.eachCount() }

    val visibleUnits = remember(selectedPart, selectedFilter, progressMap, pinCounts) {
        HanonCatalog.units
            .filter { selectedPart == null || it.part == selectedPart }
            .mapNotNull { unit ->
                val drills = HanonCatalog.drillsInUnit(unit.unitNumber).filter { drill ->
                    val rating = progressMap[drill.id]?.rating ?: DrillRating.NONE
                    val pins = pinCounts[drill.id] ?: 0
                    when (selectedFilter) {
                        DrillFilter.ALL -> true
                        DrillFilter.WEAK -> rating == DrillRating.FAIR || rating == DrillRating.POOR
                        DrillFilter.PINNED -> pins > 0
                        DrillFilter.UNRATED -> rating == DrillRating.NONE
                    }
                }
                if (drills.isEmpty()) null else unit to drills
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedPart == null,
                onClick = { selectedPart = null },
                label = { Text("全Unit") },
            )
            HanonPart.entries.filter { it.isOfficial }.forEach { part ->
                FilterChip(
                    selected = selectedPart == part,
                    onClick = { selectedPart = if (selectedPart == part) null else part },
                    label = { Text(part.shortTitle) },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DrillFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) },
                )
            }
        }

        if (visibleUnits.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "該当するドリルがありません",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(visibleUnits, key = { it.first.unitNumber }) { (unit, drills) ->
                    val expanded = expandedUnits[unit.unitNumber] ?: (selectedFilter != DrillFilter.ALL)
                    val unitKeys = drills.flatMap { d ->
                        HanonCatalog.availableSpeedModes(d).map { m -> d.id to m }
                    }
                    val unitAudioCount = unitKeys.count { it in audioMappings.keys }
                    val unitTranscribedCount = unitKeys.count { it in transcribedTrackKeys }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedUnits[unit.unitNumber] = !expanded }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Unit ${unit.unitNumber}  (${drills.size}ドリル・文字済 $unitTranscribedCount/$unitAudioCount)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = unit.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (isAsrModelInstalled && unitAudioCount > unitTranscribedCount) {
                                    OutlinedButton(
                                        onClick = { onBatchTranscribeUnit(unit.unitNumber) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp).padding(end = 4.dp),
                                    ) {
                                        Text("事前解析", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Icon(
                                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                )
                            }

                            AnimatedVisibility(visible = expanded) {
                                Column {
                                    drills.forEachIndexed { index, drill ->
                                        if (index > 0) HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                                        DrillRow(
                                            drill = drill,
                                            progress = progressMap[drill.id],
                                            pinCount = pinCounts[drill.id] ?: 0,
                                            hasSlow = audioMappings.containsKey(drill.id to SpeedMode.SLOW),
                                            hasNatural = audioMappings.containsKey(drill.id to SpeedMode.NATURAL),
                                            hasStandard = audioMappings.containsKey(drill.id to SpeedMode.STANDARD),
                                            isSlowTranscribed = (drill.id to SpeedMode.SLOW) in transcribedTrackKeys,
                                            isNaturalTranscribed = (drill.id to SpeedMode.NATURAL) in transcribedTrackKeys,
                                            isStandardTranscribed = (drill.id to SpeedMode.STANDARD) in transcribedTrackKeys,
                                            onPlayDrill = onPlayDrill,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrillRow(
    drill: HanonDrill,
    progress: DrillProgressSnapshot?,
    pinCount: Int,
    hasSlow: Boolean,
    hasNatural: Boolean,
    hasStandard: Boolean,
    isSlowTranscribed: Boolean,
    isNaturalTranscribed: Boolean,
    isStandardTranscribed: Boolean,
    onPlayDrill: (drillId: String, mode: SpeedMode) -> Unit,
) {
    val rating = progress?.rating ?: DrillRating.NONE
    val ratingColor = when (rating) {
        DrillRating.GOOD -> EmeraldGood
        DrillRating.FAIR -> AmberFair
        DrillRating.POOR -> RosePoor
        DrillRating.NONE -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = rating.symbol,
                    color = ratingColor,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = drill.displayCode,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (pinCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.PinDrop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.height(14.dp),
                        )
                        Text(
                            text = "$pinCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                if ((progress?.stumbleCount ?: 0) > 0) {
                    Text(
                        text = "詰${progress?.stumbleCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RosePoor,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (drill.hasSlowNatural) {
                    FilledTonalButton(
                        onClick = { onPlayDrill(drill.id, SpeedMode.SLOW) },
                        enabled = hasSlow || hasNatural,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(if (isSlowTranscribed) "slow✓" else "slow", style = MaterialTheme.typography.labelSmall)
                    }
                    FilledTonalButton(
                        onClick = { onPlayDrill(drill.id, SpeedMode.NATURAL) },
                        enabled = hasNatural || hasSlow,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(if (isNaturalTranscribed) "natural✓" else "natural", style = MaterialTheme.typography.labelSmall)
                    }
                } else {
                    FilledTonalButton(
                        onClick = { onPlayDrill(drill.id, SpeedMode.STANDARD) },
                        enabled = hasStandard,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(if (isStandardTranscribed) "再生✓" else "再生", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = drill.slotPattern,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            drill.tags.firstOrNull()?.let { tag ->
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = tag.title,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}
