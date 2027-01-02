package com.hanontrainer.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.SkipNext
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hanontrainer.app.domain.diagnostic.DiagnosticItemResult
import com.hanontrainer.app.domain.diagnostic.DiagnosticMode
import com.hanontrainer.app.domain.diagnostic.DiagnosticPrescriptionPlanner
import com.hanontrainer.app.domain.diagnostic.DiagnosticPrompt
import com.hanontrainer.app.domain.diagnostic.DiagnosticTaskType
import com.hanontrainer.app.domain.diagnostic.SlaParameterEstimator
import com.hanontrainer.app.domain.diagnostic.WeakUnitItem
import com.hanontrainer.app.domain.diagnostic.WordDiffKind
import com.hanontrainer.app.domain.diagnostic.WordDiffToken
import com.hanontrainer.app.domain.diagnostics.UnitMasteryOverview
import com.hanontrainer.app.domain.model.GrammarTier
import com.hanontrainer.app.domain.model.MasteryStatus
import com.hanontrainer.app.ui.DiagnosticPhase
import com.hanontrainer.app.ui.DiagnosticSessionUiState
import com.hanontrainer.app.ui.components.SlaRadarChartCard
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
    previewPromptCount: (DiagnosticMode, Boolean) -> Int,
    onSelectMode: (DiagnosticMode) -> Unit,
    onToggleExcludeUnit0: (Boolean) -> Unit,
    onConfirmStart: () -> Unit,
    onSkipCurrentUnit: () -> Unit,
    onPlayCue: (autoStartMic: Boolean) -> Unit,
    onStopRecording: () -> Unit,
    onOverrideResult: (MasteryStatus) -> Unit,
    onManualSubmit: (MasteryStatus) -> Unit,
    onNextPrompt: () -> Unit,
    onStartWeaknessMix: (List<Int>) -> Unit,
    onOpenUnitPractice: (Int) -> Unit,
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

    // 1タップ「▶ 再生して回答スタート」から権限許可後に途切れず再生→自動録音へ進める
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        onPlayCue(granted && isAsrModelInstalled)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.phase == DiagnosticPhase.SETUP) {
            DiagnosticSetupView(
                selectedMode = state.selectedMode,
                excludeUnit0 = state.excludeUnit0,
                previewCount = previewPromptCount(state.selectedMode, state.excludeUnit0),
                isAsrModelInstalled = isAsrModelInstalled,
                onSelectMode = onSelectMode,
                onToggleExcludeUnit0 = onToggleExcludeUnit0,
                onConfirmStart = onConfirmStart,
                onGoToSettings = onGoToSettings,
            )
            return@Column
        }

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
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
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
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
        }

        if (state.phase == DiagnosticPhase.SUMMARY) {
            DiagnosticSummaryView(
                state = state,
                focusTargets = focusTargets,
                onStartWeaknessMix = onStartWeaknessMix,
                onOpenUnitPractice = onOpenUnitPractice,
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

        val tierInfo = GrammarTier.fromLevel(prompt.grammarTier)
        val isRepeatTask = prompt.taskType == DiagnosticTaskType.REPEAT_CHECK

        // 上部：テスト種別バッジ + Tier / Unit + 今回の目的（1行表示）
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isRepeatTask) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                    ) {
                        Text(
                            text = prompt.taskType.badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isRepeatTask) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = "${tierInfo.shortLabel}・Unit ${prompt.unitNumber}",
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
                    Spacer(Modifier.weight(1f))
                    if (isRepeatTask && state.phase != DiagnosticPhase.RESULT) {
                        TextButton(onClick = onSkipCurrentUnit) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("U0スキップ", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text(
                    text = prompt.taskType.oneLineGoal,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // PlayerScreen 統一：独立命令文バー（常時表示）
        DiagnosticCommandBar(
            prompt = prompt,
            phase = state.phase,
            micAmplitude = micAmplitude,
            modifier = Modifier.fillMaxWidth(),
        )

        // ① 元の文カード（隠さずに大きく表示）
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (isRepeatTask) "① 発音・連結チェック" else "① 元の文 (BASE)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = prompt.unitTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (isRepeatTask) {
                    Text(
                        text = prompt.grammarFocus,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "「▶ 再生して回答スタート」でお手本が流れます。聞こえた連結・弱形をそのまま真似して発話してください。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = prompt.modelSentence,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (prompt.modelSentenceJa.isNotBlank()) {
                        Text(
                            text = prompt.modelSentenceJa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    ) {
                        Text(
                            text = prompt.grammarFocus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }

        // ② 変換後の正解英文エリア（ここだけ隠す！）
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (state.phase == DiagnosticPhase.RESULT) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                },
            ),
            border = if (state.phase == DiagnosticPhase.RESULT) {
                null
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
            },
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.phase == DiagnosticPhase.RESULT) {
                    state.currentResult?.let { result ->
                        NoticingResultView(
                            result = result,
                            onOverride = onOverrideResult,
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isRepeatTask) {
                                "② お手本フレーズ（回答後に表示）"
                            } else {
                                "② 変換後の正解英文（回答後に表示）"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = if (isRepeatTask) {
                            "発話後にお手本英文と Whisper 認識の単語差分を確認できます。"
                        } else {
                            "上の元の文と命令バーを見て声に出すと、正解文と Whisper 認識差分がここに表示されます。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    )
                }
            }
        }

        if (!isAsrModelInstalled && state.phase != DiagnosticPhase.RESULT) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = AmberFair.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Whisper未導入のため自動採点はオフです（音声再生＋下の手動判定で進めます）。",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onGoToSettings) {
                        Text("取得", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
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

        // ③ 1タップ統一メイン操作ボタン
        when (state.phase) {
            DiagnosticPhase.READY -> {
                Button(
                    onClick = {
                        if (isAsrModelInstalled && !hasMicPermission) {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            onPlayCue(hasMicPermission && isAsrModelInstalled)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "再生して回答スタート",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                ManualSelfAssessRow(onManualSubmit = onManualSubmit)
            }

            DiagnosticPhase.PLAYING_CUE -> {
                Button(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (hasMicPermission && isAsrModelInstalled) {
                            "音声再生中…（終了後に自動録音）"
                        } else {
                            "音声再生中…"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
                ManualSelfAssessRow(onManualSubmit = onManualSubmit)
            }

            DiagnosticPhase.RECORDING -> {
                Button(
                    onClick = onStopRecording,
                    colors = ButtonDefaults.buttonColors(containerColor = RosePoor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("発話を終えて判定する", fontWeight = FontWeight.Bold)
                }
            }

            DiagnosticPhase.EVALUATING -> {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 3.dp)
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
                        .height(56.dp),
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

            DiagnosticPhase.SETUP, DiagnosticPhase.SUMMARY -> Unit
        }
    }
}

@Composable
private fun DiagnosticSetupView(
    selectedMode: DiagnosticMode,
    excludeUnit0: Boolean,
    previewCount: Int,
    isAsrModelInstalled: Boolean,
    onSelectMode: (DiagnosticMode) -> Unit,
    onToggleExcludeUnit0: (Boolean) -> Unit,
    onConfirmStart: () -> Unit,
    onGoToSettings: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        text = "診断テストの設定",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = "元の文と命令バーを見ながら2秒以内に発話します。隠れるのは「変換後の正解英文」だけです。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
        }

        Text(
            text = "出題モードを選択",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )

        DiagnosticMode.entries.forEach { mode ->
            val selected = selectedMode == mode
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectMode(mode) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ),
                border = if (selected) {
                    BorderStroke(1.8.dp, MaterialTheme.colorScheme.primary)
                } else {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected, onClick = { onSelectMode(mode) })
                    Spacer(Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(mode.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (mode == DiagnosticMode.QUICK) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = EmeraldGood.copy(alpha = 0.2f),
                                ) {
                                    Text(
                                        text = "おすすめ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldGood,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = mode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Unit 0（発音・連結リピート）を除外",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "文法変換ドリルだけ診断したい場合はONのままにします（OFFでも「リピート確認」として出題・スキップ可）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = excludeUnit0,
                    onCheckedChange = onToggleExcludeUnit0,
                )
            }
        }

        if (!isAsrModelInstalled) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AmberFair.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Whisper モデル未導入です。手動判定で始めることもできます。",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onGoToSettings) {
                        Text("設定へ", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Button(
            onClick = onConfirmStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "診断をスタート（${previewCount}問）",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * PlayerScreen の DedicatedCommandStatusBar と構造・配色の統一を取った独立命令文バー。
 */
@Composable
private fun DiagnosticCommandBar(
    prompt: DiagnosticPrompt,
    phase: DiagnosticPhase,
    micAmplitude: Float,
    modifier: Modifier = Modifier,
) {
    val isRecording = phase == DiagnosticPhase.RECORDING
    val isResult = phase == DiagnosticPhase.RESULT
    val isRepeat = prompt.taskType == DiagnosticTaskType.REPEAT_CHECK

    val pulseAlpha = if (isRecording) {
        val transition = rememberInfiniteTransition(label = "diagCmdPulse")
        val a by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(480, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "diagCmdBorder",
        )
        a
    } else 1f

    val bgColor = when {
        isResult -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.82f)
        isRecording -> RosePoor.copy(alpha = 0.12f)
        isRepeat -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f)
    }
    val borderColor = when {
        isResult -> EmeraldGood
        isRecording -> RosePoor.copy(alpha = pulseAlpha)
        isRepeat -> MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
        else -> AmberAccent
    }
    val badgeBg = when {
        isResult -> EmeraldGood
        isRecording -> RosePoor
        isRepeat -> MaterialTheme.colorScheme.primary
        else -> AmberAccent
    }
    val badgeFg = if (isRepeat || isRecording) Color.White else Color(0xFF1A1400)
    val phaseLabel = when (phase) {
        DiagnosticPhase.READY -> "待機"
        DiagnosticPhase.PLAYING_CUE -> "再生中"
        DiagnosticPhase.RECORDING -> "録音中"
        DiagnosticPhase.EVALUATING -> "解析中"
        DiagnosticPhase.RESULT -> "解答確認"
        DiagnosticPhase.SETUP, DiagnosticPhase.SUMMARY -> ""
    }
    val phaseColor = when (phase) {
        DiagnosticPhase.RECORDING -> RosePoor
        DiagnosticPhase.RESULT -> EmeraldGood
        DiagnosticPhase.PLAYING_CUE -> MaterialTheme.colorScheme.primary
        else -> AmberAccent
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.8.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = badgeBg,
                ) {
                    Text(
                        text = prompt.commandBadge,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = badgeFg,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
                if (phaseLabel.isNotBlank()) {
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
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = prompt.cue,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (prompt.cueJa.isNotBlank()) {
                    Text(
                        text = prompt.cueJa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (isRecording) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = RosePoor,
                        modifier = Modifier.size(16.dp),
                    )
                    LinearProgressIndicator(
                        progress = { micAmplitude.coerceIn(0.06f, 1f) },
                        color = RosePoor,
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                    Text(
                        text = "自動停止",
                        style = MaterialTheme.typography.labelSmall,
                        color = RosePoor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualSelfAssessRow(
    onManualSubmit: (MasteryStatus) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "録音なしで手動判定（補助）:",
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

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (result.prompt.taskType == DiagnosticTaskType.REPEAT_CHECK) {
                        "② お手本フレーズ:"
                    } else {
                        "② 変換後の正解英文:"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldGood,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = result.prompt.expectedAnswer,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (result.prompt.expectedAnswerJa.isNotBlank()) {
                    Text(
                        text = result.prompt.expectedAnswerJa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Noticing 単語差分ハイライト（ASR認識文 vs 正解文）
            if (result.diffTokens.isNotEmpty()) {
                HorizontalDivider()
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagnosticSummaryView(
    state: DiagnosticSessionUiState,
    focusTargets: List<UnitMasteryOverview>,
    onStartWeaknessMix: (List<Int>) -> Unit,
    onOpenUnitPractice: (Int) -> Unit,
    onExit: () -> Unit,
) {
    val report = remember(state.results) {
        DiagnosticPrescriptionPlanner.analyze(state.results)
    }
    val slaEstimate = remember(state.results, report) {
        SlaParameterEstimator.estimate(state.results, report)
    }

    // 1. セッション完了 & Tier別内訳カード
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldGood)
                    Text("セッション完了", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                ) {
                    Text(
                        text = "自動化率 ${report.automationRatePercent}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (report.automationRatePercent >= 90) EmeraldGood else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryCounter("自動化", report.automatedCount, EmeraldGood)
                SummaryCounter("遅延", report.proceduralCount, AmberFair)
                SummaryCounter("未定着", report.unmasteredCount, RosePoor)
            }
            if (report.tierBreakdowns.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    report.tierBreakdowns.forEach { tb ->
                        val chipColor = when {
                            tb.unmasteredCount > 0 -> RosePoor
                            tb.proceduralCount > 0 -> AmberFair
                            else -> EmeraldGood
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = chipColor.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = "T${tb.tier}: ${tb.automatedCount}/${tb.totalCount}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = chipColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // 1.5. SLA 英語 OS 5大パラメーター（五角形レーダーチャート）＆仮想スコア推定
    SlaRadarChartCard(estimate = slaEstimate)

    // 2. 自動弱点分析サマリー（オフラインルールベース）
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Rounded.Psychology,
                    contentDescription = null,
                    tint = if (report.isAllAutomated) EmeraldGood else MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = report.headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            report.primaryBottleneckZone?.let { zoneLabel ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = RosePoor.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "最大ボトルネック: $zoneLabel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = RosePoor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            report.summaryLines.forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }

    // 3. 全 Tier 要強化 Unit 一覧（隠さない・タップで練習画面へ直接遷移）
    if (report.weakUnits.isNotEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "要強化 Unit 一覧（全${report.weakUnits.size}件・優先順）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "各行をタップすると、その Unit の練習画面（Player）へ直接移動します。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                report.weakUnits.forEach { item ->
                    WeakUnitRow(
                        item = item,
                        onClick = { onOpenUnitPractice(item.unitNumber) },
                    )
                }
            }
        }
    }

    // 4. おすすめ練習プラン（処方箋）
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.EventNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "おすすめ練習プラン",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            PrescriptionItem(
                label = "① 最優先フォーカス",
                body = report.prescription.priorityMenuText,
                accentColor = RosePoor.takeIf { !report.isAllAutomated } ?: EmeraldGood,
            )
            PrescriptionItem(
                label = "② 毎日の並行メニュー",
                body = report.prescription.dailyMixMenuText,
                accentColor = AmberFair.takeIf { !report.isAllAutomated } ?: MaterialTheme.colorScheme.primary,
            )
            PrescriptionItem(
                label = "③ 再テスト目安",
                body = report.prescription.retestGuidanceText,
                accentColor = MaterialTheme.colorScheme.primary,
            )
        }
    }

    if (report.weakUnits.isNotEmpty() || focusTargets.isNotEmpty()) {
        val ctaLabel = if (report.weakUnits.isNotEmpty()) {
            "弱点ミックス練習を開始\n（${report.weakUnits.size} Unit・ランダム交互）"
        } else {
            "弱点ミックス練習を開始\n（ランダム交互）"
        }
        Button(
            onClick = {
                onStartWeaknessMix(report.weakUnits.map { it.unitNumber })
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = ctaLabel,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }

    OutlinedButton(
        onClick = onExit,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        Text("診断画面を閉じる", textAlign = TextAlign.Center)
    }
}

@Composable
private fun WeakUnitRow(
    item: WeakUnitItem,
    onClick: () -> Unit,
) {
    val isUnmastered = item.status == MasteryStatus.UNMASTERED
    val statusColor = if (isUnmastered) RosePoor else AmberFair
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = statusColor.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.30f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = "T${item.grammarTier}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.20f),
                ) {
                    Text(
                        text = item.status.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Unit ${item.unitNumber}: ${item.unitTitle}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val metaText = buildString {
                    append(item.zoneName)
                    if (item.avgLatencyMs >= 0L) {
                        append(" ・ 平均潜時 ${item.avgLatencyMs}ms")
                    }
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.NavigateNext,
                contentDescription = "練習を開く",
                tint = statusColor,
            )
        }
    }
}

@Composable
private fun PrescriptionItem(
    label: String,
    body: String,
    accentColor: Color,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accentColor,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SummaryCounter(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$count", style = MaterialTheme.typography.headlineMedium, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
