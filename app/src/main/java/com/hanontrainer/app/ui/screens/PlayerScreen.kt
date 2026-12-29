package com.hanontrainer.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanontrainer.app.data.db.StumblePinEntity
import com.hanontrainer.app.domain.model.AudioSourceType
import com.hanontrainer.app.domain.model.DrillProgressSnapshot
import com.hanontrainer.app.domain.model.DrillRating
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.PlaybackLoopMode
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.playback.PlayerUiState
import com.hanontrainer.app.playback.formatMs
import com.hanontrainer.app.ui.theme.AmberFair
import com.hanontrainer.app.ui.theme.EmeraldGood
import com.hanontrainer.app.ui.theme.RosePoor

@Composable
fun PlayerScreen(
    playerState: PlayerUiState,
    progressMap: Map<String, DrillProgressSnapshot>,
    allPins: List<StumblePinEntity>,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBack: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSwitchSpeedMode: (SpeedMode) -> Unit,
    onSwitchAudioSource: (AudioSourceType) -> Unit,
    onSetRotationEnabled: (Boolean) -> Unit,
    onSetPauseSeconds: (Float) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onToggleSingleRepeat: () -> Unit,
    onToggleAbPoint: () -> Unit,
    onClearAbLoop: () -> Unit,
    onAddPinMinus3s: () -> Unit,
    onStartPinFocusLoop: (startPinId: Long?) -> Unit,
    onDeletePin: (Long) -> Unit,
    onSetRating: (String, DrillRating) -> Unit,
    onIncrementStumble: (String) -> Unit,
) {
    val drill = playerState.currentDrillId?.let { HanonCatalog.getDrill(it) }
    val progress = drill?.let { progressMap[it.id] }
    val drillPins = remember(allPins, drill?.id) {
        if (drill == null) emptyList() else allPins.filter { it.drillId == drill.id }.sortedBy { it.positionMs }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 上部: 現在のドリル情報 & 音源ソース切替 (US公式 / UK / AU)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = buildString {
                                append(playerState.loopMode.label)
                                playerState.activeTagFilter?.let { append("・${it.title}") }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = "周回 ${playerState.loopCount}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                // 音源切替チップ
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AudioSourceType.entries.forEach { source ->
                        FilterChip(
                            selected = playerState.activeSourceType == source,
                            onClick = { onSwitchAudioSource(source) },
                            label = { Text(source.shortLabel, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                if (playerState.activeAccentTrackTitle != null) {
                    Text(
                        text = playerState.activeAccentTrackTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Unit ${drill?.unitNumber ?: ""}・${playerState.activeSourceType.label}（オリジナル類題）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    playerState.activeAccentModelSentence?.takeIf { it.isNotBlank() }?.let { model ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Model: $model",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                } else if (drill != null) {
                    Text(
                        text = drill.displayCode,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Unit ${drill.unitNumber}: ${drill.unitTitle}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = drill.slotPattern,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }

                    if (drill.hasSlowNatural) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = playerState.currentSpeedMode == SpeedMode.SLOW,
                                onClick = { onSwitchSpeedMode(SpeedMode.SLOW) },
                                label = { Text("slow") },
                                modifier = Modifier.weight(1f),
                            )
                            FilterChip(
                                selected = playerState.currentSpeedMode == SpeedMode.NATURAL,
                                onClick = { onSwitchSpeedMode(SpeedMode.NATURAL) },
                                label = { Text("natural") },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    Text(
                        text = "ドリルを選択すると再生画面が表示されます",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // エラー / インフォメッセージ
        playerState.errorMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = RosePoor.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(msg, color = RosePoor, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
            }
        }
        playerState.infoMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    msg,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        // シークバー & 速度・A-B・周回ローテーション
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val maxDur = playerState.durationMs.coerceAtLeast(1L).toFloat()
                Slider(
                    value = playerState.positionMs.coerceIn(0L, playerState.durationMs.coerceAtLeast(1L)).toFloat(),
                    valueRange = 0f..maxDur,
                    onValueChange = { onSeekTo(it.toLong()) },
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatMs(playerState.positionMs), style = MaterialTheme.typography.labelMedium)
                    val abText = when {
                        playerState.abStartMs != null && playerState.abEndMs != null ->
                            "A-B: ${formatMs(playerState.abStartMs)}〜${formatMs(playerState.abEndMs)}"
                        playerState.abStartMs != null -> "A: ${formatMs(playerState.abStartMs)} 〜"
                        playerState.activePinWindow != null ->
                            "📍 ${formatMs(playerState.activePinWindow.first)}〜${formatMs(playerState.activePinWindow.second)}"
                        else -> ""
                    }
                    if (abText.isNotEmpty()) {
                        Text(abText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Text(formatMs(playerState.durationMs), style = MaterialTheme.typography.labelMedium)
                }

                // 速度 0.9x - 1.2x
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.9f, 1.0f, 1.1f, 1.2f).forEach { speed ->
                        FilterChip(
                            selected = kotlin.math.abs(playerState.playbackSpeed - speed) < 0.03f,
                            onClick = { onSetPlaybackSpeed(speed) },
                            label = { Text("${"%.1f".format(speed)}x") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // A-B リピート & 1ドリルリピート
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onToggleAbPoint,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = when {
                                playerState.abStartMs == null -> "A点指定"
                                playerState.abEndMs == null -> "B点確定"
                                else -> "A-B解除"
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    if (playerState.abStartMs != null) {
                        OutlinedButton(onClick = onClearAbLoop) {
                            Text("クリア", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedButton(onClick = onToggleSingleRepeat, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (playerState.loopMode == PlaybackLoopMode.SINGLE_DRILL) {
                                Icons.Rounded.RepeatOne
                            } else Icons.Rounded.Repeat,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("1曲", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // 周回ローテーション & ポーズ秒数
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "周回ごとに話者/アクセント切替",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Switch(
                        checked = playerState.rotationEnabled,
                        onCheckedChange = onSetRotationEnabled,
                    )
                }
                if (playerState.rotationEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("間:", style = MaterialTheme.typography.labelSmall)
                        listOf(0f, 1.5f, 3.0f, 5.0f).forEach { sec ->
                            FilterChip(
                                selected = kotlin.math.abs(playerState.pauseSeconds - sec) < 0.2f,
                                onClick = { onSetPauseSeconds(sec) },
                                label = { Text("${sec.let { if (it == 0f) "0" else "%.1f".format(it) }}s", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // 親指ゾーン: 特大「3秒前にピン刺し」ボタン
        Button(
            onClick = onAddPinMinus3s,
            enabled = drill != null && playerState.activeSourceType == AudioSourceType.US_OFFICIAL,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
        ) {
            Icon(Icons.Rounded.PinDrop, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "📍 つまずきピンを刺す（3秒前）",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        // 親指ゾーン: −5s / −3s / 再生・停止 / 前・次
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = { onSeekBack(5_000L) },
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Rounded.Replay5, contentDescription = "-5秒", modifier = Modifier.size(20.dp))
            }
            FilledTonalButton(
                onClick = { onSeekBack(3_000L) },
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Text("-3s", fontWeight = FontWeight.Bold)
            }
            FilledIconButton(
                onClick = onTogglePlayPause,
                shape = CircleShape,
                modifier = Modifier.size(68.dp),
            ) {
                Icon(
                    imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playerState.isPlaying) "一時停止" else "再生",
                    modifier = Modifier.size(38.dp),
                )
            }
            IconButton(onClick = onSkipPrevious) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "前へ", modifier = Modifier.size(28.dp))
            }
            IconButton(onClick = onSkipNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "次へ", modifier = Modifier.size(28.dp))
            }
        }

        if (drill != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("ドリル評価", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "詰まり回数: ${progress?.stumbleCount ?: 0}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RatingButton(
                            modifier = Modifier.weight(1f),
                            label = "◎",
                            selected = progress?.rating == DrillRating.GOOD,
                            color = EmeraldGood,
                            onClick = { onSetRating(drill.id, DrillRating.GOOD) },
                        )
                        RatingButton(
                            modifier = Modifier.weight(1f),
                            label = "△",
                            selected = progress?.rating == DrillRating.FAIR,
                            color = AmberFair,
                            onClick = { onSetRating(drill.id, DrillRating.FAIR) },
                        )
                        RatingButton(
                            modifier = Modifier.weight(1f),
                            label = "×",
                            selected = progress?.rating == DrillRating.POOR,
                            color = RosePoor,
                            onClick = { onSetRating(drill.id, DrillRating.POOR) },
                        )
                        FilledTonalButton(
                            onClick = { onIncrementStumble(drill.id) },
                            modifier = Modifier.weight(1.2f).height(44.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) {
                            Text("+1詰まり", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (drillPins.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "登録済みピン (${drillPins.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedButton(
                            onClick = { onStartPinFocusLoop(drillPins.first().id) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Text("ピン集中ループ", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    drillPins.forEach { pin ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            FilledTonalButton(
                                onClick = { onSeekTo(pin.positionMs) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp),
                            ) {
                                Text("📍 ${formatMs(pin.positionMs)}", style = MaterialTheme.typography.labelMedium)
                            }
                            Text(
                                text = pin.speedMode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            IconButton(onClick = { onDeletePin(pin.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "ピン削除", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun RatingButton(
    modifier: Modifier = Modifier,
    label: String,
    selected: Boolean,
    color: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier.height(44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = color),
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.height(44.dp),
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(label, color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
