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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanontrainer.app.domain.diagnostics.LinguisticExplanation
import com.hanontrainer.app.domain.diagnostics.LinguisticKnowledgeBase
import com.hanontrainer.app.domain.diagnostics.WeaknessSummary
import com.hanontrainer.app.domain.model.LinguisticTag
import com.hanontrainer.app.ui.components.LinguisticDiagramCard

private enum class WeaknessTab(val label: String) {
    TOP3("あなたの弱点 TOP3"),
    ALL_GUIDE("全16パターン図解事典"),
}

@Composable
fun WeaknessScreen(
    topWeaknesses: List<WeaknessSummary>,
    hasAudio: Boolean,
    onStartTagTraining: (LinguisticTag) -> Unit,
) {
    var selectedTab by remember { mutableStateOf(WeaknessTab.TOP3) }
    val allGuides = remember { LinguisticKnowledgeBase.allExplanations() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "言語理論ベース弱点診断 & 図解",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeaknessTab.entries.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.label) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (selectedTab == WeaknessTab.TOP3) {
            Text(
                text = "ドリル評価（△/×）・詰まり回数・つまずきピン（📍）から、Unit 横断で根本弱点 TOP3 を自動診断します。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (topWeaknesses.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Psychology,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "まだ診断データがありません",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "プレーヤーで △ / × や +1詰まり、📍ピン を記録すると、ここに根本弱点 TOP3 と図解が表示されます。今すぐ見たい場合は上の「全16パターン図解事典」をご覧ください。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                topWeaknesses.forEachIndexed { index, summary ->
                    val explanation = remember(summary.tag) {
                        LinguisticKnowledgeBase.explanationFor(summary.tag)
                    }
                    DiagramExplanationCard(
                        badgeText = "TOP ${index + 1}・${summary.tag.domain.label}",
                        scoreText = "スコア ${"%.1f".format(summary.score)}",
                        explanation = explanation,
                        evidenceText = "根拠: ×${summary.poorCount} / △${summary.fairCount} / 詰まり${summary.stumbleTotal} / 📍${summary.pinTotal}\n影響Unit: ${summary.affectedUnits.joinToString(", ") { "Unit $it" }}",
                        hasAudio = hasAudio,
                        onStartTagTraining = { onStartTagTraining(summary.tag) },
                    )
                }
            }
        } else {
            Text(
                text = "統語・時制/相・準動詞・音声の4領域・全16パターンをベクター図解で確認できます。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            allGuides.forEach { explanation ->
                DiagramExplanationCard(
                    badgeText = explanation.tag.domain.label,
                    scoreText = null,
                    explanation = explanation,
                    evidenceText = null,
                    hasAudio = hasAudio,
                    onStartTagTraining = { onStartTagTraining(explanation.tag) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DiagramExplanationCard(
    badgeText: String,
    scoreText: String?,
    explanation: LinguisticExplanation,
    evidenceText: String?,
    hasAudio: Boolean,
    onStartTagTraining: () -> Unit,
) {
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (scoreText != null) {
                    Text(
                        text = scoreText,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Text(
                text = explanation.tag.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // Compose Canvas 4種ベクター図解
            LinguisticDiagramCard(explanation = explanation)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "なぜ口が止まるのか",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = explanation.whyYouStumble,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "突破のコツ",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = explanation.breakthroughTip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (evidenceText != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = evidenceText,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Button(
                onClick = onStartTagTraining,
                enabled = hasAudio,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("「${explanation.tag.title}」を集中特訓する")
            }
        }
    }
}
