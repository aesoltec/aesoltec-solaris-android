package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SolarPower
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.SolarSizingCalculator
import com.example.domain.model.ApplianceItem
import com.example.domain.model.ConsumptionInputMode
import com.example.domain.model.InstallationMode
import com.example.domain.model.IrradiationSource
import com.example.domain.model.LoadRegime
import com.example.domain.model.OfflineApplianceCatalog
import com.example.domain.model.OfflineBatteryCatalog
import com.example.domain.model.OfflinePanelCatalog
import com.example.domain.model.ProjectStatus
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.theme.SolarNavy
import com.example.ui.viewmodel.LocationFetchState
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private val simplePanelOptionsWp = listOf(100, 150, 200, 250, 300, 350, 400, 450, 500, 550)
private val simpleSystemVoltages = listOf(12, 24, 48)
private val simpleSunHoursOptions = listOf(1, 2, 3, 4, 5, 6, 7, 8)
private val simpleAutonomyDaysOptions = (1..14).toList()

@Composable
fun SimpleCalculatorContent(
    project: SolarProjectInput,
    result: SolarSizingResult,
    locationState: LocationFetchState,
    hasUnsavedChanges: Boolean,
    onUpdateProject: ((SolarProjectInput) -> SolarProjectInput) -> Unit,
    onAddOrUpdateAppliance: (ApplianceItem) -> Unit,
    onRemoveAppliance: (String) -> Unit,
    onRequestGpsIrradiation: () -> Unit,
    onSaveProject: (ProjectStatus) -> Unit,
    onOpenPdfExport: () -> Unit,
    onSwitchToExpertMode: () -> Unit,
    onScrollToResults: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = remember(project, result) {
        SolarSizingCalculator.computeSimpleSummary(project, result)
    }

    var editingItem by remember(project.id) { mutableStateOf<ApplianceItem?>(null) }
    var nameText by remember(project.id, editingItem?.id) {
        mutableStateOf(editingItem?.name ?: "")
    }
    var powerText by remember(project.id, editingItem?.id) {
        mutableStateOf(editingItem?.powerWatts?.toString() ?: "")
    }
    var qtyText by remember(project.id, editingItem?.id) {
        mutableStateOf(editingItem?.quantity?.toString() ?: "")
    }
    var hoursText by remember(project.id, editingItem?.id) {
        mutableStateOf(
            if (editingItem != null) {
                String.format(Locale.US, "%.1f", editingItem!!.hoursPerDay)
            } else {
                ""
            }
        )
    }
    var formError by remember { mutableStateOf<String?>(null) }
    var resultsYOffset by remember { mutableStateOf(0) }
    var hasClickedCalculate by remember(project.id) { mutableStateOf(false) }

    val activeSystemVoltage = if (project.systemVoltageV in simpleSystemVoltages) {
        project.systemVoltageV
    } else {
        result.resolvedSystemVoltageV.takeIf { it in simpleSystemVoltages } ?: 12
    }

    fun ensureSimpleStorageProject(p: SolarProjectInput): SolarProjectInput {
        val nextMode = if (p.mode == InstallationMode.GRID_TIED) InstallationMode.OFF_GRID else p.mode
        val nextSysV = if (p.systemVoltageV in simpleSystemVoltages) p.systemVoltageV else activeSystemVoltage
        return p.copy(
            mode = nextMode,
            consumptionInputMode = ConsumptionInputMode.APPLIANCES,
            systemVoltageV = nextSysV
        )
    }

    fun submitApplianceForm() {
        val parsedPower = powerText.trim().toIntOrNull()
        val parsedQty = qtyText.trim().ifEmpty { "1" }.toIntOrNull()
        val parsedHours = hoursText.trim().replace(',', '.').toDoubleOrNull()
        if (parsedPower == null || parsedPower <= 0) {
            formError = "Entrez la puissance de l'appareil en Watts (ex : 100)."
            return
        }
        if (parsedQty == null || parsedQty <= 0) {
            formError = "Entrez une quantité valide (au moins 1)."
            return
        }
        if (parsedHours == null || parsedHours <= 0.0 || parsedHours > 24.0) {
            formError = "Entrez la durée d'utilisation entre 0,1 et 24 heures/jour."
            return
        }
        formError = null
        val cleanName = nameText.trim().ifBlank { "Appareil #${project.appliances.size + 1}" }
        val item = ApplianceItem(
            id = editingItem?.id ?: UUID.randomUUID().toString(),
            name = cleanName,
            powerWatts = parsedPower.coerceIn(1, 50000),
            hoursPerDay = parsedHours.coerceIn(0.1, 24.0),
            quantity = parsedQty.coerceIn(1, 500),
            voltageV = if (project.loadRegime.isDc) activeSystemVoltage else 230
        )
        onUpdateProject { ensureSimpleStorageProject(it) }
        onAddOrUpdateAppliance(item)
        editingItem = null
        nameText = ""
        powerText = ""
        qtyText = ""
        hoursText = ""
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ÉTAPE 1 : Vos appareils à alimenter
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("simple_equipment_table_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StepHeader(stepNumber = 1, title = "Vos appareils à alimenter")
                    if (project.appliances.isEmpty()) {
                        TextButton(
                            onClick = {
                                onUpdateProject { current ->
                                    ensureSimpleStorageProject(current).copy(
                                        appliances = listOf(
                                            ApplianceItem("led", "Éclairage LED", 60, 5.0, 2, 230),
                                            ApplianceItem("fridge", "Réfrigérateur A++", 95, 8.0, 1, 230),
                                            ApplianceItem("tv", "Téléviseur LED", 85, 4.0, 1, 230)
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag("simple_load_example_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Exemple")
                        }
                    }
                }

                // Compact Appliance List / Table
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SolarAmber.copy(alpha = 0.18f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "N°",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(22.dp)
                            )
                            Text(
                                text = "Appareil",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1.3f)
                            )
                            Text(
                                text = "W × Nbr",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.85f)
                            )
                            Text(
                                text = "h/j",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.5f)
                            )
                            Text(
                                text = "Wh/j",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.75f)
                            )
                            Spacer(modifier = Modifier.width(64.dp))
                        }

                        if (project.appliances.isEmpty()) {
                            Text(
                                text = "Aucun appareil ajouté. Ajoutez vos équipements ci-dessous ou cliquez sur « Exemple ».",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        } else {
                            project.appliances.forEachIndexed { idx, item ->
                                val itemWh = item.powerWatts * item.quantity * item.hoursPerDay
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("simple_appliance_row_${item.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        modifier = Modifier.width(22.dp)
                                    )
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1.3f)
                                    )
                                    Text(
                                        text = "${item.powerWatts}×${item.quantity}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.85f)
                                    )
                                    Text(
                                        text = String.format(Locale.FRANCE, "%.1f", item.hoursPerDay),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.5f)
                                    )
                                    Text(
                                        text = "${itemWh.roundToInt()}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.75f)
                                    )
                                    Row(
                                        modifier = Modifier.width(64.dp),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        IconButton(
                                            onClick = { editingItem = item },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("simple_edit_appliance_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Modifier ${item.name}",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (editingItem?.id == item.id) editingItem = null
                                                onRemoveAppliance(item.id)
                                            },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("simple_delete_appliance_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Supprimer ${item.name}",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Puissance : ${summary.totalAppliancePowerW} W",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = String.format(Locale.FRANCE, "Besoin : %.0f Wh/j", summary.totalApplianceEnergyWh),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Quick-fill preset chips
                Text(
                    text = if (editingItem == null) "Ajout rapide ou saisie manuelle :" else "Modification : ${editingItem!!.name}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (editingItem == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OfflineApplianceCatalog.presets.take(6).forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                nameText = preset.name
                                powerText = preset.powerWatts.toString()
                                qtyText = preset.quantity.toString()
                                hoursText = String.format(Locale.US, "%.1f", preset.hoursPerDay)
                                formError = null
                            },
                            label = { Text("${preset.name.substringBefore(" (")} (${preset.powerWatts}W)") },
                            modifier = Modifier.testTag("simple_preset_${preset.id}")
                        )
                    }
                }

                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Nom de l'appareil") },
                    placeholder = { Text("Ex : Réfrigérateur, Éclairage LED, TV...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("simple_appliance_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = powerText,
                        onValueChange = {
                            powerText = it
                            formError = null
                        },
                        label = { Text("Puissance (W)") },
                        placeholder = { Text("100") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("simple_appliance_power_input")
                    )

                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = {
                            qtyText = it
                            formError = null
                        },
                        label = { Text("Nombre") },
                        placeholder = { Text("1") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("simple_appliance_qty_input")
                    )

                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = {
                            hoursText = it
                            formError = null
                        },
                        label = { Text("Heures/j") },
                        placeholder = { Text("5") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(0.95f)
                            .testTag("simple_appliance_hours_input")
                    )
                }

                if (formError != null) {
                    Text(
                        text = formError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (editingItem != null) {
                        OutlinedButton(
                            onClick = { editingItem = null },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Annuler")
                        }
                    }
                    Button(
                        onClick = { submitApplianceForm() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("simple_add_appliance_button")
                    ) {
                        Icon(
                            imageVector = if (editingItem == null) Icons.Default.Add else Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (editingItem == null) "Ajouter l'appareil" else "Enregistrer",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // ÉTAPE 2 : Votre matériel & Ensoleillement
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StepHeader(stepNumber = 2, title = "Votre matériel & ensoleillement")

                // Row 1: Panneau (Wc) & Batterie (Ah)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val panelOptions = remember(project.panelPowerWp) {
                        (simplePanelOptionsWp + project.panelPowerWp).distinct().sorted()
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        SimpleDropdownSelector(
                            label = "Panneau (Wc)",
                            selectedLabel = "${project.panelPowerWp} Wc",
                            options = panelOptions,
                            optionLabel = { "$it Wc" },
                            onSelect = { wp ->
                                val area = OfflinePanelCatalog.presets.firstOrNull { it.powerWp == wp }?.areaM2
                                    ?: (wp / 215.0).coerceIn(0.4, 3.0)
                                onUpdateProject {
                                    ensureSimpleStorageProject(it).copy(
                                        panelPowerWp = wp,
                                        panelAreaM2 = area
                                    )
                                }
                            },
                            testTag = "simple_dropdown_panel_wp"
                        )
                    }

                    val batteryAhOptions = remember(project.batteryUnitCapacityAh) {
                        (OfflineBatteryCatalog.unitCapacitiesAh + project.batteryUnitCapacityAh).distinct().sorted()
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        SimpleDropdownSelector(
                            label = "Batterie (Ah)",
                            selectedLabel = "${project.batteryUnitCapacityAh} Ah",
                            options = batteryAhOptions,
                            optionLabel = { "$it Ah" },
                            onSelect = { ah ->
                                onUpdateProject {
                                    ensureSimpleStorageProject(it).copy(batteryUnitCapacityAh = ah)
                                }
                            },
                            testTag = "simple_dropdown_battery_ah"
                        )
                    }
                }

                // Row 2: Système (V) & Tension batterie (V)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        SimpleDropdownSelector(
                            label = "Système (V)",
                            selectedLabel = "$activeSystemVoltage V",
                            options = simpleSystemVoltages,
                            optionLabel = { "$it V" },
                            onSelect = { sysV ->
                                onUpdateProject { current ->
                                    val nextBatV = if (current.batteryUnitVoltageV > sysV) {
                                        if (sysV >= 24) 24 else 12
                                    } else {
                                        current.batteryUnitVoltageV
                                    }
                                    val nextRegime = if (current.loadRegime.isDc) {
                                        when (sysV) {
                                            12 -> LoadRegime.DC_12V
                                            24 -> LoadRegime.DC_24V
                                            else -> LoadRegime.DC_48V
                                        }
                                    } else {
                                        current.loadRegime
                                    }
                                    ensureSimpleStorageProject(current).copy(
                                        systemVoltageV = sysV,
                                        batteryUnitVoltageV = nextBatV,
                                        loadRegime = nextRegime
                                    )
                                }
                            },
                            testTag = "simple_dropdown_system_v"
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        SimpleDropdownSelector(
                            label = "Tension bat. (V)",
                            selectedLabel = "${project.batteryUnitVoltageV} V",
                            options = OfflineBatteryCatalog.unitVoltages,
                            optionLabel = { "$it V" },
                            onSelect = { batV ->
                                onUpdateProject { current ->
                                    val baseSysV = if (current.systemVoltageV in simpleSystemVoltages) {
                                        current.systemVoltageV
                                    } else {
                                        activeSystemVoltage
                                    }
                                    val adjustedSysV = if (batV > baseSysV) {
                                        simpleSystemVoltages.firstOrNull { it >= batV } ?: 48
                                    } else {
                                        baseSysV
                                    }
                                    ensureSimpleStorageProject(current).copy(
                                        systemVoltageV = adjustedSysV,
                                        batteryUnitVoltageV = batV
                                    )
                                }
                            },
                            testTag = "simple_dropdown_battery_v"
                        )
                    }
                }

                // Row 3: Soleil (h/j) + GPS & Autonomie (jours)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    val currentHoursDisplay = if (project.dailyHsp % 1.0 == 0.0) {
                        "${project.dailyHsp.roundToInt()} h/j"
                    } else {
                        String.format(Locale.FRANCE, "%.1f h/j", project.dailyHsp)
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        SimpleDropdownSelector(
                            label = "Soleil / jour",
                            selectedLabel = currentHoursDisplay,
                            options = simpleSunHoursOptions,
                            optionLabel = { "$it h/jour" },
                            onSelect = { hours ->
                                onUpdateProject {
                                    ensureSimpleStorageProject(it).copy(
                                        dailyHsp = hours.toDouble(),
                                        dailyGhiKwhM2 = null,
                                        monthlyHsp = emptyList(),
                                        irradiationSource = IrradiationSource.MANUAL
                                    )
                                }
                            },
                            testTag = "simple_dropdown_sun_hours"
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        SimpleDropdownSelector(
                            label = "Autonomie",
                            selectedLabel = "${project.autonomyDays} jour${if (project.autonomyDays > 1) "s" else ""}",
                            options = simpleAutonomyDaysOptions,
                            optionLabel = { "$it jour${if (it > 1) "s" else ""}" },
                            onSelect = { days ->
                                onUpdateProject {
                                    ensureSimpleStorageProject(it).copy(autonomyDays = days)
                                }
                            },
                            testTag = "simple_dropdown_autonomy_days"
                        )
                    }
                }

                OutlinedButton(
                    onClick = onRequestGpsIrradiation,
                    enabled = locationState !is LocationFetchState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("simple_gps_button")
                ) {
                    if (locationState is LocationFetchState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Détection de l'ensoleillement...")
                    } else {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Détecter les heures de soleil par GPS",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Remplir le soleil automatiquement via GPS (${project.clientLocationName})")
                    }
                }
            }
        }

        // Primary CALCULER CTA Button
        Button(
            onClick = {
                onUpdateProject { ensureSimpleStorageProject(it) }
                hasClickedCalculate = true
                onScrollToResults(resultsYOffset)
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("simple_calculate_button")
        ) {
            Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Calculer mon installation",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // ÉTAPE 3 : Résultats clairs
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
                width = if (hasClickedCalculate && summary.hasAppliances) 2.dp else 1.dp,
                color = if (hasClickedCalculate && summary.hasAppliances) SolarEmerald else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    resultsYOffset = coords.positionInParent().y.roundToInt()
                }
                .testTag("simple_results_card")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SolarNavy)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SolarPower,
                            contentDescription = null,
                            tint = SolarAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "3. Votre installation solaire",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SolarEmerald.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = "${activeSystemVoltage}V",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 3 Key Visual KPI Tiles at a glance
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SimpleKpiTile(
                            label = "Panneaux",
                            value = "${summary.panelCount}",
                            sub = if (summary.hasAppliances) "${summary.pvArrayPowerWp} Wc" else "0 Wc",
                            accent = SolarAmber,
                            modifier = Modifier.weight(1f)
                        )
                        SimpleKpiTile(
                            label = "Batteries",
                            value = "${summary.batteryCount}",
                            sub = if (summary.hasAppliances) "${summary.batteryCapacityAh.roundToInt()} Ah" else "0 Ah",
                            accent = SolarEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        SimpleKpiTile(
                            label = "Onduleur",
                            value = if (summary.inverterPowerWatts > 0) "${summary.inverterPowerWatts} W" else "0 W",
                            sub = if (summary.regulatorCount > 0) "MPPT ${summary.regulatorAmps}A" else "0 A",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    SimpleResultLine(
                        label = "Énergie à produire",
                        value = if (summary.hasAppliances) {
                            String.format(Locale.FRANCE, "%.2f kWh/jour", summary.energyToProduceKwh)
                        } else "0 kWh/jour",
                        testTag = "simple_res_energy"
                    )
                    SimpleResultLine(
                        label = "Champ photovoltaïque",
                        value = if (summary.hasAppliances) {
                            String.format(Locale.FRANCE, "%d Wc (%.2f kWc)", summary.pvArrayPowerWp, summary.pvArrayPowerKwc)
                        } else "0 Wc",
                        testTag = "simple_res_pv_power"
                    )
                    SimpleResultLine(
                        label = "Nombre de panneaux",
                        value = "${summary.panelCount}",
                        highlight = summary.hasAppliances,
                        testTag = "simple_res_panel_count"
                    )
                    SimpleResultLine(
                        label = "Courant de charge",
                        value = if (summary.hasAppliances) {
                            String.format(Locale.FRANCE, "%.1f A", summary.chargeCurrentAmps)
                        } else "0 A",
                        testTag = "simple_res_charge_current"
                    )
                    SimpleResultLine(
                        label = "Capacité de la batterie",
                        value = if (summary.hasAppliances) {
                            "${summary.batteryCapacityAh.roundToInt()} Ah"
                        } else "0 Ah",
                        testTag = "simple_res_battery_ah"
                    )
                    SimpleResultLine(
                        label = "Nombre de batteries",
                        value = "${summary.batteryCount}",
                        highlight = summary.hasAppliances,
                        testTag = "simple_res_battery_count"
                    )
                    SimpleResultLine(
                        label = "Séries de batteries (parallèle)",
                        value = "${summary.batteryParallelStrings}",
                        testTag = "simple_res_battery_series"
                    )
                    SimpleResultLine(
                        label = "Batteries par série",
                        value = "${summary.batteriesPerSeries}",
                        testTag = "simple_res_batteries_per_series"
                    )
                    SimpleResultLine(
                        label = "Régulateur MPPT",
                        value = if (summary.hasAppliances) {
                            "${summary.regulatorCount} × ${summary.regulatorAmps} A"
                        } else "0",
                        testTag = "simple_res_regulator_count"
                    )
                    SimpleResultLine(
                        label = "Puissance de l'onduleur",
                        value = if (summary.hasAppliances && summary.inverterPowerWatts > 0) {
                            "${summary.inverterPowerWatts} W (${summary.inverterPowerVa} VA)"
                        } else "0 W",
                        highlight = summary.hasAppliances,
                        testTag = "simple_res_inverter_power"
                    )

                    AnimatedVisibility(visible = summary.hasAppliances) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onSaveProject(ProjectStatus.IN_PROGRESS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("simple_save_button")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (hasUnsavedChanges) "Enregistrer" else "Sauvegardé")
                            }
                            OutlinedButton(
                                onClick = onOpenPdfExport,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("simple_export_button")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PDF / CSV")
                            }
                        }
                    }
                }
            }
        }

        // Mode Expert Callout Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Engineering,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Vous souhaitez plus de fonctions ?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Le Mode Expert débloque l'architecture Réseau / Hybride, la saisie par compteur, les régimes triphasés, l'audit des câbles DC, le simulateur d'autonomie et le calcul de rentabilité sur 25 ans.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onSwitchToExpertMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("simple_switch_expert_button")
                ) {
                    Icon(Icons.Default.ElectricBolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Passer en Mode Expert")
                }
            }
        }
    }
}

@Composable
private fun StepHeader(
    stepNumber: Int,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "$stepNumber",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SimpleKpiTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SimpleDropdownSelector(
    label: String,
    selectedLabel: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedLabel,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag(testTag)
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(optionLabel(option)) },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SimpleResultLine(
    label: String,
    value: String,
    testTag: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1.15f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier
                .weight(1f)
                .testTag(testTag)
        )
    }
}
