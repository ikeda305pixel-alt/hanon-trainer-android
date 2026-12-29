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
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.ui.ImportUiState
import com.hanontrainer.app.ui.theme.EmeraldGood
import com.hanontrainer.app.ui.theme.RosePoor

@Composable
fun SettingsScreen(
    mappedAudioCount: Int,
    importState: ImportUiState,
    onImportZipClick: () -> Unit,
    onImportFolderClick: () -> Unit,
    onClearAudioClick: () -> Unit,
    onClearProgressClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("音声管理・設定", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // 音声マッピング状況
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("公式音声マッピング診断", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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

        // Phase 3 予定
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("UK / AU 多アクセント類題パック（Phase 3 予定）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "GitHub Actions で自動生成した完全オリジナル類題音声パック（UK男女・AU男女）を Releases から1タップで取得・周回ローテーションできる機能を追加予定です。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                    OutlinedButton(
                        onClick = onClearAudioClick,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("音声解除", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onClearProgressClick,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("履歴リセット", style = MaterialTheme.typography.labelMedium, color = RosePoor)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}
