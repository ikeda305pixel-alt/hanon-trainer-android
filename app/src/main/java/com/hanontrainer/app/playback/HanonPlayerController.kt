package com.hanontrainer.app.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.hanontrainer.app.data.db.StumblePinEntity
import com.hanontrainer.app.data.repository.HanonRepository
import com.hanontrainer.app.domain.audio.AccentRotationPlanner
import com.hanontrainer.app.domain.audio.LoopWindowCalculator
import com.hanontrainer.app.domain.model.AccentRotationConfig
import com.hanontrainer.app.domain.model.AccentTrack
import com.hanontrainer.app.domain.model.AudioSourceType
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.LinguisticTag
import com.hanontrainer.app.domain.model.PlaybackLoopMode
import com.hanontrainer.app.domain.model.SpeedMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class QueueEntry(
    val drillId: String,
    val speedMode: SpeedMode,
    val startMs: Long = 0L,
    val endMs: Long? = null,
    val pinId: Long? = null,
    val accentTrack: AccentTrack? = null,
)

data class PlayerUiState(
    val isConnected: Boolean = false,
    val currentDrillId: String? = null,
    val currentSpeedMode: SpeedMode = SpeedMode.NATURAL,
    val activeSourceType: AudioSourceType = AudioSourceType.US_OFFICIAL,
    val activeAccentTrackId: String? = null,
    val activeAccentTrackTitle: String? = null,
    val activeAccentModelSentence: String? = null,
    val rotationEnabled: Boolean = false,
    val pauseSeconds: Float = 1.5f,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val loopMode: PlaybackLoopMode = PlaybackLoopMode.NORMAL,
    val activeTagFilter: LinguisticTag? = null,
    val queueSize: Int = 0,
    val queueIndex: Int = 0,
    val loopCount: Int = 0,
    val abStartMs: Long? = null,
    val abEndMs: Long? = null,
    val activePinWindow: Pair<Long, Long>? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
)

