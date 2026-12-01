package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.data.remote.ProjectVersionReason
import com.example.data.remote.SolarProjectVersion
import com.example.domain.model.InstallationMode
import com.example.domain.model.SolarProjectInput
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.viewmodel.ProjectHistoryUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectHistorySheet(
    historyState: ProjectHistoryUiState,
    currentProject: SolarProjectInput,
    onRefresh: () -> Unit,
    onRestoreVersion: (SolarProjectVersion) -> Unit,
    onDeleteVersion: (SolarProjectVersion) -> Unit,
    onDismiss: () -> Unit
) {
    var pendingRestoreVersion by remember { mutableStateOf<SolarProjectVersion?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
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
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Historique des versions (Firestore)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        val subtitle = when (historyState) {
                            is ProjectHistoryUiState.Loaded -> historyState.projectName
                            is ProjectHistoryUiState.Loading -> historyState.projectName
                            is ProjectHistoryUiState.Error -> historyState.projectName
                            ProjectHistoryUiState.Idle -> currentProject.name
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("history_refresh_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Actualiser l'historique")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(12.dp))

            when (historyState) {
                ProjectHistoryUiState.Idle -> Unit

                is ProjectHistoryUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Chargement des versions Firestore...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is ProjectHistoryUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = historyState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("history_retry_button")
                            ) {
                                Text("Réessayer")
                            }
                        }
                    }
                }

                is ProjectHistoryUiState.Loaded -> {
                    if (historyState.versions.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = SolarEmerald
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Aucune version archivée pour l'instant",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Chaque sauvegarde ou synchronisation Cloud crée automatiquement un instantané consultable et restaurable ici.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "${historyState.versions.size} instantané(s) Cloud archivé(s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 380.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(historyState.versions, key = { it.versionId }) { version ->
                                ProjectVersionCard(
                                    version = version,
                                    isLatest = version == historyState.versions.firstOrNull(),
                                    isBusy = historyState.isRestoring,
                                    onRequestRestore = { pendingRestoreVersion = version },
                                    onDelete = { onDeleteVersion(version) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("history_close_button")
            ) {
                Text("Fermer")
            }
        }
    }

    val toConfirm = pendingRestoreVersion
    if (toConfirm != null) {
        val dateText = remember(toConfirm.createdAtMs) {
            SimpleDateFormat("dd MMM yyyy à HH:mm", Locale.FRANCE).format(Date(toConfirm.createdAtMs))
        }
        AlertDialog(
            onDismissRequest = { pendingRestoreVersion = null },
            icon = { Icon(Icons.Default.Restore, contentDescription = null) },
            title = { Text("Restaurer cette version ?") },
            text = {
                Text(
                    "Le projet « ${toConfirm.input.name} » sera restauré à son état du $dateText (${toConfirm.panelCount} panneaux • ${String.format(Locale.FRANCE, "%.2f", toConfirm.installedPeakPowerKwc)} kWc).\n\nUne copie de l'état actuel sera automatiquement archivée dans Firestore avant restauration."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreVersion = null
                        onRestoreVersion(toConfirm)
                    },
                    modifier = Modifier.testTag("confirm_restore_version_btn")
                ) {
                    Text("Restaurer")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreVersion = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun ProjectVersionCard(
    version: SolarProjectVersion,
    isLatest: Boolean,
    isBusy: Boolean,
    onRequestRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = remember(version.createdAtMs) {
        SimpleDateFormat("dd MMM yyyy • HH:mm:ss", Locale.FRANCE).format(Date(version.createdAtMs))
    }
    val reasonColor = when (version.snapshotReason) {
        ProjectVersionReason.MANUAL_SAVE -> MaterialTheme.colorScheme.primary
        ProjectVersionReason.AUTO_SYNC -> SolarEmerald
        ProjectVersionReason.PRE_RESTORE -> SolarAmber
        ProjectVersionReason.RESTORE -> MaterialTheme.colorScheme.secondary
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isLatest) 1.4.dp else 1.dp,
            color = if (isLatest) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("version_card_${version.versionId}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = reasonColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = version.snapshotReason.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = reasonColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = version.input.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = version.changeSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(6.dp))
            val specLine = buildString {
                append(version.input.mode.shortLabel)
                append(" • ")
                append("${version.panelCount} pan.")
                append(" (")
                append(String.format(Locale.FRANCE, "%.2f", version.installedPeakPowerKwc))
                append(" kWc)")
                if (version.input.mode != InstallationMode.GRID_TIED) {
                    append(" • Autonomie ${version.input.autonomyDays} j")
                }
            }
            Text(
                text = specLine,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onRequestRestore,
                    enabled = !isBusy,
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("restore_version_${version.versionId}")
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restaurer cette version")
                }
                IconButton(
                    onClick = onDelete,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("delete_version_${version.versionId}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Supprimer cette version",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
