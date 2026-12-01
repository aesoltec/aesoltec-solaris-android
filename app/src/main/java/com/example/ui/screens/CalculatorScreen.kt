package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SettingsInputComponent
import androidx.compose.material.icons.filled.SolarPower
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.AppSettings
import com.example.domain.engine.AdviceSeverity
import com.example.domain.engine.SolarAdvisorEngine
import com.example.domain.model.BatteryType
import com.example.domain.model.CableKind
import com.example.domain.model.ConsumptionInputMode
import com.example.domain.model.InstallationMode
import com.example.domain.model.LoadRegime
import com.example.domain.model.MeasurementUnitSystem
import com.example.domain.model.MeterPhase
import com.example.domain.model.OfflineBatteryCatalog
import com.example.domain.model.OfflinePanelCatalog
import com.example.domain.model.OfflineSolarAtlas
import com.example.domain.model.OrientationPreset
import com.example.domain.model.ProjectStatus
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.domain.model.UnitConverter
import com.example.ui.components.AnnualSavingsSummaryCard
import com.example.ui.components.ApplianceEntryForm
import com.example.ui.components.ApplianceLoadSheet
import com.example.ui.components.ApplianceRowCard
import com.example.ui.components.AutonomySimulatorCard
import com.example.ui.components.ConseilsTechniques
import com.example.ui.components.MetricCard
import com.example.ui.components.MonthlyProductionChart
import com.example.ui.components.PanelArrayVisualizer
import com.example.ui.components.SimpleCalculatorContent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.theme.SolarNavy
import com.example.ui.theme.SolarTerracotta
import com.example.ui.viewmodel.LocationFetchState
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    project: SolarProjectInput,
    result: SolarSizingResult,
    locationState: LocationFetchState,
    hasUnsavedChanges: Boolean,
    onUpdateProject: ((SolarProjectInput) -> SolarProjectInput) -> Unit,
    onSelectMode: (InstallationMode) -> Unit,
    onSelectLoadRegime: (LoadRegime) -> Unit,
    onSelectZone: (com.example.domain.model.SolarZonePreset) -> Unit,
    onUpdateManualHsp: (Double) -> Unit,
    onSelectPanelPreset: (com.example.domain.model.PanelPreset) -> Unit,
    onSelectOrientation: (OrientationPreset) -> Unit,
    onSelectBatteryType: (BatteryType) -> Unit,
    onAddOrUpdateAppliance: (com.example.domain.model.ApplianceItem) -> Unit,
    onRemoveAppliance: (String) -> Unit,
    onFetchGpsIrradiation: () -> Unit,
    onAutoFetchGpsIfNeeded: (Boolean) -> Unit = {},
    onApplySimulatedAutonomy: (Int, Boolean) -> Unit = { _, _ -> },
    onSaveProject: (ProjectStatus) -> Unit,
    onApplyRecommendedCables: () -> Unit = {},
    onOpenSchematics: () -> Unit,
    onOpenProfitability: () -> Unit,
    onOpenPdfExport: () -> Unit,
    onExportCsv: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onPermissionDeniedMessage: (String) -> Unit,
    onToggleExpertMode: (Boolean) -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    appSettings: AppSettings = AppSettings(),
    modifier: Modifier = Modifier
) {
    val unitSystem = appSettings.unitSystem
    val isImperial = unitSystem == MeasurementUnitSystem.IMPERIAL
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    var showApplianceSheet by remember { mutableStateOf(false) }
    var editingAppliance by remember { mutableStateOf<com.example.domain.model.ApplianceItem?>(null) }
    var showZoneDropdown by remember { mutableStateOf(false) }
    var showOrientationDropdown by remember { mutableStateOf(false) }

    var annualInputText by remember(project.id, project.annualConsumptionKwh) {
        mutableStateOf(project.annualConsumptionKwh.roundToInt().toString())
    }
    var customPanelWpText by remember(project.id, project.panelPowerWp) {
        mutableStateOf(project.panelPowerWp.toString())
    }
    var customBatteryAhText by remember(project.id, project.batteryUnitCapacityAh) {
        mutableStateOf(project.batteryUnitCapacityAh.toString())
    }
    var customMeterAmpsText by remember(project.id, project.meterAmperageA) {
        mutableStateOf(project.meterAmperageA.toString())
    }
    var peakLoadText by remember(project.id, project.peakLoadWatts) {
        mutableStateOf(project.peakLoadWatts.toString())
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onFetchGpsIrradiation()
        } else {
            onPermissionDeniedMessage("Permission de localisation refusée. Utilisez l'atlas hors-ligne ci-dessous.")
        }
    }

    fun requestGpsOrFetch() {
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fineGranted || coarseGranted) {
            onFetchGpsIrradiation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        onAutoFetchGpsIfNeeded(fineGranted || coarseGranted)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Mode Facile / Mode Expert Switcher
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calculator_mode_switcher")
            ) {
                SegmentedButton(
                    selected = !appSettings.isExpertMode,
                    onClick = { onToggleExpertMode(false) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        SegmentedButtonDefaults.Icon(active = !appSettings.isExpertMode) {
                            Icon(
                                imageVector = Icons.Default.SolarPower,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    modifier = Modifier.testTag("mode_facile_button")
                ) {
                    Text("Mode Facile")
                }
                SegmentedButton(
                    selected = appSettings.isExpertMode,
                    onClick = { onToggleExpertMode(true) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        SegmentedButtonDefaults.Icon(active = appSettings.isExpertMode) {
                            Icon(
                                imageVector = Icons.Default.Engineering,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    modifier = Modifier.testTag("mode_expert_button")
                ) {
                    Text("Mode Expert")
                }
            }

            OutlinedButton(
                onClick = onOpenAiAssistant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("calc_ai_assistant_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pré-remplir avec l'Assistant IA (3 questions)")
            }

            if (!appSettings.isExpertMode) {
                SimpleCalculatorContent(
                    project = project,
                    result = result,
                    locationState = locationState,
                    hasUnsavedChanges = hasUnsavedChanges,
                    onUpdateProject = onUpdateProject,
                    onAddOrUpdateAppliance = onAddOrUpdateAppliance,
                    onRemoveAppliance = onRemoveAppliance,
                    onRequestGpsIrradiation = { requestGpsOrFetch() },
                    onSaveProject = onSaveProject,
                    onOpenPdfExport = onOpenPdfExport,
                    onSwitchToExpertMode = { onToggleExpertMode(true) },
                    onScrollToResults = { yOffset ->
                        coroutineScope.launch {
                            scrollState.animateScrollTo(yOffset)
                        }
                    }
                )
            } else {
            // Live Hero Results Summary
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SolarNavy,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DIMENSIONNEMENT EN DIRECT",
                            style = MaterialTheme.typography.labelSmall,
                            color = SolarAmber
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = project.mode.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1.2f)) {
                            Text(
                                text = "Surface nécessaire",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.78f)
                            )
                            Text(
                                text = String.format(Locale.FRANCE, "%.1f m²", result.netPanelSurfaceM2),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = SolarAmber,
                                modifier = Modifier.testTag("result_net_surface")
                            )
                            Text(
                                text = String.format(Locale.FRANCE, "%.1f m² avec marge", result.totalSurfaceWithMarginM2),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.75f)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "${result.panelCount} panneaux",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.testTag("result_panel_count")
                            )
                            Text(
                                text = String.format(Locale.FRANCE, "%.2f kWc installés", result.installedPeakPowerKwc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = String.format(
                                    Locale.FRANCE,
                                    "%.0f kWh/an (%d%%)",
                                    result.estimatedAnnualProductionKwh,
                                    result.coverageRatioPercent.roundToInt()
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = ColorEmeraldSoft
                            )
                        }
                    }
                }
            }

            // Section 1: Project Name & Installation Type
            SectionCard(title = "1. Projet & Type d'installation", icon = Icons.Default.SolarPower) {
                OutlinedTextField(
                    value = project.name,
                    onValueChange = { txt -> onUpdateProject { it.copy(name = txt) } },
                    label = { Text("Nom du projet") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_name_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Architecture du système",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InstallationMode.entries.forEach { mode ->
                        FilterChip(
                            selected = project.mode == mode,
                            onClick = { onSelectMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("mode_chip_${mode.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = project.mode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Statut du dossier",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProjectStatus.entries.forEach { st ->
                            FilterChip(
                                selected = project.status == st,
                                onClick = { onUpdateProject { it.copy(status = st) } },
                                label = { Text(st.label) },
                                modifier = Modifier.testTag("status_chip_${st.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Section 2: Location & Solar Irradiation (GPS + GHI + Offline Atlas)
            SectionCard(title = "2. Localisation & Irradiation locale (GHI)", icon = Icons.Default.Public) {
                Button(
                    onClick = { requestGpsOrFetch() },
                    enabled = locationState !is LocationFetchState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("gps_irradiation_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    if (locationState is LocationFetchState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Détection GPS & GHI locale...")
                    } else {
                        Icon(Icons.Default.MyLocation, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Détecter position GPS & GHI locale")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = project.clientLocationName,
                            style = MaterialTheme.typography.titleSmall
                        )
                        val coords = if (project.latitude != null && project.longitude != null) {
                            String.format(Locale.US, "Lat %.3f° • Lon %.3f°", project.latitude, project.longitude)
                        } else "Coordonnées non définies"
                        Text(
                            text = "${project.irradiationSource.label} • $coords",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val displayGhi = project.dailyGhiKwhM2 ?: (project.dailyHsp * 0.91)
                        val annualGhi = displayGhi * 365.0
                        Text(
                            text = String.format(
                                Locale.FRANCE,
                                "GHI locale : %.2f kWh/m²/j (%.0f kWh/m²/an)",
                                displayGhi,
                                annualGhi
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = SolarAmber,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .testTag("local_ghi_summary")
                        )
                        val tiltNote = project.optimalTiltDeg?.let { " • Inclinaison opt. $it°" } ?: ""
                        Text(
                            text = String.format(
                                Locale.FRANCE,
                                "HSP plan incliné : %.2f kWh/m²/j (effective : %.2f)%s",
                                project.dailyHsp,
                                result.effectiveDailyHsp,
                                tiltNote
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                if (locationState is LocationFetchState.Error) {
                    Text(
                        text = locationState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                val currentZone = OfflineSolarAtlas.findById(project.zoneId)
                ExposedDropdownMenuBox(
                    expanded = showZoneDropdown,
                    onExpandedChange = { showZoneDropdown = !showZoneDropdown }
                ) {
                    OutlinedTextField(
                        value = "${currentZone.name} (${String.format(Locale.FRANCE, "%.2f", currentZone.dailyHsp)} kWh/m²/j)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Ou choisir dans l'atlas hors-ligne") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showZoneDropdown) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("zone_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = showZoneDropdown,
                        onDismissRequest = { showZoneDropdown = false }
                    ) {
                        OfflineSolarAtlas.zones.forEach { zone ->
                            DropdownMenuItem(
                                text = {
                                    Text("${zone.name} • ${zone.region} (${String.format(Locale.FRANCE, "%.2f", zone.dailyHsp)})")
                                },
                                onClick = {
                                    onSelectZone(zone)
                                    showZoneDropdown = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                ExposedDropdownMenuBox(
                    expanded = showOrientationDropdown,
                    onExpandedChange = { showOrientationDropdown = !showOrientationDropdown }
                ) {
                    OutlinedTextField(
                        value = project.orientation.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Inclinaison & Orientation") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showOrientationDropdown) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("orientation_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = showOrientationDropdown,
                        onDismissRequest = { showOrientationDropdown = false }
                    ) {
                        OrientationPreset.entries.forEach { orient ->
                            DropdownMenuItem(
                                text = { Text("${orient.label} (×${String.format(Locale.FRANCE, "%.2f", orient.factor)})") },
                                onClick = {
                                    onSelectOrientation(orient)
                                    showOrientationDropdown = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = String.format(Locale.FRANCE, "Ajustement fin HSP : %.2f kWh/m²/jour", project.dailyHsp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = project.dailyHsp.toFloat(),
                    onValueChange = { onUpdateManualHsp(it.toDouble()) },
                    valueRange = 2.0f..7.2f,
                    modifier = Modifier.testTag("hsp_slider")
                )
            }

            // Section 3: Consumption, Load Regime, Equipment List & Grid Meter
            SectionCard(title = "3. Régime, Consommation & Équipements", icon = Icons.Default.ElectricMeter) {
                Text(
                    text = "Régime d'alimentation des équipements",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LoadRegime.entries.forEach { regime ->
                        FilterChip(
                            selected = project.loadRegime == regime,
                            onClick = { onSelectLoadRegime(regime) },
                            label = { Text(regime.shortLabel) },
                            modifier = Modifier.testTag("regime_chip_${regime.name.lowercase()}")
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 10.dp)
                ) {
                    Text(
                        text = "${result.regimeAdjustmentNote} Courant max estimé : ${String.format(Locale.FRANCE, "%.1f", result.estimatedLoadCurrentA)} A.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                val availableModes = if (project.mode == InstallationMode.OFF_GRID) {
                    listOf(ConsumptionInputMode.APPLIANCES, ConsumptionInputMode.ANNUAL)
                } else {
                    listOf(
                        ConsumptionInputMode.METER,
                        ConsumptionInputMode.ANNUAL,
                        ConsumptionInputMode.APPLIANCES
                    )
                }

                Text(
                    text = "Méthode de calcul de la consommation",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableModes.forEach { cMode ->
                        FilterChip(
                            selected = project.consumptionInputMode == cMode,
                            onClick = {
                                onUpdateProject { it.copy(consumptionInputMode = cMode) }
                                if (cMode == ConsumptionInputMode.APPLIANCES && project.appliances.isEmpty()) {
                                    showApplianceSheet = true
                                }
                            },
                            label = { Text(cMode.label) },
                            modifier = Modifier.testTag("cons_mode_${cMode.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Non-off-grid Meter Phase (Monophasé / Triphasé) & Amperage
                if (project.mode != InstallationMode.OFF_GRID) {
                    Text(
                        text = "Raccordement compteur (Monophasé / Triphasé)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MeterPhase.entries.forEach { phase ->
                            FilterChip(
                                selected = project.meterPhase == phase,
                                onClick = { onUpdateProject { it.copy(meterPhase = phase) } },
                                label = { Text(phase.label) },
                                modifier = Modifier.testTag("meter_phase_${phase.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Ampérage du disjoncteur / compteur (A)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OfflineBatteryCatalog.meterAmperages.forEach { amps ->
                            FilterChip(
                                selected = project.meterAmperageA == amps,
                                onClick = {
                                    customMeterAmpsText = amps.toString()
                                    onUpdateProject { it.copy(meterAmperageA = amps) }
                                },
                                label = { Text("$amps A") },
                                modifier = Modifier.testTag("meter_amps_$amps")
                            )
                        }
                    }

                    if (project.consumptionInputMode == ConsumptionInputMode.METER) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = customMeterAmpsText,
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isDigit() }
                                customMeterAmpsText = clean
                                clean.toIntOrNull()?.let { a ->
                                    onUpdateProject { it.copy(meterAmperageA = a.coerceIn(5, 400)) }
                                }
                            },
                            label = { Text("Ampérage personnalisé (A)") },
                            suffix = { Text("A") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = String.format(
                                Locale.FRANCE,
                                "Taux d'utilisation moyen du compteur : %.0f%%",
                                project.meterLoadFactorPercent
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = project.meterLoadFactorPercent.toFloat(),
                            onValueChange = { v ->
                                onUpdateProject { it.copy(meterLoadFactorPercent = v.roundToInt().toDouble()) }
                            },
                            valueRange = 4f..50f,
                            modifier = Modifier.testTag("meter_load_factor_slider")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                when (project.consumptionInputMode) {
                    ConsumptionInputMode.APPLIANCES -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Choix des équipements à alimenter",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val totalW = project.appliances.sumOf { it.totalPowerWatts }
                                        Text(
                                            text = String.format(
                                                Locale.FRANCE,
                                                "%d équipement(s) • %d W • %.2f kWh/j",
                                                project.appliances.size,
                                                totalW,
                                                result.dailyEnergyKwh
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { showApplianceSheet = true },
                                        modifier = Modifier.testTag("open_appliances_btn")
                                    ) {
                                        Icon(Icons.Default.ListAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Catalogue")
                                    }
                                }

                                HorizontalDivider()

                                // Inline form: Nom, Tension, Puissance, Qté/Nombre, Temps/jour + Bouton Ajouter / Modifier
                                ApplianceEntryForm(
                                    editingItem = editingAppliance,
                                    defaultVoltageV = project.loadRegime.nominalVoltageV,
                                    nextIndex = project.appliances.size + 1,
                                    onSubmit = { item ->
                                        onAddOrUpdateAppliance(item)
                                        editingAppliance = null
                                    },
                                    onCancelEdit = { editingAppliance = null }
                                )

                                if (project.appliances.isNotEmpty()) {
                                    HorizontalDivider()
                                    Text(
                                        text = "Équipements ajoutés (${project.appliances.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        project.appliances.forEach { app ->
                                            ApplianceRowCard(
                                                item = app,
                                                isBeingEdited = editingAppliance?.id == app.id,
                                                onUpdateQuantity = { newQty ->
                                                    onAddOrUpdateAppliance(app.copy(quantity = newQty))
                                                },
                                                onEdit = { editingAppliance = app },
                                                onRemove = {
                                                    if (editingAppliance?.id == app.id) {
                                                        editingAppliance = null
                                                    }
                                                    onRemoveAppliance(app.id)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ConsumptionInputMode.ANNUAL -> {
                        OutlinedTextField(
                            value = annualInputText,
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isDigit() }
                                annualInputText = clean
                                clean.toDoubleOrNull()?.let { kwh ->
                                    onUpdateProject { it.copy(annualConsumptionKwh = kwh.coerceIn(100.0, 250000.0)) }
                                }
                            },
                            label = { Text("Consommation annuelle (kWh/an)") },
                            suffix = { Text("kWh/an") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("annual_consumption_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(2400, 4500, 6500, 9500, 14000).forEach { preset ->
                                FilterChip(
                                    selected = project.annualConsumptionKwh.roundToInt() == preset,
                                    onClick = {
                                        annualInputText = preset.toString()
                                        onUpdateProject { it.copy(annualConsumptionKwh = preset.toDouble()) }
                                    },
                                    label = { Text("$preset kWh") }
                                )
                            }
                        }
                    }

                    ConsumptionInputMode.METER -> {
                        // Displayed below in live consumption summary
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = String.format(
                                Locale.FRANCE,
                                "Consommation quotidienne calculée : %.2f kWh/jour",
                                result.dailyEnergyKwh
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.testTag("daily_consumption_summary")
                        )
                        val subInfo = if (project.mode != InstallationMode.OFF_GRID) {
                            String.format(
                                Locale.FRANCE,
                                "Compteur %s %d A (%.1f kVA) • %.0f kWh/an",
                                project.meterPhase.shortLabel,
                                project.meterAmperageA,
                                result.meterSubscribedKva,
                                result.effectiveAnnualConsumptionKwh
                            )
                        } else {
                            String.format(Locale.FRANCE, "Soit %.0f kWh/an", result.effectiveAnnualConsumptionKwh)
                        }
                        Text(
                            text = subInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Section 4: Panels, Batteries, Regulator & Inverter
            SectionCard(title = "4. Panneaux, Batteries & Équipement", icon = Icons.Default.GridView) {
                Text(
                    text = "Modèle de panneau photovoltaïque",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OfflinePanelCatalog.presets.forEach { preset ->
                        FilterChip(
                            selected = project.panelPowerWp == preset.powerWp,
                            onClick = {
                                customPanelWpText = preset.powerWp.toString()
                                onSelectPanelPreset(preset)
                            },
                            label = { Text("${preset.powerWp} Wc (${String.format(Locale.FRANCE, "%.2f", preset.areaM2)} m²)") },
                            modifier = Modifier.testTag("panel_chip_${preset.powerWp}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = customPanelWpText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() }
                        customPanelWpText = clean
                        clean.toIntOrNull()?.let { wp ->
                            val clamped = wp.coerceIn(20, 900)
                            val estArea = (clamped / 215.0).coerceIn(0.25, 3.5)
                            onUpdateProject { it.copy(panelPowerWp = clamped, panelAreaM2 = estArea) }
                        }
                    },
                    label = { Text("Puissance unitaire panneau personnalisée (Wc)") },
                    suffix = { Text("Wc") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_panel_wp_input")
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Marge de pose / espacement toiture : +${project.spacingMarginPercent.roundToInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = project.spacingMarginPercent.toFloat(),
                    onValueChange = { v -> onUpdateProject { it.copy(spacingMarginPercent = v.roundToInt().toDouble()) } },
                    valueRange = 0f..30f
                )

                AnimatedVisibility(visible = project.mode != InstallationMode.GRID_TIED) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Parc Batteries (Capacité, Tension & Autonomie)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        // Autonomy days choice
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Jours d'autonomie au choix", style = MaterialTheme.typography.bodyMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (project.autonomyDays > 1) {
                                            onUpdateProject { it.copy(autonomyDays = it.autonomyDays - 1) }
                                        }
                                    },
                                    modifier = Modifier.testTag("autonomy_minus_btn")
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Réduire autonomie")
                                }
                                Text(
                                    text = "${project.autonomyDays} j",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                                )
                                IconButton(
                                    onClick = {
                                        if (project.autonomyDays < 14) {
                                            onUpdateProject { it.copy(autonomyDays = it.autonomyDays + 1) }
                                        }
                                    },
                                    modifier = Modifier.testTag("autonomy_plus_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Augmenter autonomie")
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BatteryType.entries.forEach { bt ->
                                FilterChip(
                                    selected = project.batteryType == bt,
                                    onClick = { onSelectBatteryType(bt) },
                                    label = { Text(bt.shortLabel) },
                                    modifier = Modifier.testTag("battery_chip_${bt.name.lowercase()}")
                                )
                            }
                        }

                        // Battery Unit Voltage (2V, 6V, 12V, 24V, 48V)
                        Text(
                            text = "Tension d'une batterie unitaire",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OfflineBatteryCatalog.unitVoltages.forEach { uv ->
                                FilterChip(
                                    selected = project.batteryUnitVoltageV == uv,
                                    onClick = { onUpdateProject { it.copy(batteryUnitVoltageV = uv) } },
                                    label = { Text("$uv V") },
                                    modifier = Modifier.testTag("bat_unit_v_$uv")
                                )
                            }
                        }

                        // Battery Unit Capacity (Ah)
                        Text(
                            text = "Capacité d'une batterie unitaire (Ah)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OfflineBatteryCatalog.unitCapacitiesAh.forEach { ah ->
                                FilterChip(
                                    selected = project.batteryUnitCapacityAh == ah,
                                    onClick = {
                                        customBatteryAhText = ah.toString()
                                        onUpdateProject { it.copy(batteryUnitCapacityAh = ah) }
                                    },
                                    label = { Text("$ah Ah") },
                                    modifier = Modifier.testTag("bat_unit_ah_$ah")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = customBatteryAhText,
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isDigit() }
                                customBatteryAhText = clean
                                clean.toIntOrNull()?.let { ah ->
                                    onUpdateProject { it.copy(batteryUnitCapacityAh = ah.coerceIn(4, 3000)) }
                                }
                            },
                            label = { Text("Capacité batterie personnalisée (Ah)") },
                            suffix = { Text("Ah") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_battery_ah_input")
                        )

                        // System DC Bus Voltage
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Tension parc :", style = MaterialTheme.typography.bodySmall)
                            listOf(0 to "Auto", 12 to "12V", 24 to "24V", 48 to "48V").forEach { (v, lbl) ->
                                FilterChip(
                                    selected = project.systemVoltageV == v,
                                    onClick = { onUpdateProject { it.copy(systemVoltageV = v) } },
                                    label = { Text(lbl) }
                                )
                            }
                        }

                        if (project.consumptionInputMode != ConsumptionInputMode.APPLIANCES) {
                            OutlinedTextField(
                                value = peakLoadText,
                                onValueChange = { raw ->
                                    val clean = raw.filter { it.isDigit() }
                                    peakLoadText = clean
                                    clean.toIntOrNull()?.let { w ->
                                        onUpdateProject { it.copy(peakLoadWatts = w.coerceIn(200, 50000)) }
                                    }
                                },
                                label = { Text("Puissance de pointe simultanée (W)") },
                                suffix = { Text("W") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Wiring & Distance Audit Subsection
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text(
                    text = "Câblage & Distances prévues (Audit pro)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))

                val pvRange = if (isImperial) 7f..131f else 2f..40f
                val pvDisplayDist = UnitConverter.toDisplayLength(project.pvToRegulatorDistanceM, unitSystem).toFloat()
                Text(
                    text = "Liaison PV ↔ Régulateur/Onduleur : ${UnitConverter.formatLength(project.pvToRegulatorDistanceM, unitSystem, 1)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Slider(
                    value = pvDisplayDist.coerceIn(pvRange.start, pvRange.endInclusive),
                    onValueChange = { v ->
                        val meters = UnitConverter.fromDisplayLengthToMeters(v.roundToInt().toDouble(), unitSystem)
                        onUpdateProject { it.copy(pvToRegulatorDistanceM = (meters * 10.0).roundToInt() / 10.0) }
                    },
                    valueRange = pvRange,
                    modifier = Modifier.testTag("pv_distance_slider")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Câble PV :", style = MaterialTheme.typography.bodySmall)
                    OfflineBatteryCatalog.pvCableSectionsMm2.forEach { mm2 ->
                        val lbl = if (mm2 % 1.0 == 0.0) "${mm2.toInt()} mm²" else "${String.format(Locale.FRANCE, "%.1f", mm2)} mm²"
                        FilterChip(
                            selected = project.pvToRegulatorCableMm2 == mm2,
                            onClick = { onUpdateProject { it.copy(pvToRegulatorCableMm2 = mm2) } },
                            label = { Text(lbl) },
                            modifier = Modifier.testTag("pv_cable_mm2_$mm2")
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(CableKind.SOLAR_FLEX_H1Z2Z2, CableKind.RIGID_CU).forEach { kind ->
                        FilterChip(
                            selected = project.pvCableKind == kind,
                            onClick = { onUpdateProject { it.copy(pvCableKind = kind) } },
                            label = { Text(kind.shortLabel) },
                            modifier = Modifier.testTag("pv_cable_kind_${kind.name.lowercase()}")
                        )
                    }
                }
                val pvAudit = remember(project, result, appSettings) {
                    SolarAdvisorEngine.evaluatePvCable(
                        input = project,
                        result = result,
                        rooftopAmbientTempC = appSettings.rooftopAmbientTempC,
                        maxPvDropPct = appSettings.maxPvVoltageDropPercent,
                        safetyCurrentFactor = appSettings.safetyCurrentFactor
                    )
                }
                val recPvText = if (pvAudit.recommendedMm2 == 2) "2,5 mm²" else "${pvAudit.recommendedMm2} mm²"
                Text(
                    text = String.format(
                        Locale.FRANCE,
                        "Calcul PV (%s) : I = %.1f A • U = %.0f V • L = %s → ΔU = %.1f%% (Iz = %.0f A) • Min normatif : %s",
                        UnitConverter.formatTemperature(appSettings.rooftopAmbientTempC, unitSystem),
                        pvAudit.currentA,
                        pvAudit.voltageV,
                        UnitConverter.formatLength(pvAudit.distanceM, unitSystem, 0),
                        pvAudit.dropPct,
                        pvAudit.effectiveIzA,
                        recPvText
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pvAudit.isCompliant) SolarEmerald else SolarTerracotta
                )

                if (project.mode != InstallationMode.GRID_TIED) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val regRange = if (isImperial) 2f..82f else 0.5f..25f
                    val regDisplayDist = UnitConverter.toDisplayLength(project.regToBatteryDistanceM, unitSystem).toFloat()
                    Text(
                        text = "Distance Régulateur ↔ Batteries : ${UnitConverter.formatLength(project.regToBatteryDistanceM, unitSystem, 1)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = regDisplayDist.coerceIn(regRange.start, regRange.endInclusive),
                        onValueChange = { v ->
                            val meters = if (isImperial) {
                                UnitConverter.fromDisplayLengthToMeters(v.roundToInt().toDouble(), unitSystem)
                            } else {
                                (v * 2).roundToInt() / 2.0
                            }
                            onUpdateProject { it.copy(regToBatteryDistanceM = (meters * 10.0).roundToInt() / 10.0) }
                        },
                        valueRange = regRange,
                        modifier = Modifier.testTag("reg_bat_distance_slider")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Câble Bat. :", style = MaterialTheme.typography.bodySmall)
                        OfflineBatteryCatalog.batteryCableSectionsMm2.forEach { mm2 ->
                            val lbl = if (mm2 % 1.0 == 0.0) "${mm2.toInt()} mm²" else "${String.format(Locale.FRANCE, "%.1f", mm2)} mm²"
                            FilterChip(
                                selected = project.regToBatteryCableMm2 == mm2,
                                onClick = { onUpdateProject { it.copy(regToBatteryCableMm2 = mm2) } },
                                label = { Text(lbl) },
                                modifier = Modifier.testTag("reg_bat_cable_mm2_$mm2")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(CableKind.FLEXIBLE_CU, CableKind.RIGID_CU).forEach { kind ->
                            FilterChip(
                                selected = project.regToBatteryCableKind == kind,
                                onClick = { onUpdateProject { it.copy(regToBatteryCableKind = kind) } },
                                label = { Text(kind.shortLabel) },
                                modifier = Modifier.testTag("reg_bat_cable_kind_${kind.name.lowercase()}")
                            )
                        }
                    }
                    val regAudit = remember(project, result, appSettings) {
                        SolarAdvisorEngine.evaluateRegBatteryCable(
                            input = project,
                            result = result,
                            maxBatDropPct = appSettings.maxBatteryVoltageDropPercent,
                            safetyCurrentFactor = appSettings.safetyCurrentFactor
                        )
                    }
                    val recBatText = if (regAudit.recommendedMm2 == 2) "2,5 mm²" else "${regAudit.recommendedMm2} mm²"
                    Text(
                        text = String.format(
                            Locale.FRANCE,
                            "Calcul Bat. : I = %.0f A • U = %.0f V • L = %s → ΔU = %.2f V (%.1f%%) • Iz = %.0f A • Min : %s",
                            regAudit.currentA,
                            regAudit.voltageV,
                            UnitConverter.formatLength(regAudit.distanceM, unitSystem, 1),
                            regAudit.dropV,
                            regAudit.dropPct,
                            regAudit.effectiveIzA,
                            recBatText
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (regAudit.isCompliant) SolarEmerald else SolarTerracotta
                    )
                    if (!pvAudit.isCompliant || !regAudit.isCompliant) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onApplyRecommendedCables,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("apply_recommended_cables_btn")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Appliquer les sections souples conformes")
                        }
                    }
                } else if (!pvAudit.isCompliant) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onApplyRecommendedCables,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apply_recommended_cables_btn")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Appliquer la section PV H1Z2Z2-K conforme")
                    }
                }
            }

            AutonomySimulatorCard(
                project = project,
                result = result,
                onApplyAutonomyDays = { days -> onApplySimulatedAutonomy(days, false) },
                onSwitchToHybridWithAutonomy = { days -> onApplySimulatedAutonomy(days, true) }
            )

            // Section 5: Results Cards (Surface, Panels, Battery Count, Ideal Regulator, Proposed Inverter)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = "SURFACE TOTALE",
                    value = String.format(Locale.FRANCE, "%.1f m²", result.totalSurfaceWithMarginM2),
                    subtitle = String.format(Locale.FRANCE, "%.1f m² nets de capteurs", result.netPanelSurfaceM2),
                    accentColor = SolarAmber,
                    icon = Icons.Default.SquareFoot,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "PUISSANCE CRÊTE",
                    value = String.format(Locale.FRANCE, "%.2f kWc", result.installedPeakPowerKwc),
                    subtitle = "${result.panelCount} × ${project.panelPowerWp} Wc",
                    accentColor = SolarNavy,
                    icon = Icons.Default.WbSunny,
                    modifier = Modifier.weight(1f)
                )
            }

            if (project.mode != InstallationMode.GRID_TIED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        title = "BATTERIES REQUISES",
                        value = "${result.totalBatteryCount} unités",
                        subtitle = "${result.batterySeriesCount}S × ${result.batteryParallelCount}P (${result.batteryUnitVoltageV}V ${result.batteryUnitCapacityAh}Ah • ${String.format(Locale.FRANCE, "%.1f", result.installedBatteryBankKwh)} kWh)",
                        accentColor = SolarEmerald,
                        icon = Icons.Default.BatteryChargingFull,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("result_battery_count")
                    )
                    MetricCard(
                        title = "RÉGULATEUR IDÉAL",
                        value = "MPPT ${result.idealRegulatorAmps} A",
                        subtitle = "Max ${result.idealRegulatorMaxPvV}V PV • Parc ${result.resolvedSystemVoltageV}V",
                        accentColor = SolarAmber,
                        icon = Icons.Default.SettingsInputComponent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("result_ideal_regulator")
                    )
                }
            }

            // Proposed Inverter / Convertisseur Card (shown for all modes!)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recommended_inverter_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (project.mode == InstallationMode.OFF_GRID) {
                                "INVERSEUR / CONVERTISSEUR PROPOSÉ"
                            } else {
                                "ONDULEUR / INVERSEUR PROPOSÉ"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = result.recommendedInverterLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (project.mode != InstallationMode.GRID_TIED) {
                            Text(
                                text = result.idealRegulatorLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Régime ${project.loadRegime.shortLabel} • Courant de pointe ~${String.format(Locale.FRANCE, "%.1f", result.estimatedLoadCurrentA)} A",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            val allAdvice = remember(project, result, appSettings) {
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
            ConseilsTechniques(
                adviceItems = allAdvice,
                projectName = project.name,
                onApplyRecommendedCables = onApplyRecommendedCables,
                modifier = Modifier.testTag("calculator_conseils_techniques")
            )

            PanelArrayVisualizer(
                panelCount = result.panelCount,
                netSurfaceM2 = result.netPanelSurfaceM2,
                totalSurfaceM2 = result.totalSurfaceWithMarginM2,
                installedKwc = result.installedPeakPowerKwc
            )

            SectionCard(title = "Courbe annuelle : Production vs Consommation", icon = Icons.Default.WbSunny) {
                MonthlyProductionChart(
                    monthlyProductionKwh = result.monthlyProductionKwh,
                    monthlyConsumptionKwh = result.monthlyConsumptionKwh
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = String.format(
                        Locale.FRANCE,
                        "Impact environnemental : %.0f kg de CO₂ évités par an",
                        result.co2AvoidedKgPerYear
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Medium
                )
            }

            AnnualSavingsSummaryCard(
                project = project,
                result = result,
                currencySymbol = appSettings.currencySymbol,
                onSelectClassicRate = { rate ->
                    onUpdateProject { it.copy(electricityRatePerKwh = rate) }
                },
                onOpenDetailedProfitability = onOpenProfitability
            )

            // Action Buttons Bar (Save to Room, ROI Module, PDF Export)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSaveProject(project.status) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_project_button")
                        ) {
                            Icon(
                                imageVector = if (hasUnsavedChanges || project.id == 0L) Icons.Default.Save else Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (project.id == 0L) "Sauvegarder" else "Mettre à jour")
                        }

                        OutlinedButton(
                            onClick = onOpenPdfExport,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export PDF")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportCsv,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_csv_button")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export CSV")
                        }

                        OutlinedButton(
                            onClick = onOpenHistory,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_history_button")
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Historique")
                        }
                    }

                    TextButton(
                        onClick = onOpenSchematics,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goto_schematics_button")
                    ) {
                        Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Schéma de câblage & combinaisons PV / Batteries"
                        )
                    }

                    TextButton(
                        onClick = onOpenProfitability,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goto_profitability_button")
                    ) {
                        Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = String.format(
                                Locale.FRANCE,
                                "Étudier la rentabilité : ROI %s (%.0f %s/an)",
                                result.profitability.paybackFormatted,
                                result.profitability.annualNetSavings,
                                appSettings.currencySymbol
                            )
                        )
                    }
                }
            }

            } // End of Expert Mode content
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showApplianceSheet) {
        ApplianceLoadSheet(
            appliances = project.appliances,
            defaultVoltageV = project.loadRegime.nominalVoltageV,
            initialEditingItem = editingAppliance,
            onAddOrUpdate = onAddOrUpdateAppliance,
            onRemove = { id ->
                if (editingAppliance?.id == id) editingAppliance = null
                onRemoveAppliance(id)
            },
            onDismiss = { showApplianceSheet = false }
        )
    }
}

@Composable
fun SectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

private val ColorEmeraldSoft = Color(0xFF6EE7B7)
