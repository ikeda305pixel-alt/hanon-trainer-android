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
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanontrainer.app.domain.diagnostics.AttentionFocus
import com.hanontrainer.app.domain.diagnostics.UnitMasteryOverview
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.ResumePoint
import com.hanontrainer.app.playback.formatMs
import com.hanontrainer.app.ui.HomeStats
import com.hanontrainer.app.ui.ImportUiState
import com.hanontrainer.app.ui.components.AttentionFocusCard
import com.hanontrainer.app.ui.components.QuickJumpStrip
import com.hanontrainer.app.ui.theme.AmberAccent
import com.hanontrainer.app.ui.theme.AmberFair
import com.hanontrainer.app.ui.theme.EmeraldGood
import com.hanontrainer.app.ui.theme.RosePoor

@Composable
fun HomeScreen(
    resumePoint: ResumePoint?,
    stats: HomeStats,
    importState: ImportUiState,
    attentionFocus: AttentionFocus?,
    focusTargets: List<UnitMasteryOverview>,
    dueSrsCount: Int,
    currentUnit: Int?,
    weakUnits: Set<Int>,
    onResumeClick: () -> Unit,
    onQuickJumpUnit: (Int) -> Unit,
    onOpenQuickJumpGrid: () -> Unit,
    onOpenAttentionDetail: () -> Unit,
    onImportZipClick: () -> Unit,
    onImportFolderClick: () -> Unit,
    onWeakLoopClick: () -> Unit,
    onPinLoopClick: () -> Unit,
    onMultiAccentClick: () -> Unit,
    onOpenWeaknessClick: () -> Unit,
    onStartDiagnosticClick: () -> Unit,
    onStartWeaknessMixClick: () -> Unit,
    onStartSrsReviewClick: () -> Unit,
) {
    val scroll = rememberScrollState()
    val hasAudio = stats.mappedAudioCount > 0
    val hasAnyAudio = hasAudio || stats.accentTrackCount > 0 || stats.standardTrackCount > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "初級 Unit 0〜19（134ドリル）＋ 標準コア Unit 20〜36（Tier 1〜4）",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val resumeDrill = resumePoint?.let { HanonCatalog.getDrill(it.drillId) }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = if (resumeDrill != null) "続きから1タップ再開" else "トレーニングを始める",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
                Spacer(Modifier.height(6.dp))
                if (resumeDrill != null) {
                    Text(
                        text = "${resumeDrill.displayCode}  (${resumePoint.speedMode.label})",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = "Unit ${resumeDrill.unitNumber}: ${resumeDrill.unitTitle}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "前回位置: ${formatMs(resumePoint.positionMs)}  /  速度 ${"%.1f".format(resumePoint.playbackSpeed)}x",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                } else {
                    Text(
                        text = if (hasAnyAudio) "最初のドリルから再生できます" else "まずは公式MP3を取り込み",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "US公式: ${stats.mappedAudioCount}/${HanonCatalog.EXPECTED_OFFICIAL_AUDIO_COUNT}  UK/AU: ${stats.accentTrackCount}  標準: ${stats.standardTrackCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = if (hasAnyAudio) onResumeClick else onImportZipClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = if (hasAnyAudio) Icons.Rounded.PlayArrow else Icons.Rounded.FolderZip,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (hasAnyAudio) {
                            if (resumeDrill != null) "続きを再生する" else "再生を始める"
                        } else {
                            "公式ZIPを1タップで自動展開"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // 初回診断テスト・弱点ミックス・SRS復習（v0.8.0）
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "診断テスト & 下位Tier弱点ミックス",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (dueSrsCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AmberAccent.copy(alpha = 0.22f),
                        ) {
                            Text(
                                text = "SRS復習 $dueSrsCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberAccent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = if (focusTargets.isNotEmpty()) {
                        "現在の集中ターゲット: " + focusTargets.joinToString(" / ") { "T${it.unit.grammarTier}-U${it.unit.unitNumber}" }
                    } else {
                        "全Unitが自動化済みです！SRS抜き打ち復習で維持しましょう。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onStartDiagnosticClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("診断テスト", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onStartWeaknessMixClick,
                        enabled = focusTargets.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("弱点ミックス", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
                if (dueSrsCount > 0) {
                    Button(
                        onClick = onStartSrsReviewClick,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberAccent),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("期限到来のSRS抜き打ち復習（${dueSrsCount} Unit）", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // クイックジャンプ（U0〜U19 横ワンタップバー＋5x4グリッド）
        QuickJumpStrip(
            currentUnit = currentUnit ?: resumeDrill?.unitNumber,
            weakUnits = weakUnits,
            onUnitSelected = onQuickJumpUnit,
            onOpenGrid = onOpenQuickJumpGrid,
        )

        // 最優先弱点（アテンション解説カード）
        AttentionFocusCard(
            focus = attentionFocus,
            onClick = onOpenAttentionDetail,
            onOpenGuide = onOpenWeaknessClick,
        )

        if (!hasAudio || importState.isImporting) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "公式音声の取り込み（著作権クリーン・完全オフライン）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (importState.isImporting) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        val p = importState.progress
                        Text(
                            text = "${p?.phase ?: "準備中…"}  紐づけ済み: ${p?.mappedCount ?: 0} 本\n${p?.currentFileName.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "筑摩書房の公式ページからダウンロードしたZIP（約403MB）をそのまま選択すると、解凍アプリ不要で全134ドリルへ自動マッピングします。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onImportZipClick, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ZIP選択")
                            }
                            OutlinedButton(onClick = onImportFolderClick, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("フォルダ選択")
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "集中特訓モード",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuickModeCard(
                modifier = Modifier.weight(1f),
                title = "弱点ループ",
                subtitle = "△ / × のみ連続",
                badge = "${stats.fairCount + stats.poorCount} ドリル",
                icon = Icons.Rounded.Loop,
                enabled = hasAudio && (stats.fairCount + stats.poorCount) > 0,
                onClick = onWeakLoopClick,
            )
            QuickModeCard(
                modifier = Modifier.weight(1f),
                title = "📍ピン集中",
                subtitle = "−3秒〜＋10秒",
                badge = "${stats.totalPins} 箇所",
                icon = Icons.Rounded.PinDrop,
                enabled = hasAudio && stats.totalPins > 0,
                onClick = onPinLoopClick,
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            onClick = onMultiAccentClick,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    Icons.Rounded.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(30.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UK / AU 4話者 多アクセント周回",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (stats.accentTrackCount > 0) {
                            "オリジナル類題 ${stats.accentTrackCount} トラック導入済み・タップで周回開始"
                        } else {
                            "無料・APIキー不要｜タップして設定から1タップ取得"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onOpenWeaknessClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("言語理論「弱点 TOP3 & 全16図解事典」")
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "全134ドリル 習熟進捗",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "総周回数 ${stats.totalPlays}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val evaluated = (stats.goodCount + stats.fairCount + stats.poorCount).coerceAtLeast(0)
                val ratio = evaluated.toFloat() / HanonCatalog.TOTAL_DRILLS.toFloat()
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatChip(label = "◎ 余裕", count = stats.goodCount, color = EmeraldGood)
                    StatChip(label = "△ 詰まり", count = stats.fairCount, color = AmberFair)
                    StatChip(label = "× 要反復", count = stats.poorCount, color = RosePoor)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun QuickModeCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    badge: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        onClick = onClick,
        enabled = enabled,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatChip(label: String, count: Int, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
        Text(text = "$count", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}
