package com.hanontrainer.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.data.asr.AsrModelSpec
import com.hanontrainer.app.data.asr.TrackTranscriptionState
import com.hanontrainer.app.data.db.StumblePinEntity
import com.hanontrainer.app.data.prefs.TranscriptCoverageMeta
import com.hanontrainer.app.domain.asr.AudioPcmUtils
import com.hanontrainer.app.domain.asr.CommandBarPhase
import com.hanontrainer.app.domain.asr.CommandBarState
import com.hanontrainer.app.domain.asr.DrillCommandParser
import com.hanontrainer.app.domain.asr.DrillStreamStep
import com.hanontrainer.app.domain.asr.StreamStepRole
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
import com.hanontrainer.app.ui.theme.AmberAccent
import com.hanontrainer.app.ui.theme.AmberFair
import com.hanontrainer.app.ui.theme.EmeraldGood
import com.hanontrainer.app.ui.theme.RosePoor
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    playerState: PlayerUiState,
    progressMap: Map<String, DrillProgressSnapshot>,
    allPins: List<StumblePinEntity>,
    textDisplayMode: TextDisplayMode,
    showOriginalJa: Boolean,
    activeOriginalScript: OriginalDrillScript?,
    transcriptSegments: List<TranscriptSegment>,
    currentTrackCoverage: TranscriptCoverageMeta?,
    transcriptionState: TrackTranscriptionState,
    asrModelState: AsrModelUiState,
    onSelectTextDisplayMode: (TextDisplayMode) -> Unit,
    onSetShowOriginalJa: (Boolean) -> Unit,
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
    val manuallyRevealedKeys = remember(
        playerState.currentDrillId,
        playerState.activeAccentTrackId,
        playerState.currentSpeedMode,
    ) {
        mutableStateListOf<String>()
    }
    var editingSegment by remember { mutableStateOf<TranscriptSegment?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var lastPinnedFeedback by remember { mutableStateOf<String?>(null) }

    var showMemoSheet by remember { mutableStateOf(false) }
    var showGrammarSheet by remember { mutableStateOf(false) }
    var showPlaybackSettingsSheet by remember { mutableStateOf(false) }
    var showFullScriptSheet by remember { mutableStateOf(false) }

    var memoDraft by remember(drill?.id) {
        mutableStateOf(progress?.stumbleMemo.orEmpty())
    }
    LaunchedEffect(progress?.stumbleMemo, drill?.id) {
        if (memoDraft.isEmpty() && !progress?.stumbleMemo.isNullOrEmpty()) {
            memoDraft = progress?.stumbleMemo.orEmpty()
        }
    }

    val effectiveOriginalScript = activeOriginalScript?.takeIf {
        playerState.activeSourceType != AudioSourceType.US_OFFICIAL || playerState.activeAccentTrackId != null
    }
    val isCurrentTrackTranscribing = transcriptionState.isRunning &&
        transcriptionState.activeDrillId == playerState.currentDrillId &&
        transcriptionState.activeSpeedMode == playerState.currentSpeedMode

    val streamSteps = remember(effectiveOriginalScript?.id, playerState.durationMs, transcriptSegments) {
        if (effectiveOriginalScript != null) {
            DrillCommandParser.buildOriginalStream(effectiveOriginalScript, playerState.durationMs)
        } else {
            DrillCommandParser.buildAsrStream(transcriptSegments)
        }
    }
    val commandBarState = remember(streamSteps, playerState.positionMs) {
        TranscriptSyncResolver.resolveCommandBarState(streamSteps, playerState.positionMs)
    }
    val sentenceSteps = remember(streamSteps) {
        streamSteps.filter { it.role == StreamStepRole.BASE || it.role == StreamStepRole.ANSWER }
    }
    val visibleSentenceSteps = remember(sentenceSteps, playerState.positionMs) {
        TranscriptSyncResolver.filterVisibleStepsUpToPosition(sentenceSteps, playerState.positionMs)
    }
    val activeVisibleIndex = remember(visibleSentenceSteps, playerState.positionMs) {
        TranscriptSyncResolver.findActiveStreamIndex(visibleSentenceSteps, playerState.positionMs)
    }
    val selectedSpec = AsrModelSpec.fromId(asrModelState.selectedModelId)
    val cachedModelDiffers = effectiveOriginalScript == null &&
        transcriptSegments.isNotEmpty() &&
        asrModelState.isSelectedInstalled &&
        !isCurrentTrackTranscribing &&
        currentTrackCoverage != null &&
        currentTrackCoverage.modelId != selectedSpec.id

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var isManualScrollPaused by remember(
        playerState.currentDrillId,
        playerState.activeAccentTrackId,
        playerState.currentSpeedMode,
    ) { mutableStateOf(false) }
    var programmaticScrollInProgress by remember { mutableStateOf(false) }

    // 手動スクロール検出（プログラム側の追従スクロールは除外）
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling && !programmaticScrollInProgress) {
                    isManualScrollPaused = true
                }
            }
    }

    // 再生位置に連動して出現した最新カードへ自動追従（未来カード非表示）
    LaunchedEffect(visibleSentenceSteps.size, activeVisibleIndex, isManualScrollPaused) {
        if (!isManualScrollPaused && visibleSentenceSteps.isNotEmpty()) {
            val targetIdx = if (activeVisibleIndex >= 0) {
                activeVisibleIndex
            } else {
                visibleSentenceSteps.lastIndex
            }
            try {
                programmaticScrollInProgress = true
                listState.animateScrollToItem(index = targetIdx, scrollOffset = 0)
            } finally {
                programmaticScrollInProgress = false
            }
        }
    }

    val activeUnitNumber = effectiveOriginalScript?.unitNumber ?: drill?.unitNumber ?: 0

    Column(modifier = Modifier.fillMaxSize()) {
        // === 上部コンパクトヘッダー＆モードバー（固定） ===
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Row 1: ドリルタイトル + slow/natural + Quick Jump + メモ/構文/設定
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = when {
                                    playerState.activeAccentTrackTitle != null -> playerState.activeAccentTrackTitle
                                    drill != null -> drill.displayCode
                                    else -> "特訓ステージ"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (effectiveOriginalScript == null && drill?.hasSlowNatural == true) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.clickable {
                                        val nextMode = if (playerState.currentSpeedMode == SpeedMode.SLOW) {
                                            SpeedMode.NATURAL
                                        } else {
                                            SpeedMode.SLOW
                                        }
                                        onSwitchSpeedMode(nextMode)
                                    },
                                ) {
                                    Text(
                                        text = playerState.currentSpeedMode.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        if (effectiveOriginalScript != null || drill != null) {
                            Text(
                                text = if (effectiveOriginalScript != null) {
                                    "U${effectiveOriginalScript.unitNumber}・${playerState.activeSourceType.shortLabel} 類題"
                                } else {
                                    "U${drill!!.unitNumber}: ${drill.unitTitle}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Quick Jump
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.clickable(onClick = onOpenQuickJump),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(Icons.Rounded.GridView, contentDescription = "ジャンプ", modifier = Modifier.size(13.dp))
                            Text(
                                text = "U0-19",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    HeaderToolButton(
                        icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        label = "一覧",
                        hasBadge = false,
                        onClick = { showFullScriptSheet = true },
                    )
                    HeaderToolButton(
                        icon = Icons.Rounded.Edit,
                        label = "メモ",
                        hasBadge = !progress?.stumbleMemo.isNullOrBlank() || drillPins.isNotEmpty(),
                        onClick = { showMemoSheet = true },
                    )
                    HeaderToolButton(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        label = "構文",
                        hasBadge = false,
                        onClick = { showGrammarSheet = true },
                    )
                    HeaderToolButton(
                        icon = Icons.Rounded.Tune,
                        label = "設定",
                        hasBadge = playerState.rotationEnabled,
                        onClick = { showPlaybackSettingsSheet = true },
                    )
                }

                // Row 2: 開本 / 問題 / 閉本 コンパクト3段切替 + ループ状態 + 周回
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.weight(1.15f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            TextDisplayMode.entries.forEach { mode ->
                                val selected = textDisplayMode == mode
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(28.dp)
                                        .clickable {
                                            onSelectTextDisplayMode(mode)
                                            tempRevealClosed = false
                                        },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = mode.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.weight(0.85f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            Text(
                                text = buildString {
                                    append(playerState.loopMode.label)
                                    playerState.activeTagFilter?.let { append("・${it.title}") }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "周${playerState.loopCount}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        // === 独立固定：現在の命令・組み立てステータス専用バー（ストリームと分離） ===
        DedicatedCommandStatusBar(
            state = commandBarState,
            slotHint = effectiveOriginalScript?.grammarFocus ?: drill?.slotPattern.orEmpty(),
            showOriginalJa = showOriginalJa && effectiveOriginalScript != null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )

        // === 上部ステージ（weight(1f)・純粋な英文ストリーム専用領域） ===
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
        ) {
            val hideAll = textDisplayMode == TextDisplayMode.CLOSED && !tempRevealClosed

            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (hideAll) 0.55f else 0.94f),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                ),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        drill == null && effectiveOriginalScript == null -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "ドリルを選択すると特訓ストリームが流れます",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                FilledTonalButton(onClick = onOpenQuickJump) {
                                    Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("U0〜19 から選ぶ")
                                }
                            }
                        }

                        hideAll -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(36.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "閉本モード：耳だけで反応しましょう",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FilledTonalButton(onClick = { tempRevealClosed = true }) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("全文を一時表示", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        effectiveOriginalScript == null && !asrModelState.isSelectedInstalled && streamSteps.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Whisper 英語モデルで自動文字起こし",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "英語モデル（約104MB・無料・オフライン）を1タップ取得すると、手元の公式MP3から英文＆⚡コマンドが自動ストリーム表示されます。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Whisper tiny.en を1タップ取得")
                                    }
                                }
                                asrModelState.errorMessage?.let { err ->
                                    Text(err, style = MaterialTheme.typography.labelSmall, color = RosePoor)
                                }
                                drill?.let { d ->
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    Text(
                                        text = "${d.slotPattern}\n${d.transformSchema}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        else -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // 進行中のバックグラウンド文字起こしスリムバー
                                if (isCurrentTrackTranscribing) {
                                    val prog = if (transcriptionState.totalSegments > 0) {
                                        transcriptionState.processedSegments.toFloat() /
                                            transcriptionState.totalSegments.toFloat()
                                    } else null
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                                            .padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        if (prog != null) {
                                            LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth().height(3.dp))
                                        } else {
                                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp))
                                        }
                                        Text(
                                            text = if (transcriptionState.totalSegments > 0) {
                                                "解析中… ${transcriptionState.processedSegments}/${transcriptionState.totalSegments} フレーズ（順次流れ込みます）"
                                            } else {
                                                "MP3をデコード＆無音区切り解析中…"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                if (cachedModelDiffers) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "旧モデル (${currentTrackCoverage?.modelId?.removePrefix("whisper-") ?: ""}) のキャッシュ表示中",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            TextButton(
                                                onClick = onRetranscribeClick,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                modifier = Modifier.height(26.dp),
                                            ) {
                                                Text(
                                                    text = "${selectedSpec.shortLabel} で再解析",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                }

                                if (sentenceSteps.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(20.dp),
                                        ) {
                                            if (transcriptionState.errorMessage != null) {
                                                Text(
                                                    text = transcriptionState.errorMessage,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = RosePoor,
                                                )
                                            } else {
                                                Text(
                                                    text = if (isCurrentTrackTranscribing) {
                                                        "音声を解析しています…"
                                                    } else {
                                                        "このトラックの文字起こしデータはまだありません"
                                                    },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (asrModelState.isSelectedInstalled && !isCurrentTrackTranscribing) {
                                                OutlinedButton(onClick = onRetranscribeClick) {
                                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("文字起こしを開始")
                                                }
                                            }
                                        }
                                    }
                                } else if (visibleSentenceSteps.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(24.dp),
                                        ) {
                                            Text(
                                                text = "再生位置に合わせて英文が1フレーズずつ出現します",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            OutlinedButton(onClick = { showFullScriptSheet = true }) {
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.FormatListBulleted,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("全スクリプト一覧から頭出し")
                                            }
                                        }
                                    }
                                } else {
                                    val showJaForSentences = showOriginalJa && effectiveOriginalScript != null
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 12.dp,
                                            end = 12.dp,
                                            top = 12.dp,
                                            bottom = 58.dp,
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        itemsIndexed(
                                            items = visibleSentenceSteps,
                                            key = { _, item -> item.key },
                                        ) { idx, step ->
                                            val isActive = idx == activeVisibleIndex
                                            val isPast = activeVisibleIndex >= 0 && idx < activeVisibleIndex
                                            val revealed = TranscriptSyncResolver.shouldRevealStreamAnswer(
                                                step = step,
                                                stepIndex = idx,
                                                activeIndex = activeVisibleIndex,
                                                textDisplayMode = textDisplayMode,
                                                tempRevealClosed = tempRevealClosed,
                                                manuallyRevealedKeys = manuallyRevealedKeys.toSet(),
                                            )

                                            val occurrenceLabel = if (step.occurrences.size > 1) {
                                                val occNum = if (isActive) {
                                                    TranscriptSyncResolver.resolveOccurrenceIndex(step, playerState.positionMs) + 1
                                                } else {
                                                    step.occurrences.size
                                                }
                                                "$occNum/${step.occurrences.size}"
                                            } else {
                                                null
                                            }

                                            // 出現時のフェード＋スライドイン演出＋フォーカス強調
                                            var entered by remember(step.key) { mutableStateOf(false) }
                                            LaunchedEffect(step.key) { entered = true }
                                            val enterProgress by animateFloatAsState(
                                                targetValue = if (entered) 1f else 0f,
                                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                                                label = "stepEnter",
                                            )
                                            val targetAlpha = when {
                                                isActive -> 1f
                                                isPast -> 0.58f
                                                else -> 0.78f
                                            }
                                            val targetScale = if (isActive) 1f else 0.975f
                                            val alpha by animateFloatAsState(
                                                targetValue = targetAlpha,
                                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                                label = "stepAlpha",
                                            )
                                            val scale by animateFloatAsState(
                                                targetValue = targetScale,
                                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                                label = "stepScale",
                                            )

                                            val stepModifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .graphicsLayer {
                                                    this.alpha = alpha * enterProgress
                                                    this.translationY = (1f - enterProgress) * 28f
                                                    this.scaleX = scale
                                                    this.scaleY = scale
                                                }

                                            when (step.role) {
                                                StreamStepRole.BASE -> BaseSentenceCard(
                                                    modifier = stepModifier,
                                                    step = step,
                                                    unitNumber = activeUnitNumber,
                                                    isActive = isActive,
                                                    isOriginalModel = effectiveOriginalScript != null,
                                                    showJa = showJaForSentences,
                                                    occurrenceLabel = occurrenceLabel,
                                                    onClick = { onSeekTo(step.startMs) },
                                                    onEdit = step.sourceSegment?.let { seg ->
                                                        {
                                                            editingSegment = seg
                                                            editDraft = seg.text
                                                        }
                                                    },
                                                )

                                                StreamStepRole.ANSWER -> AnswerSentenceCard(
                                                    modifier = stepModifier,
                                                    step = step,
                                                    unitNumber = activeUnitNumber,
                                                    isActive = isActive,
                                                    revealed = revealed,
                                                    showJa = showJaForSentences,
                                                    occurrenceLabel = occurrenceLabel,
                                                    onClick = {
                                                        if (!revealed) {
                                                            manuallyRevealedKeys.add(step.key)
                                                        } else {
                                                            onSeekTo(step.startMs)
                                                        }
                                                    },
                                                    onEdit = step.sourceSegment?.let { seg ->
                                                        {
                                                            editingSegment = seg
                                                            editDraft = seg.text
                                                        }
                                                    },
                                                    onPin = {
                                                        val targetDrillId = if (effectiveOriginalScript != null) {
                                                            HanonCatalog.buildDrillId(effectiveOriginalScript.unitNumber, 1)
                                                        } else {
                                                            drill?.id ?: return@AnswerSentenceCard
                                                        }
                                                        val posMs = step.sourceSegment?.startMs ?: playerState.positionMs
                                                        val speedMode = step.sourceSegment?.speedMode ?: playerState.currentSpeedMode
                                                        onPinSegment(targetDrillId, speedMode, posMs, step.text)
                                                        lastPinnedFeedback = "📍 「${step.text.take(22)}…」を記録"
                                                    },
                                                )

                                                StreamStepRole.COMMAND, StreamStepRole.PAUSE -> Unit
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 閉本一時表示中の「隠す」小チップ
                    if (textDisplayMode == TextDisplayMode.CLOSED && tempRevealClosed) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clickable { tempRevealClosed = false },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(13.dp))
                                Text("隠す", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // エラー / インフォ / ピン留めフィードバック（ステージ内に重ねて下部ドックを動かさない）
                    val overlayMsg = lastPinnedFeedback ?: playerState.errorMessage ?: playerState.infoMessage
                    if (overlayMsg != null) {
                        val isError = lastPinnedFeedback == null && playerState.errorMessage != null
                        val isPinFeedback = lastPinnedFeedback != null
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isError -> RosePoor.copy(alpha = 0.92f)
                                isPinFeedback -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f)
                            },
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = overlayMsg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isError) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isPinFeedback) {
                                    TextButton(
                                        onClick = {
                                            lastPinnedFeedback = null
                                            onOpenAttentionDetail()
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(26.dp),
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text("解説", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                    IconButton(
                                        onClick = { lastPinnedFeedback = null },
                                        modifier = Modifier.size(22.dp),
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "閉じる", modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }

                    // 手動スクロール時のみ表示する「現在位置へ戻る」小チップ
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isManualScrollPaused && activeVisibleIndex >= 0 && visibleSentenceSteps.isNotEmpty() && !hideAll,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 4.dp,
                            modifier = Modifier.clickable {
                                isManualScrollPaused = false
                                val targetIdx = activeVisibleIndex.coerceAtLeast(0)
                                coroutineScope.launch {
                                    try {
                                        programmaticScrollInProgress = true
                                        listState.animateScrollToItem(index = targetIdx, scrollOffset = 0)
                                    } finally {
                                        programmaticScrollInProgress = false
                                    }
                                }
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "現在位置へ戻る",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }

        // === 下部固定コントロールドック（常時表示・スクロール不要） ===
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                // 1) コンパクトシークバー（経過時間／総時間）
                Column(modifier = Modifier.fillMaxWidth()) {
                    val maxDur = playerState.durationMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = playerState.positionMs.coerceIn(0L, playerState.durationMs.coerceAtLeast(1L)).toFloat(),
                        valueRange = 0f..maxDur,
                        onValueChange = { onSeekTo(it.toLong()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            formatMs(playerState.positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val midText = when {
                            playerState.abStartMs != null && playerState.abEndMs != null ->
                                "A-B ${formatMs(playerState.abStartMs)}〜${formatMs(playerState.abEndMs)}"
                            playerState.abStartMs != null -> "A ${formatMs(playerState.abStartMs)}〜"
                            playerState.activePinWindow != null ->
                                "📍 ${formatMs(playerState.activePinWindow.first)}〜${formatMs(playerState.activePinWindow.second)}"
                            else -> ""
                        }
                        if (midText.isNotEmpty()) {
                            Text(
                                midText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Text(
                            formatMs(playerState.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // 2) 速度チップ (0.9x/1.0x/1.1x/1.2x) + A点指定 + 1曲リピート
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(0.9f, 1.0f, 1.1f, 1.2f).forEach { speed ->
                        val selected = kotlin.math.abs(playerState.playbackSpeed - speed) < 0.03f
                        DockChip(
                            label = "${"%.1f".format(speed)}x",
                            selected = selected,
                            onClick = { onSetPlaybackSpeed(speed) },
                            modifier = Modifier.weight(0.95f),
                        )
                    }
                    DockChip(
                        label = when {
                            playerState.abStartMs == null -> "A点指定"
                            playerState.abEndMs == null -> "B点確定"
                            else -> "A-B解除"
                        },
                        selected = playerState.abStartMs != null,
                        onClick = onToggleAbPoint,
                        modifier = Modifier.weight(1.2f),
                    )
                    if (playerState.abStartMs != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .height(30.dp)
                                .width(26.dp)
                                .clickable(onClick = onClearAbLoop),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Close, contentDescription = "A-B解除", modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (playerState.loopMode == PlaybackLoopMode.SINGLE_DRILL) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        },
                        border = if (playerState.loopMode == PlaybackLoopMode.SINGLE_DRILL) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        modifier = Modifier
                            .weight(1.0f)
                            .height(30.dp)
                            .clickable(onClick = onToggleSingleRepeat),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            Icon(
                                imageVector = if (playerState.loopMode == PlaybackLoopMode.SINGLE_DRILL) {
                                    Icons.Rounded.RepeatOne
                                } else {
                                    Icons.Rounded.Repeat
                                },
                                contentDescription = "1曲リピート",
                                modifier = Modifier.size(14.dp),
                                tint = if (playerState.loopMode == PlaybackLoopMode.SINGLE_DRILL) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "1曲",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                color = if (playerState.loopMode == PlaybackLoopMode.SINGLE_DRILL) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }

                // 3) 📍 つまずきピン（-3s）1行収まり・文字切れ防止
                val canPin = drill != null || effectiveOriginalScript != null
                Button(
                    onClick = {
                        if (effectiveOriginalScript != null) {
                            val activeOrNearestAnswer = streamSteps
                                .filter { it.role == StreamStepRole.ANSWER }
                                .minByOrNull { kotlin.math.abs(it.startMs - playerState.positionMs) }
                            val sentence = activeOrNearestAnswer?.text ?: effectiveOriginalScript.model
                            val targetDrillId = HanonCatalog.buildDrillId(effectiveOriginalScript.unitNumber, 1)
                            val pinPos = (playerState.positionMs - 3_000L).coerceAtLeast(0L)
                            onPinSegment(targetDrillId, playerState.currentSpeedMode, pinPos, sentence)
                            lastPinnedFeedback = "📍 「${sentence.take(22)}…」を記録"
                        } else {
                            onAddPinMinus3s()
                        }
                    },
                    enabled = canPin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                ) {
                    Icon(Icons.Rounded.PinDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "📍 つまずきピン（-3s）",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // 4) 再生操作行（戻す / -3s / ▶再生 / 前へ / 次へ）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = { onSeekBack(5_000L) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Icon(Icons.Rounded.Replay5, contentDescription = "戻す(-5秒)", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("戻す", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    FilledTonalButton(
                        onClick = { onSeekBack(3_000L) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Text("-3s", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    FilledIconButton(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        modifier = Modifier.size(54.dp),
                    ) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playerState.isPlaying) "一時停止" else "再生",
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    IconButton(onClick = onSkipPrevious) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "前へ", modifier = Modifier.size(28.dp))
                    }
                    IconButton(onClick = onSkipNext) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "次へ", modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }

    // === モーダルシート1: メモ・評価・登録済みピン ===
    if (showMemoSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMemoSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("メモ・評価・つまずきピン", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                if (drill != null) {
                    OutlinedTextField(
                        value = memoDraft,
                        onValueChange = { memoDraft = it },
                        label = { Text("自分のつまずきメモ（Room保存）") },
                        placeholder = { Text("例：didの後ろで過去形に戻った…") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                    )
                    Button(
                        onClick = { onSaveStumbleMemo(drill.id, memoDraft.trim()) },
                        modifier = Modifier.align(Alignment.End),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("メモを保存")
                    }

                    HorizontalDivider()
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
                            modifier = Modifier
                                .weight(1.2f)
                                .height(44.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) {
                            Text("+1詰まり", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text(
                        text = "ドリルを選択するとメモ・評価を記録できます。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider()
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
                    if (drillPins.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                showMemoSheet = false
                                onStartPinFocusLoop(drillPins.first().id)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Text("ピン集中ループ", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (drillPins.isEmpty()) {
                    Text(
                        text = "まだピンはありません。再生中に「📍 つまずきピン（-3s）」をタップしてください。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    drillPins.forEach { pin ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        showMemoSheet = false
                                        onSeekTo(pin.positionMs)
                                    },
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
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // === モーダルシート2: 構文ルール詳細 ===
    if (showGrammarSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showGrammarSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("構文ルール・言語理論タグ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                effectiveOriginalScript?.let { script ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "オリジナル類題フォーカス",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(script.grammarFocus, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            if (script.tags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    script.tags.forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                        ) {
                                            Text(
                                                text = tag.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                drill?.let { d ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("スロット構造", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(d.slotPattern, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(d.transformSchema, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (d.tags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            d.tags.forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                ) {
                                    Text(
                                        text = "${tag.domain.label}: ${tag.title}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // 文字起こしカバー率診断カード（US公式MP3）
                if (effectiveOriginalScript == null && drill != null) {
                    val decodedMs = currentTrackCoverage?.decodedDurationMs
                        ?: transcriptionState.decodedDurationMs.takeIf { it > 0L }
                        ?: 0L
                    val expectedMs = currentTrackCoverage?.expectedDurationMs
                        ?: transcriptionState.expectedDurationMs.takeIf { it > 0L }
                        ?: playerState.durationMs
                    val totalMs = if (expectedMs > 0L) expectedMs else decodedMs
                    val ratioPct = (AudioPcmUtils.computeCoverageRatio(decodedMs, totalMs) * 100f).toInt()
                    val coveredEndMs = transcriptSegments.maxOfOrNull { it.endMs } ?: 0L
                    val coveredPct = if (totalMs > 0L) {
                        (AudioPcmUtils.computeCoverageRatio(coveredEndMs, totalMs) * 100f).toInt()
                    } else 0
                    val modelLabel = currentTrackCoverage?.modelId?.removePrefix("whisper-")
                        ?: transcriptSegments.firstOrNull()?.modelId?.removePrefix("whisper-")
                        ?: "未解析"

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "文字起こしカバー率診断",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (totalMs > 0L) {
                                    "デコード: ${decodedMs / 1000L}s / ${totalMs / 1000L}s (${ratioPct}%)・発話終端 ${coveredEndMs / 1000L}s (${coveredPct}%)"
                                } else {
                                    "未計測（再解析で更新されます）"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "セグメント数: ${transcriptSegments.size} 件・モデル: $modelLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (asrModelState.isSelectedInstalled) {
                                OutlinedButton(
                                    onClick = {
                                        showGrammarSheet = false
                                        onRetranscribeClick()
                                    },
                                    enabled = !isCurrentTrackTranscribing,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isCurrentTrackTranscribing) "解析中…" else "このトラックを ${selectedSpec.shortLabel} で再解析")
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        showGrammarSheet = false
                        onOpenAttentionDetail()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("弱点アテンション解説を開く", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // === モーダルシート3: 音源・話者ローテーション・再解析設定 ===
    if (showPlaybackSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPlaybackSettingsSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("音源・話者・解析設定", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Text("音源切替", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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

                if (drill?.hasSlowNatural == true && effectiveOriginalScript == null) {
                    Text("音声スピード版（公式MP3）", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

                if (effectiveOriginalScript != null) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = "オリジナル類題の和訳を表示", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = showOriginalJa, onCheckedChange = onSetShowOriginalJa)
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = "周回ごとに話者/アクセント切替", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = playerState.rotationEnabled, onCheckedChange = onSetRotationEnabled)
                }
                if (playerState.rotationEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("間:", style = MaterialTheme.typography.labelMedium)
                        listOf(0f, 1.5f, 3.0f, 5.0f).forEach { sec ->
                            FilterChip(
                                selected = kotlin.math.abs(playerState.pauseSeconds - sec) < 0.2f,
                                onClick = { onSetPauseSeconds(sec) },
                                label = {
                                    Text(
                                        "${if (sec == 0f) "0" else "%.1f".format(sec)}s",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                if (effectiveOriginalScript == null && asrModelState.isSelectedInstalled) {
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = {
                            showPlaybackSettingsSheet = false
                            onRetranscribeClick()
                        },
                        enabled = !isCurrentTrackTranscribing,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isCurrentTrackTranscribing) "バックグラウンド解析中…" else "このトラックを再解析 (${selectedSpec.shortLabel})")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // === モーダルシート4: 全スクリプト一覧（頭出し用） ===
    if (showFullScriptSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val activeKey = visibleSentenceSteps.getOrNull(activeVisibleIndex)?.key
        val showJaForSheet = showOriginalJa && effectiveOriginalScript != null
        ModalBottomSheet(
            onDismissRequest = { showFullScriptSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "全スクリプト一覧（${sentenceSteps.size} フレーズ）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "タップするとそのフレーズの先頭へジャンプします",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (sentenceSteps.isEmpty()) {
                    Text(
                        text = "表示できるスクリプトはまだありません。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val secondaryColor = MaterialTheme.colorScheme.secondary
                    val verbalColor = EmeraldGood
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(
                            items = sentenceSteps,
                            key = { _, item -> "sheet_${item.key}" },
                        ) { _, step ->
                            val isCurrent = step.key == activeKey
                            val roleLabel = when {
                                step.role == StreamStepRole.ANSWER -> "ANSWER"
                                effectiveOriginalScript != null -> "MODEL"
                                else -> "BASE"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = if (isCurrent) BorderStroke(1.5.dp, primaryColor) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        isManualScrollPaused = false
                                        showFullScriptSheet = false
                                        onSeekTo(step.startMs)
                                    },
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = formatMs(step.startMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isCurrent) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = roleLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (step.role == StreamStepRole.ANSWER) verbalColor else primaryColor,
                                        )
                                        if (step.occurrences.size > 1) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                            ) {
                                                Text(
                                                    text = "×${step.occurrences.size}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (step.role == StreamStepRole.ANSWER) {
                                            buildHighlightedAnswer(
                                                step.text,
                                                activeUnitNumber,
                                                step.baseReferenceText,
                                                primaryColor,
                                                secondaryColor,
                                                verbalColor,
                                            )
                                        } else {
                                            buildHighlightedSentence(
                                                step.text,
                                                activeUnitNumber,
                                                primaryColor,
                                                secondaryColor,
                                                verbalColor,
                                            )
                                        },
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                    )
                                    if (showJaForSheet && step.jaText.isNotBlank()) {
                                        Text(
                                            text = step.jaText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    },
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

@Composable
private fun DedicatedCommandStatusBar(
    state: CommandBarState,
    slotHint: String,
    showOriginalJa: Boolean,
    modifier: Modifier = Modifier,
) {
    val isIdle = state.phase == CommandBarPhase.IDLE || state.command == null
    val isPause = state.phase == CommandBarPhase.PAUSE

    val pulseAlpha = if (isPause) {
        val transition = rememberInfiniteTransition(label = "cmdBarPulse")
        val a by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "cmdBarDot",
        )
        a
    } else 1f

    val bgColor = when (state.phase) {
        CommandBarPhase.IDLE -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
        CommandBarPhase.COMMAND -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.95f)
        CommandBarPhase.PAUSE -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f)
        CommandBarPhase.ANSWER -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.82f)
    }
    val borderColor = when (state.phase) {
        CommandBarPhase.IDLE -> MaterialTheme.colorScheme.surfaceVariant
        CommandBarPhase.COMMAND -> AmberAccent
        CommandBarPhase.PAUSE -> AmberAccent.copy(alpha = pulseAlpha)
        CommandBarPhase.ANSWER -> EmeraldGood
    }
    val phaseLabel = when (state.phase) {
        CommandBarPhase.IDLE -> "待機"
        CommandBarPhase.COMMAND -> "命令"
        CommandBarPhase.PAUSE -> "組み立て中…"
        CommandBarPhase.ANSWER -> "解答確認"
    }
    val phaseColor = when (state.phase) {
        CommandBarPhase.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
        CommandBarPhase.COMMAND -> AmberAccent
        CommandBarPhase.PAUSE -> AmberAccent
        CommandBarPhase.ANSWER -> EmeraldGood
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (isIdle) 1.dp else 1.8.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (isIdle) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "元の文を聴く（命令待機中）",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (slotHint.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                        ) {
                            Text(
                                text = slotHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            } else {
                val cmd = state.command!!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (state.phase == CommandBarPhase.ANSWER) EmeraldGood else AmberAccent,
                    ) {
                        Text(
                            text = cmd.badgeText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1A1400),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.cueText.isNotBlank()) state.cueText else cmd.kind.jaLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (showOriginalJa && state.cueJaText.isNotBlank()) {
                            Text(
                                text = state.cueJaText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (isPause) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(AmberAccent.copy(alpha = pulseAlpha)),
                            )
                        }
                        Text(
                            text = phaseLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = phaseColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                if (isPause) {
                    LinearProgressIndicator(
                        progress = { state.pauseProgress },
                        color = AmberAccent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun BaseSentenceCard(
    modifier: Modifier = Modifier,
    step: DrillStreamStep,
    unitNumber: Int,
    isActive: Boolean,
    isOriginalModel: Boolean,
    showJa: Boolean,
    occurrenceLabel: String? = null,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val verbalColor = EmeraldGood

    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
        },
        border = if (isActive) BorderStroke(1.5.dp, primaryColor.copy(alpha = 0.85f)) else null,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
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
                        text = if (isOriginalModel) "MODEL" else "BASE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = formatMs(step.startMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (step.sourceSegment?.isEdited == true) {
                        Text(
                            text = "編集済",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldGood,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (occurrenceLabel != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isActive) {
                                primaryColor.copy(alpha = 0.20f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            },
                        ) {
                            Text(
                                text = occurrenceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isActive) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (onEdit != null) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = "修正", modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            Text(
                text = buildHighlightedSentence(
                    sentence = step.text,
                    unitNumber = unitNumber,
                    primaryColor = primaryColor,
                    auxColor = secondaryColor,
                    verbalColor = verbalColor,
                ),
                style = if (isActive) {
                    MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 28.sp,
                    )
                } else {
                    MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                },
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (showJa && step.jaText.isNotBlank()) {
                Text(
                    text = step.jaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AnswerSentenceCard(
    modifier: Modifier = Modifier,
    step: DrillStreamStep,
    unitNumber: Int,
    isActive: Boolean,
    revealed: Boolean,
    showJa: Boolean,
    occurrenceLabel: String? = null,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    onPin: () -> Unit,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val verbalColor = EmeraldGood

    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = when {
            !revealed -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f)
        },
        border = if (isActive) BorderStroke(1.5.dp, verbalColor) else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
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
                            text = "ANSWER",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) verbalColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatMs(step.startMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (step.sourceSegment?.isEdited == true) {
                            Text(
                                text = "編集済",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldGood,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (occurrenceLabel != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isActive) {
                                verbalColor.copy(alpha = 0.20f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            },
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            Text(
                                text = occurrenceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isActive) verbalColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                if (revealed) {
                    Text(
                        text = buildHighlightedAnswer(
                            sentence = step.text,
                            unitNumber = unitNumber,
                            baseReferenceText = step.baseReferenceText,
                            primaryColor = primaryColor,
                            auxColor = secondaryColor,
                            verbalColor = verbalColor,
                        ),
                        style = if (isActive) {
                            MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                lineHeight = 28.sp,
                            )
                        } else {
                            MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (showJa && step.jaText.isNotBlank()) {
                        Text(
                            text = step.jaText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "タップで解答を開示（音声開始で自動表示）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (revealed) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onPin, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.PinDrop,
                            contentDescription = "この文をつまずきに記録",
                            tint = secondaryColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (onEdit != null) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "修正",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderToolButton(
    icon: ImageVector,
    label: String,
    hasBadge: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (hasBadge) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                icon,
                contentDescription = label,
                modifier = Modifier.size(15.dp),
                tint = if (hasBadge) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun DockChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        },
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .height(30.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun buildHighlightedSentence(
    sentence: String,
    unitNumber: Int,
    primaryColor: Color,
    auxColor: Color,
    verbalColor: Color,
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

private fun buildHighlightedAnswer(
    sentence: String,
    unitNumber: Int,
    baseReferenceText: String?,
    primaryColor: Color,
    auxColor: Color,
    verbalColor: Color,
): AnnotatedString = buildAnnotatedString {
    append(sentence)
    // 1) 文法スロットハイライト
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
                background = color.copy(alpha = 0.12f),
            ),
            start = span.start,
            end = span.end,
        )
    }
    // 2) 直前文との語句差分ハイライト（前置詞・語順変化・新規語句を強調）
    val changedRanges = DrillCommandParser.findChangedWordRanges(baseReferenceText, sentence)
    for (range in changedRanges) {
        val start = range.first.coerceIn(0, sentence.length)
        val end = (range.last + 1).coerceIn(start, sentence.length)
        if (end > start) {
            addStyle(
                style = SpanStyle(
                    color = auxColor,
                    fontWeight = FontWeight.ExtraBold,
                    background = auxColor.copy(alpha = 0.22f),
                ),
                start = start,
                end = end,
            )
        }
    }
}

@Composable
private fun RatingButton(
    modifier: Modifier = Modifier,
    label: String,
    selected: Boolean,
    color: Color,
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
