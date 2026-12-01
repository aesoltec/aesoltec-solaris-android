package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.SolarSizingCalculator
import com.example.domain.model.InstallationMode
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.theme.SolarNavy
import com.example.ui.theme.SolarTerracotta
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

@Composable
fun AutonomySimulatorCard(
    project: SolarProjectInput,
    result: SolarSizingResult,
    onApplyAutonomyDays: (Int) -> Unit,
    onSwitchToHybridWithAutonomy: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var simulatedDays by remember(project.id, project.autonomyDays) {
        mutableIntStateOf(project.autonomyDays.coerceIn(1, 14))
    }
    var batteryCountOverride by remember(
        project.id,
        project.autonomyDays,
        project.batteryUnitVoltageV,
        project.batteryUnitCapacityAh,
        project.batteryType,
        project.systemVoltageV,
        project.loadRegime
    ) {
        mutableStateOf<Int?>(null)
    }

    LaunchedEffect(project.autonomyDays) {
        simulatedDays = project.autonomyDays.coerceIn(1, 14)
        batteryCountOverride = null
    }

    val simulation = remember(project, result, simulatedDays, batteryCountOverride) {
        SolarSizingCalculator.simulateAutonomy(
            input = project,
            result = result,
            simulatedDaysWithoutSun = simulatedDays,
            simulatedBatteryCountOverride = batteryCountOverride
        )
    }

    val seriesStep = simulation.requiredSeriesCount.coerceAtLeast(1)
    val maxBatteriesSlider = (seriesStep * 12).coerceAtLeast(seriesStep * 2)
    val isGridTied = project.mode == InstallationMode.GRID_TIED
    val appliedDaysFromSim = floor(simulation.exactAutonomyDays).toInt().coerceIn(1, 14)
    val isSyncedWithProject = !isGridTied &&
        batteryCountOverride == null &&
        simulatedDays == project.autonomyDays

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("autonomy_simulator_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudQueue,
                        contentDescription = null,
                        tint = SolarAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Simulateur d'autonomie sans soleil",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ajustez les jours couverts ou le nombre de batteries",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isGridTied) SolarAmber.copy(alpha = 0.16f) else SolarEmerald.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (isGridTied) "Aperçu stockage" else project.batteryType.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isGridTied) SolarAmber else SolarEmerald,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // KPI Banner of Simulation
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SolarNavy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AUTONOMIE RÉELLE SIMULÉE",
                            style = MaterialTheme.typography.labelSmall,
                            color = SolarAmber
                        )
                        Text(
                            text = String.format(
                                Locale.FRANCE,
                                "%.1f j (%d h)",
                                simulation.exactAutonomyDays,
                                simulation.exactAutonomyHours.roundToInt()
                            ),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            modifier = Modifier.testTag("sim_exact_autonomy_label")
                        )
                        Text(
                            text = String.format(
                                Locale.FRANCE,
                                "%.1f kWh utiles • Bus %d V",
                                simulation.usableEnergyKwh,
                                result.resolvedSystemVoltageV
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${simulation.requiredBatteryCount} batteries",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            modifier = Modifier.testTag("sim_battery_count_label")
                        )
                        Text(
                            text = "${simulation.requiredSeriesCount}S × ${simulation.requiredParallelCount}P (${result.batteryUnitVoltageV}V ${result.batteryUnitCapacityAh}Ah)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        val deltaLabel = when {
                            isGridTied -> String.format(Locale.FRANCE, "+%.0f € stockage", simulation.estimatedBatteryCostDeltaEur)
                            simulation.deltaBatteriesVsCurrent > 0 -> String.format(
                                Locale.FRANCE,
                                "+%d bat. (+%.0f €)",
                                simulation.deltaBatteriesVsCurrent,
                                simulation.estimatedBatteryCostDeltaEur
                            )
                            simulation.deltaBatteriesVsCurrent < 0 -> String.format(
                                Locale.FRANCE,
                                "%d bat. (%.0f €)",
                                simulation.deltaBatteriesVsCurrent,
                                simulation.estimatedBatteryCostDeltaEur
                            )
                            else -> "Conforme au projet actuel"
                        }
                        Text(
                            text = deltaLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                simulation.deltaBatteriesVsCurrent > 0 -> SolarAmber
                                simulation.deltaBatteriesVsCurrent < 0 -> Color(0xFF6EE7B7)
                                else -> Color(0xFF6EE7B7)
                            }
                        )
                    }
                }
            }

            // Slider 1: Consecutive sunless days
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Jours consécutifs sans soleil",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "$simulatedDays jour${if (simulatedDays > 1) "s" else ""}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = simulatedDays.toFloat(),
                    onValueChange = { raw ->
                        val nextDays = raw.roundToInt().coerceIn(1, 14)
                        simulatedDays = nextDays
                        batteryCountOverride = null
                    },
                    valueRange = 1f..14f,
                    steps = 12,
                    modifier = Modifier.testTag("simulator_autonomy_days_slider")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 2, 3, 5, 7, 10).forEach { presetDay ->
                        FilterChip(
                            selected = simulatedDays == presetDay && batteryCountOverride == null,
                            onClick = {
                                simulatedDays = presetDay
                                batteryCountOverride = null
                            },
                            label = { Text("${presetDay}j") },
                            modifier = Modifier.testTag("sim_day_chip_$presetDay")
                        )
                    }
                }
            }

            HorizontalDivider()

            // Slider 2: Direct adjustment of battery count (by series-branch steps)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ajuster le nombre de batteries",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "${simulation.requiredBatteryCount} unités (${simulation.requiredBankKwh.let { String.format(Locale.FRANCE, "%.1f", it) }} kWh)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = simulation.requiredBatteryCount.coerceIn(seriesStep, maxBatteriesSlider).toFloat(),
                    onValueChange = { raw ->
                        val branches = (raw / seriesStep.toFloat()).roundToInt().coerceIn(1, 12)
                        val snappedBats = branches * seriesStep
                        batteryCountOverride = snappedBats
                        val computed = SolarSizingCalculator.simulateAutonomy(
                            input = project,
                            result = result,
                            simulatedDaysWithoutSun = simulatedDays,
                            simulatedBatteryCountOverride = snappedBats
                        )
                        simulatedDays = floor(computed.exactAutonomyDays).toInt().coerceIn(1, 14)
                    },
                    valueRange = seriesStep.toFloat()..maxBatteriesSlider.toFloat(),
                    steps = ((maxBatteriesSlider / seriesStep) - 2).coerceAtLeast(0),
                    modifier = Modifier.testTag("simulator_battery_count_slider")
                )
                Text(
                    text = "Pas de $seriesStep batterie${if (seriesStep > 1) "s" else ""} par branche parallèle pour maintenir le bus ${result.resolvedSystemVoltageV} V.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Day-by-day State of Charge reserve visualizer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Réserve batterie jour après jour (SoC)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Seuil DoD : ${simulation.minSafeSocPercent.roundToInt()}% min",
                        style = MaterialTheme.typography.labelSmall,
                        color = SolarTerracotta
                    )
                }

                val points = simulation.dayByDayReserve
                val gridCol = MaterialTheme.colorScheme.outlineVariant
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                ) {
                    val count = points.size.coerceAtLeast(1)
                    val slotW = size.width / count
                    val barW = (slotW * 0.58f).coerceAtMost(28.dp.toPx())
                    val usableH = size.height - 6.dp.toPx()

                    // DoD threshold dashed line
                    val dodY = size.height - ((simulation.minSafeSocPercent / 100.0).toFloat() * usableH)
                    drawLine(
                        color = SolarTerracotta,
                        start = Offset(0f, dodY),
                        end = Offset(size.width, dodY),
                        strokeWidth = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )

                    points.forEachIndexed { idx, pt ->
                        val bx = idx * slotW + (slotW - barW) / 2f
                        val frac = (pt.remainingPercent / 100.0).toFloat().coerceIn(0.03f, 1f)
                        val bh = frac * usableH
                        val barColor = when {
                            !pt.isAboveDodLimit -> SolarTerracotta
                            pt.remainingPercent <= simulation.minSafeSocPercent + 15.0 -> SolarAmber
                            else -> SolarEmerald
                        }
                        drawRoundRect(
                            color = gridCol.copy(alpha = 0.35f),
                            topLeft = Offset(bx, size.height - usableH),
                            size = Size(barW, usableH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(bx, size.height - bh),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    points.forEach { pt ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                text = "J${pt.day}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Apply simulation to project sizing
            if (isGridTied) {
                OutlinedButton(
                    onClick = { onSwitchToHybridWithAutonomy(appliedDaysFromSim) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("switch_hybrid_autonomy_btn")
                ) {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Activer en mode Hybride (${simulation.requiredBatteryCount} batteries • $appliedDaysFromSim j)")
                }
            } else {
                Button(
                    onClick = { onApplyAutonomyDays(appliedDaysFromSim) },
                    enabled = !isSyncedWithProject,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("apply_autonomy_simulation_btn")
                ) {
                    Icon(
                        imageVector = if (isSyncedWithProject) Icons.Default.CheckCircle else Icons.Default.BatteryChargingFull,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (isSyncedWithProject) {
                            "Autonomie de $appliedDaysFromSim j appliquée (${result.totalBatteryCount} bat.)"
                        } else {
                            "Appliquer au dimensionnement ($appliedDaysFromSim j • ${simulation.requiredBatteryCount} bat.)"
                        }
                    )
                }
            }
        }
    }
}
