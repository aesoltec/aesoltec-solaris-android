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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SolarPower
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.ThemeMode
import com.example.domain.model.BatteryType
import com.example.domain.model.MeasurementUnitSystem
import com.example.domain.model.UnitConverter
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.CloudSyncUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    userEmail: String?,
    cloudSyncState: CloudSyncUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onApplyDefaultsToCurrentProject: () -> Unit,
    onResetSettings: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            // 0. Compte Google & Synchronisation Firestore
            SettingsSectionCard(title = "Compte Google & Cloud Firestore", icon = Icons.Default.CloudSync) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userEmail ?: "Compte Google connecté",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val syncStatusText = when (cloudSyncState) {
                            is CloudSyncUiState.Synced -> "Synchronisation multi-appareils active (Room + Firestore)"
                            is CloudSyncUiState.Syncing -> "Synchronisation Firestore en cours..."
                            is CloudSyncUiState.Error -> "Erreur sync : ${cloudSyncState.message}"
                            is CloudSyncUiState.Offline -> "Synchronisation en pause (Mode hors-ligne)"
                        }
                        Text(
                            text = syncStatusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSyncNow,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Synchroniser")
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Déconnexion")
                    }
                }
            }

            // 1. Apparence & Interface
            SettingsSectionCard(title = "1. Apparence & Interface", icon = Icons.Default.Contrast) {
                Text(
                    text = "Thème d'affichage",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Devise affichée pour les devis & ROI",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("€", "FCFA", "CHF", "MAD", "$").forEach { curr ->
                        FilterChip(
                            selected = settings.currencySymbol == curr,
                            onClick = { onUpdateSettings { it.copy(currencySymbol = curr) } },
                            label = { Text(curr) },
                            modifier = Modifier.testTag("settings_currency_$curr")
                        )
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Système d'unités (Longueur de câble & Température)",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MeasurementUnitSystem.entries.forEach { unitSys ->
                        FilterChip(
                            selected = settings.unitSystem == unitSys,
                            onClick = { onUpdateSettings { it.copy(unitSystem = unitSys) } },
                            label = { Text(unitSys.label) },
                            modifier = Modifier.testTag("settings_unit_${unitSys.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = if (settings.unitSystem == MeasurementUnitSystem.METRIC) {
                        "Longueurs de câbles en mètres (m) et températures de pose en degrés Celsius (°C)."
                    } else {
                        "Longueurs de câbles en pieds (ft) et températures de pose en degrés Fahrenheit (°F)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_expert_mode_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Mode Expert par défaut",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Affiche toutes les options avancées (PVGIS, triphasé, câblage normatif, simulateur d'autonomie) au lieu de l'interface simplifiée.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.isExpertMode,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(isExpertMode = enabled) }
                        },
                        modifier = Modifier.testTag("settings_expert_mode_switch")
                    )
                }
            }

            // 2. Paramètres par défaut de dimensionnement
            SettingsSectionCard(title = "2. Paramètres par défaut (Nouveaux projets)", icon = Icons.Default.SolarPower) {
                Text(
                    text = "Puissance panneau unitaire par défaut : ${settings.defaultPanelPowerWp} Wc",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(400, 450, 500, 550).forEach { wp ->
                        FilterChip(
                            selected = settings.defaultPanelPowerWp == wp,
                            onClick = { onUpdateSettings { it.copy(defaultPanelPowerWp = wp) } },
                            label = { Text("$wp Wc") }
                        )
                    }
                }

                Text(
                    text = "Marge d'espacement toiture : +${settings.defaultSpacingMarginPercent.roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = settings.defaultSpacingMarginPercent.toFloat(),
                    onValueChange = { v ->
                        onUpdateSettings { it.copy(defaultSpacingMarginPercent = v.roundToInt().toDouble()) }
                    },
                    valueRange = 0f..30f,
                    modifier = Modifier.testTag("settings_margin_slider")
                )

                Text(
                    text = "Autonomie sans soleil par défaut : ${settings.defaultAutonomyDays} jour${if (settings.defaultAutonomyDays > 1) "s" else ""}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = settings.defaultAutonomyDays.toFloat(),
                    onValueChange = { v ->
                        onUpdateSettings { it.copy(defaultAutonomyDays = v.roundToInt().coerceIn(1, 10)) }
                    },
                    valueRange = 1f..10f,
                    steps = 8,
                    modifier = Modifier.testTag("settings_autonomy_slider")
                )

                Text(
                    text = "Technologie batterie par défaut",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BatteryType.entries.forEach { bt ->
                        FilterChip(
                            selected = settings.defaultBatteryType == bt,
                            onClick = { onUpdateSettings { it.copy(defaultBatteryType = bt) } },
                            label = { Text(bt.shortLabel) }
                        )
                    }
                }

                Text(
                    text = String.format(
                        Locale.FRANCE,
                        "Tarif électricité réseau par défaut : %.2f %s/kWh",
                        settings.defaultElectricityRate,
                        settings.currencySymbol
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = settings.defaultElectricityRate.toFloat(),
                    onValueChange = { v ->
                        val rounded = (v * 100f).roundToInt() / 100.0
                        onUpdateSettings { it.copy(defaultElectricityRate = rounded) }
                    },
                    valueRange = 0.08f..0.60f
                )

                Text(
                    text = "Abonnement réseau classique de référence : ${settings.defaultGridSubscriptionAnnual.roundToInt()} ${settings.currencySymbol}/an",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0.0 to "Sans", 160.0 to "160 (6–9 kVA)", 240.0 to "240 (12 kVA Tri)").forEach { (sub, lbl) ->
                        FilterChip(
                            selected = kotlin.math.abs(settings.defaultGridSubscriptionAnnual - sub) < 1.0,
                            onClick = { onUpdateSettings { it.copy(defaultGridSubscriptionAnnual = sub) } },
                            label = { Text("$lbl ${settings.currencySymbol}") },
                            modifier = Modifier.testTag("settings_grid_sub_${sub.roundToInt()}")
                        )
                    }
                }

                Button(
                    onClick = onApplyDefaultsToCurrentProject,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_apply_current_btn")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Appliquer ces réglages au projet en cours")
                }
            }

            // 3. Autres réglages : Normes électriques & Câblage
            SettingsSectionCard(title = "3. Autres réglages : Normes & Câblage", icon = Icons.Default.Tune) {
                Text(
                    text = String.format(Locale.FRANCE, "Chute de tension max PV (UTE C 15-712) : %.1f%%", settings.maxPvVoltageDropPercent),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1.5, 2.0, 3.0).forEach { drop ->
                        FilterChip(
                            selected = kotlin.math.abs(settings.maxPvVoltageDropPercent - drop) < 0.1,
                            onClick = { onUpdateSettings { it.copy(maxPvVoltageDropPercent = drop) } },
                            label = { Text(String.format(Locale.FRANCE, "%.1f%%", drop)) }
                        )
                    }
                }

                Text(
                    text = String.format(Locale.FRANCE, "Chute de tension max Batterie DC : %.1f%%", settings.maxBatteryVoltageDropPercent),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1.0, 1.5, 2.0).forEach { drop ->
                        FilterChip(
                            selected = kotlin.math.abs(settings.maxBatteryVoltageDropPercent - drop) < 0.1,
                            onClick = { onUpdateSettings { it.copy(maxBatteryVoltageDropPercent = drop) } },
                            label = { Text(String.format(Locale.FRANCE, "%.1f%%", drop)) }
                        )
                    }
                }

                val roofTempText = UnitConverter.formatTemperature(settings.rooftopAmbientTempC, settings.unitSystem)
                val roofKt = UnitConverter.rooftopDeratingKt(settings.rooftopAmbientTempC)
                Text(
                    text = String.format(
                        Locale.FRANCE,
                        "Température de pose toiture (kt = %.2f) : %s",
                        roofKt,
                        roofTempText
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(40, 50, 60, 70).forEach { tempC ->
                        val chipLabel = UnitConverter.formatTemperature(tempC, settings.unitSystem)
                        FilterChip(
                            selected = settings.rooftopAmbientTempC == tempC,
                            onClick = { onUpdateSettings { it.copy(rooftopAmbientTempC = tempC) } },
                            label = { Text(chipLabel) },
                            modifier = Modifier.testTag("settings_rooftop_temp_$tempC")
                        )
                    }
                }

                Text(
                    text = String.format(Locale.FRANCE, "Facteur de sécurité courant (Iz / MPPT) : ×%.2f", settings.safetyCurrentFactor),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1.25, 1.35, 1.50).forEach { factor ->
                        FilterChip(
                            selected = kotlin.math.abs(settings.safetyCurrentFactor - factor) < 0.02,
                            onClick = { onUpdateSettings { it.copy(safetyCurrentFactor = factor) } },
                            label = { Text(String.format(Locale.FRANCE, "×%.2f", factor)) }
                        )
                    }
                }
            }

            // 4. Localisation GPS, Mode Hors-Ligne & Réinitialisation
            SettingsSectionCard(title = "4. Localisation GPS, Réseau & Système", icon = Icons.Default.Settings) {
                SettingSwitchRow(
                    title = "Détection GPS & GHI automatique",
                    subtitle = "Récupère automatiquement l'irradiation locale (GHI) à l'ouverture si la localisation est autorisée",
                    icon = Icons.Default.MyLocation,
                    checked = settings.autoDetectGpsGhi,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(autoDetectGpsGhi = enabled) }
                    },
                    testTag = "settings_autogps_switch"
                )

                HorizontalDivider()

                SettingSwitchRow(
                    title = "Mode Hors-Ligne Terrain forcé",
                    subtitle = "Désactive les appels réseau PVGIS/Open-Meteo et utilise le modèle astronomique embarqué",
                    icon = Icons.Default.CloudOff,
                    checked = settings.forceOfflineMode,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(forceOfflineMode = enabled) }
                    },
                    testTag = "settings_offline_switch"
                )

                HorizontalDivider()

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "AESOLTEC Solaris v1.0 • Référentiels normatifs",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "UTE C 15-712-1/2 • EN 50618 (H1Z2Z2-K) • HD 60364-5-52 • NF C 15-100",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onResetSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_reset_btn")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Réinitialiser tous les réglages par défaut")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
