package com.hanontrainer.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanontrainer.app.domain.diagnostics.CognitiveVisualMode
import com.hanontrainer.app.domain.diagnostics.DiagramSpec
import com.hanontrainer.app.domain.diagnostics.LinguisticExplanation
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun LinguisticDiagramCard(
    explanation: LinguisticExplanation,
    modifier: Modifier = Modifier,
) {
    val bgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceColor = MaterialTheme.colorScheme.surface
    val textMeasurer = rememberTextMeasurer()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (val spec = explanation.diagram) {
                is DiagramSpec.MovementDiagramSpec -> MovementArrowDiagram(
                    spec = spec,
                    textMeasurer = textMeasurer,
                    primary = primary,
                    secondary = secondary,
                    onSurface = onSurface,
                    muted = muted,
                    surfaceColor = surfaceColor,
                )
                is DiagramSpec.TimelineDiagramSpec -> TimelineDiagram(
                    spec = spec,
                    textMeasurer = textMeasurer,
                    primary = primary,
                    secondary = secondary,
                    onSurface = onSurface,
                    muted = muted,
                )
                is DiagramSpec.CognitiveImageDiagramSpec -> CognitiveImageDiagram(
                    spec = spec,
                    textMeasurer = textMeasurer,
                    primary = primary,
                    secondary = secondary,
                    onSurface = onSurface,
                    muted = muted,
                    surfaceColor = surfaceColor,
                )
                is DiagramSpec.SlotStructureDiagramSpec -> SlotStructureDiagram(
                    spec = spec,
                    textMeasurer = textMeasurer,
                    primary = primary,
                    secondary = secondary,
                    onSurface = onSurface,
                    muted = muted,
                    surfaceColor = surfaceColor,
                )
            }
        }
    }
}

@Composable
private fun MovementArrowDiagram(
    spec: DiagramSpec.MovementDiagramSpec,
    textMeasurer: TextMeasurer,
    primary: Color,
    secondary: Color,
    onSurface: Color,
    muted: Color,
    surfaceColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "語順・移動図｜${spec.focusBadge}",
            style = MaterialTheme.typography.labelSmall,
            color = primary,
            fontWeight = FontWeight.Bold,
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
        ) {
            val topY = 22f
            val boxH = 54f
            val bottomY = size.height - boxH - 18f
            val count = maxOf(spec.beforeSlots.size, spec.afterSlots.size, 1)
            val gap = 12f
            val slotW = (size.width - gap * (count - 1)) / count

            fun drawSlotRow(slots: List<String>, y: Float, highlightIdx: Int, accent: Color) {
                slots.forEachIndexed { idx, label ->
                    val x = idx * (slotW + gap)
                    val isHi = idx == highlightIdx
                    drawRoundRect(
                        color = if (isHi) accent.copy(alpha = 0.22f) else surfaceColor,
                        topLeft = Offset(x, y),
                        size = Size(slotW, boxH),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                    drawRoundRect(
                        color = if (isHi) accent else muted.copy(alpha = 0.35f),
                        topLeft = Offset(x, y),
                        size = Size(slotW, boxH),
                        cornerRadius = CornerRadius(12f, 12f),
                        style = Stroke(width = if (isHi) 3.5f else 2f),
                    )
                    drawCenteredText(
                        textMeasurer = textMeasurer,
                        text = label,
                        center = Offset(x + slotW / 2f, y + boxH / 2f),
                        style = TextStyle(
                            color = if (isHi) accent else onSurface,
                            fontSize = 12.sp,
                            fontWeight = if (isHi) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                }
            }

            drawSlotRow(spec.beforeSlots, topY, spec.moveFromIndex, secondary)
            drawSlotRow(spec.afterSlots, bottomY, spec.moveToIndex, primary)

            val fromX = spec.moveFromIndex * (slotW + gap) + slotW / 2f
            val toX = spec.moveToIndex * (slotW + gap) + slotW / 2f
            val start = Offset(fromX, topY + boxH + 4f)
            val end = Offset(toX, bottomY - 6f)
            val midY = (start.y + end.y) / 2f

            val path = Path().apply {
                moveTo(start.x, start.y)
                cubicTo(start.x, midY, end.x, midY, end.x, end.y)
            }
            drawPath(
                path = path,
                color = secondary,
                style = Stroke(width = 4.5f, cap = StrokeCap.Round),
            )
            // Arrow head
            drawLine(secondary, end, Offset(end.x - 12f, end.y - 16f), strokeWidth = 4.5f, cap = StrokeCap.Round)
            drawLine(secondary, end, Offset(end.x + 12f, end.y - 16f), strokeWidth = 4.5f, cap = StrokeCap.Round)

            // Label pill at center
            val labelText = spec.arrowLabel
            val measured = textMeasurer.measure(
                text = labelText,
                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = onSurface),
            )
            val lx = ((start.x + end.x) / 2f).coerceIn(
                measured.size.width / 2f + 8f,
                (size.width - measured.size.width / 2f - 8f).coerceAtLeast(measured.size.width / 2f + 8f),
            )
            drawRoundRect(
                color = surfaceColor.copy(alpha = 0.94f),
                topLeft = Offset(lx - measured.size.width / 2f - 10f, midY - measured.size.height / 2f - 4f),
                size = Size(measured.size.width + 20f, measured.size.height + 8f),
                cornerRadius = CornerRadius(8f, 8f),
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(lx - measured.size.width / 2f, midY - measured.size.height / 2f),
            )
        }
    }
}

