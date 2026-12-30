package com.hanontrainer.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.hanontrainer.app.data.asr.TrackTranscriptionState
import com.hanontrainer.app.data.db.StumblePinEntity
import com.hanontrainer.app.domain.asr.TranscriptSyncResolver
import com.hanontrainer.app.domain.audio.GrammarHighlighter
import com.hanontrainer.app.domain.audio.HighlightRole
import com.hanontrainer.app.domain.model.AudioSourceType
import com.hanontrainer.app.domain.model.DrillProgressSnapshot
import com.hanontrainer.app.domain.model.DrillRating
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.PlaybackLoopMode
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.domain.model.TextDisplayMode
import com.hanontrainer.app.domain.model.TranscriptSegment
import com.hanontrainer.app.playback.PlayerUiState
import com.hanontrainer.app.playback.formatMs
import com.hanontrainer.app.ui.AsrModelUiState
import com.hanontrainer.app.ui.theme.AmberFair
import com.hanontrainer.app.ui.theme.EmeraldGood
import com.hanontrainer.app.ui.theme.RosePoor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    playerState: PlayerUiState,
    progressMap: Map<String, DrillProgressSnapshot>,
    allPins: List<StumblePinEntity>,
    textDisplayMode: TextDisplayMode,
    activeOriginalScript: OriginalDrillScript?,
    transcriptSegments: List<TranscriptSegment>,
    transcriptionState: TrackTranscriptionState,
    asrModelState: AsrModelUiState,
    onSelectTextDisplayMode: (TextDisplayMode) -> Unit,
    onDownloadAsrModelClick: () -> Unit,
    onRetranscribeClick: () -> Unit,
    onUpdateSegmentText: (Long, String) -> Unit,
    onPinSegment: (drillId: String, speedMode: SpeedMode, positionMs: Long, sentenceText: String) -> Unit,
    onOpenAttentionDetail: () -> Unit,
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

    var tempRevealClosed by remember(playerState.currentDrillId, playerState.activeAccentTrackId) {
        mutableStateOf(false)
    }
    val manuallyRevealedIndices = remember(playerState.currentDrillId, playerState.activeAccentTrackId, playerState.currentSpeedMode) {
        mutableStateListOf<Int>()
    }
    var editingSegment by remember { mutableStateOf<TranscriptSegment?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var lastPinnedFeedback by remember { mutableStateOf<String?>(null) }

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
    val isCurrentTrackTranscribing = transcriptionState.isRunning &&
        transcriptionState.activeDrillId == playerState.currentDrillId &&
        transcriptionState.activeSpeedMode == playerState.currentSpeedMode
    val activeSegmentIndex = remember(transcriptSegments, playerState.positionMs) {
        TranscriptSyncResolver.findActiveSegmentIndex(transcriptSegments, playerState.positionMs)
    }
    val autoRevealedOriginalIndex = remember(playerState.positionMs, playerState.durationMs, activeOriginalScript?.id) {
        TranscriptSyncResolver.estimateOriginalItemRevealIndex(
            positionMs = playerState.positionMs,
            durationMs = playerState.durationMs,
            itemCount = activeOriginalScript?.items?.size ?: 0,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 上部: 現在のドリル情報 & Quick Jump & 文章表示 3段切替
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

                // 文章表示モード 3段切替（デフォルト＝OPEN）
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    text = "文章表示モード",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TextDisplayMode.entries.forEach { mode ->
                        FilterChip(
                            selected = textDisplayMode == mode,
                            onClick = {
                                onSelectTextDisplayMode(mode)
                                tempRevealClosed = false
                            },
                            label = {
                                Text(
                                    text = mode.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // つまずきピン留め後の弱点解説導線バナー
        lastPinnedFeedback?.let { feedback ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = feedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenAttentionDetail) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("弱点解説", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // メイン文章パネル（3段切替対応）
        if (drill != null || isShowingOriginalScript) {
            val hideAll = textDisplayMode == TextDisplayMode.CLOSED && !tempRevealClosed
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (hideAll) {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (hideAll) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "閉本モード：耳だけで反応しましょう",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            FilledTonalButton(
                                onClick = { tempRevealClosed = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("全文を一時表示", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        if (textDisplayMode == TextDisplayMode.CLOSED && tempRevealClosed) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                OutlinedButton(
                                    onClick = { tempRevealClosed = false },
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
                            val primaryColor = MaterialTheme.colorScheme.primary
                            val secondaryColor = MaterialTheme.colorScheme.secondary
                            val verbalColor = EmeraldGood

                            Text(
                                text = "オリジナル類題（${activeOriginalScript.grammarFocus}）",
                                style = MaterialTheme.typography.labelMedium,
                                color = primaryColor,
                                fontWeight = FontWeight.Bold,
                            )
                            if (activeOriginalScript.tags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    activeOriginalScript.tags.forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        ) {
                                            Text(
                                                text = tag.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            // Model 文
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Model（お手本）", style = MaterialTheme.typography.labelSmall, color = primaryColor, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = buildHighlightedSentence(
                                            activeOriginalScript.model,
                                            activeOriginalScript.unitNumber,
                                            primaryColor, secondaryColor, verbalColor,
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    if (activeOriginalScript.modelJa.isNotBlank()) {
                                        Text(
                                            text = activeOriginalScript.modelJa,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            // Q1〜Q3
                            activeOriginalScript.items.forEachIndexed { idx, item ->
                                val showAnswer = textDisplayMode != TextDisplayMode.PROMPT_ONLY ||
                                    tempRevealClosed ||
                                    idx in manuallyRevealedIndices ||
                                    idx <= autoRevealedOriginalIndex

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Q${idx + 1} 指示: ${item.cue}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (item.cueJa.isNotBlank()) {
                                            Text(
                                                text = item.cueJa,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (showAnswer) {
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                            Text(
                                                text = buildHighlightedSentence(
                                                    item.answer,
                                                    activeOriginalScript.unitNumber,
                                                    primaryColor, secondaryColor, verbalColor,
                                                ),
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                            if (item.answerJa.isNotBlank()) {
                                                Text(
                                                    text = item.answerJa,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End,
                                            ) {
                                                TextButton(
                                                    onClick = {
                                                        val targetDrill = HanonCatalog.buildDrillId(activeOriginalScript.unitNumber, 1)
                                                        onPinSegment(targetDrill, playerState.currentSpeedMode, playerState.positionMs, item.answer)
                                                        lastPinnedFeedback = "📍 「${item.answer.take(26)}…」をつまずきに記録しました"
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                ) {
                                                    Icon(Icons.Rounded.PinDrop, contentDescription = null, modifier = Modifier.size(15.dp), tint = secondaryColor)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("つまずいた", style = MaterialTheme.typography.labelSmall, color = secondaryColor, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { manuallyRevealedIndices.add(idx) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(34.dp),
                                            ) {
                                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("解答をタップでめくる", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (drill != null) {
                            // === 公式MP3 オンデバイス自動文字起こし＆タイムスタンプ同期パネル ===
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "オンデバイス自動文字起こし（端末内完結）",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (asrModelState.isSelectedInstalled && !isCurrentTrackTranscribing) {
                                    IconButton(
                                        onClick = onRetranscribeClick,
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "再解析", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            if (!asrModelState.isSelectedInstalled) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Whisper 英語モデル（約104MB・無料・オフライン）を1タップ取得すると、手元の公式MP3から自動で英文を表示＆同期ハイライトできます。",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        if (asrModelState.isDownloading) {
                                            val f = asrModelState.progress?.fraction
                                            if (f != null) {
                                                LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth())
                                            } else {
                                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                            }
                                            Text(
                                                text = asrModelState.progress?.phase ?: "モデル取得中…",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        } else {
                                            Button(
                                                onClick = onDownloadAsrModelClick,
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(10.dp),
                                            ) {
                                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Whisper tiny.en を1タップ取得")
                                            }
                                        }
                                        asrModelState.errorMessage?.let { err ->
                                            Text(err, style = MaterialTheme.typography.labelSmall, color = RosePoor)
                                        }
                                    }
                                }
                            }

                            if (isCurrentTrackTranscribing) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    val prog = if (transcriptionState.totalSegments > 0) {
                                        transcriptionState.processedSegments.toFloat() / transcriptionState.totalSegments.toFloat()
                                    } else null
                                    if (prog != null) {
                                        LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth())
                                    } else {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                    Text(
                                        text = if (transcriptionState.totalSegments > 0) {
                                            "バックグラウンド解析中… ${transcriptionState.processedSegments} / ${transcriptionState.totalSegments} フレーズ"
                                        } else {
                                            "MP3をデコード＆無音区切り解析中…"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }

                            if (transcriptSegments.isNotEmpty()) {
                                val primaryColor = MaterialTheme.colorScheme.primary
                                val secondaryColor = MaterialTheme.colorScheme.secondary
                                val verbalColor = EmeraldGood

                                transcriptSegments.forEachIndexed { idx, seg ->
                                    val isActive = idx == activeSegmentIndex
                                    val showText = textDisplayMode != TextDisplayMode.PROMPT_ONLY ||
                                        tempRevealClosed ||
                                        TranscriptSyncResolver.shouldRevealAnswerInPromptOnly(
                                            segmentIndex = idx,
                                            activeIndex = activeSegmentIndex,
                                            manuallyRevealed = manuallyRevealedIndices.toSet(),
                                        )

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isActive) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                        },
                                        border = if (isActive) BorderStroke(1.5.dp, primaryColor) else null,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (!showText) {
                                                    manuallyRevealedIndices.add(idx)
                                                } else {
                                                    onSeekTo(seg.startMs)
                                                }
                                            },
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = formatMs(seg.startMs),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (isActive) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                    if (seg.isEdited) {
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = EmeraldGood.copy(alpha = 0.18f),
                                                        ) {
                                                            Text(
                                                                text = "編集済",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = EmeraldGood,
                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                                if (showText) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        IconButton(
                                                            onClick = {
                                                                editingSegment = seg
                                                                editDraft = seg.text
                                                            },
                                                            modifier = Modifier.size(28.dp),
                                                        ) {
                                                            Icon(Icons.Rounded.Edit, contentDescription = "修正", modifier = Modifier.size(15.dp))
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                onPinSegment(drill.id, seg.speedMode, seg.startMs, seg.text)
                                                                lastPinnedFeedback = "📍 「${seg.text.take(24)}…」をピン留めしました"
                                                            },
                                                            modifier = Modifier.size(28.dp),
                                                        ) {
                                                            Icon(
                                                                Icons.Rounded.PinDrop,
                                                                contentDescription = "つまずいた",
                                                                tint = secondaryColor,
                                                                modifier = Modifier.size(16.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            if (showText) {
                                                Text(
                                                    text = buildHighlightedSentence(
                                                        seg.text,
                                                        drill.unitNumber,
                                                        primaryColor, secondaryColor, verbalColor,
                                                    ),
                                                    style = if (isActive) {
                                                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                                    } else {
                                                        MaterialTheme.typography.bodyMedium
                                                    },
                                                )
                                            } else {
                                                Text(
                                                    text = "タップして解答を表示…",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (asrModelState.isSelectedInstalled && !isCurrentTrackTranscribing && transcriptionState.errorMessage != null) {
                                Text(
                                    text = transcriptionState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RosePoor,
                                )
                            }

                            // 著作権クリーンな文法変換スロット図式＋つまずきメモ欄
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = drill.slotPattern,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = drill.transformSchema,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = memoDraft,
                                onValueChange = { memoDraft = it },
                                label = { Text("自分のつまずきメモ（Room保存）") },
                                placeholder = { Text("例：didの後ろで過去形に戻った…") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 1,
                                maxLines = 3,
                            )
                            Button(
                                onClick = { onSaveStumbleMemo(drill.id, memoDraft.trim()) },
                                modifier = Modifier.align(Alignment.End),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("メモ保存", style = MaterialTheme.typography.labelSmall)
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
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                            if (pin.note.isNotBlank()) {
                                Text(
                                    text = "“${pin.note}”",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
    }

    // 文字起こしテキスト手動修正ダイアログ
    val targetEdit = editingSegment
    if (targetEdit != null) {
        AlertDialog(
            onDismissRequest = { editingSegment = null },
            title = { Text("文字起こしテキスト修正") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 5,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSegmentText(targetEdit.id, editDraft)
                        editingSegment = null
                    }
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSegment = null }) {
                    Text("キャンセル")
                }
            },
        )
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
