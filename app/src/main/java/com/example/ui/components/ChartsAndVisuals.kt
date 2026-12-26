package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CenterComparison
import com.example.domain.DailyTrendPoint
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SlateTertiary
import java.util.Locale
import kotlin.math.max

@Composable
fun InteractiveProductionBarChart(
    title: String,
    points: List<DailyTrendPoint>,
    modifier: Modifier = Modifier
) {
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }
    val selected = points.getOrNull(selectedIdx)
    val maxVal = max(10.0, points.maxOfOrNull { it.totalLiters } ?: 10.0)
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (selected != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${selected.dayLabel}: ${String.format(Locale.US, "%.1f", selected.totalLiters)} L (${selected.batchCount})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                points.forEachIndexed { idx, point ->
                    val ratio = (point.totalLiters / maxVal).toFloat().coerceIn(0.05f, 1f)
                    val isSelected = idx == selectedIdx
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedIdx = idx }
                            .padding(vertical = 4.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(trackColor.copy(alpha = 0.55f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((106f * ratio).dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) secondaryColor else primaryColor)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = point.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QualityTrendLineChart(
    title: String,
    points: List<DailyTrendPoint>,
    modifier: Modifier = Modifier
) {
    val fatColor = AmberSecondary
    val snfColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendDot("Fat %", fatColor)
                    LegendDot("SNF %", snfColor)
                }
            }
            Spacer(Modifier.height(14.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            ) {
                val padH = 16.dp.toPx()
                val padV = 12.dp.toPx()
                val chartW = (size.width - padH * 2).coerceAtLeast(1f)
                val chartH = (size.height - padV * 2).coerceAtLeast(1f)

                // Horizontal grid lines
                for (i in 0..3) {
                    val y = padV + chartH * (i / 3f)
                    drawLine(gridColor, Offset(padH, y), Offset(padH + chartW, y), strokeWidth = 1.dp.toPx())
                }

                if (points.size >= 2) {
                    val stepX = chartW / (points.size - 1)
                    val fatPath = Path()
                    val snfPath = Path()
                    var fatStarted = false
                    var snfStarted = false

                    points.forEachIndexed { i, p ->
                        val x = padH + i * stepX
                        if (p.avgFat > 0.0) {
                            val normFat = ((p.avgFat - 2.0) / 4.5).toFloat().coerceIn(0f, 1f)
                            val yFat = padV + chartH * (1f - normFat)
                            if (!fatStarted) {
                                fatPath.moveTo(x, yFat)
                                fatStarted = true
                            } else fatPath.lineTo(x, yFat)
                            drawCircle(fatColor, radius = 4.dp.toPx(), center = Offset(x, yFat))
                        }
                        if (p.avgSnf > 0.0) {
                            val normSnf = ((p.avgSnf - 6.5) / 3.5).toFloat().coerceIn(0f, 1f)
                            val ySnf = padV + chartH * (1f - normSnf)
                            if (!snfStarted) {
                                snfPath.moveTo(x, ySnf)
                                snfStarted = true
                            } else snfPath.lineTo(x, ySnf)
                            drawCircle(snfColor, radius = 4.dp.toPx(), center = Offset(x, ySnf))
                        }
                    }

                    if (fatStarted) {
                        drawPath(fatPath, fatColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                    if (snfStarted) {
                        drawPath(snfPath, snfColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                points.forEach { p ->
                    Text(
                        text = p.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun CenterComparisonCard(
    title: String,
    centers: List<CenterComparison>,
    modifier: Modifier = Modifier
) {
    val maxLiters = max(1.0, centers.maxOfOrNull { it.totalLiters } ?: 1.0)
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            centers.forEachIndexed { idx, center ->
                val ratio = (center.totalLiters / maxLiters).toFloat().coerceIn(0.08f, 1f)
                val barColor = if (idx % 2 == 0) MaterialTheme.colorScheme.primary else SlateTertiary
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = center.centerName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.1f", center.totalLiters)} L • Fat ${String.format(Locale.US, "%.1f", center.avgFat)}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(barColor)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Deterministic visual QR-style matrix badge rendered from a Farmer's unique ID code
 * for quick collection center identification & verification cards.
 */
@Composable
fun FarmerQrPassCard(
    farmerCode: String,
    farmerName: String,
    centerName: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Canvas(modifier = Modifier.size(84.dp)) {
                val grid = 11
                val cell = size.width / grid
                val seed = farmerCode.hashCode()
                for (r in 0 until grid) {
                    for (c in 0 until grid) {
                        val isFinder = (r < 3 && c < 3) || (r < 3 && c >= grid - 3) || (r >= grid - 3 && c < 3)
                        val isFinderInner = (r == 1 && c == 1) || (r == 1 && c == grid - 2) || (r == grid - 2 && c == 1)
                        val isFinderBorder = isFinder && !isFinderInner
                        val bit = ((seed ushr ((r * 7 + c * 13) and 31)) xor (r * 31 + c * 17)) and 1 == 1
                        if (isFinderBorder || (!isFinder && bit)) {
                            drawRoundRect(
                                color = EmeraldPrimary,
                                topLeft = Offset(c * cell + 0.5f, r * cell + 0.5f),
                                size = Size(cell - 1f, cell - 1f),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        }
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "FARMER ID PASS",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = farmerCode,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color(0xFF161D19),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = farmerName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF161D19)
                )
                Text(
                    text = centerName,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4B5750)
                )
            }
        }
    }
}
