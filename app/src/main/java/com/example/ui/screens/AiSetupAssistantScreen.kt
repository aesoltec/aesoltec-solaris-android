package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.remote.AiBillInputUnit
import com.example.data.remote.AiPrimaryGoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.viewmodel.AiSetupUiState
import java.util.Locale
import kotlin.math.roundToInt

private val quickCities = listOf("Marseille", "Paris", "Casablanca", "Dakar")

@Composable
fun AiSetupAssistantScreen(
    aiState: AiSetupUiState,
    currencySymbol: String,
    defaultLocation: String,
    onGenerateSetup: (String, Double, AiBillInputUnit, AiPrimaryGoal) -> Unit,
    onResetState: () -> Unit,
    onOpenCalculator: () -> Unit,
    modifier: Modifier = Modifier
) {
    var locationText by remember(defaultLocation) {
        mutableStateOf(defaultLocation.substringBefore(" /").ifBlank { "" })
    }
    var billText by remember { mutableStateOf("120") }
    var billUnit by remember { mutableStateOf(AiBillInputUnit.MONTHLY_CURRENCY) }
    var selectedGoal by remember { mutableStateOf(AiPrimaryGoal.FULL_AUTONOMY) }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    fun submit() {
        val parsedBill = billText.trim().replace(',', '.').toDoubleOrNull()
        if (locationText.isBlank()) {
            localValidationError = "Indiquez votre ville ou région."
            return
        }
        if (parsedBill == null || parsedBill <= 0.0) {
            localValidationError = "Indiquez un montant ou une consommation positive."
            return
        }
        localValidationError = null
        onGenerateSetup(locationText.trim(), parsedBill, billUnit, selectedGoal)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Minimal Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Assistant IA",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Assistant IA de configuration",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "3 questions simples pour pré-remplir votre projet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Question 1: Location
            MinimalQuestionCard(number = 1, question = "Où se situe votre installation ?") {
                OutlinedTextField(
                    value = locationText,
                    onValueChange = {
                        locationText = it
                        localValidationError = null
                    },
                    label = { Text("Ville ou région") },
                    placeholder = { Text("Ex : Marseille, Lyon, Dakar...") },
                    leadingIcon = { Icon(Icons.Default.Place, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_assistant_location_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickCities.forEach { city ->
                        FilterChip(
                            selected = locationText.equals(city, ignoreCase = true),
                            onClick = {
                                locationText = city
                                localValidationError = null
                            },
                            label = { Text(city) },
                            modifier = Modifier.testTag("ai_city_${city.lowercase()}")
                        )
                    }
                }
            }

            // Question 2: Approximate Electricity Bill
            MinimalQuestionCard(number = 2, question = "Quelle est votre facture d'électricité approximative ?") {
                OutlinedTextField(
                    value = billText,
                    onValueChange = {
                        billText = it
                        localValidationError = null
                    },
                    label = {
                        Text(
                            when (billUnit) {
                                AiBillInputUnit.MONTHLY_CURRENCY -> "Facture mensuelle ($currencySymbol)"
                                AiBillInputUnit.ANNUAL_CURRENCY -> "Facture annuelle ($currencySymbol)"
                                AiBillInputUnit.ANNUAL_KWH -> "Consommation annuelle (kWh)"
                            }
                        )
                    },
                    placeholder = { Text("Ex : 120") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_assistant_bill_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiBillInputUnit.entries.forEach { unit ->
                        val chipLabel = when (unit) {
                            AiBillInputUnit.MONTHLY_CURRENCY -> "$currencySymbol / mois"
                            AiBillInputUnit.ANNUAL_CURRENCY -> "$currencySymbol / an"
                            AiBillInputUnit.ANNUAL_KWH -> "kWh / an"
                        }
                        FilterChip(
                            selected = billUnit == unit,
                            onClick = { billUnit = unit },
                            label = { Text(chipLabel) },
                            modifier = Modifier.testTag("ai_bill_unit_${unit.name.lowercase()}")
                        )
                    }
                }
            }

            // Question 3: Primary Goal
            MinimalQuestionCard(number = 3, question = "Quel est votre objectif principal ?") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiPrimaryGoal.entries.forEach { goal ->
                        val isSelected = selectedGoal == goal
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedGoal = goal }
                                .testTag("ai_goal_${goal.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSelected) {
                                        Icons.Default.RadioButtonChecked
                                    } else {
                                        Icons.Default.RadioButtonUnchecked
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = goal.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = goal.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (localValidationError != null) {
                Text(
                    text = localValidationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Submit Button
            Button(
                onClick = { submit() },
                enabled = aiState !is AiSetupUiState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("ai_assistant_submit_button")
            ) {
                if (aiState is AiSetupUiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Configuration IA en cours...")
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pré-remplir mon dimensionnement", fontWeight = FontWeight.Bold)
                }
            }

            // Error Feedback
            AnimatedVisibility(visible = aiState is AiSetupUiState.Error) {
                val errMsg = (aiState as? AiSetupUiState.Error)?.message.orEmpty()
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_assistant_error_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = "Erreur IA",
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = errMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        TextButton(
                            onClick = { submit() },
                            modifier = Modifier.testTag("ai_assistant_retry_button")
                        ) {
                            Text("Réessayer")
                        }
                    }
                }
            }

            // Success Summary Card
            AnimatedVisibility(visible = aiState is AiSetupUiState.Success) {
                val rec = (aiState as? AiSetupUiState.Success)?.recommendation
                if (rec != null) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, SolarEmerald),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_assistant_success_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Configuration prête",
                                    tint = SolarEmerald
                                )
                                Text(
                                    text = rec.projectName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = rec.rationale,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            HorizontalDivider()

                            AiSummaryLine("Site & Ensoleillement", "${rec.resolvedLocationName} (${String.format(Locale.FRANCE, "%.1f", rec.dailyHsp)} h/j)")
                            AiSummaryLine("Architecture", rec.recommendedMode.label)
                            AiSummaryLine("Consommation estimée", "${rec.estimatedAnnualConsumptionKwh.roundToInt()} kWh/an (${rec.suggestedAppliances.size} appareils)")
                            AiSummaryLine("Matériel suggéré", "Panneaux ${rec.recommendedPanelPowerWp} Wc • ${rec.recommendedSystemVoltageV}V • Bat. ${rec.recommendedBatteryUnitCapacityAh} Ah")

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onResetState,
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .height(48.dp)
                                        .testTag("ai_assistant_reset_button")
                                ) {
                                    Text("Ajuster")
                                }
                                Button(
                                    onClick = onOpenCalculator,
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(48.dp)
                                        .testTag("ai_assistant_open_calculator_button")
                                ) {
                                    Text("Voir le calcul")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MinimalQuestionCard(
    number: Int,
    question: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SolarAmber.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = "$number/3",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = question,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            content()
        }
    }
}

@Composable
private fun AiSummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1.2f)
        )
    }
}