class HanonPlayerController(
    private val context: Context,
    private val repository: HanonRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ttsFallback = OnDeviceTtsFallback(context)
    private var controller: MediaController? = null
    private var monitorJob: Job? = null
    private var pauseJob: Job? = null
    private var queue: List<QueueEntry> = emptyList()
    private var queueIndex: Int = 0
    private var lastSavedAtMs: Long = 0L
    private var activeEntryEndMs: Long? = null
    private var activeEntryStartMs: Long = 0L
    private var isTransitioning: Boolean = false
    private var cachedAccentTracks: List<AccentTrack> = emptyList()
    private var hasUsOfficialAudio: Boolean = false
    private var lastUnitForAccent: Int = 1

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) {
                persistResumeNow()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = controller ?: return
            _state.update {
                it.copy(
                    durationMs = player.duration.coerceAtLeast(0L),
                    positionMs = player.currentPosition.coerceAtLeast(0L),
                )
            }
            if (playbackState == Player.STATE_ENDED && !isTransitioning) {
                handleTrackEnded()
            }
        }
    }

    fun updateAccentTracks(tracks: List<AccentTrack>) {
        cachedAccentTracks = tracks
    }

    fun updateHasUsOfficialAudio(hasAudio: Boolean) {
        hasUsOfficialAudio = hasAudio
    }

    fun updateRotationPrefs(enabled: Boolean, pauseSeconds: Float) {
        _state.update { it.copy(rotationEnabled = enabled, pauseSeconds = pauseSeconds.coerceIn(0f, 10f)) }
    }

    fun connect() {
        if (controller != null) return
        scope.launch {
            runCatching {
                val token = SessionToken(context, ComponentName(context, HanonPlaybackService::class.java))
                val mc = MediaController.Builder(context, token).buildAsync().await()
                controller = mc
                mc.addListener(playerListener)
                _state.update {
                    it.copy(
                        isConnected = true,
                        isPlaying = mc.isPlaying,
                        durationMs = mc.duration.coerceAtLeast(0L),
                        positionMs = mc.currentPosition.coerceAtLeast(0L),
                    )
                }
                startMonitorLoop()
            }.onFailure { err ->
                _state.update { it.copy(errorMessage = "再生サービスの接続に失敗しました: ${err.message}") }
            }
        }
    }

    private fun startMonitorLoop() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            while (isActive) {
                val player = controller
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(0L)
                    val ui = _state.value

                    _state.update { it.copy(positionMs = pos, durationMs = dur) }

                    if (player.isPlaying && !isTransitioning) {
                        val abStart = ui.abStartMs
                        val abEnd = ui.abEndMs
                        if (abStart != null && abEnd != null && pos >= abEnd) {
                            player.seekTo(abStart)
                            _state.update { it.copy(loopCount = it.loopCount + 1) }
                        } else if (ui.loopMode == PlaybackLoopMode.PIN_FOCUS) {
                            val endMs = activeEntryEndMs ?: if (dur > 0L) {
                                LoopWindowCalculator.pinLoopWindow(activeEntryStartMs, dur).second
                            } else {
                                null
                            }
                            if (endMs != null && pos >= endMs) {
                                handlePinSegmentEnded()
                            }
                        }

                        val now = System.currentTimeMillis()
                        if (ui.activeSourceType == AudioSourceType.US_OFFICIAL &&
                            ui.currentDrillId != null &&
                            now - lastSavedAtMs >= 2_000L
                        ) {
                            lastSavedAtMs = now
                            repository.saveResumePoint(
                                drillId = ui.currentDrillId,
                                speedMode = ui.currentSpeedMode,
                                positionMs = pos,
                                playbackSpeed = ui.playbackSpeed,
                            )
                        }
                    }
                }
                delay(200L)
            }
        }
    }

    fun playDrill(
        drillId: String,
        preferredMode: SpeedMode,
        startPositionMs: Long = 0L,
        loopMode: PlaybackLoopMode = PlaybackLoopMode.NORMAL,
    ) {
        pauseJob?.cancel()
        ttsFallback.stop()
        val entries = HanonCatalog.drills.map { drill ->
            val mode = if (drill.hasSlowNatural) {
                if (preferredMode == SpeedMode.STANDARD) SpeedMode.NATURAL else preferredMode
            } else {
                SpeedMode.STANDARD
            }
            QueueEntry(drillId = drill.id, speedMode = mode)
        }
        val idx = entries.indexOfFirst { it.drillId == drillId }.coerceAtLeast(0)
        queue = entries
        queueIndex = idx
        HanonCatalog.getDrill(drillId)?.let { if (it.unitNumber >= 1) lastUnitForAccent = it.unitNumber }
        _state.update {
            it.copy(
                loopMode = loopMode,
                activeTagFilter = null,
                abStartMs = null,
                abEndMs = null,
                activePinWindow = null,
                errorMessage = null,
                infoMessage = null,
            )
        }
        scope.launch {
            loadAndPlayCurrent(overrideStartMs = startPositionMs, incrementPlay = true)
        }
    }

    fun playAccentTrack(track: AccentTrack) {
        pauseJob?.cancel()
        ttsFallback.stop()
        lastUnitForAccent = track.unitNumber
        val sameSourceTracks = cachedAccentTracks.filter { it.sourceType == track.sourceType }
            .ifEmpty { listOf(track) }
        queue = sameSourceTracks.map {
            QueueEntry(
                drillId = "U${it.unitNumber}_01",
                speedMode = SpeedMode.NATURAL,
                accentTrack = it,
            )
        }
        queueIndex = sameSourceTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        _state.update {
            it.copy(
                loopMode = PlaybackLoopMode.NORMAL,
                activeTagFilter = null,
                abStartMs = null,
                abEndMs = null,
                activePinWindow = null,
                errorMessage = null,
                infoMessage = "${track.sourceType.label} で再生中",
            )
        }
        scope.launch { loadAndPlayCurrent(overrideStartMs = 0L, incrementPlay = false) }
    }

    fun startMultiAccentLoop(tracks: List<AccentTrack>, preferredUnit: Int? = null) {
        if (tracks.isEmpty()) {
            _state.update { it.copy(infoMessage = "UK/AU パックが未導入です。設定から1タップで取得できます。") }
            return
        }
        pauseJob?.cancel()
        ttsFallback.stop()
        val unitFiltered = preferredUnit?.let { u ->
            tracks.filter { it.unitNumber == u }
        }.orEmpty()
        val selected = if (unitFiltered.isNotEmpty()) unitFiltered else tracks
        lastUnitForAccent = selected.first().unitNumber
        queue = selected.map {
            QueueEntry(
                drillId = "U${it.unitNumber}_01",
                speedMode = SpeedMode.NATURAL,
                accentTrack = it,
            )
        }
        queueIndex = 0
        _state.update {
            it.copy(
                loopMode = PlaybackLoopMode.WEAK_DRILLS,
                rotationEnabled = true,
                loopCount = 0,
                activeTagFilter = null,
                abStartMs = null,
                abEndMs = null,
                activePinWindow = null,
                errorMessage = null,
                infoMessage = "UK/AU 多アクセント周回 (${selected.size}トラック) を開始",
            )
        }
        scope.launch {
            repository.saveRotationSettings(true, _state.value.pauseSeconds)
            loadAndPlayCurrent(overrideStartMs = 0L, incrementPlay = false)
        }
    }

    fun startWeaknessMixAudioLoop(unitIds: List<Int>, tracks: List<AccentTrack>) {
        if (unitIds.isEmpty()) {
            _state.update { it.copy(infoMessage = "弱点ターゲットUnitがありません。") }
            return
        }
        val poolByUnit = unitIds.distinct().associateWith { u ->
            tracks.filter { it.unitNumber == u }.shuffled()
        }.filterValues { it.isNotEmpty() }.toMutableMap()

        if (poolByUnit.isEmpty()) {
            _state.update { it.copy(infoMessage = "対象のUK/AUまたは標準コア音声パックを先に取得してください。") }
            return
        }

        val interleaved = mutableListOf<AccentTrack>()
        var lastUnit: Int? = null
        while (poolByUnit.isNotEmpty()) {
            val candidates = poolByUnit.keys.filter { it != lastUnit }.ifEmpty { poolByUnit.keys.toList() }
            val pickUnit = candidates.shuffled().first()
            val list = poolByUnit[pickUnit]!!.toMutableList()
            interleaved.add(list.removeAt(0))
            if (list.isEmpty()) poolByUnit.remove(pickUnit) else poolByUnit[pickUnit] = list
            lastUnit = pickUnit
        }

        pauseJob?.cancel()
        ttsFallback.stop()
        lastUnitForAccent = interleaved.first().unitNumber
        queue = interleaved.map {
            QueueEntry(
                drillId = "U${it.unitNumber}_01",
                speedMode = SpeedMode.NATURAL,
                accentTrack = it,
            )
        }
        queueIndex = 0
        _state.update {
            it.copy(
                loopMode = PlaybackLoopMode.WEAKNESS_MIX,
                rotationEnabled = true,
                loopCount = 0,
                activeTagFilter = null,
                abStartMs = null,
                abEndMs = null,
                activePinWindow = null,
                errorMessage = null,
                infoMessage = "弱点ミックス交互ループ (${interleaved.size}トラック / ${unitIds.distinct().size} Unit) を開始",
            )
        }
        scope.launch {
            loadAndPlayCurrent(overrideStartMs = 0L, incrementPlay = false)
        }
    }

    fun startAccentUnit(unitNumber: Int) {
        val targetUnit = unitNumber.coerceIn(1, HanonCatalog.MAX_CURRICULUM_UNIT)
        lastUnitForAccent = targetUnit
        val unitTracks = cachedAccentTracks.filter { it.unitNumber == targetUnit }
        if (unitTracks.isNotEmpty()) {
            startMultiAccentLoop(unitTracks, preferredUnit = targetUnit)
        } else {
            val script = repository.findOriginalScriptsForUnit(targetUnit).firstOrNull()
            val preview = script?.model
                ?: "Unit $targetUnit original UK and AU practice pack preview."
            val spoke = ttsFallback.speak(preview, AudioSourceType.UK_FEMALE)
            _state.update {
                it.copy(
                    currentDrillId = HanonCatalog.buildDrillId(targetUnit, 1),
                    activeAccentTrackId = script?.id,
                    activeAccentTrackTitle = script?.title,
                    activeAccentModelSentence = script?.model,
                    infoMessage = if (spoke) {
                        "Unit $targetUnit UK 類題プレビュー再生中（フルパックは設定から1タップ取得）"
                    } else {
                        "Unit $targetUnit のUK/AUパックは設定から1タップで取得できます"
                    },
                )
            }
        }
    }

    fun switchAudioSource(sourceType: AudioSourceType) {
        val currentDrill = _state.value.currentDrillId?.let { HanonCatalog.getDrill(it) }
        val targetUnit = (currentDrill?.unitNumber ?: lastUnitForAccent).coerceIn(1, HanonCatalog.MAX_CURRICULUM_UNIT)
        lastUnitForAccent = targetUnit

        if (sourceType == AudioSourceType.US_OFFICIAL) {
            val drillId = currentDrill?.id ?: HanonCatalog.buildDrillId(targetUnit, 1)
            playDrill(drillId, _state.value.currentSpeedMode, 0L, _state.value.loopMode)
            return
        }

        val matchingTrack = cachedAccentTracks.firstOrNull {
            it.sourceType == sourceType && it.unitNumber == targetUnit
        } ?: cachedAccentTracks.firstOrNull { it.sourceType == sourceType }

        if (matchingTrack != null) {
            playAccentTrack(matchingTrack)
        } else {
            val script = repository.findOriginalScriptsForUnit(targetUnit).firstOrNull()
            val preview = script?.model
                ?: "Unit $targetUnit ${sourceType.label} preview."
            val spoke = ttsFallback.speak(preview, sourceType)
            _state.update {
                it.copy(
                    activeAccentTrackId = script?.id,
                    activeAccentTrackTitle = script?.title,
                    activeAccentModelSentence = script?.model,
                    infoMessage = if (spoke) {
                        "${sourceType.shortLabel} プレビュー再生中（フルパックは設定から1タップ取得）"
                    } else {
                        "${sourceType.shortLabel} パックは設定から1タップで取得できます"
                    }
                )
            }
        }
    }

    fun setRotationEnabled(enabled: Boolean) {
        _state.update { it.copy(rotationEnabled = enabled) }
        scope.launch { repository.saveRotationSettings(enabled, _state.value.pauseSeconds) }
    }

    fun setPauseSeconds(seconds: Float) {
        val clamped = seconds.coerceIn(0f, 10f)
        _state.update { it.copy(pauseSeconds = clamped) }
        scope.launch { repository.saveRotationSettings(_state.value.rotationEnabled, clamped) }
    }

    fun startWeakDrillLoop(weakDrillIds: List<String>, preferredMode: SpeedMode = SpeedMode.NATURAL) {
        if (weakDrillIds.isEmpty()) {
            _state.update { it.copy(infoMessage = "△ / × の弱点ドリルがまだありません。") }
            return
        }
        pauseJob?.cancel()
        ttsFallback.stop()
        val entries = weakDrillIds.mapNotNull { id ->
            val drill = HanonCatalog.getDrill(id) ?: return@mapNotNull null
            val mode = if (drill.hasSlowNatural) {
                if (preferredMode == SpeedMode.STANDARD) SpeedMode.NATURAL else preferredMode
            } else {
                SpeedMode.STANDARD
            }
            QueueEntry(drillId = id, speedMode = mode)
        }
        if (entries.isEmpty()) return
        queue = entries
        queueIndex = 0
        _state.update {
            it.copy(
                loopMode = PlaybackLoopMode.WEAK_DRILLS,
                activeTagFilter = null,
                loopCount = 0,
                abStartMs = null,
                abEndMs = null,
                activePinWindow = null,
                infoMessage = "弱点ドリル ${entries.size} 件を連続ループ中",
            )
        }
        scope.launch { loadAndPlayCurrent(overrideStartMs = 0L, incrementPlay = true) }
    }

    fun startTagTrainingLoop(tag: LinguisticTag, drillIds: List<String>, preferredMode: SpeedMode = SpeedMode.NATURAL) {
        if (drillIds.isEmpty()) {
            _state.update { it.copy(infoMessage = "${tag.title} の該当ドリルがありません。") }
            return
        }
        pauseJob?.cancel()
        ttsFallback.stop()
        val entries = drillIds.mapNotNull { id ->
            val drill = HanonCatalog.getDrill(id) ?: return@mapNotNull null
            val mode = if (drill.hasSlowNatural) {
                if (preferredMode == SpeedMode.STANDARD) SpeedMode.NATURAL else preferredMode
            } else {
                SpeedMode.STANDARD
            }
            QueueEntry(drillId = id, speedMode = mode)
        }
        queue = entries
        queueIndex = 0
        _state.update {
            it.copy(
                loopMode = PlaybackLoopMode.TAG_TRAINING,
                activeTagFilter = tag,
                loopCount = 0,
                abStartMs = null,
                abEndMs = null,
                activePinWindow = null,
                infoMessage = "${tag.title} 特訓 (${entries.size}ドリル) ループ中",
            )
        }
        scope.launch { loadAndPlayCurrent(overrideStartMs = 0L, incrementPlay = true) }
    }

    fun startPinFocusLoop(pins: List<StumblePinEntity>, startPinId: Long? = null) {
        if (pins.isEmpty()) {
            _state.update { it.copy(infoMessage = "つまずきピン（📍）がまだありません。") }
            return
        }
        pauseJob?.cancel()
        ttsFallback.stop()
        val entries = pins.map { pin ->
            val mode = runCatching { SpeedMode.valueOf(pin.speedMode) }.getOrDefault(SpeedMode.NATURAL)
            val window = LoopWindowCalculator.pinLoopWindow(pin.positionMs, durationMs = 0L)
            QueueEntry(
                drillId = pin.drillId,
                speedMode = mode,
                startMs = window.first,
                endMs = window.second,
                pinId = pin.id,
            )
        }
        queue = entries
        queueIndex = startPinId?.let { target ->
            entries.indexOfFirst { it.pinId == target }.coerceAtLeast(0)
        } ?: 0
        _state.update {
            it.copy(
                loopMode = PlaybackLoopMode.PIN_FOCUS,
                activeTagFilter = null,
                loopCount = 0,
                abStartMs = null,
                abEndMs = null,
                infoMessage = "ピン前後（−3秒〜＋10秒） ${entries.size} 箇所をループ中",
            )
        }
        scope.launch { loadAndPlayCurrent(overrideStartMs = entries[queueIndex].startMs, incrementPlay = false) }
    }

    private suspend fun loadAndPlayCurrent(overrideStartMs: Long?, incrementPlay: Boolean) {
        val player = controller ?: run {
            connect()
            delay(400L)
            controller
        } ?: return

        val entry = queue.getOrNull(queueIndex) ?: return

        // Phase 3: UK/AU オリジナル類題トラック再生
        val accentTrack = entry.accentTrack
        if (accentTrack != null) {
            val file = repository.resolveAccentAudioFile(accentTrack)
            if (!file.exists()) {
                _state.update { it.copy(errorMessage = "音声ファイルが見つかりません: ${accentTrack.relativeFilePath}") }
                return
            }
            val mediaItem = MediaItem.Builder()
                .setMediaId(accentTrack.id)
                .setUri(Uri.fromFile(file))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("${accentTrack.title} (${accentTrack.sourceType.shortLabel})")
                        .setArtist("Unit ${accentTrack.unitNumber}・${accentTrack.sourceType.label}")
                        .build()
                )
                .build()

            isTransitioning = true
            try {
                val startPos = overrideStartMs ?: 0L
                activeEntryStartMs = startPos
                activeEntryEndMs = null
                lastUnitForAccent = accentTrack.unitNumber

                player.setMediaItem(mediaItem, startPos)
                player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
                player.prepare()
                player.play()

                _state.update {
                    it.copy(
                        currentDrillId = HanonCatalog.buildDrillId(accentTrack.unitNumber, 1),
                        activeSourceType = accentTrack.sourceType,
                        activeAccentTrackId = accentTrack.id,
                        activeAccentTrackTitle = accentTrack.title,
                        activeAccentModelSentence = accentTrack.modelSentence,
                        positionMs = startPos,
                        queueSize = queue.size,
                        queueIndex = queueIndex,
                        activePinWindow = null,
                        errorMessage = null,
                    )
                }
            } finally {
                isTransitioning = false
            }
            return
        }

        // US 公式音声再生
        val drill = HanonCatalog.getDrill(entry.drillId) ?: return
        val mapping = repository.resolveAudioMapping(entry.drillId, entry.speedMode)
        if (mapping == null) {
            _state.update {
                it.copy(
                    currentDrillId = drill.id,
                    currentSpeedMode = entry.speedMode,
                    errorMessage = "${drill.displayCode} の音声がまだ取り込まれていません。設定から公式ZIPを取り込んでください。",
                )
            }
            return
        }

        val resolvedMode = runCatching { SpeedMode.valueOf(mapping.speedMode) }
            .getOrDefault(entry.speedMode)
        val mediaUri = if (mapping.isLocalFile) {
            Uri.fromFile(File(mapping.uriOrPath))
        } else {
            Uri.parse(mapping.uriOrPath)
        }

        val mediaItem = MediaItem.Builder()
            .setMediaId("${drill.id}_${resolvedMode.name}")
            .setUri(mediaUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("${drill.displayCode} (${resolvedMode.label})")
                    .setArtist("Unit ${drill.unitNumber}: ${drill.unitTitle}")
                    .build()
            )
            .build()

        isTransitioning = true
        try {
            val startPos = overrideStartMs ?: entry.startMs
            activeEntryStartMs = startPos
            activeEntryEndMs = entry.endMs
            if (drill.unitNumber >= 1) lastUnitForAccent = drill.unitNumber

            player.setMediaItem(mediaItem, startPos)
            player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
            player.prepare()
            player.play()

            val pinWindow = if (_state.value.loopMode == PlaybackLoopMode.PIN_FOCUS && entry.endMs != null) {
                entry.startMs to entry.endMs
            } else {
                null
            }

            _state.update {
                    it.copy(
                        currentDrillId = drill.id,
                        currentSpeedMode = resolvedMode,
                        activeSourceType = AudioSourceType.US_OFFICIAL,
                        activeAccentTrackId = null,
                        activeAccentTrackTitle = null,
                        activeAccentModelSentence = null,
                    positionMs = startPos,
                    queueSize = queue.size,
                    queueIndex = queueIndex,
                    activePinWindow = pinWindow,
                    errorMessage = null,
                )
            }

            if (incrementPlay) {
                repository.incrementPlayCount(drill.id)
            }
            repository.saveResumePoint(drill.id, resolvedMode, startPos, _state.value.playbackSpeed)
        } finally {
            isTransitioning = false
        }
    }

    private fun handlePinSegmentEnded() {
        if (queue.isEmpty()) return
        val nextIdx = (queueIndex + 1) % queue.size
        val completedFullCycle = nextIdx == 0
        queueIndex = nextIdx
        val nextEntry = queue[queueIndex]
        _state.update {
            it.copy(loopCount = if (completedFullCycle) it.loopCount + 1 else it.loopCount)
        }
        scope.launch {
            loadAndPlayCurrent(overrideStartMs = nextEntry.startMs, incrementPlay = false)
        }
    }

    private fun handleTrackEnded() {
        val ui = _state.value
        val pauseDelayMs = AccentRotationPlanner.pauseMs(
            AccentRotationConfig(enabled = ui.rotationEnabled, pauseSeconds = ui.pauseSeconds)
        )

        when (ui.loopMode) {
            PlaybackLoopMode.SINGLE_DRILL -> {
                val nextLap = ui.loopCount + 1
                _state.update { it.copy(loopCount = nextLap) }
                pauseJob?.cancel()
                pauseJob = scope.launch {
                    if (pauseDelayMs > 0L) delay(pauseDelayMs)
                    if (ui.rotationEnabled && cachedAccentTracks.isNotEmpty()) {
                        val available = buildAvailableSources()
                        val nextSource = AccentRotationPlanner.sourceForLap(
                            lapIndex = nextLap,
                            config = AccentRotationConfig(enabled = true, pauseSeconds = ui.pauseSeconds),
                            availableSources = available,
                        )
                        val rotatedTrack = if (nextSource != AudioSourceType.US_OFFICIAL) {
                            cachedAccentTracks.firstOrNull {
                                it.sourceType == nextSource && it.unitNumber == lastUnitForAccent
                            } ?: cachedAccentTracks.firstOrNull { it.sourceType == nextSource }
                        } else null
                        if (rotatedTrack != null) {
                            queue = queue.toMutableList().apply {
                                if (queueIndex in indices) {
                                    this[queueIndex] = this[queueIndex].copy(accentTrack = rotatedTrack)
                                }
                            }
                            _state.update { it.copy(infoMessage = "周回 $nextLap: ${nextSource.label} へ自動切替") }
                            loadAndPlayCurrent(overrideStartMs = 0L, incrementPlay = false)
                            return@launch
                        } else {
                            queue = queue.toMutableList().apply {
                                if (queueIndex in indices) {
                                    this[queueIndex] = this[queueIndex].copy(accentTrack = null)
                                }
                            }
                            loadAndPlayCurrent(overrideStartMs = 0L, incrementPlay = true)
                            return@launch
                        }
                    }
                    controller?.seekTo(0L)
                    controller?.play()
                    ui.currentDrillId?.let { id -> repository.incrementPlayCount(id) }
                }
            }
            PlaybackLoopMode.WEAK_DRILLS, PlaybackLoopMode.TAG_TRAINING, PlaybackLoopMode.WEAKNESS_MIX -> {
                if (queue.isNotEmpty()) {
                    val nextIdx = (queueIndex + 1) % queue.size
                    val completedCycle = nextIdx == 0
                    queueIndex = nextIdx
                    _state.update {
                        it.copy(loopCount = if (completedCycle) it.loopCount + 1 else it.loopCount)
                    }
                    pauseJob?.cancel()
                    pauseJob = scope.launch {
                        if (pauseDelayMs > 0L && ui.rotationEnabled) delay(pauseDelayMs)
                        loadAndPlayCurrent(overrideStartMs = 0L, incrementPlay = queue[queueIndex].accentTrack == null)
                    }
                }
            }
            PlaybackLoopMode.PIN_FOCUS -> handlePinSegmentEnded()
            PlaybackLoopMode.NORMAL -> {
                if (queueIndex + 1 < queue.size) {
                    queueIndex += 1
                    scope.launch {
                        loadAndPlayCurrent(overrideStartMs = 0L, incrementPlay = queue[queueIndex].accentTrack == null)
                    }
                } else {
                    _state.update { it.copy(loopCount = it.loopCount + 1, isPlaying = false) }
                }
            }
        }
    }

    private fun buildAvailableSources(): Set<AudioSourceType> {
        val set = mutableSetOf<AudioSourceType>()
        if (hasUsOfficialAudio) set.add(AudioSourceType.US_OFFICIAL)
        cachedAccentTracks.forEach { set.add(it.sourceType) }
        return set
    }

    fun togglePlayPause() {
        val player = controller ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val player = controller ?: return
        val bounded = if (player.duration > 0L) positionMs.coerceIn(0L, player.duration) else positionMs.coerceAtLeast(0L)
        player.seekTo(bounded)
        _state.update { it.copy(positionMs = bounded) }
    }

    fun seekBack(deltaMs: Long) {
        val player = controller ?: return
        val target = LoopWindowCalculator.seekBack(player.currentPosition, deltaMs)
        seekTo(target)
    }

    fun skipNext() {
        if (queue.isEmpty()) return
        pauseJob?.cancel()
        queueIndex = (queueIndex + 1) % queue.size
        _state.update { it.copy(abStartMs = null, abEndMs = null) }
        scope.launch {
            loadAndPlayCurrent(overrideStartMs = queue[queueIndex].startMs, incrementPlay = queue[queueIndex].accentTrack == null)
        }
    }

    fun skipPrevious() {
        if (queue.isEmpty()) return
        pauseJob?.cancel()
        queueIndex = if (queueIndex - 1 < 0) queue.lastIndex else queueIndex - 1
        _state.update { it.copy(abStartMs = null, abEndMs = null) }
        scope.launch {
            loadAndPlayCurrent(overrideStartMs = queue[queueIndex].startMs, incrementPlay = queue[queueIndex].accentTrack == null)
        }
    }

    fun switchSpeedMode(targetMode: SpeedMode) {
        val drillId = _state.value.currentDrillId ?: return
        val drill = HanonCatalog.getDrill(drillId) ?: return
        if (!drill.hasSlowNatural) return
        if (_state.value.activeSourceType != AudioSourceType.US_OFFICIAL) return

        if (queue.getOrNull(queueIndex)?.drillId == drillId) {
            queue = queue.toMutableList().apply {
                this[queueIndex] = this[queueIndex].copy(speedMode = targetMode)
            }
        }
        scope.launch { loadAndPlayCurrent(overrideStartMs = 0L, incrementPlay = false) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.9f, 1.2f)
        controller?.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
        scope.launch { repository.savePlaybackSpeed(clamped) }
    }

    fun toggleSingleDrillRepeat() {
        val nextMode = if (_state.value.loopMode == PlaybackLoopMode.SINGLE_DRILL) {
            PlaybackLoopMode.NORMAL
        } else {
            PlaybackLoopMode.SINGLE_DRILL
        }
        _state.update { it.copy(loopMode = nextMode, activePinWindow = null) }
    }

    fun toggleAbPoint() {
        val player = controller ?: return
        val current = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.coerceAtLeast(0L)
        val ui = _state.value

        when {
            ui.abStartMs == null -> {
                _state.update { it.copy(abStartMs = current, abEndMs = null, infoMessage = "A点を記録しました。もう一度タップでB点を確定") }
            }
            ui.abEndMs == null -> {
                val range = LoopWindowCalculator.normalizeAbRange(ui.abStartMs, current, dur)
                if (range == null) {
                    _state.update { it.copy(infoMessage = "A-B区間は1秒以上あけてください") }
                } else {
                    player.seekTo(range.first)
                    _state.update {
                        it.copy(
                            abStartMs = range.first,
                            abEndMs = range.second,
                            infoMessage = "A-Bリピートを開始しました",
                        )
                    }
                }
            }
            else -> {
                clearAbLoop()
            }
        }
    }

    fun clearAbLoop() {
        _state.update { it.copy(abStartMs = null, abEndMs = null, infoMessage = null) }
    }

    fun addStumblePinAtMinus3s(note: String = "") {
        val ui = _state.value
        val drillId = ui.currentDrillId ?: return
        val pinPos = LoopWindowCalculator.createPinPositionMs(ui.positionMs)
        scope.launch {
            repository.addPin(drillId, ui.currentSpeedMode, pinPos, note)
            _state.update {
                it.copy(infoMessage = "📍 ${formatMs(pinPos)} にピンを刺しました（3秒前）")
            }
        }
    }

    fun clearMessages() {
        _state.update { it.copy(infoMessage = null, errorMessage = null) }
    }

    private fun persistResumeNow() {
        val ui = _state.value
        if (ui.activeSourceType != AudioSourceType.US_OFFICIAL) return
        val drillId = ui.currentDrillId ?: return
        scope.launch {
            repository.saveResumePoint(drillId, ui.currentSpeedMode, ui.positionMs, ui.playbackSpeed)
        }
    }

    fun release() {
        persistResumeNow()
        pauseJob?.cancel()
        monitorJob?.cancel()
        ttsFallback.shutdown()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
        scope.cancel()
    }
}

fun formatMs(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
