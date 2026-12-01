package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.domain.model.InstallationMode
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.theme.SolarNavy
import com.example.ui.theme.SolarTerracotta
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun FullWiringDiagramCanvas(
    project: SolarProjectInput,
    result: SolarSizingResult,
    modifier: Modifier = Modifier
) {
    val wiring = result.wiringSpec
    val isDarkBg = MaterialTheme.colorScheme.surface
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val cardBorder = MaterialTheme.colorScheme.outlineVariant

    val posWire = Color(0xFFDC2626) // + Red
    val negWire = Color(0xFF1D4ED8) // - Blue
    val acWire = SolarAmber
    val earthWire = SolarEmerald

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(isDarkBg)
            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Text(
            text = "Schéma unifilaire / multifilaire complet",
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = "Architecture ${project.mode.label} • Régime ${project.loadRegime.shortLabel}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
        ) {
            val w = size.width
            val h = size.height

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 11.dp.toPx()
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedColor
                textSize = 9.2.dp.toPx()
                textAlign = Paint.Align.CENTER
            }
            val wireLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 8.5.dp.toPx()
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            fun drawNodeBox(
                cx: Float,
                cy: Float,
                bw: Float,
                bh: Float,
                accent: Color,
                title: String,
                line1: String,
                line2: String = ""
            ) {
                val left = cx - bw / 2f
                val top = cy - bh / 2f
                drawRoundRect(
                    color = accent.copy(alpha = 0.12f),
                    topLeft = Offset(left, top),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(left, top),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    style = Stroke(width = 1.6.dp.toPx())
                )
                drawContext.canvas.nativeCanvas.apply {
                    drawText(title, cx, top + bh * 0.34f, titlePaint)
                    drawText(line1, cx, top + bh * 0.62f, subPaint)
                    if (line2.isNotEmpty()) {
                        drawText(line2, cx, top + bh * 0.85f, subPaint)
                    }
                }
            }

            fun drawDcPair(x1: Float, y1: Float, x2: Float, y2: Float, label: String) {
                val offset = 3.dp.toPx()
                drawLine(posWire, Offset(x1, y1 - offset), Offset(x2, y2 - offset), strokeWidth = 2.dp.toPx())
                drawLine(negWire, Offset(x1, y1 + offset), Offset(x2, y2 + offset), strokeWidth = 2.dp.toPx())
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    (x1 + x2) / 2f,
                    ((y1 + y2) / 2f) - 7.dp.toPx(),
                    wireLabelPaint
                )
            }

            val boxW = w * 0.27f
            val boxH = 58.dp.toPx()
            val row1Y = 44.dp.toPx()
            val row2Y = 148.dp.toPx()
            val row3Y = 248.dp.toPx()

            val colLeft = w * 0.17f
            val colMid = w * 0.50f
            val colRight = w * 0.83f

            // Node 1: PV Array
            val pvTopology = if (wiring.pvParallelCount > 1) {
                "${wiring.pvSeriesCount}S × ${wiring.pvParallelCount}P"
            } else {
                "${result.panelCount} en série"
            }
            drawNodeBox(
                colLeft, row1Y, boxW, boxH, SolarAmber,
                "CHAMP PV",
                "${result.panelCount} pan. (${String.format(Locale.FRANCE, "%.1f", result.installedPeakPowerKwc)} kWc)",
                pvTopology
            )

            // Node 2: Coffret Protection DC PV
            drawNodeBox(
                colMid, row1Y, boxW, boxH, SolarTerracotta,
                "COFFRET DC PV",
                "Parafoudre + Sect.",
                "Fus. gPV ${wiring.pvFuseOrBreakerAmps} A"
            )
            drawDcPair(colLeft + boxW / 2f, row1Y, colMid - boxW / 2f, row1Y, "${wiring.pvCableSectionMm2}mm²")

            if (project.mode == InstallationMode.GRID_TIED) {
                // Grid-tied: PV -> Coffret DC -> Onduleur Réseau -> Coffret AC -> Compteur & Charges
                drawNodeBox(
                    colRight, row1Y, boxW, boxH, SolarNavy,
                    "ONDULEUR RÉSEAU",
                    "${result.recommendedInverterVa} VA",
                    project.meterPhase.shortLabel
                )
                drawDcPair(colMid + boxW / 2f, row1Y, colRight - boxW / 2f, row1Y, "${wiring.pvCableSectionMm2}mm²")

                // Vertical AC down to Coffret AC
                drawLine(
                    acWire,
                    Offset(colRight, row1Y + boxH / 2f),
                    Offset(colRight, row2Y - boxH / 2f),
                    strokeWidth = 2.5.dp.toPx()
                )
                drawContext.canvas.nativeCanvas.drawText(
                    "${wiring.acCableSectionMm2}mm² AC",
                    colRight - 28.dp.toPx(),
                    (row1Y + row2Y) / 2f,
                    wireLabelPaint
                )

                drawNodeBox(
                    colRight, row2Y, boxW, boxH, SolarTerracotta,
                    "COFFRET AC",
                    "Diff 30mA + Disj ${wiring.acBreakerAmps}A",
                    "Parafoudre AC"
                )
                drawNodeBox(
                    colMid, row2Y, boxW, boxH, SolarEmerald,
                    "TABLEAU CHARGES",
                    project.loadRegime.shortLabel,
                    "~${String.format(Locale.FRANCE, "%.1f", result.estimatedLoadCurrentA)} A"
                )
                drawNodeBox(
                    colLeft, row2Y, boxW, boxH, SolarNavy,
                    "COMPTEUR RÉSEAU",
                    "${project.meterAmperageA} A (${String.format(Locale.FRANCE, "%.1f", result.meterSubscribedKva)} kVA)",
                    "Injection / Conso"
                )

                drawLine(acWire, Offset(colRight - boxW / 2f, row2Y), Offset(colMid + boxW / 2f, row2Y), 2.4.dp.toPx())
                drawLine(acWire, Offset(colMid - boxW / 2f, row2Y), Offset(colLeft + boxW / 2f, row2Y), 2.4.dp.toPx())
            } else {
                // OFF_GRID or HYBRID: Coffret DC -> MPPT -> Bus DC <-> Batteries -> (DC Dist or Inverter -> AC -> Charges)
                drawNodeBox(
                    colRight, row1Y, boxW, boxH, SolarNavy,
                    "RÉGULATEUR MPPT",
                    "${result.idealRegulatorAmps} A • ${result.idealRegulatorMaxPvV}V",
                    "Bus ${result.resolvedSystemVoltageV}V DC"
                )
                drawDcPair(colMid + boxW / 2f, row1Y, colRight - boxW / 2f, row1Y, "${wiring.pvCableSectionMm2}mm²")

                // Down from MPPT to DC Bus / Fuse
                drawDcPair(colRight, row1Y + boxH / 2f, colRight, row2Y - boxH / 2f, "${wiring.batteryCableSectionMm2}mm²")

                drawNodeBox(
                    colRight, row2Y, boxW, boxH, SolarEmerald,
                    "PARC BATTERIES",
                    "${result.totalBatteryCount} bat. (${result.batterySeriesCount}S×${result.batteryParallelCount}P)",
                    "Fusible ${wiring.batteryFuseAmps} A"
                )

                if (project.loadRegime.isDc && project.mode == InstallationMode.OFF_GRID) {
                    // Pure DC distribution (No Inverter)
                    drawNodeBox(
                        colMid, row2Y, boxW, boxH, SolarAmber,
                        "TABLEAU DC ${result.resolvedSystemVoltageV}V",
                        "Disj. DC ${wiring.acBreakerAmps} A",
                        "Sans onduleur"
                    )
                    drawNodeBox(
                        colLeft, row2Y, boxW, boxH, SolarNavy,
                        "ÉQUIPEMENTS DC",
                        project.loadRegime.shortLabel,
                        "~${String.format(Locale.FRANCE, "%.1f", result.estimatedLoadCurrentA)} A"
                    )
                    drawDcPair(colRight - boxW / 2f, row2Y, colMid + boxW / 2f, row2Y, "${wiring.batteryCableSectionMm2}mm²")
                    drawDcPair(colMid - boxW / 2f, row2Y, colLeft + boxW / 2f, row2Y, "${wiring.acCableSectionMm2}mm²")
                } else {
                    // DC Bus -> Inverter -> AC Coffret -> Charges (+ Grid in Hybrid)
                    drawNodeBox(
                        colMid, row2Y, boxW, boxH, SolarNavy,
                        if (project.mode == InstallationMode.HYBRID) "ONDULEUR HYBRIDE" else "CONVERTISSEUR",
                        "${result.recommendedInverterVa} VA",
                        "${result.resolvedSystemVoltageV}V -> ${if (project.loadRegime.isThreePhase) "400V Tri" else "230V"}"
                    )
                    drawDcPair(colRight - boxW / 2f, row2Y, colMid + boxW / 2f, row2Y, "${wiring.batteryCableSectionMm2}mm²")

                    drawNodeBox(
                        colLeft, row2Y, boxW, boxH, SolarTerracotta,
                        "COFFRET AC",
                        "Diff 30mA • ${wiring.acBreakerAmps} A",
                        "${wiring.acCableSectionMm2}mm² AC"
                    )
                    drawLine(acWire, Offset(colMid - boxW / 2f, row2Y), Offset(colLeft + boxW / 2f, row2Y), 2.4.dp.toPx())

                    // Charges box on Row 3 Left
                    drawNodeBox(
                        colLeft, row3Y, boxW, 46.dp.toPx(), SolarEmerald,
                        "CHARGES ${project.loadRegime.shortLabel}",
                        "~${String.format(Locale.FRANCE, "%.1f", result.estimatedLoadCurrentA)} A max",
                        ""
                    )
                    drawLine(acWire, Offset(colLeft, row2Y + boxH / 2f), Offset(colLeft, row3Y - 23.dp.toPx()), 2.2.dp.toPx())

                    if (project.mode == InstallationMode.HYBRID) {
                        drawNodeBox(
                            colMid, row3Y, boxW, 46.dp.toPx(), SolarNavy,
                            "RÉSEAU / COMPTEUR",
                            "${project.meterPhase.shortLabel} ${project.meterAmperageA} A",
                            ""
                        )
                        drawLine(
                            acWire,
                            Offset(colMid, row2Y + boxH / 2f),
                            Offset(colMid, row3Y - 23.dp.toPx()),
                            2.2.dp.toPx()
                        )
                    }
                }
            }

            // Earth Busbar PE at bottom
            val earthY = h - 14.dp.toPx()
            drawLine(
                color = earthWire,
                start = Offset(colLeft - boxW * 0.35f, earthY),
                end = Offset(colRight + boxW * 0.35f, earthY),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
            drawContext.canvas.nativeCanvas.drawText(
                "Liaison équipotentielle Terre (PE) • Cuivre ${wiring.earthCableSectionMm2} mm²",
                colMid,
                earthY - 5.dp.toPx(),
                wireLabelPaint
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ColorLegendItem(posWire, "+ DC")
            ColorLegendItem(negWire, "- DC")
            ColorLegendItem(acWire, "AC / Puissance")
            ColorLegendItem(earthWire, "Terre PE")
        }
    }
}

