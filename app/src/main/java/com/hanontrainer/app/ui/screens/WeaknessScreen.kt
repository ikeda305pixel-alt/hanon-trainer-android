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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanontrainer.app.domain.diagnostics.AttentionFocus
import com.hanontrainer.app.domain.diagnostics.LinguisticExplanation
import com.hanontrainer.app.domain.diagnostics.LinguisticKnowledgeBase
import com.hanontrainer.app.domain.diagnostics.UnitMasteryOverview
import com.hanontrainer.app.domain.diagnostics.WeaknessSummary
import com.hanontrainer.app.domain.model.GrammarTier
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.LinguisticTag
import com.hanontrainer.app.domain.model.MasteryStatus
import com.hanontrainer.app.domain.srs.SrsMasteryEngine
import com.hanontrainer.app.domain.srs.UnitMastery
import com.hanontrainer.app.ui.components.AttentionFocusCard
import com.hanontrainer.app.ui.components.LinguisticDiagramCard
import com.hanontrainer.app.ui.theme.AmberAccent
import com.hanontrainer.app.ui.theme.AmberFair
import com.hanontrainer.app.ui.theme.EmeraldGood
import com.hanontrainer.app.ui.theme.RosePoor

private enum class WeaknessTab(val label: String) {
    TIER_SRS("Tier攻略&SRS"),
    TOP3("弱点TOP3"),
    ALL_GUIDE("全16図解"),
}

