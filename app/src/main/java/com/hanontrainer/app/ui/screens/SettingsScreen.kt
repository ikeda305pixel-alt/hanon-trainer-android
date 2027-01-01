package com.hanontrainer.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanontrainer.app.data.asr.AsrModelSpec
import com.hanontrainer.app.data.asr.BatchTranscriptionState
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.ui.AccentPackUiState
import com.hanontrainer.app.ui.AsrModelUiState
import com.hanontrainer.app.ui.ImportUiState
import com.hanontrainer.app.ui.theme.EmeraldGood
import com.hanontrainer.app.ui.theme.RosePoor

@Composable
fun SettingsScreen(
    mappedAudioCount: Int,
    transcribedCount: Int,
    importState: ImportUiState,
    accentPackState: AccentPackUiState,
    standardPackState: AccentPackUiState,
    asrModelState: AsrModelUiState,
    batchTranscriptionState: BatchTranscriptionState,
    rotationEnabled: Boolean,
    pauseSeconds: Float,
    onImportZipClick: () -> Unit,
    onImportFolderClick: () -> Unit,
    onSelectAsrModel: (AsrModelSpec) -> Unit,
    onDownloadAsrModel: (AsrModelSpec) -> Unit,
    onDeleteAsrModel: (AsrModelSpec) -> Unit,
    onStartBatchTranscription: () -> Unit,
    onClearAndBatchRetranscribe: () -> Unit,
    onCancelBatchTranscription: () -> Unit,
    onClearTranscriptsClick: () -> Unit,
    onDownloadAccentPackClick: () -> Unit,
    onDeleteAccentPackClick: () -> Unit,
    onDownloadStandardPackClick: () -> Unit,
    onDeleteStandardPackClick: () -> Unit,
    onSetRotationEnabled: (Boolean) -> Unit,
    onSetPauseSeconds: (Float) -> Unit,
    onClearAudioClick: () -> Unit,
    onClearProgressClick: () -> Unit,
) {
    val selectedSpec = AsrModelSpec.fromId(asrModelState.selectedModelId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("音声管理・設定", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // オンデバイス英語 ASR（sherpa-onnx Whisper int8）モデル管理 & 一括事前解析
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "オンデバイス自動文字起こし（Whisper・無料・オフライン）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "公式MP3から端末内で直接英文を自動文字起こし＆タイムスタンプ同期します（APK非同梱・ピーク正規化＆短コマンド保護・Room DBキャッシュ保存）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AsrModelSpec.entries.forEach { spec ->
                        val installed = spec.id in asrModelState.installedModelIds
                        FilterChip(
                            selected = selectedSpec == spec,
                            onClick = { onSelectAsrModel(spec) },
                            label = {
                                Text(
                                    text = buildString {
                                        append(spec.shortLabel)
                                        if (spec == AsrModelSpec.WHISPER_SMALL_EN) append("・高精度推奨")
                                        if (installed) append(" ✓")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selectedSpec == spec) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Text(
                    text = selectedSpec.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (asrModelState.isDownloading) {
                    val fraction = asrModelState.progress?.fraction
                    if (fraction != null) {
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    val p = asrModelState.progress
                    Text(
                        text = buildString {
                            append(p?.phase ?: "ダウンロード中…")
                            if (p != null && p.totalBytes > 0L) {
                                append(" (%.1f / %.1f MB)".format(p.bytesRead / 1_048_576f, p.totalBytes / 1_048_576f))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                asrModelState.statusMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldGood.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(msg, color = EmeraldGood, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }

                asrModelState.errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RosePoor.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(err, color = RosePoor, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onDownloadAsrModel(selectedSpec) },
                        enabled = !asrModelState.isDownloading,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (selectedSpec.id in asrModelState.installedModelIds) "再検証/再取得" else "モデル取得")
                    }
                    if (selectedSpec.id in asrModelState.installedModelIds) {
                        OutlinedButton(
                            onClick = { onDeleteAsrModel(selectedSpec) },
                            enabled = !asrModelState.isDownloading,
                        ) {
                            Text("削除", color = RosePoor)
                        }
                    }
                }

                HorizontalDivider()
                Text(
                    text = "解析キャッシュ: $transcribedCount / $mappedAudioCount トラック完了",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (mappedAudioCount > 0 && transcribedCount >= mappedAudioCount) EmeraldGood else MaterialTheme.colorScheme.onSurface,
                )

                if (batchTranscriptionState.isRunning) {
                    val f = if (batchTranscriptionState.totalTracks > 0) {
                        batchTranscriptionState.completedTracks.toFloat() / batchTranscriptionState.totalTracks.toFloat()
                    } else null
                    if (f != null) {
                        LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Text(
                        text = "一括解析中: ${batchTranscriptionState.completedTracks} / ${batchTranscriptionState.totalTracks} (${batchTranscriptionState.currentDrillCode})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    OutlinedButton(
                        onClick = onCancelBatchTranscription,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("一括解析をキャンセル")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onStartBatchTranscription,
                            enabled = asrModelState.isSelectedInstalled && mappedAudioCount > 0,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("未解析をまとめて事前解析")
                        }
                        if (transcribedCount > 0) {
                            OutlinedButton(onClick = onClearTranscriptsClick) {
                                Text("全消去", color = RosePoor, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    if (transcribedCount > 0 && asrModelState.isSelectedInstalled) {
                        OutlinedButton(
                            onClick = onClearAndBatchRetranscribe,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "選択モデル (${selectedSpec.shortLabel}) で全キャッシュ再解析",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                batchTranscriptionState.finishedMessage?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = EmeraldGood)
                }
                batchTranscriptionState.errorMessage?.let { err ->
                    Text(err, style = MaterialTheme.typography.labelSmall, color = RosePoor)
                }
            }
        }

        // US公式音声マッピング
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("US公式音声マッピング診断（『英語のハノン 初級』）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "認識済み: $mappedAudioCount / ${HanonCatalog.EXPECTED_OFFICIAL_AUDIO_COUNT} 本（全${HanonCatalog.TOTAL_DRILLS}ドリル）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (mappedAudioCount >= HanonCatalog.EXPECTED_OFFICIAL_AUDIO_COUNT) EmeraldGood else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )

                if (importState.isImporting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    val p = importState.progress
                    Text(
                        text = "${p?.phase ?: "処理中…"} (${p?.mappedCount ?: 0} 本)\n${p?.currentFileName.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                importState.lastReport?.let { report ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldGood.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${report.sourceLabel} 完了: ${report.mappedCount} / ${report.totalAudioFilesFound} 本を自動紐づけ",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldGood,
                            )
                            if (report.unmatchedNames.isNotEmpty()) {
                                Text(
                                    text = "未マッチ (${report.unmatchedNames.size}件): ${report.unmatchedNames.take(5).joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                importState.errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RosePoor.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(err, color = RosePoor, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }

                Button(
                    onClick = onImportZipClick,
                    enabled = !importState.isImporting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("公式ZIP（まとめてDL）を自動展開")
                }

                OutlinedButton(
                    onClick = onImportFolderClick,
                    enabled = !importState.isImporting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("解凍済みMP3フォルダを選択（SAF）")
                }
            }
        }

        // UK / AU 4話者オリジナル類題パック（1タップ取得）
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "UK / AU 4話者オリジナル類題パック（無料・APIキー不要）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Unit 1〜19 の文法構造に沿った完全オリジナル類題38本×4話者（UK男女 Sonia/Ryan・AU男女 Natasha/William ＝ 計152トラック）を GitHub Releases から1タップ取得してオフライン再生します。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = "導入済み: ${accentPackState.installedTracks.size} トラック",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (accentPackState.installedTracks.isNotEmpty()) EmeraldGood else MaterialTheme.colorScheme.onSurface,
                )

                if (accentPackState.isDownloading) {
                    val fraction = accentPackState.progress?.fraction
                    if (fraction != null) {
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    val p = accentPackState.progress
                    Text(
                        text = buildString {
                            append(p?.phase ?: "準備中…")
                            if (p != null && p.totalBytes > 0L) {
                                append(" (%.1f / %.1f MB)".format(p.bytesRead / 1_048_576f, p.totalBytes / 1_048_576f))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                accentPackState.statusMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldGood.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(msg, color = EmeraldGood, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }

                accentPackState.errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RosePoor.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(err, color = RosePoor, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onDownloadAccentPackClick,
                        enabled = !accentPackState.isDownloading,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (accentPackState.installedTracks.isNotEmpty()) "再取得" else "1タップ取得")
                    }
                    if (accentPackState.installedTracks.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onDeleteAccentPackClick,
                            enabled = !accentPackState.isDownloading,
                        ) {
                            Text("削除", color = RosePoor)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("周回ごとに話者/アクセント切替", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = rotationEnabled, onCheckedChange = onSetRotationEnabled)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("周回の間:", style = MaterialTheme.typography.labelSmall)
                    listOf(0f, 1.5f, 3.0f, 5.0f).forEach { sec ->
                        FilterChip(
                            selected = kotlin.math.abs(pauseSeconds - sec) < 0.2f,
                            onClick = { onSetPauseSeconds(sec) },
                            label = { Text("${if (sec == 0f) "0" else "%.1f".format(sec)}s", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 標準コア範囲（Tier 3〜4）UK / AU 4話者パック（standard-pack-v1）
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "標準コア範囲パック（Unit 20〜36 / Tier 3〜4・無料）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "接続詞・名詞節・間接疑問・比較・過去/未来完了・間接話法・関係詞・仮定法の完全オリジナル類題34本×4話者（計136トラック）を GitHub Releases (standard-pack-v1) から1タップ取得します。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = "導入済み: ${standardPackState.installedTracks.size} トラック",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (standardPackState.installedTracks.isNotEmpty()) EmeraldGood else MaterialTheme.colorScheme.onSurface,
                )

                if (standardPackState.isDownloading) {
                    val fraction = standardPackState.progress?.fraction
                    if (fraction != null) {
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    val p = standardPackState.progress
                    Text(
                        text = buildString {
                            append(p?.phase ?: "準備中…")
                            if (p != null && p.totalBytes > 0L) {
                                append(" (%.1f / %.1f MB)".format(p.bytesRead / 1_048_576f, p.totalBytes / 1_048_576f))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                standardPackState.statusMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldGood.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(msg, color = EmeraldGood, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }

                standardPackState.errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RosePoor.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(err, color = RosePoor, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onDownloadStandardPackClick,
                        enabled = !standardPackState.isDownloading,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (standardPackState.installedTracks.isNotEmpty()) "再取得" else "標準コアパック取得")
                    }
                    if (standardPackState.installedTracks.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onDeleteStandardPackClick,
                            enabled = !standardPackState.isDownloading,
                        ) {
                            Text("削除", color = RosePoor)
                        }
                    }
                }
            }
        }

        // リセット
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("データ管理", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onClearAudioClick, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("US音声解除", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(onClick = onClearProgressClick, modifier = Modifier.weight(1f)) {
                        Text("履歴リセット", style = MaterialTheme.typography.labelMedium, color = RosePoor)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}