@Composable
private fun TimelineDiagram(
    spec: DiagramSpec.TimelineDiagramSpec,
    textMeasurer: TextMeasurer,
    primary: Color,
    secondary: Color,
    onSurface: Color,
    muted: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "時間軸イメージ図",
            style = MaterialTheme.typography.labelSmall,
            color = primary,
            fontWeight = FontWeight.Bold,
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp),
        ) {
            val padX = 24f
            val usableW = size.width - padX * 2f
            val axisY = size.height * 0.56f
            val nowX = padX + usableW * 0.5f

            // Baseline axis
            drawLine(
                color = muted.copy(alpha = 0.65f),
                start = Offset(padX, axisY),
                end = Offset(size.width - padX, axisY),
                strokeWidth = 3.5f,
                cap = StrokeCap.Round,
            )
            // Arrow tip on right
            drawLine(muted.copy(alpha = 0.65f), Offset(size.width - padX, axisY), Offset(size.width - padX - 14f, axisY - 9f), strokeWidth = 3.5f)
            drawLine(muted.copy(alpha = 0.65f), Offset(size.width - padX, axisY), Offset(size.width - padX - 14f, axisY + 9f), strokeWidth = 3.5f)

            // NOW vertical tick
            drawLine(
                color = primary,
                start = Offset(nowX, axisY - 46f),
                end = Offset(nowX, axisY + 24f),
                strokeWidth = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
            )

            // Span or progressive wave
            val sX = padX + usableW * spec.spanStart.coerceIn(0f, 1f)
            val eX = padX + usableW * spec.spanEnd.coerceIn(0f, 1f)
            val spanColor = secondary
            if (spec.isProgressiveWave) {
                val wave = Path()
                val steps = 48
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = sX + (eX - sX) * t
                    val y = axisY - 22f + sin(t * 5.0 * PI).toFloat() * 11f
                    if (i == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
                }
                drawPath(wave, color = spanColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
            } else {
                drawRoundRect(
                    color = spanColor.copy(alpha = 0.3f),
                    topLeft = Offset(sX, axisY - 28f),
                    size = Size((eX - sX).coerceAtLeast(10f), 20f),
                    cornerRadius = CornerRadius(10f, 10f),
                )
                drawLine(spanColor, Offset(sX, axisY - 18f), Offset(eX, axisY - 18f), strokeWidth = 5f, cap = StrokeCap.Round)
            }
            // Start dot & end arrow
            drawCircle(color = spanColor, radius = 7f, center = Offset(sX, axisY - 18f))

            spec.focusPoint?.let { fp ->
                val fx = padX + usableW * fp.coerceIn(0f, 1f)
                drawCircle(color = primary, radius = 12f, center = Offset(fx, axisY))
                drawCircle(color = Color.White, radius = 5f, center = Offset(fx, axisY))
            }

            // Labels
            drawCenteredText(
                textMeasurer, spec.pastLabel, Offset(padX + usableW * 0.16f, axisY + 38f),
                TextStyle(color = muted, fontSize = 10.sp, fontWeight = FontWeight.Medium),
            )
            drawCenteredText(
                textMeasurer, spec.nowLabel, Offset(nowX, axisY + 38f),
                TextStyle(color = primary, fontSize = 10.sp, fontWeight = FontWeight.Bold),
            )
            drawCenteredText(
                textMeasurer, spec.futureLabel, Offset(padX + usableW * 0.84f, axisY + 38f),
                TextStyle(color = muted, fontSize = 10.sp, fontWeight = FontWeight.Medium),
            )
        }
        Text(text = spec.caption, style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

@Composable
private fun CognitiveImageDiagram(
    spec: DiagramSpec.CognitiveImageDiagramSpec,
    textMeasurer: TextMeasurer,
    primary: Color,
    secondary: Color,
    onSurface: Color,
    muted: Color,
    surfaceColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "認知イメージ図",
            style = MaterialTheme.typography.labelSmall,
            color = primary,
            fontWeight = FontWeight.Bold,
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp),
        ) {
            val midGap = 36f
            val cardW = (size.width - midGap) / 2f
            val cardH = size.height - 8f

            // Left card
            drawRoundRect(
                color = surfaceColor,
                topLeft = Offset(0f, 4f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(14f, 14f),
            )
            drawRoundRect(
                color = primary.copy(alpha = 0.6f),
                topLeft = Offset(0f, 4f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 2.5f),
            )

            // Right card
            val rightX = cardW + midGap
            drawRoundRect(
                color = surfaceColor,
                topLeft = Offset(rightX, 4f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(14f, 14f),
            )
            drawRoundRect(
                color = secondary.copy(alpha = 0.7f),
                topLeft = Offset(rightX, 4f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 2.5f),
            )

            // Center visual connector
            val cy = 4f + cardH / 2f
            val cLeft = cardW + 4f
            val cRight = rightX - 4f
            when (spec.mode) {
                CognitiveVisualMode.VECTOR_VS_CYCLE -> {
                    drawCenteredText(textMeasurer, "vs", Offset((cLeft + cRight) / 2f, cy), TextStyle(color = muted, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                }
                CognitiveVisualMode.ACTIVE_VS_PASSIVE -> {
                    drawLine(primary, Offset(cLeft, cy - 10f), Offset(cRight, cy - 10f), strokeWidth = 3.5f)
                    drawLine(secondary, Offset(cRight, cy + 10f), Offset(cLeft, cy + 10f), strokeWidth = 3.5f)
                }
                CognitiveVisualMode.CLAUSE_COMPRESSION -> {
                    drawLine(secondary, Offset(cLeft, cy), Offset(cRight, cy), strokeWidth = 4.5f, cap = StrokeCap.Round)
                    drawLine(secondary, Offset(cRight, cy), Offset(cRight - 10f, cy - 8f), strokeWidth = 4f, cap = StrokeCap.Round)
                    drawLine(secondary, Offset(cRight, cy), Offset(cRight - 10f, cy + 8f), strokeWidth = 4f, cap = StrokeCap.Round)
                }
            }

            // Left content
            drawCenteredText(
                textMeasurer, spec.leftTitle, Offset(cardW / 2f, 30f),
                TextStyle(color = primary, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
            drawCenteredText(
                textMeasurer, spec.leftSymbol, Offset(cardW / 2f, 66f),
                TextStyle(color = onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            )
            drawCenteredText(
                textMeasurer, spec.leftCaption, Offset(cardW / 2f, 100f),
                TextStyle(color = muted, fontSize = 10.sp),
            )

            // Right content
            drawCenteredText(
                textMeasurer, spec.rightTitle, Offset(rightX + cardW / 2f, 30f),
                TextStyle(color = secondary, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
            drawCenteredText(
                textMeasurer, spec.rightSymbol, Offset(rightX + cardW / 2f, 66f),
                TextStyle(color = onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            )
            drawCenteredText(
                textMeasurer, spec.rightCaption, Offset(rightX + cardW / 2f, 100f),
                TextStyle(color = muted, fontSize = 10.sp),
            )
        }
        Text(text = spec.bridgeNote, style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

@Composable
private fun SlotStructureDiagram(
    spec: DiagramSpec.SlotStructureDiagramSpec,
    textMeasurer: TextMeasurer,
    primary: Color,
    secondary: Color,
    onSurface: Color,
    muted: Color,
    surfaceColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "文型スロット＆連結図",
            style = MaterialTheme.typography.labelSmall,
            color = primary,
            fontWeight = FontWeight.Bold,
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp),
        ) {
            val count = spec.slots.size.coerceAtLeast(1)
            val gap = 10f
            val slotW = (size.width - gap * (count - 1)) / count
            val boxY = 38f
            val boxH = 62f

            // Link arcs above boxes
            spec.linkArcs.forEach { (fromIdx, toIdx) ->
                if (fromIdx in spec.slots.indices && toIdx in spec.slots.indices) {
                    val x1 = fromIdx * (slotW + gap) + slotW / 2f
                    val x2 = toIdx * (slotW + gap) + slotW / 2f
                    val midX = (x1 + x2) / 2f
                    val arcHeight = if (kotlin.math.abs(toIdx - fromIdx) > 1) 34f else 22f
                    val path = Path().apply {
                        moveTo(x1, boxY - 2f)
                        quadraticTo(midX, boxY - arcHeight, x2, boxY - 2f)
                    }
                    drawPath(path, color = secondary, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
                    drawCircle(color = secondary, radius = 4.5f, center = Offset(x2, boxY - 2f))
                }
            }

            spec.slots.forEachIndexed { idx, slot ->
                val x = idx * (slotW + gap)
                val accent = if (slot.emphasized) primary else muted
                drawRoundRect(
                    color = if (slot.emphasized) primary.copy(alpha = 0.16f) else surfaceColor,
                    topLeft = Offset(x, boxY),
                    size = Size(slotW, boxH),
                    cornerRadius = CornerRadius(12f, 12f),
                )
                drawRoundRect(
                    color = accent.copy(alpha = if (slot.emphasized) 0.9f else 0.4f),
                    topLeft = Offset(x, boxY),
                    size = Size(slotW, boxH),
                    cornerRadius = CornerRadius(12f, 12f),
                    style = Stroke(width = if (slot.emphasized) 3f else 2f),
                )
                drawCenteredText(
                    textMeasurer, slot.label, Offset(x + slotW / 2f, boxY + 22f),
                    TextStyle(color = if (slot.emphasized) primary else onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                )
                drawCenteredText(
                    textMeasurer, slot.role, Offset(x + slotW / 2f, boxY + 46f),
                    TextStyle(color = muted, fontSize = 9.sp),
                )
            }
        }
        Text(text = spec.caption, style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

private fun DrawScope.drawCenteredText(
    textMeasurer: TextMeasurer,
    text: String,
    center: Offset,
    style: TextStyle,
) {
    val result = textMeasurer.measure(text = text, style = style, maxLines = 1)
    drawText(
        textLayoutResult = result,
        topLeft = Offset(
            x = (center.x - result.size.width / 2f).coerceAtLeast(0f),
            y = (center.y - result.size.height / 2f).coerceAtLeast(0f),
        ),
    )
}