@Composable
fun PvCombinationDiagramCanvas(
    project: SolarProjectInput,
    result: SolarSizingResult,
    modifier: Modifier = Modifier
) {
    val wiring = result.wiringSpec
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val posColor = Color(0xFFDC2626)
    val negColor = Color(0xFF1D4ED8)

    val displayedStrings = wiring.pvStrings.take(4)
    val canvasHeight = (displayedStrings.size * 58 + 56).coerceIn(130, 300).dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Text(
            text = "Schéma de combinaison des panneaux PV",
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = if (wiring.pvParallelCount > 1) {
                "${wiring.pvParallelCount} chaînes en parallèle (${wiring.pvStrings.joinToString(" + ")} panneaux en série)"
            } else {
                "1 chaîne unique de ${result.panelCount} panneau(x) en série"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(canvasHeight)
        ) {
            val w = size.width
            val h = size.height
            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 9.dp.toPx()
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedColor
                textSize = 8.5.dp.toPx()
            }

            val busLeftX = 16.dp.toPx()
            val busRightX = w - 76.dp.toPx()

            // Positive & Negative Combiner Busbars on the right
            val topY = 24.dp.toPx()
            val rowSpacing = if (displayedStrings.size <= 1) 0f else (h - 60.dp.toPx()) / (displayedStrings.size - 1)
            val bottomY = topY + (displayedStrings.size - 1) * rowSpacing

            if (displayedStrings.size > 1) {
                drawLine(posColor, Offset(busRightX, topY - 8.dp.toPx()), Offset(busRightX, bottomY - 8.dp.toPx()), 3.dp.toPx())
                drawLine(negColor, Offset(busRightX + 18.dp.toPx(), topY + 8.dp.toPx()), Offset(busRightX + 18.dp.toPx(), bottomY + 8.dp.toPx()), 3.dp.toPx())
            }

            displayedStrings.forEachIndexed { sIdx, countInString ->
                val cy = topY + sIdx * rowSpacing + 14.dp.toPx()
                val shownPanels = min(countInString, 6)
                val availW = (busRightX - busLeftX - 30.dp.toPx()).coerceAtLeast(80f)
                val panelW = min(38.dp.toPx(), availW / shownPanels * 0.72f)
                val panelH = 26.dp.toPx()
                val gap = if (shownPanels > 1) (availW - shownPanels * panelW) / (shownPanels - 1).coerceAtLeast(1) else 0f
                val stepGap = min(gap, 14.dp.toPx())

                for (p in 0 until shownPanels) {
                    val px = busLeftX + p * (panelW + stepGap)
                    drawRoundRect(
                        color = SolarNavy,
                        topLeft = Offset(px, cy - panelH / 2f),
                        size = Size(panelW, panelH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    drawRoundRect(
                        color = SolarAmber,
                        topLeft = Offset(px, cy - panelH / 2f),
                        size = Size(panelW, panelH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = Stroke(1.2.dp.toPx())
                    )
                    if (p < shownPanels - 1) {
                        // Series jumper (+ to -)
                        drawLine(
                            color = SolarAmber,
                            start = Offset(px + panelW, cy),
                            end = Offset(px + panelW + stepGap, cy),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }

                val lastX = busLeftX + (shownPanels - 1) * (panelW + stepGap) + panelW
                // Lead to + and - busbars
                drawLine(posColor, Offset(lastX, cy - 6.dp.toPx()), Offset(busRightX, cy - 6.dp.toPx()), 2.dp.toPx())
                drawLine(negColor, Offset(busLeftX, cy + panelH / 2f + 5.dp.toPx()), Offset(busRightX + 18.dp.toPx(), cy + panelH / 2f + 5.dp.toPx()), 1.8.dp.toPx())
                drawLine(negColor, Offset(busLeftX, cy), Offset(busLeftX, cy + panelH / 2f + 5.dp.toPx()), 1.8.dp.toPx())

                drawContext.canvas.nativeCanvas.drawText(
                    "S${sIdx + 1}: ${countInString}× ${project.panelPowerWp}Wc",
                    busLeftX,
                    cy - panelH / 2f - 4.dp.toPx(),
                    lblPaint
                )
            }

            // Output label on right
            drawContext.canvas.nativeCanvas.apply {
                drawText("+ Sortie PV", busRightX - 4.dp.toPx(), h - 18.dp.toPx(), lblPaint)
                drawText(
                    "${wiring.pvStringVmpV.roundToInt()}Vmp • ${String.format(Locale.FRANCE, "%.1f", wiring.pvTotalCurrentA)}A",
                    busRightX - 18.dp.toPx(),
                    h - 5.dp.toPx(),
                    subPaint
                )
            }
        }
    }
}

@Composable
fun BatteryCombinationDiagramCanvas(
    result: SolarSizingResult,
    modifier: Modifier = Modifier
) {
    val wiring = result.wiringSpec
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val posColor = Color(0xFFDC2626)
    val negColor = Color(0xFF1D4ED8)

    val displayedBranches = min(result.batteryParallelCount, 4)
    val displayedSeries = min(result.batterySeriesCount, 6)
    val canvasHeight = (displayedBranches * 56 + 52).coerceIn(120, 290).dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Text(
            text = "Schéma de combinaison des batteries",
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = "${result.totalBatteryCount} batteries (${result.batterySeriesCount} en série × ${result.batteryParallelCount} en parallèle) • Parc ${result.resolvedSystemVoltageV}V ${result.installedBatteryBankAh.roundToInt()}Ah",
            style = MaterialTheme.typography.bodySmall,
            color = SolarEmerald
        )
        Spacer(modifier = Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(canvasHeight)
        ) {
            val w = size.width
            val h = size.height
            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 9.dp.toPx()
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedColor
                textSize = 8.5.dp.toPx()
            }

            val busLeftX = 24.dp.toPx()
            val busRightX = w - 64.dp.toPx()
            val topY = 26.dp.toPx()
            val rowSpacing = if (displayedBranches <= 1) 0f else (h - 62.dp.toPx()) / (displayedBranches - 1)

            if (displayedBranches > 1) {
                val bottomY = topY + (displayedBranches - 1) * rowSpacing
                drawLine(posColor, Offset(busLeftX, topY), Offset(busLeftX, bottomY), 3.dp.toPx())
                drawLine(negColor, Offset(busRightX, topY), Offset(busRightX, bottomY), 3.dp.toPx())
            }

            for (b in 0 until displayedBranches) {
                val cy = topY + b * rowSpacing + 10.dp.toPx()
                val availW = (busRightX - busLeftX - 28.dp.toPx()).coerceAtLeast(80f)
                val batW = min(44.dp.toPx(), availW / displayedSeries * 0.72f)
                val batH = 26.dp.toPx()
                val stepGap = min(14.dp.toPx(), (availW - displayedSeries * batW) / (displayedSeries).coerceAtLeast(1))
                val startX = busLeftX + 16.dp.toPx()

                // Branch + lead from left busbar
                drawLine(posColor, Offset(busLeftX, cy), Offset(startX, cy), 2.dp.toPx())

                for (s in 0 until displayedSeries) {
                    val bx = startX + s * (batW + stepGap)
                    drawRoundRect(
                        color = SolarEmerald.copy(alpha = 0.16f),
                        topLeft = Offset(bx, cy - batH / 2f),
                        size = Size(batW, batH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = SolarEmerald,
                        topLeft = Offset(bx, cy - batH / 2f),
                        size = Size(batW, batH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(1.4.dp.toPx())
                    )
                    // + and - terminals
                    drawCircle(posColor, radius = 2.5.dp.toPx(), center = Offset(bx + 5.dp.toPx(), cy - batH / 2f))
                    drawCircle(negColor, radius = 2.5.dp.toPx(), center = Offset(bx + batW - 5.dp.toPx(), cy - batH / 2f))

                    if (s < displayedSeries - 1) {
                        // Series link - to +
                        drawLine(
                            color = SolarAmber,
                            start = Offset(bx + batW, cy),
                            end = Offset(bx + batW + stepGap, cy),
                            strokeWidth = 2.2.dp.toPx()
                        )
                    }
                }

                val lastX = startX + (displayedSeries - 1) * (batW + stepGap) + batW
                drawLine(negColor, Offset(lastX, cy), Offset(busRightX, cy), 2.dp.toPx())

                drawContext.canvas.nativeCanvas.drawText(
                    "Branche ${b + 1}: ${result.batterySeriesCount}× (${result.batteryUnitVoltageV}V ${result.batteryUnitCapacityAh}Ah)",
                    startX,
                    cy - batH / 2f - 4.dp.toPx(),
                    lblPaint
                )
            }

            drawContext.canvas.nativeCanvas.apply {
                drawText("+ Bus ${result.resolvedSystemVoltageV}V", busLeftX, h - 8.dp.toPx(), lblPaint)
                drawText("Fusible ${wiring.batteryFuseAmps}A • ${wiring.batteryCableSectionMm2}mm²", busRightX - 110.dp.toPx(), h - 8.dp.toPx(), subPaint)
            }
        }
    }
}

@Composable
private fun ColorLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(10.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.padding(horizontal = 3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
