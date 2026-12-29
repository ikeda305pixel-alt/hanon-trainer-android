package com.hanontrainer.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanontrainer.app.domain.model.DrillProgressSnapshot
import com.hanontrainer.app.domain.model.DrillRating
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.ui.theme.AmberAccent
import com.hanontrainer.app.ui.theme.EmeraldGood
import com.hanontrainer.app.ui.theme.RosePoor

/**
 * ホーム画面・プレーヤー画面から U0〜U19 へワンタップで飛べる横スクロールバー。
 */
@Composable
fun QuickJumpStrip(
    currentUnit: Int?,
    weakUnits: Set<Int>,
    onUnitSelected: (Int) -> Unit,
    onOpenGrid: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenGrid),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Icons.Rounded.GridView,
                    contentDescription = "全Unitグリッド",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "一覧ジャンプ",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }

        HanonCatalog.units.forEach { unit ->
            val selected = currentUnit == unit.unitNumber
            val hasWeak = unit.unitNumber in weakUnits
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onUnitSelected(unit.unitNumber) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "U${unit.unitNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                    if (hasWeak) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(AmberAccent, CircleShape),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 5列×4行の U0〜U19 番号グリッド＋ドリル番号＆slow/natural即再生ボトムシート。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickJumpSheet(
    initialUnit: Int,
    weakUnits: Set<Int>,
    progressMap: Map<String, DrillProgressSnapshot>,
    hasAccentPack: Boolean,
    onDismiss: () -> Unit,
    onPlayDrill: (drillId: String, mode: SpeedMode) -> Unit,
    onPlayAccentUnit: (unitNumber: Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedUnit by remember(initialUnit) { mutableIntStateOf(initialUnit.coerceIn(0, 19)) }
    var preferredSpeed by remember { mutableStateOf(SpeedMode.NATURAL) }

    val unitInfo = remember(selectedUnit) { HanonCatalog.getUnit(selectedUnit) }
    val drills = remember(selectedUnit) { HanonCatalog.drillsInUnit(selectedUnit) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "クイックジャンプ（Unit 0〜19）",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )

            // 5列×4行の U0〜U19 ワンタップグリッド
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        (0..4).forEach { col ->
                            val u = row * 5 + col
                            val selected = selectedUnit == u
                            val isWeak = u in weakUnits
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedUnit = u },
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    selected -> MaterialTheme.colorScheme.primary
                                    isWeak -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "U$u",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            selected -> MaterialTheme.colorScheme.onPrimary
                                            isWeak -> MaterialTheme.colorScheme.onSecondaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (unitInfo != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Unit ${unitInfo.unitNumber}: ${unitInfo.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        if (unitInfo.hasSlowNatural) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = preferredSpeed == SpeedMode.SLOW,
                                    onClick = { preferredSpeed = SpeedMode.SLOW },
                                    label = { Text("slow で開始") },
                                )
                                FilterChip(
                                    selected = preferredSpeed == SpeedMode.NATURAL,
                                    onClick = { preferredSpeed = SpeedMode.NATURAL },
                                    label = { Text("natural で開始") },
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            drills.forEach { drill ->
                                val rating = progressMap[drill.id]?.rating ?: DrillRating.NONE
                                val dotColor = when (rating) {
                                    DrillRating.GOOD -> EmeraldGood
                                    DrillRating.FAIR -> AmberAccent
                                    DrillRating.POOR -> RosePoor
                                    DrillRating.NONE -> null
                                }
                                OutlinedButton(
                                    onClick = {
                                        val mode = if (drill.hasSlowNatural) preferredSpeed else SpeedMode.STANDARD
                                        onPlayDrill(drill.id, mode)
                                        onDismiss()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(36.dp),
                                ) {
                                    if (dotColor != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .background(dotColor, CircleShape),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                    }
                                    Text(
                                        text = if (drill.unitNumber == 0) {
                                            "0.${drill.drillNumber}"
                                        } else {
                                            "${drill.unitNumber}.${drill.drillNumber.toString().padStart(2, '0')}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        if (unitInfo.unitNumber in 1..19) {
                            Button(
                                onClick = {
                                    onPlayAccentUnit(unitInfo.unitNumber)
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (hasAccentPack) {
                                        "Unit ${unitInfo.unitNumber} の UK/AU 類題で練習"
                                    } else {
                                        "Unit ${unitInfo.unitNumber} の UK/AU 類題プレビュー"
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
