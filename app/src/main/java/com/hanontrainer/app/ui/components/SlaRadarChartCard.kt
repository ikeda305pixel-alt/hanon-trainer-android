package com.hanontrainer.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanontrainer.app.domain.diagnostic.SlaAxisScore
import com.hanontrainer.app.domain.diagnostic.SlaEstimateReport
import com.hanontrainer.app.domain.diagnostic.SlaRank
import com.hanontrainer.app.ui.theme.AmberFair
import com.hanontrainer.app.ui.theme.EmeraldGood
import com.hanontrainer.app.ui.theme.IndigoLight
import com.hanontrainer.app.ui.theme.RosePoor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val RadarCyan = Color(0xFF22D3EE)
private val RadarPurple = Color(0xFFA78BFA)

@Composable
fun SlaRadarChartCard(
    estimate: SlaEstimateReport,
    modifier: Modifier = Modifier,
) {
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
    val labelColor = MaterialTheme.colorScheme.onSurface
    val subLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        Icons.Rounded.Radar,
                        contentDescription = null,
                        tint = RadarCyan,
                    )
                    Column {
                        Text(
                            text = "英語 OS 5大パラメーター",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "SLA理論（CAF・処理可能性・自動化）",
                            style = MaterialTheme.typography.labelSmall,
                            color = subLabelColor,
                        )
                    }
                }
                val overallColor = rankColor(estimate.overallRank)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = overallColor.copy(alpha = 0.18f),
                ) {
                    Text(
                        text = "総合 ${estimate.compositeScore} [${estimate.overallRank.label}]",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = overallColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // 五角形レーダーチャート（Compose Canvas のみ・外部ライブラリ不使用）
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp),
            ) {
                val centerX = size.width / 2f
                val centerY = size.height / 2f + 4.dp.toPx()
                val radius = min(size.width, size.height) * 0.30f
                val axisCount = estimate.axes.size.coerceAtLeast(5)
                val stepAngle = (2.0 * PI) / axisCount

                fun pointAt(index: Int, ratio: Float): Offset {
                    val angle = -PI / 2.0 + index * stepAngle
                    val r = radius * ratio
                    return Offset(
                        x = centerX + (r * cos(angle)).toFloat(),
                        y = centerY + (r * sin(angle)).toFloat(),
                    )
                }

                // 5段階の同心五角形グリッド
                for (level in 1..5) {
                    val ratio = level / 5f
                    val path = Path().apply {
                        val first = pointAt(0, ratio)
                        moveTo(first.x, first.y)
                        for (i in 1 until axisCount) {
                            val pt = pointAt(i, ratio)
                            lineTo(pt.x, pt.y)
                        }
                        close()
                    }
                    drawPath(
                        path = path,
                        color = gridColor,
                        style = Stroke(width = if (level == 5) 1.5.dp.toPx() else 1.dp.toPx()),
                    )
                }

                // 放射軸線
                val center = Offset(centerX, centerY)
                for (i in 0 until axisCount) {
                    drawLine(
                        color = gridColor,
                        start = center,
                        end = pointAt(i, 1f),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                // データポリゴン
                val dataPoints = estimate.axes.mapIndexed { idx, axis ->
                    pointAt(idx, (axis.score / 100f).coerceIn(0.04f, 1f))
                }
                val dataPath = Path().apply {
                    val first = dataPoints.first()
                    moveTo(first.x, first.y)
                    for (i in 1 until dataPoints.size) {
                        lineTo(dataPoints[i].x, dataPoints[i].y)
                    }
                    close()
                }
                drawPath(
                    path = dataPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            RadarCyan.copy(alpha = 0.36f),
                            RadarPurple.copy(alpha = 0.34f),
                        ),
                        start = Offset(centerX - radius, centerY - radius),
                        end = Offset(centerX + radius, centerY + radius),
                    ),
                )
                drawPath(
                    path = dataPath,
                    brush = Brush.linearGradient(
                        colors = listOf(RadarCyan, RadarPurple),
                        start = Offset(centerX - radius, centerY - radius),
                        end = Offset(centerX + radius, centerY + radius),
                    ),
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // 頂点ドット & 外側軸ラベル（画面内に厳密クランプして見切れ防止）
                val labelRadius = radius + 24.dp.toPx()
                val titleStyle = TextStyle(
                    color = labelColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                val scoreStyle = TextStyle(
                    color = RadarCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )

                estimate.axes.forEachIndexed { idx, axis ->
                    val pt = dataPoints[idx]
                    val dotColor = rankColor(axis.rank)
                    drawCircle(
                        color = dotColor.copy(alpha = 0.28f),
                        radius = 7.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = dotColor,
                        radius = 4.dp.toPx(),
                        center = pt,
                    )

                    val angle = -PI / 2.0 + idx * stepAngle
                    val lx = centerX + (labelRadius * cos(angle)).toFloat()
                    val ly = centerY + (labelRadius * sin(angle)).toFloat()

                    val labelLayout = textMeasurer.measure(
                        text = axis.id.shortRadarLabel,
                        style = titleStyle,
                    )
                    val scoreLayout = textMeasurer.measure(
                        text = "${axis.score} [${axis.rank.label}]",
                        style = scoreStyle.copy(color = dotColor),
                    )
                    val blockW = maxOf(labelLayout.size.width, scoreLayout.size.width).toFloat()
                    val blockH = (labelLayout.size.height + scoreLayout.size.height).toFloat()
                    val blockLeft = (lx - blockW / 2f).coerceIn(4f, (size.width - blockW - 4f).coerceAtLeast(4f))
                    val blockTop = (ly - blockH / 2f).coerceIn(4f, (size.height - blockH - 4f).coerceAtLeast(4f))

                    drawText(
                        textLayoutResult = labelLayout,
                        topLeft = Offset(
                            x = blockLeft + (blockW - labelLayout.size.width) / 2f,
                            y = blockTop,
                        ),
                    )
                    drawText(
                        textLayoutResult = scoreLayout,
                        topLeft = Offset(
                            x = blockLeft + (blockW - scoreLayout.size.width) / 2f,
                            y = blockTop + labelLayout.size.height,
                        ),
                    )
                }
            }

            // 5軸スコアバー一覧
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                estimate.axes.forEach { axis ->
                    SlaAxisBarRow(axis = axis)
                }
            }

            HorizontalDivider()

            // 仮想 CEFR / TOEIC L&R / Speaking レンジバッジ
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VirtualRangeBadge(
                    label = "仮想 CEFR",
                    value = estimate.cefrRange,
                    accent = RadarCyan,
                    modifier = Modifier.weight(1f),
                )
                VirtualRangeBadge(
                    label = "仮想 TOEIC L&R",
                    value = estimate.toeicLrRangeLabel,
                    accent = RadarPurple,
                    modifier = Modifier.weight(1f),
                )
                VirtualRangeBadge(
                    label = "仮想 Speaking",
                    value = estimate.toeicSpeakingRangeLabel,
                    accent = EmeraldGood,
                    modifier = Modifier.weight(1f),
                )
            }

            // ネクストターゲット1行
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = RadarCyan.copy(alpha = 0.11f),
            ) {
                Text(
                    text = "Next: ${estimate.nextTargetText}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }

            // 誠実な注記
            Text(
                text = estimate.disclaimerText,
                style = MaterialTheme.typography.labelSmall,
                color = subLabelColor,
            )
        }
    }
}

@Composable
private fun SlaAxisBarRow(axis: SlaAxisScore) {
    val barColor = rankColor(axis.rank)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "${axis.id.jaLabel} (${axis.id.enSubtitle})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!axis.measured) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = "推定",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            Text(
                text = "${axis.score}点 [${axis.rank.label}]",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = barColor,
            )
        }
        LinearProgressIndicator(
            progress = { (axis.score / 100f).coerceIn(0f, 1f) },
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
    }
}

@Composable
private fun VirtualRangeBadge(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.12f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun rankColor(rank: SlaRank): Color = when (rank) {
    SlaRank.S -> EmeraldGood
    SlaRank.A -> RadarCyan
    SlaRank.B -> IndigoLight
    SlaRank.C -> AmberFair
    SlaRank.D -> RosePoor
}
