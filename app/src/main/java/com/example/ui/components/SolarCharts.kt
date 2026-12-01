package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.YearlyCostPoint
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.theme.SolarNavy
import com.example.ui.theme.SolarTerracotta
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun PanelArrayVisualizer(
    panelCount: Int,
    netSurfaceM2: Double,
    totalSurfaceM2: Double,
    installedKwc: Double,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val panelFill = SolarNavy
    val panelCellBorder = Color(0xFF38BDF8).copy(alpha = 0.45f)
    val frameHighlight = SolarAmber

    val displayCount = min(panelCount, 36)
    val cols = when {
        displayCount <= 2 -> displayCount.coerceAtLeast(1)
        displayCount <= 6 -> 3
        displayCount <= 12 -> 4
        displayCount <= 20 -> 5
        else -> 6
    }
    val rows = ceil(displayCount.toDouble() / cols).toInt().coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Implantation du champ PV",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = String.format(Locale.FRANCE, "%.1f m² nets • %.2f kWc", netSurfaceM2, installedKwc),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height((rows * 34).coerceIn(78, 168).dp)
        ) {
            val step = 18.dp.toPx()
            var gx = 0f
            while (gx < size.width) {
                drawLine(gridColor.copy(alpha = 0.45f), Offset(gx, 0f), Offset(gx, size.height), 1f)
                gx += step
            }
            var gy = 0f
            while (gy < size.height) {
                drawLine(gridColor.copy(alpha = 0.45f), Offset(0f, gy), Offset(size.width, gy), 1f)
                gy += step
            }

            val hPad = 12.dp.toPx()
            val vPad = 8.dp.toPx()
            val gap = 6.dp.toPx()
            val availW = (size.width - hPad * 2 - gap * (cols - 1)).coerceAtLeast(24f)
            val availH = (size.height - vPad * 2 - gap * (rows - 1)).coerceAtLeast(20f)
            val cellW = min(availW / cols, 56.dp.toPx())
            val cellH = min(availH / rows, cellW * 0.65f)

            val totalGridW = cols * cellW + (cols - 1) * gap
            val totalGridH = rows * cellH + (rows - 1) * gap
            val startX = (size.width - totalGridW) / 2f
            val startY = (size.height - totalGridH) / 2f

            var drawn = 0
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if (drawn >= displayCount) break
                    val px = startX + c * (cellW + gap)
                    val py = startY + r * (cellH + gap)

                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(panelFill, Color(0xFF1E3A5F)),
                            start = Offset(px, py),
                            end = Offset(px + cellW, py + cellH)
                        ),
                        topLeft = Offset(px, py),
                        size = Size(cellW, cellH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    drawRoundRect(
                        color = frameHighlight.copy(alpha = 0.85f),
                        topLeft = Offset(px, py),
                        size = Size(cellW, cellH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    // Internal photovoltaic cell lines
                    drawLine(
                        color = panelCellBorder,
                        start = Offset(px + cellW * 0.5f, py + 2f),
                        end = Offset(px + cellW * 0.5f, py + cellH - 2f),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    drawLine(
                        color = panelCellBorder,
                        start = Offset(px + 2f, py + cellH * 0.5f),
                        end = Offset(px + cellW - 2f, py + cellH * 0.5f),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    drawn++
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (panelCount > 36) {
                    "$panelCount panneaux (aperçu 36/${panelCount})"
                } else {
                    "$panelCount panneau${if (panelCount > 1) "x" else ""} représenté${if (panelCount > 1) "s" else ""}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = String.format(Locale.FRANCE, "Emprise totale : %.1f m²", totalSurfaceM2),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun MonthlyProductionChart(
    monthlyProductionKwh: List<Double>,
    monthlyConsumptionKwh: List<Double>,
    modifier: Modifier = Modifier
) {
    val months = remember {
        listOf("Jan", "Fév", "Mar", "Avr", "Mai", "Jun", "Jul", "Aoû", "Sep", "Oct", "Nov", "Déc")
    }
    val prodColor = SolarAmber
    val consColor = SolarNavy

    val prodSeries = remember(monthlyProductionKwh) {
        (0 until 12).map { monthlyProductionKwh.getOrElse(it) { 0.0 } }
    }
    val consSeries = remember(monthlyConsumptionKwh) {
        (0 until 12).map { monthlyConsumptionKwh.getOrElse(it) { 0.0 } }
    }
    val maxVal = remember(prodSeries, consSeries) {
        max(prodSeries.maxOrNull() ?: 100.0, consSeries.maxOrNull() ?: 100.0).coerceAtLeast(10.0)
    }

    val modelProducer = remember { CartesianChartModelProducer() }
    LaunchedEffect(prodSeries, consSeries) {
        modelProducer.runTransaction {
            lineSeries {
                series(prodSeries)
                series(consSeries)
            }
        }
    }

    val bottomAxisFormatter = remember(months) {
        CartesianValueFormatter { _, x, _ ->
            months.getOrElse(x.roundToInt().coerceIn(0, 11)) { "" }
        }
    }
    val startAxisFormatter = remember {
        CartesianValueFormatter { _, y, _ ->
            "${y.roundToInt()}"
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LegendDot(color = prodColor, label = "Production PV")
                Spacer(modifier = Modifier.width(14.dp))
                LegendDot(color = consColor, label = "Consommation")
            }
            Text(
                text = "Pic ${maxVal.roundToInt()} kWh/mois",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    lineProvider = LineCartesianLayer.LineProvider.series(
                        LineCartesianLayer.rememberLine(
                            fill = LineCartesianLayer.LineFill.single(fill(prodColor)),
                            areaFill = LineCartesianLayer.AreaFill.single(fill(prodColor.copy(alpha = 0.22f)))
                        ),
                        LineCartesianLayer.rememberLine(
                            fill = LineCartesianLayer.LineFill.single(fill(consColor)),
                            areaFill = LineCartesianLayer.AreaFill.single(fill(consColor.copy(alpha = 0.12f)))
                        )
                    )
                ),
                startAxis = VerticalAxis.rememberStart(
                    valueFormatter = startAxisFormatter
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    valueFormatter = bottomAxisFormatter
                )
            ),
            modelProducer = modelProducer,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .testTag("annual_production_vico_chart")
        )

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Total PV : ${prodSeries.sum().roundToInt()} kWh/an",
                style = MaterialTheme.typography.labelSmall,
                color = prodColor,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Conso : ${consSeries.sum().roundToInt()} kWh/an",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private enum class CostChartView { CUMULATIVE, ANNUAL }

@Composable
fun BeforeAfterCostChart(
    yearlyPoints: List<YearlyCostPoint>,
    paybackYears: Double,
    modifier: Modifier = Modifier
) {
    var selectedView by remember { mutableStateOf(CostChartView.CUMULATIVE) }
    val withoutColor = SolarTerracotta
    val withColor = SolarEmerald
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedView == CostChartView.CUMULATIVE,
                onClick = { selectedView = CostChartView.CUMULATIVE },
                label = { Text("Coût cumulé (25 ans)") },
                modifier = Modifier.testTag("chart_mode_cumulative")
            )
            FilterChip(
                selected = selectedView == CostChartView.ANNUAL,
                onClick = { selectedView = CostChartView.ANNUAL },
                label = { Text("Coût annuel comparé") },
                modifier = Modifier.testTag("chart_mode_annual")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LegendDot(color = withoutColor, label = "Avant (Sans solaire)")
                Spacer(modifier = Modifier.width(12.dp))
                LegendDot(color = withColor, label = "Après (Avec solaire)")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (selectedView == CostChartView.CUMULATIVE) {
            val maxCost = remember(yearlyPoints) {
                yearlyPoints.maxOfOrNull {
                    max(it.cumulativeCostWithoutSolar, it.cumulativeCostWithSolar)
                }?.coerceAtLeast(1000.0) ?: 1000.0
            }
            val maxYear = (yearlyPoints.lastOrNull()?.year ?: 25).toFloat().coerceAtLeast(1f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            ) {
                val topPad = 12.dp.toPx()
                val bottomPad = 10.dp.toPx()
                val chartH = size.height - topPad - bottomPad

                for (i in 0..3) {
                    val y = topPad + (i / 3f) * chartH
                    drawLine(
                        color = gridColor.copy(alpha = 0.7f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val pathWithout = Path()
                val pathWith = Path()
                yearlyPoints.forEachIndexed { idx, pt ->
                    val px = (pt.year / maxYear) * size.width
                    val pyWo = topPad + chartH - ((pt.cumulativeCostWithoutSolar / maxCost).toFloat() * chartH)
                    val pyW = topPad + chartH - ((pt.cumulativeCostWithSolar / maxCost).toFloat() * chartH)
                    if (idx == 0) {
                        pathWithout.moveTo(px, pyWo)
                        pathWith.moveTo(px, pyW)
                    } else {
                        pathWithout.lineTo(px, pyWo)
                        pathWith.lineTo(px, pyW)
                    }
                }

                drawPath(
                    path = pathWithout,
                    color = withoutColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = pathWith,
                    color = withColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                // Break-even vertical marker
                if (paybackYears in 0.1..maxYear.toDouble()) {
                    val bx = (paybackYears.toFloat() / maxYear) * size.width
                    drawLine(
                        color = SolarAmber,
                        start = Offset(bx, topPad),
                        end = Offset(bx, topPad + chartH),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                    // Interpolated Y at payback
                    val yrFloor = paybackYears.toInt().coerceIn(0, yearlyPoints.lastIndex - 1)
                    val frac = (paybackYears - yrFloor).toFloat()
                    val yA = yearlyPoints[yrFloor].cumulativeCostWithoutSolar
                    val yB = yearlyPoints[yrFloor + 1].cumulativeCostWithoutSolar
                    val yBreak = yA + (yB - yA) * frac
                    val by = topPad + chartH - ((yBreak / maxCost).toFloat() * chartH)
                    drawCircle(color = SolarAmber, radius = 6.dp.toPx(), center = Offset(bx, by))
                    drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = Offset(bx, by))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("An 0", "An 5", "An 10", "An 15", "An 20", "An 25").forEach {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val sampleYears = remember(yearlyPoints) {
                listOf(1, 5, 10, 15, 25).mapNotNull { yr -> yearlyPoints.getOrNull(yr) }
            }
            val maxAnnual = remember(sampleYears) {
                sampleYears.maxOfOrNull {
                    max(it.annualCostWithoutSolar, max(0.0, it.annualCostWithSolar))
                }?.coerceAtLeast(100.0) ?: 100.0
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            ) {
                val topPad = 10.dp.toPx()
                val bottomPad = 8.dp.toPx()
                val chartH = size.height - topPad - bottomPad

                for (i in 0..3) {
                    val y = topPad + (i / 3f) * chartH
                    drawLine(
                        color = gridColor.copy(alpha = 0.7f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val groupW = size.width / sampleYears.size.coerceAtLeast(1)
                val barW = (groupW * 0.28f).coerceAtLeast(10.dp.toPx())
                sampleYears.forEachIndexed { idx, pt ->
                    val gx = idx * groupW + (groupW - barW * 2 - 4.dp.toPx()) / 2f
                    val hWo = ((pt.annualCostWithoutSolar / maxAnnual).toFloat().coerceIn(0f, 1f)) * chartH
                    val hW = ((max(0.0, pt.annualCostWithSolar) / maxAnnual).toFloat().coerceIn(0f, 1f)) * chartH

                    drawRoundRect(
                        color = withoutColor,
                        topLeft = Offset(gx, topPad + chartH - hWo),
                        size = Size(barW, hWo),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = withColor,
                        topLeft = Offset(gx + barW + 4.dp.toPx(), topPad + chartH - hW),
                        size = Size(barW, hW.coerceAtLeast(3.dp.toPx())),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                sampleYears.forEach { pt ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = "An ${pt.year}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
