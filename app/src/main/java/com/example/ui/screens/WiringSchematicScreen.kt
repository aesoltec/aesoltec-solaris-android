package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.domain.engine.AdviceSeverity
import com.example.domain.engine.SolarAdvisorEngine
import com.example.domain.model.InstallationMode
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.ui.components.BatteryCombinationDiagramCanvas
import com.example.ui.components.ConseilsTechniques
import com.example.ui.components.FullWiringDiagramCanvas
import com.example.ui.components.PvCombinationDiagramCanvas
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun WiringSchematicScreen(
    project: SolarProjectInput,
    result: SolarSizingResult,
    appSettings: AppSettings = AppSettings(),
    onApplyRecommendedCables: (() -> Unit)? = null,
    onOpenPdfExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wiring = result.wiringSpec
    val projectAdvice = remember(project, result, appSettings) {
        SolarAdvisorEngine.analyzeProject(
            input = project,
            result = result,
            unitSystem = appSettings.unitSystem,
            rooftopAmbientTempC = appSettings.rooftopAmbientTempC,
            maxPvDropPct = appSettings.maxPvVoltageDropPercent,
            maxBatDropPct = appSettings.maxBatteryVoltageDropPercent,
            safetyCurrentFactor = appSettings.safetyCurrentFactor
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
            // 1. Full System Wiring Diagram
            FullWiringDiagramCanvas(
                project = project,
                result = result,
                modifier = Modifier.testTag("full_wiring_diagram")
            )

            // 2. PV Combination Diagram
            PvCombinationDiagramCanvas(
                project = project,
                result = result,
                modifier = Modifier.testTag("pv_combination_diagram")
            )

            // 3. Battery Combination Diagram (if applicable)
            if (project.mode != InstallationMode.GRID_TIED) {
                BatteryCombinationDiagramCanvas(
                    result = result,
                    modifier = Modifier.testTag("battery_combination_diagram")
                )
            } else {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Schéma de combinaison batteries non applicable en mode Raccordé au réseau sans stockage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4. Cable Sections & Protection BOM Table
            SectionCard(title = "Nomenclature câbles & protections", icon = Icons.Default.Cable) {
                WiringSpecRow(
                    label = "Câble solaire PV (DC)",
                    value = "${wiring.pvCableSectionMm2} mm² H1Z2Z2-K • Fusible gPV ${wiring.pvFuseOrBreakerAmps} A"
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                WiringSpecRow(
                    label = "Tension chaîne PV (Vmp / Voc)",
                    value = "${wiring.pvStringVmpV.roundToInt()} V / ${wiring.pvStringVocV.roundToInt()} V (Froid ${wiring.pvStringVocColdV.roundToInt()} V)"
                )
                if (project.mode != InstallationMode.GRID_TIED) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    WiringSpecRow(
                        label = "Liaison batteries -> bus DC",
                        value = "${wiring.batteryCableSectionMm2} mm² • Fusible Mega ${wiring.batteryFuseAmps} A"
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    WiringSpecRow(
                        label = "Régulateur MPPT idéal",
                        value = result.idealRegulatorLabel
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                WiringSpecRow(
                    label = if (project.loadRegime.isDc && project.mode == InstallationMode.OFF_GRID) {
                        "Distribution ${project.loadRegime.shortLabel}"
                    } else {
                        "Départ AC (${project.loadRegime.shortLabel})"
                    },
                    value = "${wiring.acCableSectionMm2} mm² • Disjoncteur ${wiring.acBreakerAmps} A"
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                WiringSpecRow(
                    label = "Mise à la terre (Terre PE)",
                    value = "Cuivre ${wiring.earthCableSectionMm2} mm² (châssis + parafoudres)"
                )
            }

            // 5. Contextual Technical Advice for this Project
            ConseilsTechniques(
                adviceItems = projectAdvice,
                projectName = project.name,
                onApplyRecommendedCables = onApplyRecommendedCables,
                modifier = Modifier.testTag("wiring_conseils_techniques")
            )

            OutlinedButton(
                onClick = onOpenPdfExport,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("wiring_export_pdf_button")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Exporter le dossier avec schémas (PDF)")
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun WiringSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.weight(1.2f)
        )
    }
}
