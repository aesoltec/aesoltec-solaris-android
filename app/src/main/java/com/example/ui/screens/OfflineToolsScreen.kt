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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.domain.engine.AdviceSeverity
import com.example.domain.engine.PracticalAdviceModule
import com.example.domain.engine.SolarAdvisorEngine
import com.example.domain.model.MeasurementUnitSystem
import com.example.domain.model.OfflineSolarAtlas
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.domain.model.SolarZonePreset
import com.example.domain.model.UnitConverter
import com.example.ui.components.ConseilsTechniques
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun OfflineToolsScreen(
    project: SolarProjectInput,
    result: SolarSizingResult,
    isOfflineMode: Boolean,
    isNetworkAvailable: Boolean,
    isHighContrastDark: Boolean,
    activeZoneId: String,
    appSettings: AppSettings = AppSettings(),
    onToggleOfflineMode: (Boolean) -> Unit,
    onToggleHighContrast: (Boolean) -> Unit,
    onApplyZoneToProject: (SolarZonePreset) -> Unit,
    onApplyRecommendedCables: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var searchAtlas by remember { mutableStateOf("") }
    val filteredZones = remember(searchAtlas) {
        OfflineSolarAtlas.zones.filter {
            searchAtlas.isBlank() ||
                it.name.contains(searchAtlas, ignoreCase = true) ||
                it.region.contains(searchAtlas, ignoreCase = true)
        }
    }

    val unitSystem = appSettings.unitSystem
    val projectAdvice = remember(project, result, appSettings) {
        SolarAdvisorEngine.analyzeProject(
            input = project,
            result = result,
            unitSystem = unitSystem,
            rooftopAmbientTempC = appSettings.rooftopAmbientTempC,
            maxPvDropPct = appSettings.maxPvVoltageDropPercent,
            maxBatDropPct = appSettings.maxBatteryVoltageDropPercent,
            safetyCurrentFactor = appSettings.safetyCurrentFactor
        )
    }

    var expandedModuleId by remember { mutableStateOf<String?>(SolarAdvisorEngine.staticModules.firstOrNull()?.id) }

    // Interactive DC cable section calculator state (canonical length stored in meters)
    var cableCurrentA by remember { mutableFloatStateOf(25f) }
    var cableLengthM by remember { mutableFloatStateOf(10f) }
    var cableVoltageV by remember { mutableIntStateOf(result.resolvedSystemVoltageV.coerceAtLeast(12)) }
    var cableDeratingFactor by remember(appSettings.rooftopAmbientTempC) {
        mutableFloatStateOf(UnitConverter.rooftopDeratingKt(appSettings.rooftopAmbientTempC).toFloat())
    }
    val recommendedCableMm2 = remember(cableCurrentA, cableLengthM, cableVoltageV, cableDeratingFactor) {
        SolarAdvisorEngine.computeRecommendedDcCableMm2(
            currentAmps = cableCurrentA.toDouble(),
            oneWayLengthMeters = cableLengthM.toDouble(),
            voltageV = cableVoltageV,
            deratingFactor = cableDeratingFactor.toDouble()
        )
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
            // 1. Contextual Technical Advice Component
            ConseilsTechniques(
                adviceItems = projectAdvice,
                projectName = project.name,
                onApplyRecommendedCables = onApplyRecommendedCables,
                modifier = Modifier.testTag("offline_conseils_techniques")
            )

            // 2. Practical Advice Modules (Expandable Field Guides)
            SectionCard(title = "Modules de conseil pratique", icon = Icons.Default.MenuBook) {
                Text(
                    text = "Touchez un module pour consulter les consignes d'installation et de sécurité.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SolarAdvisorEngine.staticModules.forEach { mod ->
                        AdviceModuleCard(
                            module = mod,
                            expanded = expandedModuleId == mod.id,
                            onToggle = {
                                expandedModuleId = if (expandedModuleId == mod.id) null else mod.id
                            }
                        )
                    }
                }
            }

            // 3. Interactive DC Cable Section Calculator (Offline Tool)
            SectionCard(title = "Calculateur rapide de section câble DC", icon = Icons.Default.Straighten) {
                Text(
                    text = "Calcul normatif (ρ = 0,0225 Ω·mm²/m à chaud, chute ≤ 2,5%, Iz × kt ≥ 1,25 × I).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tension :", style = MaterialTheme.typography.bodySmall)
                    listOf(12, 24, 48, 230).forEach { v ->
                        FilterChip(
                            selected = cableVoltageV == v,
                            onClick = { cableVoltageV = v },
                            label = { Text("$v V") },
                            modifier = Modifier.testTag("cable_calc_v_$v")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pose :", style = MaterialTheme.typography.bodySmall)
                    val t40 = UnitConverter.formatTemperature(40, unitSystem)
                    val t60 = UnitConverter.formatTemperature(60, unitSystem)
                    val t70 = UnitConverter.formatTemperature(70, unitSystem)
                    listOf(
                        0.91f to "Local $t40 (kt=0,91)",
                        0.71f to "Toiture $t60 (kt=0,71)",
                        0.58f to "Toiture $t70 (kt=0,58)"
                    ).forEach { (factor, label) ->
                        FilterChip(
                            selected = kotlin.math.abs(cableDeratingFactor - factor) < 0.02f,
                            onClick = { cableDeratingFactor = factor },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Intensité : ${cableCurrentA.roundToInt()} A",
                    style = MaterialTheme.typography.bodySmall
                )
                Slider(
                    value = cableCurrentA,
                    onValueChange = { cableCurrentA = it },
                    valueRange = 5f..160f,
                    modifier = Modifier.testTag("cable_calc_current_slider")
                )
                val oneWayDisplay = UnitConverter.formatLength(cableLengthM.toDouble(), unitSystem, 0)
                val roundTripDisplay = UnitConverter.formatLength((cableLengthM * 2).toDouble(), unitSystem, 0)
                Text(
                    text = "Distance aller simple : $oneWayDisplay ($roundTripDisplay A/R)",
                    style = MaterialTheme.typography.bodySmall
                )
                val sliderVal = if (unitSystem == MeasurementUnitSystem.METRIC) {
                    cableLengthM
                } else {
                    UnitConverter.metersToFeet(cableLengthM.toDouble()).toFloat().coerceIn(3f, 164f)
                }
                val sliderRange = if (unitSystem == MeasurementUnitSystem.METRIC) 1f..50f else 3f..164f
                Slider(
                    value = sliderVal,
                    onValueChange = { v ->
                        cableLengthM = if (unitSystem == MeasurementUnitSystem.METRIC) {
                            v
                        } else {
                            UnitConverter.feetToMeters(v.roundToInt().toDouble()).toFloat()
                        }
                    },
                    valueRange = sliderRange,
                    modifier = Modifier.testTag("cable_calc_length_slider")
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Section cuivre recommandée :",
                            style = MaterialTheme.typography.titleSmall
                        )
                        val displaySection = if (recommendedCableMm2 == 2) "2,5 mm²" else "$recommendedCableMm2 mm²"
                        Text(
                            text = displaySection,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("cable_calc_result")
                        )
                    }
                }
            }

            // 4. Offline Mode Control Card
            SectionCard(title = "Mode Hors-Ligne (Zones isolées)", icon = Icons.Default.CloudOff) {
                Text(
                    text = if (isNetworkAvailable) {
                        "Réseau détecté : vous pouvez forcer le mode hors-ligne pour travailler en zone blanche sans attente réseau."
                    } else {
                        "Aucun réseau détecté : AESOLTEC Solaris fonctionne automatiquement à 100% en local (Room, GPS astronomique, PDF)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Forcer le mode Hors-Ligne", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Calcul GPS local + atlas embarqué sans requête internet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isOfflineMode,
                        onCheckedChange = onToggleOfflineMode,
                        modifier = Modifier.testTag("offline_mode_switch")
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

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
                            Icons.Default.Contrast,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Thème Sombre Terrain", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Confort visuel & économie d'énergie",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = isHighContrastDark,
                        onCheckedChange = onToggleHighContrast,
                        modifier = Modifier.testTag("dark_theme_switch")
                    )
                }
            }

            // 5. Offline Solar Irradiation Atlas
            SectionCard(title = "Atlas d'irradiation hors-ligne", icon = Icons.Default.Explore) {
                Text(
                    text = "Touchez une zone pour l'appliquer directement au projet en cours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchAtlas,
                    onValueChange = { searchAtlas = it },
                    placeholder = { Text("Filtrer par ville ou région...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredZones.forEach { zone ->
                        val isSelected = zone.id == activeZoneId
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onApplyZoneToProject(zone) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(zone.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${zone.region} • Inclinaison opt. ${zone.optimalTiltDeg}°",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = String.format(Locale.FRANCE, "%.2f kWh/m²/j", zone.dailyHsp),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Technical Field Reference Guide
            SectionCard(title = "Mémo formules AESOLTEC Solaris", icon = Icons.Default.Cable) {
                GuideRow(
                    title = "Choix tension système DC (Site isolé)",
                    body = "• ≤ 1 200 W : 12 V\n• 1 200 W à 3 600 W : 24 V\n• > 3 600 W : 48 V (pertes câble réduites)"
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                GuideRow(
                    title = "Formules de dimensionnement",
                    body = "• Pc (kWc) = E_jour / (HSP × K_orient × PR)\n• Surface nette (m²) = Nb_panneaux × Surface_unitaire\n• Batterie (kWh) = (E_jour × Jours_autonomie) / DoD"
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AdviceModuleCard(
    module: PracticalAdviceModule,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("advice_module_${module.id}")
            .clickable(onClick = onToggle)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = module.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = module.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Réduire" else "Déplier"
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider()
                    module.tips.forEach { tip ->
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideRow(title: String, body: String) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Cable,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(end = 6.dp)
            )
            Text(title, style = MaterialTheme.typography.titleSmall)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