@Composable
fun WeaknessScreen(
    attentionFocus: AttentionFocus?,
    topWeaknesses: List<WeaknessSummary>,
    tierOverview: List<UnitMasteryOverview>,
    focusTargets: List<UnitMasteryOverview>,
    dueSrsReviews: List<UnitMastery>,
    hasAudio: Boolean,
    hasAccentPack: Boolean,
    hasAnyAccentAudio: Boolean,
    onOpenAttentionDetail: () -> Unit,
    onStartTagTraining: (LinguisticTag) -> Unit,
    onStartAccentUnit: (Int) -> Unit,
    onStartDiagnosticTest: () -> Unit,
    onStartSrsReview: () -> Unit,
    onStartWeaknessMixPractice: () -> Unit,
    onStartWeaknessMixAudio: () -> Unit,
) {
    var selectedTab by remember { mutableStateOf(WeaknessTab.TIER_SRS) }
    val allGuides = remember { LinguisticKnowledgeBase.allExplanations() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "弱点診断・Tier攻略・SRS復習",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )

        if (attentionFocus != null && selectedTab != WeaknessTab.TIER_SRS) {
            AttentionFocusCard(
                focus = attentionFocus,
                onClick = onOpenAttentionDetail,
                onOpenGuide = { selectedTab = WeaknessTab.ALL_GUIDE },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WeaknessTab.entries.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        when (selectedTab) {
            WeaknessTab.TIER_SRS -> {
                TierSrsSection(
                    tierOverview = tierOverview,
                    focusTargets = focusTargets,
                    dueSrsReviews = dueSrsReviews,
                    hasAnyAccentAudio = hasAnyAccentAudio,
                    onStartDiagnosticTest = onStartDiagnosticTest,
                    onStartSrsReview = onStartSrsReview,
                    onStartWeaknessMixPractice = onStartWeaknessMixPractice,
                    onStartWeaknessMixAudio = onStartWeaknessMixAudio,
                )
            }

            WeaknessTab.TOP3 -> {
                Text(
                    text = "ドリル評価（△/×）・詰まり回数・📍ピン・直近度から、Unit 横断で根本弱点 TOP3 を自動診断します。",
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
                                text = "プレーヤーで △ / × や +1詰まり、📍ピン を記録すると、ここに根本弱点 TOP3 と図解が表示されます。今すぐ見たい場合は上の「全16図解」をご覧ください。",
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
                        val accentUnit = summary.affectedUnits.firstOrNull { it in 1..19 }
                        DiagramExplanationCard(
                            badgeText = "TOP ${index + 1}・${summary.tag.domain.label}",
                            scoreText = "スコア ${"%.1f".format(summary.score)}",
                            explanation = explanation,
                            evidenceText = "根拠: ×${summary.poorCount} / △${summary.fairCount} / 詰まり${summary.stumbleTotal} / 📍${summary.pinTotal}\n影響Unit: ${summary.affectedUnits.joinToString(", ") { "Unit $it" }}",
                            hasAudio = hasAudio,
                            hasAccentPack = hasAccentPack,
                            accentUnitNumber = accentUnit,
                            onStartTagTraining = { onStartTagTraining(summary.tag) },
                            onStartAccentUnit = { u -> onStartAccentUnit(u) },
                        )
                    }
                }
            }

            WeaknessTab.ALL_GUIDE -> {
                Text(
                    text = "統語・時制/相・準動詞・音声の4領域・全16パターンを理論メカニズム＆ベクター図解で確認できます。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                allGuides.forEach { explanation ->
                    val accentUnit = remember(explanation.tag) {
                        HanonCatalog.drills.firstOrNull {
                            it.unitNumber in 1..19 && explanation.tag in it.tags
                        }?.unitNumber
                    }
                    DiagramExplanationCard(
                        badgeText = explanation.tag.domain.label,
                        scoreText = null,
                        explanation = explanation,
                        evidenceText = null,
                        hasAudio = hasAudio,
                        hasAccentPack = hasAccentPack,
                        accentUnitNumber = accentUnit,
                        onStartTagTraining = { onStartTagTraining(explanation.tag) },
                        onStartAccentUnit = { u -> onStartAccentUnit(u) },
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun TierSrsSection(
    tierOverview: List<UnitMasteryOverview>,
    focusTargets: List<UnitMasteryOverview>,
    dueSrsReviews: List<UnitMastery>,
    hasAnyAccentAudio: Boolean,
    onStartDiagnosticTest: () -> Unit,
    onStartSrsReview: () -> Unit,
    onStartWeaknessMixPractice: () -> Unit,
    onStartWeaknessMixAudio: () -> Unit,
) {
    val graduatedCount = tierOverview.count { it.isGraduatedAndFresh }
    val totalUnits = tierOverview.size

    // 診断テスト & SRS抜き打ち復習カード
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        text = "初回診断テスト（全$totalUnits Unit）",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = "自動化済 $graduatedCount/$totalUnits",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                text = "2秒以内＆一致率90%以上のUnitはスキップし、遅延/未定着を最下位Tierから優先ロックオンします（Whisper＋VAD判定／手動修正可）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
            Button(
                onClick = onStartDiagnosticTest,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("診断テストを開始（一発勝負）", fontWeight = FontWeight.Bold)
            }
            if (dueSrsReviews.isNotEmpty()) {
                Button(
                    onClick = onStartSrsReview,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberAccent),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("SRS抜き打ち復習（期限到来 ${dueSrsReviews.size} Unit）", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // 最下位階層ロックオン（3〜4 Unit）＆交互練習（Interleaving）
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(
                    text = "集中ターゲット（最下位階層ロックオン ${focusTargets.size} Unit）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (focusTargets.isEmpty()) {
                Text(
                    text = "全Unitが自動化＆SRS待機中です。素晴らしい定着度です！",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldGood,
                )
            } else {
                focusTargets.forEach { overview ->
                    val statusColor = when {
                        overview.isDueForSrsReview -> AmberAccent
                        overview.effectiveStatus == MasteryStatus.UNMASTERED -> RosePoor
                        overview.effectiveStatus == MasteryStatus.PROCEDURAL -> AmberFair
                        overview.effectiveStatus == MasteryStatus.AUTOMATED -> EmeraldGood
                        else -> MaterialTheme.colorScheme.outline
                    }
                    val statusLabel = when {
                        overview.isDueForSrsReview -> "SRS期限"
                        overview.effectiveStatus != null -> overview.effectiveStatus!!.shortLabel
                        else -> "未診断"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "T${overview.unit.grammarTier}・U${overview.unit.unitNumber} ${overview.unit.title}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusColor.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = statusLabel,
                                color = statusColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Button(
                    onClick = onStartWeaknessMixPractice,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("弱点ミックス練習（ランダム交互）", fontWeight = FontWeight.Bold)
                }
                if (hasAnyAccentAudio) {
                    OutlinedButton(
                        onClick = onStartWeaknessMixAudio,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("弱点ターゲットをUK/AU音声で交互ループ")
                    }
                }
            }
        }
    }

    // Tier 1〜4 昇順マップ
    val groupedByTier = tierOverview.groupBy { it.unit.grammarTier }
    val nowMs = System.currentTimeMillis()
    GrammarTier.entries.forEach { tier ->
        val unitsInTier = groupedByTier[tier.level].orEmpty()
        if (unitsInTier.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val doneInTier = unitsInTier.count { it.isGraduatedAndFresh }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tier.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "卒業 $doneInTier/${unitsInTier.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = tier.summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider()
                    unitsInTier.forEach { overview ->
                        val m = overview.mastery
                        val badgeColor = when {
                            overview.isDueForSrsReview -> AmberAccent
                            m == null -> MaterialTheme.colorScheme.outline
                            m.status == MasteryStatus.AUTOMATED -> EmeraldGood
                            m.status == MasteryStatus.PROCEDURAL -> AmberFair
                            else -> RosePoor
                        }
                        val metaText = when {
                            m == null -> "未診断"
                            overview.isDueForSrsReview -> "SRS復習待ち"
                            SrsMasteryEngine.isGraduated(m) -> {
                                val daysLeft = ((m.nextReviewAtEpochMs - nowMs) / SrsMasteryEngine.MILLIS_PER_DAY)
                                    .coerceAtLeast(0L)
                                "SRS${m.srsStage} (${SrsMasteryEngine.intervalDaysForStage(m.srsStage)}日 / 残${daysLeft}日)"
                            }
                            else -> {
                                val lat = if (m.avgLatencyMs > 0L) " ${m.avgLatencyMs}ms" else ""
                                "${m.status.shortLabel}$lat (${m.consecutivePassCount}/2)"
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "U${overview.unit.unitNumber} ${overview.unit.title}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = metaText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagramExplanationCard(
    badgeText: String,
    scoreText: String?,
    explanation: LinguisticExplanation,
    evidenceText: String?,
    hasAudio: Boolean,
    hasAccentPack: Boolean,
    accentUnitNumber: Int?,
    onStartTagTraining: () -> Unit,
    onStartAccentUnit: (Int) -> Unit,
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

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "言語理論メカニズム",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = explanation.theoreticalMechanism,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "発声時の意識チェック",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
                explanation.attentionChecklist.forEach { item ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(14.dp),
                        )
                        Text(text = item, style = MaterialTheme.typography.bodySmall)
                    }
                }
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

            if (accentUnitNumber != null) {
                OutlinedButton(
                    onClick = { onStartAccentUnit(accentUnitNumber) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (hasAccentPack) {
                            "同じ文法（Unit $accentUnitNumber）の UK/AU 類題へ"
                        } else {
                            "同じ文法（Unit $accentUnitNumber）の UK/AU プレビュー"
                        },
                    )
                }
            }
        }
    }
}
