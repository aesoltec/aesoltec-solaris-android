package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.ApplianceItem
import com.example.domain.model.OfflineApplianceCatalog
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import java.util.UUID

@Composable
fun OfflineStatusPill(
    isOfflineMode: Boolean,
    isNetworkAvailable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeOffline = isOfflineMode || !isNetworkAvailable
    val bgColor = if (activeOffline) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val fgColor = if (activeOffline) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        onClick = onClick,
        color = bgColor,
        shape = RoundedCornerShape(50),
        modifier = modifier.testTag("offline_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (activeOffline) Icons.Default.CloudOff else Icons.Default.Wifi,
                contentDescription = if (activeOffline) "Mode hors-ligne" else "Connecté",
                tint = fgColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = when {
                    isOfflineMode -> "Hors-ligne forcé"
                    !isNetworkAvailable -> "Hors-ligne prêt"
                    else -> "En ligne"
                },
                style = MaterialTheme.typography.labelMedium,
                color = fgColor
            )
        }
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ApplianceEntryForm(
    editingItem: ApplianceItem?,
    defaultVoltageV: Int,
    nextIndex: Int,
    onSubmit: (ApplianceItem) -> Unit,
    onCancelEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nameText by remember(editingItem?.id) {
        mutableStateOf(editingItem?.name ?: "")
    }
    var voltageText by remember(editingItem?.id, defaultVoltageV) {
        mutableStateOf((editingItem?.voltageV ?: defaultVoltageV).toString())
    }
    var wattsText by remember(editingItem?.id) {
        mutableStateOf((editingItem?.powerWatts ?: 150).toString())
    }
    var qtyText by remember(editingItem?.id) {
        mutableStateOf((editingItem?.quantity ?: 1).toString())
    }
    var hoursText by remember(editingItem?.id) {
        mutableStateOf(
            if (editingItem != null) String.format(Locale.US, "%.1f", editingItem.hoursPerDay) else "3.0"
        )
    }

    val previewWatts = wattsText.toIntOrNull()?.coerceAtLeast(1) ?: 0
    val previewQty = qtyText.toIntOrNull()?.coerceIn(1, 500) ?: 1
    val previewVoltage = voltageText.toIntOrNull()?.coerceIn(1, 1000) ?: defaultVoltageV
    val previewHours = hoursText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 24.0) ?: 0.0
    val previewDailyKwh = (previewWatts * previewQty * previewHours) / 1000.0
    val previewCurrentA = if (previewVoltage > 0) (previewWatts * previewQty).toDouble() / previewVoltage else 0.0

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (editingItem != null) {
            Text(
                text = "Modification : ${editingItem.name}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        OutlinedTextField(
            value = nameText,
            onValueChange = { nameText = it },
            label = { Text("Nom de l'équipement (ex: Pompe, TV, Frigo...)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appliance_name_input")
        )

        // Quick voltage chips (12V, 24V, 48V, 230V, 400V)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tension :",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(OfflineApplianceCatalog.voltageOptions) { v ->
                    androidx.compose.material3.FilterChip(
                        selected = voltageText.toIntOrNull() == v,
                        onClick = { voltageText = v.toString() },
                        label = { Text("${v}V") },
                        modifier = Modifier.testTag("appliance_voltage_chip_$v")
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = voltageText,
                onValueChange = { voltageText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Tension (V)") },
                suffix = { Text("V") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("appliance_voltage_input")
            )
            OutlinedTextField(
                value = wattsText,
                onValueChange = { wattsText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Puissance (W)") },
                suffix = { Text("W") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1.1f)
                    .testTag("appliance_watts_input")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = qtyText,
                onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Qté / Nombre") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(0.9f)
                    .testTag("appliance_qty_input")
            )
            OutlinedTextField(
                value = hoursText,
                onValueChange = { hoursText = it },
                label = { Text("Temps / jour (h)") },
                suffix = { Text("h/j") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(1.1f)
                    .testTag("appliance_hours_input")
            )
        }

        Text(
            text = String.format(
                Locale.FRANCE,
                "Calcul : %d W tot. sous %d V (~%.1f A) • %.2f kWh/jour",
                previewWatts * previewQty,
                previewVoltage,
                previewCurrentA,
                previewDailyKwh
            ),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (editingItem != null) {
                OutlinedButton(
                    onClick = onCancelEdit,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cancel_edit_appliance_btn")
                ) {
                    Text("Annuler")
                }
            }
            Button(
                onClick = {
                    val w = wattsText.toIntOrNull()?.coerceAtLeast(1) ?: 100
                    val q = qtyText.toIntOrNull()?.coerceIn(1, 500) ?: 1
                    val v = voltageText.toIntOrNull()?.coerceIn(1, 1000) ?: defaultVoltageV
                    val h = hoursText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.1, 24.0) ?: 2.0
                    val label = nameText.trim().ifBlank { "Équipement $nextIndex" }
                    onSubmit(
                        ApplianceItem(
                            id = editingItem?.id ?: UUID.randomUUID().toString().take(8),
                            name = label,
                            powerWatts = w,
                            hoursPerDay = h,
                            quantity = q,
                            voltageV = v,
                            isEssential = editingItem?.isEssential ?: true
                        )
                    )
                    if (editingItem == null) {
                        nameText = ""
                        qtyText = "1"
                    }
                },
                modifier = Modifier
                    .weight(1.4f)
                    .height(48.dp)
                    .testTag("add_custom_appliance_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (editingItem != null) "Enregistrer" else "Ajouter")
            }
        }
    }
}

@Composable
fun ApplianceRowCard(
    item: ApplianceItem,
    isBeingEdited: Boolean,
    onUpdateQuantity: (Int) -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isBeingEdited) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            width = if (isBeingEdited) 1.5.dp else 1.dp,
            color = if (isBeingEdited) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${item.quantity}× ${item.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = String.format(
                            Locale.FRANCE,
                            "%d V • %d W • %.1f h/j -> %.2f kWh/j",
                            item.voltageV,
                            item.powerWatts,
                            item.hoursPerDay,
                            item.dailyKwh
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_appliance_${item.id}")
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.Edit,
                        contentDescription = "Modifier ${item.name}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_appliance_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Retirer ${item.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = String.format(
                        Locale.FRANCE,
                        "Puissance : %d W (~%.1f A)",
                        item.totalPowerWatts,
                        item.estimatedCurrentA
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (item.quantity > 1) onUpdateQuantity(item.quantity - 1) else onRemove()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Diminuer quantité", modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "${item.quantity}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = { onUpdateQuantity(item.quantity + 1) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Augmenter quantité", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplianceLoadSheet(
    appliances: List<ApplianceItem>,
    defaultVoltageV: Int = 230,
    initialEditingItem: ApplianceItem? = null,
    onAddOrUpdate: (ApplianceItem) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var editingItem by remember(initialEditingItem?.id) { mutableStateOf(initialEditingItem) }

    val totalPowerWatts = appliances.sumOf { it.totalPowerWatts }
    val totalDailyKwh = appliances.sumOf { it.dailyKwh }
    val totalAnnualKwh = totalDailyKwh * 365.0

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Équipements & Puissance quotidienne",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = String.format(
                    Locale.FRANCE,
                    "%d W installés • %.2f kWh/jour (%.0f kWh/an)",
                    totalPowerWatts,
                    totalDailyKwh,
                    totalAnnualKwh
                ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))

            ApplianceEntryForm(
                editingItem = editingItem,
                defaultVoltageV = defaultVoltageV,
                nextIndex = appliances.size + 1,
                onSubmit = { item ->
                    onAddOrUpdate(item)
                    editingItem = null
                },
                onCancelEdit = { editingItem = null }
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Équipements ajoutés & catalogue rapide",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (appliances.isNotEmpty()) {
                    items(appliances, key = { "active_${it.id}" }) { item ->
                        ApplianceRowCard(
                            item = item,
                            isBeingEdited = editingItem?.id == item.id,
                            onUpdateQuantity = { newQty -> onAddOrUpdate(item.copy(quantity = newQty)) },
                            onEdit = { editingItem = item },
                            onRemove = {
                                if (editingItem?.id == item.id) editingItem = null
                                onRemove(item.id)
                            }
                        )
                    }
                }

                val activeIds = appliances.map { it.id }.toSet()
                val remaining = OfflineApplianceCatalog.presets.filterNot { it.id in activeIds }
                items(remaining, key = { "preset_${it.id}" }) { preset ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.clickable {
                            onAddOrUpdate(preset.copy(voltageV = defaultVoltageV))
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = String.format(
                                        Locale.FRANCE,
                                        "%d V • %d W • %.1f h/j (%.2f kWh/j)",
                                        defaultVoltageV,
                                        preset.powerWatts,
                                        preset.hoursPerDay,
                                        preset.dailyKwh
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Ajouter ${preset.name}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("close_appliance_sheet_btn")
            ) {
                Text("Valider le bilan d'équipements")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfExportSheet(
    projectName: String,
    isFinalized: Boolean,
    onFinalizeAndExportPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePdfToDevice: () -> Unit,
    onShareCsv: () -> Unit = {},
    onSaveCsvToDevice: () -> Unit = {},
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (isFinalized) "Exporter la fiche finalisée" else "Exporter les données du projet",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Rapport PDF (iText) ou tableur CSV (Excel / Sheets) pour « $projectName »",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(14.dp))

            if (!isFinalized) {
                Button(
                    onClick = {
                        onDismiss()
                        onFinalizeAndExportPdf()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pdf_finalize_export_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Finaliser la fiche & Exporter PDF")
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            Button(
                onClick = {
                    onDismiss()
                    onSharePdf()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pdf_share_button")
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isFinalized) "Partager la fiche finalisée PDF" else "Partager ou Ouvrir le PDF")
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onSavePdfToDevice()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pdf_save_device_button")
            ) {
                Icon(Icons.Default.SaveAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Enregistrer PDF dans mes documents")
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Export tableur CSV (Dimensionnement, 12 mois, ROI 25 ans)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onShareCsv()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("csv_share_button")
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Partager CSV")
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSaveCsvToDevice()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("csv_save_device_button")
                ) {
                    Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Enregistrer CSV")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Annuler")
            }
        }
    }
}
