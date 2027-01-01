package com.hanontrainer.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hanontrainer.app.domain.diagnostic.DiagnosticItemResult
import com.hanontrainer.app.domain.diagnostic.WordDiffKind
import com.hanontrainer.app.domain.diagnostic.WordDiffToken
import com.hanontrainer.app.domain.diagnostics.UnitMasteryOverview
import com.hanontrainer.app.domain.model.GrammarTier
import com.hanontrainer.app.domain.model.MasteryStatus
import com.hanontrainer.app.ui.DiagnosticPhase
import com.hanontrainer.app.ui.DiagnosticSessionUiState
import com.hanontrainer.app.ui.theme.AmberAccent
import com.hanontrainer.app.ui.theme.AmberFair
import com.hanontrainer.app.ui.theme.EmeraldGood
import com.hanontrainer.app.ui.theme.RosePoor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosticScreen(
    state: DiagnosticSessionUiState,
    micAmplitude: Float,
    isAsrModelInstalled: Boolean,
    focusTargets: List<UnitMasteryOverview>,
    onPlayCue: (autoStartMic: Boolean) -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onOverrideResult: (MasteryStatus) -> Unit,
    onManualSubmit: (MasteryStatus) -> Unit,
    onNextPrompt: () -> Unit,
    onStartWeaknessMix: () -> Unit,
    onGoToSettings: () -> Unit,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            onStartRecording()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // セッションタイトル & 進捗バー
        val total = state.prompts.size.coerceAtLeast(1)
        val completedCount = if (state.phase == DiagnosticPhase.SUMMARY) {
            state.prompts.size
        } else {
            state.currentIndex
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.sessionTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$completedCount / ${state.prompts.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                LinearProgressIndicator(
                    progress = { (completedCount.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
        }

        if (state.phase == DiagnosticPhase.SUMMARY) {
            DiagnosticSummaryView(
                state = state,
                focusTargets = focusTargets,
                onStartWeaknessMix = onStartWeaknessMix,
                onExit = onExit,
            )
            return@Column
        }

        val prompt = state.currentPrompt
        if (prompt == null) {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("出題するドリルがありません", fontWeight = FontWeight.Bold)
                    Button(onClick = onExit) { Text("戻る") }
                }
            }
            return@Column
        }

        // 出題Unit情報（答えはネタバレしない）
        val tierInfo = GrammarTier.fromLevel(prompt.grammarTier)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = tierInfo.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = "Unit ${prompt.unitNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (prompt.isSrsReview) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AmberAccent.copy(alpha = 0.22f),
                        ) {
                            Text(
                                text = "SRS復習",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AmberAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Text(
                    text = prompt.unitTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = prompt.grammarFocus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                HorizontalDivider()

                // スポイラーフリー領域：結果確定前は正解文を表示しない
                when (state.phase) {
                    DiagnosticPhase.READY,
                    DiagnosticPhase.PLAYING_CUE,
                    DiagnosticPhase.RECORDING,
                    DiagnosticPhase.EVALUATING -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "音声キューを聞いて即答（スポイラー防止中）",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "まず音声を聴き、2秒以内に英文を声に出してください。モデル文と正解文は回答後に表示されます。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (!isAsrModelInstalled) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AmberFair.copy(alpha = 0.16f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Whisper 音声認識モデルが未導入です。下の自己判定ボタンで進めるか、設定からモデルを取得すると自動遅延・一致率判定が有効になります。",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    OutlinedButton(onClick = onGoToSettings) {
                                        Text("設定でモデルを取得", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    DiagnosticPhase.RESULT -> {
                        state.currentResult?.let { result ->
                            NoticingResultView(
                                result = result,
                                onOverride = onOverrideResult,
                            )
                        }
                    }

                    DiagnosticPhase.SUMMARY -> Unit
                }
            }
        }

        state.errorMessage?.let { err ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = RosePoor.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = err,
                    color = RosePoor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        // 操作パネル
        when (state.phase) {
            DiagnosticPhase.READY,
            DiagnosticPhase.PLAYING_CUE -> {
                Button(
                    onClick = {
                        val canAutoMic = hasMicPermission && isAsrModelInstalled
                        onPlayCue(canAutoMic)
                    },
                    enabled = state.phase != DiagnosticPhase.PLAYING_CUE,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = if (state.phase == DiagnosticPhase.PLAYING_CUE) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.Rounded.PlayArrow
                        },
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (state.phase == DiagnosticPhase.PLAYING_CUE) {
                            "キュー音声を再生中…"
                        } else {
                            "音声キューを再生して開始"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (!hasMicPermission) {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            onStartRecording()
                        }
                    },
                    enabled = isAsrModelInstalled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("録音のみ即開始（Whisper判定）")
                }

                ManualSelfAssessRow(onManualSubmit = onManualSubmit)
            }

            DiagnosticPhase.RECORDING -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, RosePoor),
                    colors = CardDefaults.cardColors(containerColor = RosePoor.copy(alpha = 0.08f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = RosePoor)
                            Text(
                                text = "聞き取り中… 話し終えると自動停止",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RosePoor,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { micAmplitude.coerceIn(0.05f, 1f) },
                            color = RosePoor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                        )
                        Button(
                            onClick = onStopRecording,
                            colors = ButtonDefaults.buttonColors(containerColor = RosePoor),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("発話を終えて判定する", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            DiagnosticPhase.EVALUATING -> {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Whisper ASR & 反応潜時を解析中…", fontWeight = FontWeight.Bold)
                    }
                }
            }

            DiagnosticPhase.RESULT -> {
                Button(
                    onClick = onNextPrompt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = if (state.currentIndex + 1 >= state.prompts.size) {
                            "診断結果と弱点ターゲットを見る"
                        } else {
                            "次の問題へ"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
                }
            }

            DiagnosticPhase.SUMMARY -> Unit
        }
    }
}

@Composable
private fun ManualSelfAssessRow(
    onManualSubmit: (MasteryStatus) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "音声認識なしで手動判定して進む:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { onManualSubmit(MasteryStatus.AUTOMATED) },
                modifier = Modifier.weight(1f),
            ) {
                Text("◎ 自動化", color = EmeraldGood, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { onManualSubmit(MasteryStatus.PROCEDURAL) },
                modifier = Modifier.weight(1f),
            ) {
                Text("△ 遅延", color = AmberFair, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { onManualSubmit(MasteryStatus.UNMASTERED) },
                modifier = Modifier.weight(1f),
            ) {
                Text("× 未定着", color = RosePoor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoticingResultView(
    result: DiagnosticItemResult,
    onOverride: (MasteryStatus) -> Unit,
) {
    val statusColor = when (result.status) {
        MasteryStatus.AUTOMATED -> EmeraldGood
        MasteryStatus.PROCEDURAL -> AmberFair
        MasteryStatus.UNMASTERED -> RosePoor
    }

    AnimatedVisibility(
        visible = true,
        enter = fadeIn() + slideInVertically { it / 4 },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.18f),
                ) {
                    Text(
                        text = buildString {
                            append(result.status.label)
                            if (result.isManualOverride) append("（手動）")
                        },
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Text(
                    text = buildString {
                        if (result.latencyMs >= 0L) append("潜時 ${result.latencyMs}ms  ")
                        append("一致率 ${(result.matchRatio * 100).toInt()}%")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            // キューと正解
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("元文: ${result.prompt.modelSentence}", style = MaterialTheme.typography.bodySmall)
                    Text("指示: ${result.prompt.cue}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    if (result.prompt.cueJa.isNotBlank()) {
                        Text(result.prompt.cueJa, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("正解文:", style = MaterialTheme.typography.labelSmall, color = EmeraldGood, fontWeight = FontWeight.Bold)
                    Text(result.prompt.expectedAnswer, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                    if (result.prompt.expectedAnswerJa.isNotBlank()) {
                        Text(result.prompt.expectedAnswerJa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Noticing 単語差分ハイライト（ASR認識文 vs 正解文）
            if (result.diffTokens.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Noticing 単語差分（ASR認識 vs 正解）",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        result.diffTokens.forEach { token ->
                            DiffTokenChip(token = token)
                        }
                    }
                    if (result.spokenTranscript.isNotBlank()) {
                        Text(
                            text = "あなたの認識文: ${result.spokenTranscript}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 手動修正ボタン（誤認識対策）
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "判定を手動修正（誤認識時）:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    MasteryStatus.entries.forEach { st ->
                        FilterChip(
                            selected = result.status == st,
                            onClick = { onOverride(st) },
                            label = { Text(st.shortLabel, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiffTokenChip(token: WordDiffToken) {
    val bg: Color
    val fg: Color
    val label: String
    val strike: Boolean
    when (token.kind) {
        WordDiffKind.MATCHED -> {
            bg = EmeraldGood.copy(alpha = 0.16f)
            fg = EmeraldGood
            label = token.expectedWord.orEmpty()
            strike = false
        }
        WordDiffKind.MISSING -> {
            bg = RosePoor.copy(alpha = 0.18f)
            fg = RosePoor
            label = "[欠] ${token.expectedWord.orEmpty()}"
            strike = false
        }
        WordDiffKind.EXTRA -> {
            bg = AmberFair.copy(alpha = 0.20f)
            fg = AmberFair
            label = "+${token.spokenWord.orEmpty()}"
            strike = true
        }
        WordDiffKind.SUBSTITUTED -> {
            bg = RosePoor.copy(alpha = 0.22f)
            fg = RosePoor
            label = "${token.spokenWord.orEmpty()}→${token.expectedWord.orEmpty()}"
            strike = false
        }
    }

    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            textDecoration = if (strike) TextDecoration.LineThrough else TextDecoration.None,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun DiagnosticSummaryView(
    state: DiagnosticSessionUiState,
    focusTargets: List<UnitMasteryOverview>,
    onStartWeaknessMix: () -> Unit,
    onExit: () -> Unit,
) {
    val automated = state.results.count { it.status == MasteryStatus.AUTOMATED }
    val procedural = state.results.count { it.status == MasteryStatus.PROCEDURAL }
    val unmastered = state.results.count { it.status == MasteryStatus.UNMASTERED }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldGood)
                Text("セッション完了", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryCounter("自動化", automated, EmeraldGood)
                SummaryCounter("遅延", procedural, AmberFair)
                SummaryCounter("未定着", unmastered, RosePoor)
            }
        }
    }

    if (focusTargets.isNotEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        text = "次の最下位階層 集中ターゲット（${focusTargets.size} Unit）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                focusTargets.forEach { overview ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "T${overview.unit.grammarTier}・Unit ${overview.unit.unitNumber}: ${overview.unit.title}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        val dotColor = when (overview.effectiveStatus) {
                            MasteryStatus.AUTOMATED -> EmeraldGood
                            MasteryStatus.PROCEDURAL -> AmberFair
                            MasteryStatus.UNMASTERED -> RosePoor
                            null -> MaterialTheme.colorScheme.outline
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(dotColor, CircleShape),
                        )
                    }
                }
            }
        }
    }

    Button(
        onClick = onStartWeaknessMix,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("弱点ミックス練習（ランダム交互）を開始", fontWeight = FontWeight.Bold)
    }

    OutlinedButton(
        onClick = onExit,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    ) {
        Text("診断画面を閉じる")
    }
}

@Composable
private fun SummaryCounter(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$count", style = MaterialTheme.typography.headlineMedium, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
