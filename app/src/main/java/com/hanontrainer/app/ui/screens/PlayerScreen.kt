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
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.data.db.StumblePinEntity
import com.hanontrainer.app.domain.audio.GrammarHighlighter
import com.hanontrainer.app.domain.audio.HighlightRole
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
    openBookMode: Boolean,
    activeOriginalScript: OriginalDrillScript?,
    onToggleOpenBookMode: (Boolean) -> Unit,
    onOpenQuickJump: () -> Unit,
    onSaveStumbleMemo: (String, String) -> Unit,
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

    // 閉本モード時の一時開示フラグ（トラック・ドリル切替で自動リセット）
    var tempReveal by remember(playerState.currentDrillId, playerState.activeAccentTrackId) {
        mutableStateOf(false)
    }
    var memoDraft by remember(drill?.id) {
        mutableStateOf(progress?.stumbleMemo.orEmpty())
    }
    LaunchedEffect(progress?.stumbleMemo, drill?.id) {
        if (memoDraft.isEmpty() && !progress?.stumbleMemo.isNullOrEmpty()) {
            memoDraft = progress?.stumbleMemo.orEmpty()
        }
    }

    val isShowingOriginalScript = activeOriginalScript != null &&
        (playerState.activeSourceType != AudioSourceType.US_OFFICIAL || playerState.activeAccentTrackId != null)
    val shouldShowContent = openBookMode || tempReveal

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 上部: 現在のドリル情報 & Quick Jump & 開本/閉本トグル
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onOpenQuickJump,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp),
                        ) {
                            Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("U0-19", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "周回 ${playerState.loopCount}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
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

                // 開本 ⇄ 閉本トグルバー
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (openBookMode) Icons.Rounded.AutoStories else Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = if (openBookMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (openBookMode) "開本モード（テキスト表示 ON）" else "閉本モード（耳だけで練習）",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Switch(
                        checked = openBookMode,
                        onCheckedChange = {
                            onToggleOpenBookMode(it)
                            if (it) tempReveal = false
                        },
                    )
                }
            }
        }

        // 開本 / 閉本 ドリルテキストカード
        if (drill != null || isShowingOriginalScript) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (shouldShowContent) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!shouldShowContent) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "閉本中：まずは音だけで反応しましょう",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            FilledTonalButton(
                                onClick = { tempReveal = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isShowingOriginalScript) "答えを見る" else "図式/メモ",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    } else {
                        if (!openBookMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                OutlinedButton(
                                    onClick = { tempReveal = false },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp),
                                ) {
                                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("隠す", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        if (isShowingOriginalScript && activeOriginalScript != null) {
                            // UK/AU オリジナル類題：Model + Cue + 色分けハイライト正解英文
                            val primaryColor = MaterialTheme.colorScheme.primary
                            val secondaryColor = MaterialTheme.colorScheme.secondary
                            val tertiaryColor = EmeraldGood

                            Text(
                                text = "オリジナル類題テキスト（${activeOriginalScript.grammarFocus}）",
                                style = MaterialTheme.typography.labelMedium,
                                color = primaryColor,
                                fontWeight = FontWeight.Bold,
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Model", style = MaterialTheme.typography.labelSmall, color = primaryColor, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = buildHighlightedSentence(
                                            sentence = activeOriginalScript.model,
                                            unitNumber = activeOriginalScript.unitNumber,
                                            primaryColor = primaryColor,
                                            auxColor = secondaryColor,
                                            verbalColor = tertiaryColor,
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }
                            activeOriginalScript.items.forEachIndexed { idx, item ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Q${idx + 1}: ${item.cue}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = buildHighlightedSentence(
                                                sentence = item.answer,
                                                unitNumber = activeOriginalScript.unitNumber,
                                                primaryColor = primaryColor,
                                                auxColor = secondaryColor,
                                                verbalColor = tertiaryColor,
                                            ),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                    }
                                }
                            }
                        } else if (drill != null) {
                            // US 公式MP3再生時：著作権保護のため書籍本文ゼロ・抽象変換スロット図式＋つまずきメモ欄
                            Text(
                                text = "文法変換スロット図式（書籍本文は非表示）",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = drill.slotPattern,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = drill.transformSchema,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            drill.tags.firstOrNull()?.let { tag ->
                                Text(
                                    text = "意識ヒント: ${tag.shortHint}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            HorizontalDivider()
                            Text(
                                text = "自分のつまずきメモ（端末内 Room 保存）",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            OutlinedTextField(
                                value = memoDraft,
                                onValueChange = { memoDraft = it },
                                placeholder = { Text("例：didの後ろで過去形に戻ってしまった…") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4,
                            )
                            Button(
                                onClick = { onSaveStumbleMemo(drill.id, memoDraft.trim()) },
                                modifier = Modifier.align(Alignment.End),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("メモ保存", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = "周回ごとに話者/アクセント切替", style = MaterialTheme.typography.labelMedium)
                    Switch(checked = playerState.rotationEnabled, onCheckedChange = onSetRotationEnabled)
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
                                label = { Text("${if (sec == 0f) "0" else "%.1f".format(sec)}s", style = MaterialTheme.typography.labelSmall) },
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

private fun buildHighlightedSentence(
    sentence: String,
    unitNumber: Int,
    primaryColor: androidx.compose.ui.graphics.Color,
    auxColor: androidx.compose.ui.graphics.Color,
    verbalColor: androidx.compose.ui.graphics.Color,
): AnnotatedString = buildAnnotatedString {
    append(sentence)
    val spans = GrammarHighlighter.highlight(sentence, unitNumber)
    for (span in spans) {
        val color = when (span.role) {
            HighlightRole.PRIMARY_STRUCTURE -> primaryColor
            HighlightRole.AUX_OR_MARKER -> auxColor
            HighlightRole.VERBAL_OR_ENDING -> verbalColor
        }
        addStyle(
            style = SpanStyle(
                color = color,
                fontWeight = FontWeight.Bold,
                background = color.copy(alpha = 0.14f),
            ),
            start = span.start,
            end = span.end,
        )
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
