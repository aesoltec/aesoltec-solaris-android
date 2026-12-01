package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.domain.model.InstallationMode
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.ui.components.BeforeAfterCostChart
import com.example.ui.components.MetricCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.theme.SolarNavy
import com.example.ui.theme.SolarTerracotta
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ProfitabilityScreen(
    project: SolarProjectInput,
    result: SolarSizingResult,
    onUpdateProject: ((SolarProjectInput) -> SolarProjectInput) -> Unit,
    onOpenPdfExport: () -> Unit,
    onExportCsv: () -> Unit = {},
    appSettings: AppSettings = AppSettings(),
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val roi = result.profitability
    val curr = appSettings.currencySymbol

    var rateText by remember(project.id, project.electricityRatePerKwh) {
        mutableStateOf(String.format(Locale.US, "%.2f", project.electricityRatePerKwh))
    }
    var feedInText by remember(project.id, project.feedInTariffPerKwh) {
        mutableStateOf(String.format(Locale.US, "%.2f", project.feedInTariffPerKwh))
    }
    var customCostText by remember(project.id, project.customInstallationCost) {
        mutableStateOf(project.customInstallationCost?.roundToInt()?.toString() ?: "")
    }
    var subsidyText by remember(project.id, project.subsidyAmount) {
        mutableStateOf(project.subsidyAmount.roundToInt().toString())
    }
    var maintenanceText by remember(project.id, project.annualMaintenanceCost) {
        mutableStateOf(project.annualMaintenanceCost.roundToInt().toString())
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero ROI Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = "RETOUR (ROI)",
                    value = roi.paybackFormatted,
                    subtitle = String.format(Locale.FRANCE, "Invest. net : %.0f %s", roi.netInvestment, curr),
                    accentColor = SolarAmber,
                    icon = Icons.Default.Schedule,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("roi_payback_card")
                )
                MetricCard(
                    title = "ÉCONOMIES / AN",
                    value = String.format(Locale.FRANCE, "+%.0f %s", roi.annualNetSavings, curr),
                    subtitle = String.format(
                        Locale.FRANCE,
                        "+%.0f %s/mois • -%.0f%% facture",
                        roi.monthlyNetSavings,
                        curr,
                        roi.billReductionPercent
                    ),
                    accentColor = SolarEmerald,
                    icon = Icons.Default.Savings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("roi_annual_savings_card")
                )
            }

            // Before vs After Annual Comparison Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Économies vs Consommation réseau classique (An 1)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SolarTerracotta.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, SolarTerracotta.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "RÉSEAU CLASSIQUE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SolarTerracotta
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = String.format(Locale.FRANCE, "%.0f %s/an", roi.annualBillBeforeSolar, curr),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = String.format(Locale.FRANCE, "%.0f %s/mois", roi.annualBillBeforeSolar / 12.0, curr),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${result.effectiveAnnualConsumptionKwh.roundToInt()} kWh × ${String.format(Locale.FRANCE, "%.2f", project.electricityRatePerKwh)} $curr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SolarEmerald.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, SolarEmerald.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "AVEC SOLAIRE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SolarEmerald
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = String.format(Locale.FRANCE, "%.0f %s/an", roi.annualBillAfterSolar, curr),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = String.format(Locale.FRANCE, "%.0f %s/mois", roi.annualBillAfterSolar / 12.0, curr),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (project.mode == InstallationMode.OFF_GRID) {
                                        "Autonomie totale"
                                    } else {
                                        String.format(
                                            Locale.FRANCE,
                                            "Surplus : +%.0f %s/an",
                                            roi.annualSurplusRevenue,
                                            curr
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SolarEmerald.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = String.format(
                                    Locale.FRANCE,
                                    "Économie nette An 1 : +%.0f %s/an (+%.0f %s/mois • -%.0f%%)",
                                    roi.annualNetSavings,
                                    curr,
                                    roi.monthlyNetSavings,
                                    curr,
                                    roi.billReductionPercent
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = SolarEmerald
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = String.format(
                                    Locale.FRANCE,
                                    "Économies cumulées sur factures : +%.0f %s à 5 ans • +%.0f %s à 10 ans",
                                    roi.savings5Years,
                                    curr,
                                    roi.savings10Years,
                                    curr
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Évolution comparative des coûts",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    BeforeAfterCostChart(
                        yearlyPoints = roi.yearlyComparison,
                        paybackYears = roi.paybackYears
                    )
                }
            }

            // Detailed Annual Financial Savings Breakdown
            SectionCard(title = "Détail des économies financières annuelles", icon = Icons.Default.Savings) {
                SavingsBreakdownRow(
                    label = "Facture énergie réseau classique (${result.effectiveAnnualConsumptionKwh.roundToInt()} kWh)",
                    value = String.format(Locale.FRANCE, "%.0f %s/an", roi.classicGridEnergyCostEur, curr)
                )
                if (roi.classicGridSubscriptionEur > 0.0) {
                    SavingsBreakdownRow(
                        label = if (project.mode == InstallationMode.OFF_GRID) {
                            "Abonnement réseau classique évité"
                        } else {
                            "Abonnement réseau classique annuel"
                        },
                        value = String.format(Locale.FRANCE, "%.0f %s/an", roi.classicGridSubscriptionEur, curr),
                        highlightPositive = project.mode == InstallationMode.OFF_GRID
                    )
                }
                HorizontalDivider()
                SavingsBreakdownRow(
                    label = "Énergie autoconsommée (${roi.selfConsumedKwhYear1.roundToInt()} kWh)",
                    value = String.format(Locale.FRANCE, "+%.0f %s/an", roi.annualSelfConsumptionSavings, curr),
                    highlightPositive = true
                )
                if (project.mode != InstallationMode.OFF_GRID) {
                    SavingsBreakdownRow(
                        label = "Revente surplus injecté (${roi.surplusExportedKwhYear1.roundToInt()} kWh)",
                        value = String.format(Locale.FRANCE, "+%.0f %s/an", roi.annualSurplusRevenue, curr),
                        highlightPositive = roi.annualSurplusRevenue > 0.0
                    )
                    SavingsBreakdownRow(
                        label = "Achat réseau résiduel (${roi.residualGridKwhYear1.roundToInt()} kWh)",
                        value = String.format(Locale.FRANCE, "-%.0f %s/an", roi.residualGridCostYear1, curr)
                    )
                }
                SavingsBreakdownRow(
                    label = "Entretien / maintenance annuelle",
                    value = String.format(Locale.FRANCE, "-%.0f %s/an", project.annualMaintenanceCost, curr)
                )
                HorizontalDivider()
                SavingsBreakdownRow(
                    label = "Économies annuelles nettes totales",
                    value = String.format(
                        Locale.FRANCE,
                        "+%.0f %s/an (+%.0f %s/mois)",
                        roi.annualNetSavings,
                        curr,
                        roi.monthlyNetSavings,
                        curr
                    ),
                    highlightPositive = true,
                    bold = true
                )
            }

            // Financial Parameters Card
            SectionCard(title = "Paramètres financiers", icon = Icons.Default.AccountBalanceWallet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { raw ->
                            rateText = raw
                            raw.replace(',', '.').toDoubleOrNull()?.let { v ->
                                onUpdateProject { it.copy(electricityRatePerKwh = v.coerceIn(0.02, 2.0)) }
                            }
                        },
                        label = { Text("Coût kWh ($curr)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("electricity_rate_input")
                    )

                    if (project.mode != InstallationMode.OFF_GRID) {
                        OutlinedTextField(
                            value = feedInText,
                            onValueChange = { raw ->
                                feedInText = raw
                                raw.replace(',', '.').toDoubleOrNull()?.let { v ->
                                    onUpdateProject { it.copy(feedInTariffPerKwh = v.coerceIn(0.0, 1.0)) }
                                }
                            },
                            label = { Text("Rachat surplus ($curr)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("feed_in_rate_input")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Références tarifaires classiques :",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0.25 to "Base 0,25", 0.32 to "HP 0,32", 0.45 to "Groupe 0,45").forEach { (presetRate, lbl) ->
                        FilterChip(
                            selected = abs(project.electricityRatePerKwh - presetRate) < 0.009,
                            onClick = {
                                rateText = String.format(Locale.US, "%.2f", presetRate)
                                onUpdateProject { it.copy(electricityRatePerKwh = presetRate) }
                            },
                            label = { Text("$lbl $curr") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customCostText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }
                            customCostText = clean
                            val parsed = clean.toDoubleOrNull()
                            onUpdateProject { it.copy(customInstallationCost = parsed) }
                        },
                        label = { Text("Coût projet ($curr)") },
                        placeholder = { Text("Auto : ${roi.estimatedGrossCost.roundToInt()} $curr") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("installation_cost_input")
                    )

                    OutlinedTextField(
                        value = subsidyText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }
                            subsidyText = clean
                            val parsed = clean.toDoubleOrNull() ?: 0.0
                            onUpdateProject { it.copy(subsidyAmount = parsed) }
                        },
                        label = { Text("Aides / Prime ($curr)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("subsidy_input")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = maintenanceText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() }
                        maintenanceText = clean
                        val parsed = clean.toDoubleOrNull() ?: 0.0
                        onUpdateProject { it.copy(annualMaintenanceCost = parsed) }
                    },
                    label = { Text("Entretien annuel estimé ($curr/an)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("maintenance_cost_input")
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Abonnement réseau classique inclus : ${appSettings.defaultGridSubscriptionAnnual.roundToInt()} $curr/an",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0.0 to "Sans (0 $curr)", 160.0 to "6–9 kVA (160 $curr)", 240.0 to "Tri (240 $curr)").forEach { (sub, lbl) ->
                        FilterChip(
                            selected = abs(appSettings.defaultGridSubscriptionAnnual - sub) < 1.0,
                            onClick = { onUpdateSettings { it.copy(defaultGridSubscriptionAnnual = sub) } },
                            label = { Text(lbl) }
                        )
                    }
                }

                if (project.customInstallationCost != null) {
                    TextButton(
                        onClick = {
                            customCostText = ""
                            onUpdateProject { it.copy(customInstallationCost = null) }
                        }
                    ) {
                        Text("Revenir à l'estimation automatique du matériel")
                    }
                }

                if (project.mode != InstallationMode.OFF_GRID) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Taux d'autoconsommation : ${project.selfConsumptionPercent.roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = project.selfConsumptionPercent.toFloat(),
                        onValueChange = { v ->
                            onUpdateProject { it.copy(selfConsumptionPercent = v.roundToInt().toDouble()) }
                        },
                        valueRange = 20f..100f
                    )
                }

                Text(
                    text = String.format(
                        Locale.FRANCE,
                        "Hausse annuelle du prix de l'électricité : %.1f%% / an",
                        project.annualInflationPercent
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = project.annualInflationPercent.toFloat(),
                    onValueChange = { v ->
                        val rounded = (v * 2f).roundToInt() / 2.0
                        onUpdateProject { it.copy(annualInflationPercent = rounded) }
                    },
                    valueRange = 0f..8f
                )
            }

            // Key Milestones Table
            SectionCard(title = "Bilan cumulé à horizon 25 ans", icon = Icons.Default.Euro) {
                val milestones = listOf(1, 5, 10, 15, 25).mapNotNull { yr ->
                    roi.yearlyComparison.getOrNull(yr)
                }
                milestones.forEachIndexed { idx, pt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Année ${pt.year}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = String.format(
                                Locale.FRANCE,
                                "Avant : %.0f %s  |  Après : %.0f %s",
                                pt.cumulativeCostWithoutSolar,
                                curr,
                                pt.cumulativeCostWithSolar,
                                curr
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = if (pt.cumulativeCostWithSolar <= pt.cumulativeCostWithoutSolar) {
                                SolarEmerald
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    if (idx < milestones.lastIndex) HorizontalDivider()
                }
            }

            OutlinedButton(
                onClick = onOpenPdfExport,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("roi_export_pdf_button")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Exporter le rapport complet avec étude ROI (PDF)")
            }

            OutlinedButton(
                onClick = onExportCsv,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("roi_export_csv_button")
            ) {
                Icon(Icons.Default.TableChart, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Exporter les données & ROI 25 ans (CSV)")
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SavingsBreakdownRow(
    label: String,
    value: String,
    highlightPositive: Boolean = false,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall).copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = if (bold || highlightPositive) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (highlightPositive) SolarEmerald else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
