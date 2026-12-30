package com.hanontrainer.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.ui.components.AttentionDetailSheet
import com.hanontrainer.app.ui.components.QuickJumpSheet
import com.hanontrainer.app.ui.screens.DrillListScreen
import com.hanontrainer.app.ui.screens.HomeScreen
import com.hanontrainer.app.ui.screens.PlayerScreen
import com.hanontrainer.app.ui.screens.SettingsScreen
import com.hanontrainer.app.ui.screens.WeaknessScreen

private enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("ホーム", Icons.Rounded.Home),
    DRILLS("一覧", Icons.AutoMirrored.Rounded.FormatListBulleted),
    PLAYER("特訓", Icons.Rounded.PlayCircle),
    WEAKNESS("診断", Icons.Rounded.Psychology),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HanonApp(viewModel: MainViewModel) {
    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showSettings by remember { mutableStateOf(false) }
    var showQuickJump by remember { mutableStateOf(false) }
    var showAttentionDetail by remember { mutableStateOf(false) }

    val playerState by viewModel.playerState.collectAsState()
    val audioMappings by viewModel.audioMappings.collectAsState()
    val progressMap by viewModel.progressMap.collectAsState()
    val allPins by viewModel.allPins.collectAsState()
    val transcribedTrackKeys by viewModel.transcribedTrackKeys.collectAsState()
    val resumePoint by viewModel.resumePoint.collectAsState()
    val textDisplayMode by viewModel.textDisplayMode.collectAsState()
    val showOriginalJa by viewModel.showOriginalJa.collectAsState()
    val homeStats by viewModel.homeStats.collectAsState()
    val importState by viewModel.importState.collectAsState()
    val accentPackState by viewModel.accentPackState.collectAsState()
    val asrModelState by viewModel.asrModelState.collectAsState()
    val trackTranscriptionState by viewModel.trackTranscriptionState.collectAsState()
    val batchTranscriptionState by viewModel.batchTranscriptionState.collectAsState()
    val currentTranscriptSegments by viewModel.currentTranscriptSegments.collectAsState()
    val currentTrackCoverage by viewModel.currentTrackCoverage.collectAsState()
    val topWeaknesses by viewModel.topWeaknesses.collectAsState()
    val attentionFocus by viewModel.attentionFocus.collectAsState()

    val weakUnits = remember(topWeaknesses) {
        topWeaknesses.flatMap { it.affectedUnits }.toSet()
    }
    val currentUnit = remember(playerState.currentDrillId, resumePoint?.drillId) {
        (playerState.currentDrillId ?: resumePoint?.drillId)
            ?.let { HanonCatalog.getDrill(it)?.unitNumber }
    }
    val activeOriginalScript = remember(playerState.activeAccentTrackId) {
        viewModel.getOriginalDrillScript(playerState.activeAccentTrackId)
    }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importZip(uri)
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.importFolder(uri)
    }

    val openZipPicker = {
        zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
    }
    val openFolderPicker = {
        folderPicker.launch(null)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (showSettings) "設定・音声管理" else "英語のハノン 初級 トレーナー")
                },
                navigationIcon = {
                    if (showSettings) {
                        IconButton(onClick = { showSettings = false }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "戻る")
                        }
                    }
                },
                actions = {
                    if (!showSettings) {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Rounded.Settings, contentDescription = "設定")
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!showSettings) {
                NavigationBar {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            if (showSettings) {
                SettingsScreen(
                    mappedAudioCount = homeStats.mappedAudioCount,
                    transcribedCount = homeStats.transcribedCount,
                    importState = importState,
                    accentPackState = accentPackState,
                    asrModelState = asrModelState,
                    batchTranscriptionState = batchTranscriptionState,
                    rotationEnabled = playerState.rotationEnabled,
                    pauseSeconds = playerState.pauseSeconds,
                    onImportZipClick = openZipPicker,
                    onImportFolderClick = openFolderPicker,
                    onSelectAsrModel = { viewModel.selectAsrModel(it) },
                    onDownloadAsrModel = { viewModel.downloadAsrModel(it) },
                    onDeleteAsrModel = { viewModel.deleteAsrModel(it) },
                    onStartBatchTranscription = { viewModel.startBatchTranscription(null) },
                    onClearAndBatchRetranscribe = { viewModel.clearAndBatchRetranscribe() },
                    onCancelBatchTranscription = { viewModel.cancelBatchTranscription() },
                    onClearTranscriptsClick = { viewModel.clearAllTranscripts() },
                    onDownloadAccentPackClick = { viewModel.downloadAccentPack() },
                    onDeleteAccentPackClick = { viewModel.deleteAccentPack() },
                    onSetRotationEnabled = { viewModel.setRotationEnabled(it) },
                    onSetPauseSeconds = { viewModel.setPauseSeconds(it) },
                    onClearAudioClick = { viewModel.clearAudioOnly() },
                    onClearProgressClick = { viewModel.clearProgressAndPins() },
                )
            } else {
                when (currentTab) {
                    AppTab.HOME -> HomeScreen(
                        resumePoint = resumePoint,
                        stats = homeStats,
                        importState = importState,
                        attentionFocus = attentionFocus,
                        currentUnit = currentUnit,
                        weakUnits = weakUnits,
                        onResumeClick = {
                            if (viewModel.resumeLastSession()) {
                                currentTab = AppTab.PLAYER
                            }
                        },
                        onQuickJumpUnit = { unitNum ->
                            viewModel.jumpToUnit(unitNum)
                            currentTab = AppTab.PLAYER
                        },
                        onOpenQuickJumpGrid = { showQuickJump = true },
                        onOpenAttentionDetail = { showAttentionDetail = true },
                        onImportZipClick = openZipPicker,
                        onImportFolderClick = openFolderPicker,
                        onWeakLoopClick = {
                            viewModel.startWeakLoop()
                            currentTab = AppTab.PLAYER
                        },
                        onPinLoopClick = {
                            viewModel.startPinFocusLoop()
                            currentTab = AppTab.PLAYER
                        },
                        onMultiAccentClick = {
                            if (accentPackState.installedTracks.isNotEmpty()) {
                                viewModel.startMultiAccentLoop()
                                currentTab = AppTab.PLAYER
                            } else {
                                showSettings = true
                            }
                        },
                        onOpenWeaknessClick = { currentTab = AppTab.WEAKNESS },
                    )
                    AppTab.DRILLS -> DrillListScreen(
                        audioMappings = audioMappings,
                        progressMap = progressMap,
                        allPins = allPins,
                        transcribedTrackKeys = transcribedTrackKeys,
                        isAsrModelInstalled = asrModelState.isSelectedInstalled,
                        onPlayDrill = { drillId, mode ->
                            viewModel.playDrill(drillId, mode)
                            currentTab = AppTab.PLAYER
                        },
                        onBatchTranscribeUnit = { unitNum ->
                            viewModel.startBatchTranscription(unitNum)
                        },
                    )
                    AppTab.PLAYER -> PlayerScreen(
                        playerState = playerState,
                        progressMap = progressMap,
                        allPins = allPins,
                        textDisplayMode = textDisplayMode,
                        showOriginalJa = showOriginalJa,
                        activeOriginalScript = activeOriginalScript,
                        transcriptSegments = currentTranscriptSegments,
                        currentTrackCoverage = currentTrackCoverage,
                        transcriptionState = trackTranscriptionState,
                        asrModelState = asrModelState,
                        onSelectTextDisplayMode = { viewModel.setTextDisplayMode(it) },
                        onSetShowOriginalJa = { viewModel.setShowOriginalJa(it) },
                        onDownloadAsrModelClick = { viewModel.downloadAsrModel() },
                        onRetranscribeClick = { viewModel.retranscribeCurrentTrack() },
                        onUpdateSegmentText = { id, txt -> viewModel.updateTranscriptSegmentText(id, txt) },
                        onPinSegment = { drillId, speedMode, posMs, sentence ->
                            viewModel.pinStumbledSegment(drillId, speedMode, posMs, sentence)
                        },
                        onOpenAttentionDetail = {
                            if (attentionFocus != null) {
                                showAttentionDetail = true
                            } else {
                                currentTab = AppTab.WEAKNESS
                            }
                        },
                        onOpenQuickJump = { showQuickJump = true },
                        onSaveStumbleMemo = { id, memo -> viewModel.saveStumbleMemo(id, memo) },
                        onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                        onSeekTo = { viewModel.playerController.seekTo(it) },
                        onSeekBack = { viewModel.playerController.seekBack(it) },
                        onSkipNext = { viewModel.playerController.skipNext() },
                        onSkipPrevious = { viewModel.playerController.skipPrevious() },
                        onSwitchSpeedMode = { viewModel.playerController.switchSpeedMode(it) },
                        onSwitchAudioSource = { viewModel.switchAudioSource(it) },
                        onSetRotationEnabled = { viewModel.setRotationEnabled(it) },
                        onSetPauseSeconds = { viewModel.setPauseSeconds(it) },
                        onSetPlaybackSpeed = { viewModel.playerController.setPlaybackSpeed(it) },
                        onToggleSingleRepeat = { viewModel.playerController.toggleSingleDrillRepeat() },
                        onToggleAbPoint = { viewModel.playerController.toggleAbPoint() },
                        onClearAbLoop = { viewModel.playerController.clearAbLoop() },
                        onAddPinMinus3s = { viewModel.addPinNow() },
                        onStartPinFocusLoop = { startId -> viewModel.startPinFocusLoop(startId) },
                        onDeletePin = { viewModel.deletePin(it) },
                        onSetRating = { drillId, rating -> viewModel.setRating(drillId, rating) },
                        onIncrementStumble = { viewModel.incrementStumble(it) },
                    )
                    AppTab.WEAKNESS -> WeaknessScreen(
                        attentionFocus = attentionFocus,
                        topWeaknesses = topWeaknesses,
                        hasAudio = homeStats.mappedAudioCount > 0,
                        hasAccentPack = homeStats.accentTrackCount > 0,
                        onOpenAttentionDetail = { showAttentionDetail = true },
                        onStartTagTraining = { tag ->
                            viewModel.startTagTrainingOpenBook(tag)
                            currentTab = AppTab.PLAYER
                        },
                        onStartAccentUnit = { unitNum ->
                            viewModel.startAccentForUnit(unitNum)
                            currentTab = AppTab.PLAYER
                        },
                    )
                }
            }
        }
    }

    if (showQuickJump) {
        QuickJumpSheet(
            initialUnit = currentUnit ?: 1,
            weakUnits = weakUnits,
            progressMap = progressMap,
            hasAccentPack = homeStats.accentTrackCount > 0,
            onDismiss = { showQuickJump = false },
            onPlayDrill = { drillId, mode ->
                viewModel.playDrill(drillId, mode)
                showSettings = false
                currentTab = AppTab.PLAYER
            },
            onPlayAccentUnit = { unitNum ->
                viewModel.startAccentForUnit(unitNum)
                showSettings = false
                currentTab = AppTab.PLAYER
            },
        )
    }

    val focus = attentionFocus
    if (showAttentionDetail && focus != null) {
        AttentionDetailSheet(
            focus = focus,
            allPins = allPins,
            hasUsAudio = homeStats.mappedAudioCount > 0,
            hasAccentPack = homeStats.accentTrackCount > 0,
            onDismiss = { showAttentionDetail = false },
            onStartTagTrainingOpenBook = { tag ->
                viewModel.startTagTrainingOpenBook(tag)
                showSettings = false
                currentTab = AppTab.PLAYER
            },
            onJumpDrill = { drillId ->
                val drill = HanonCatalog.getDrill(drillId)
                val mode = if (drill?.hasSlowNatural == true) SpeedMode.NATURAL else SpeedMode.STANDARD
                viewModel.playDrill(drillId, mode)
                showSettings = false
                currentTab = AppTab.PLAYER
            },
            onStartAccentUnit = { unitNum ->
                viewModel.startAccentForUnit(unitNum)
                showSettings = false
                currentTab = AppTab.PLAYER
            },
        )
    }
}
