package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TrendingUp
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.InstallationMode
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.theme.SolarTerracotta
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AnnualSavingsSummaryCard(
    project: SolarProjectInput,
    result: SolarSizingResult,
    currencySymbol: String = "€",
    onSelectClassicRate: (Double) -> Unit,
    onOpenDetailedProfitability: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val roi = result.profitability
    val reductionPct = roi.billReductionPercent.roundToInt()

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, SolarEmerald.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("annual_savings_summary_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        imageVector = Icons.Default.Savings,
                        contentDescription = null,
                        tint = SolarEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Économies financières annuelles",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (roi.annualNetSavings >= 0) SolarEmerald.copy(alpha = 0.16f) else SolarTerracotta.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (reductionPct >= 0) "-$reductionPct% facture" else "+${abs(reductionPct)}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (roi.annualNetSavings >= 0) SolarEmerald else SolarTerracotta,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Comparatif par rapport à une consommation réseau classique (${result.effectiveAnnualConsumptionKwh.roundToInt()} kWh/an)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SolarTerracotta.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, SolarTerracotta.copy(alpha = 0.30f)),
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
                            text = String.format(Locale.FRANCE, "%.0f %s/an", roi.annualBillBeforeSolar, currencySymbol),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format(Locale.FRANCE, "%.0f %s/mois", roi.annualBillBeforeSolar / 12.0, currencySymbol),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (roi.classicGridSubscriptionEur > 0.0) {
                            Text(
                                text = "dont abo. ${roi.classicGridSubscriptionEur.roundToInt()} $currencySymbol",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SolarEmerald.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, SolarEmerald.copy(alpha = 0.30f)),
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
                            text = String.format(Locale.FRANCE, "%.0f %s/an", roi.annualBillAfterSolar, currencySymbol),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format(Locale.FRANCE, "%.0f %s/mois", roi.annualBillAfterSolar / 12.0, currencySymbol),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val modeSub = if (project.mode == InstallationMode.OFF_GRID) {
                            "Abo. réseau évité"
                        } else {
                            String.format(Locale.FRANCE, "Surplus +%.0f %s", roi.annualSurplusRevenue, currencySymbol)
                        }
                        Text(
                            text = modeSub,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SolarEmerald.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ÉCONOMIES NETTES ANNUELLES",
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarEmerald,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = String.format(
                                    Locale.FRANCE,
                                    "+%.0f %s/an",
                                    roi.annualNetSavings,
                                    currencySymbol
                                ),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SolarEmerald,
                                modifier = Modifier.testTag("annual_savings_hero_amount")
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = String.format(
                                    Locale.FRANCE,
                                    "+%.0f %s/mois",
                                    roi.monthlyNetSavings,
                                    currencySymbol
                                ),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "ROI : ${roi.paybackFormatted}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarAmber,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = SolarEmerald.copy(alpha = 0.25f))
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SavingsMilestoneMini("5 ans (factures)", roi.savings5Years, currencySymbol)
                        SavingsMilestoneMini("10 ans (factures)", roi.savings10Years, currencySymbol)
                        SavingsMilestoneMini("25 ans (net)", roi.netGain25Years, currencySymbol)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = String.format(
                    Locale.FRANCE,
                    "Tarif réseau classique comparé : %.2f %s/kWh",
                    project.electricityRatePerKwh,
                    currencySymbol
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0.20 to "0,20",
                    0.25 to "0,25 (Base)",
                    0.32 to "0,32 (HP)",
                    0.45 to "0,45 (Groupe)"
                ).forEach { (rate, label) ->
                    FilterChip(
                        selected = abs(project.electricityRatePerKwh - rate) < 0.009,
                        onClick = { onSelectClassicRate(rate) },
                        label = { Text("$label $currencySymbol") },
                        modifier = Modifier.testTag("quick_grid_rate_${(rate * 100).roundToInt()}")
                    )
                }
            }

            if (onOpenDetailedProfitability != null) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenDetailedProfitability,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_detailed_savings_btn")
                ) {
                    Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simulateur complet des économies & ROI 25 ans")
                }
            }
        }
    }
}

@Composable
private fun SavingsMilestoneMini(label: String, amount: Double, currencySymbol: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = String.format(Locale.FRANCE, "+%.0f %s", amount, currencySymbol),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
