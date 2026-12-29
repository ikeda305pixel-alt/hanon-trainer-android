package com.hanontrainer.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanontrainer.app.domain.diagnostics.AttentionFocus
import com.hanontrainer.app.domain.diagnostics.LinguisticKnowledgeBase
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.LinguisticTag

/**
 * ホーム画面＆弱点診断画面に表示する「最優先アテンションカード」。
 */
@Composable
fun AttentionFocusCard(
    focus: AttentionFocus?,
    onClick: () -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
        ),
        onClick = if (focus != null) onClick else onOpenGuide,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (focus != null) "最優先弱点（アテンション解説）" else "言語理論アテンション診断",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (focus != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondary,
                    ) {
                        Text(
                            text = "スコア ${"%.1f".format(focus.summary.score)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            if (focus != null) {
                Text(
                    text = focus.summary.tag.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = focus.priorityReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                )
                Text(
                    text = "タップしてベクター図解・理論解説・克服アクションを見る →",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Text(
                    text = "ピンや △/× を記録すると、今もっとも注意を向けるべき弱点を自動抽出します",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                )
                Text(
                    text = "タップして全16パターン図解事典を開く →",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * 最優先弱点タップ時に開く詳細ボトムシート（Canvas図解＋理論メカニズム＋意識チェック＋3行動ボタン）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttentionDetailSheet(
    focus: AttentionFocus,
    hasUsAudio: Boolean,
    hasAccentPack: Boolean,
    onDismiss: () -> Unit,
    onStartTagTraining: (LinguisticTag) -> Unit,
    onJumpDrill: (String) -> Unit,
    onStartAccentUnit: (Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val explanation = remember(focus.summary.tag) {
        LinguisticKnowledgeBase.explanationFor(focus.summary.tag)
    }
    val recommendedDrill = focus.recommendedDrillId?.let { HanonCatalog.getDrill(it) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = "${focus.summary.tag.domain.label}｜Attention Score ${"%.1f".format(focus.summary.score)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            Text(
                text = focus.summary.tag.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "抽出理由: ${focus.priorityReason}\n影響Unit: ${focus.summary.affectedUnits.joinToString(", ") { "U$it" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Compose Canvas 4種ベクター図解
            LinguisticDiagramCard(explanation = explanation)

            // 言語理論メカニズム詳細解説
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "言語理論メカニズム（脳内で何が詰まるか）",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = explanation.theoreticalMechanism,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // 克服のための意識チェックポイント
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "発声時のアテンション（意識チェック）",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                )
                explanation.attentionChecklist.forEach { point ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp),
                        )
                        Text(text = point, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 3つの即行動ボタン
            Button(
                onClick = {
                    onStartTagTraining(focus.summary.tag)
                    onDismiss()
                },
                enabled = hasUsAudio,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("「${focus.summary.tag.title}」を集中特訓する")
            }

            if (recommendedDrill != null) {
                OutlinedButton(
                    onClick = {
                        onJumpDrill(recommendedDrill.id)
                        onDismiss()
                    },
                    enabled = hasUsAudio,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("最優先ドリル ${recommendedDrill.displayCode} へ即ジャンプ")
                }
            }

            focus.recommendedAccentUnit?.let { unitNum ->
                OutlinedButton(
                    onClick = {
                        onStartAccentUnit(unitNum)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (hasAccentPack) {
                            "同じ文法（Unit $unitNum）の UK/AU 類題で鍛える"
                        } else {
                            "同じ文法（Unit $unitNum）の UK/AU 類題プレビュー"
                        },
                    )
                }
            }
        }
    }
}
