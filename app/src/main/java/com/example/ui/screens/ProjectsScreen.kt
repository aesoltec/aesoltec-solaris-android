package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SolarPower
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.InstallationMode
import com.example.domain.model.ProjectStatus
import com.example.domain.model.SolarProjectSummary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.viewmodel.CloudSyncUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class ProjectFilter(val label: String) {
    ALL("Tous"),
    IN_PROGRESS("En cours"),
    COMPLETED("Finalisés"),
    OFF_GRID("Site isolé"),
    GRID_TIED("Raccordé")
}

@Composable
fun ProjectsScreen(
    projects: List<SolarProjectSummary>,
    activeProjectId: Long,
    cloudSyncState: CloudSyncUiState,
    pendingSyncCount: Int = 0,
    onSyncNow: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onNewProject: () -> Unit,
    onLoadSample: (Boolean) -> Unit,
    onDuplicateProject: (Long) -> Unit,
    onDeleteProject: (Long) -> Unit,
    onToggleStatus: (SolarProjectSummary) -> Unit,
    onExportPdf: (Long) -> Unit,
    onExportCsv: (Long) -> Unit = {},
    onOpenHistory: (Long) -> Unit = {},
    onOpenInExpertMode: (Long) -> Unit = onOpenProject,
    onOpenAiAssistant: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(ProjectFilter.ALL) }

    val recentProjects = remember(projects) {
        projects.sortedByDescending { it.updatedAt }.take(5)
    }

    val filtered = remember(projects, searchQuery, selectedFilter) {
        projects.filter { p ->
            val matchesQuery = searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.locationName.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                ProjectFilter.ALL -> true
                ProjectFilter.IN_PROGRESS -> p.status == ProjectStatus.IN_PROGRESS
                ProjectFilter.COMPLETED -> p.status == ProjectStatus.COMPLETED
                ProjectFilter.OFF_GRID -> p.mode == InstallationMode.OFF_GRID
                ProjectFilter.GRID_TIED -> p.mode == InstallationMode.GRID_TIED
            }
            matchesQuery && matchesFilter
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
        ) {
            CloudSyncBanner(
                cloudSyncState = cloudSyncState,
                projectCount = projects.size,
                pendingSyncCount = pendingSyncCount,
                onSyncNow = onSyncNow
            )

            if (projects.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_solar_hero),
                        contentDescription = "Illustration maison solaire photovoltaïque",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(22.dp))
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "Aucun projet sauvegardé",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Vos projets sont sauvegardés localement dans Room et synchronisés en temps réel via Firebase Firestore.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onNewProject,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("empty_new_project_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Démarrer un dimensionnement")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = onOpenAiAssistant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("empty_ai_assistant_btn")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Assistant IA (3 questions simples)")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onLoadSample(true) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Exemple Site isolé")
                        }
                        OutlinedButton(
                            onClick = { onLoadSample(false) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Exemple Réseau")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Dashboard Overview & AI Setup Quick Launch
                    item(key = "dashboard_overview") {
                        DashboardOverviewCard(
                            projects = projects,
                            onOpenAiAssistant = onOpenAiAssistant
                        )
                    }

                    // Recent Projects Dashboard Carousel
                    item(key = "recent_projects_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Projets récents",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${recentProjects.size} dernier${if (recentProjects.size > 1) "s" else ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    item(key = "recent_projects_carousel") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recent_projects_dashboard")
                        ) {
                            items(recentProjects, key = { "recent_${it.id}" }) { summary ->
                                RecentProjectDashboardCard(
                                    summary = summary,
                                    isActive = summary.id == activeProjectId,
                                    onOpen = { onOpenProject(summary.id) },
                                    onToggleStatus = { onToggleStatus(summary) },
                                    onViewReport = { onExportPdf(summary.id) },
                                    onOpenInExpertMode = { onOpenInExpertMode(summary.id) }
                                )
                            }
                        }
                    }

                    // All Projects Search & Filter Header
                    item(key = "all_projects_search") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Tous les projets (${filtered.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                placeholder = { Text("Rechercher un projet ou un site...") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("projects_search_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ProjectFilter.entries.forEach { filter ->
                                    FilterChip(
                                        selected = selectedFilter == filter,
                                        onClick = { selectedFilter = filter },
                                        label = { Text(filter.label) }
                                    )
                                }
                            }
                        }
                    }

                    items(filtered, key = { it.id }) { item ->
                        ProjectSummaryCard(
                            summary = item,
                            isActive = item.id == activeProjectId,
                            onOpen = { onOpenProject(item.id) },
                            onDuplicate = { onDuplicateProject(item.id) },
                            onDelete = { onDeleteProject(item.id) },
                            onToggleStatus = { onToggleStatus(item) },
                            onExportPdf = { onExportPdf(item.id) },
                            onExportCsv = { onExportCsv(item.id) },
                            onOpenHistory = { onOpenHistory(item.id) },
                            onOpenInExpertMode = { onOpenInExpertMode(item.id) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        }
    }
}

@Composable
private fun DashboardOverviewCard(
    projects: List<SolarProjectSummary>,
    onOpenAiAssistant: () -> Unit
) {
    val totalKwc = remember(projects) { projects.sumOf { it.installedPeakPowerKwc } }
    val completedCount = remember(projects) { projects.count { it.status == ProjectStatus.COMPLETED } }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tableau de bord",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(
                            Locale.FRANCE,
                            "%d projet%s • %.1f kWc cumulés • %d finalisé%s",
                            projects.size,
                            if (projects.size > 1) "s" else "",
                            totalKwc,
                            completedCount,
                            if (completedCount > 1) "s" else ""
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onOpenAiAssistant,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("dashboard_ai_assistant_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Assistant IA")
                }
            }
        }
    }
}

@Composable
private fun RecentProjectDashboardCard(
    summary: SolarProjectSummary,
    isActive: Boolean,
    onOpen: () -> Unit,
    onToggleStatus: () -> Unit,
    onViewReport: () -> Unit,
    onOpenInExpertMode: () -> Unit
) {
    val dateStr = remember(summary.updatedAt) {
        SimpleDateFormat("dd MMM • HH:mm", Locale.FRANCE).format(Date(summary.updatedAt))
    }

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = if (isActive) 4.dp else 2.dp),
        modifier = Modifier
            .width(308.dp)
            .clickable(onClick = onOpen)
            .testTag("recent_project_card_${summary.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Name + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Place,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${summary.locationName} • $dateStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    onClick = onToggleStatus,
                    shape = RoundedCornerShape(50),
                    color = if (summary.status == ProjectStatus.COMPLETED) {
                        SolarEmerald.copy(alpha = 0.16f)
                    } else {
                        SolarAmber.copy(alpha = 0.16f)
                    }
                ) {
                    Text(
                        text = summary.status.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (summary.status == ProjectStatus.COMPLETED) SolarEmerald else SolarAmber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // At-a-glance System Size & Specs Strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SolarPower,
                            contentDescription = null,
                            tint = SolarAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = String.format(Locale.FRANCE, "%.2f kWc", summary.installedPeakPowerKwc),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "${summary.panelCount} pan. • ${String.format(Locale.FRANCE, "%.1f m²", summary.netSurfaceM2)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = summary.mode.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (summary.mode == InstallationMode.GRID_TIED) {
                                summary.loadRegime.shortLabel
                            } else {
                                "${summary.systemVoltageV}V • ROI ${summary.paybackFormatted}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick Actions: View Report & Open in Expert Mode
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onViewReport,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("recent_view_report_${summary.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Voir rapport", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onOpenInExpertMode,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("recent_open_expert_${summary.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Engineering,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Mode Expert", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun ProjectSummaryCard(
    summary: SolarProjectSummary,
    isActive: Boolean,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onToggleStatus: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenInExpertMode: () -> Unit
) {
    val dateStr = remember(summary.updatedAt) {
        SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.FRANCE).format(Date(summary.updatedAt))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isActive) 1.6.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("project_card_${summary.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (summary.isSynced) Icons.Default.CloudDone else Icons.Default.CloudSync,
                            contentDescription = if (summary.isSynced) "Synchronisé Firestore" else "En attente de synchronisation",
                            tint = if (summary.isSynced) SolarEmerald else SolarAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${summary.locationName} • $dateStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = onToggleStatus,
                    shape = RoundedCornerShape(50),
                    color = if (summary.status == ProjectStatus.COMPLETED) {
                        SolarEmerald.copy(alpha = 0.16f)
                    } else {
                        SolarAmber.copy(alpha = 0.16f)
                    }
                ) {
                    Text(
                        text = summary.status.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (summary.status == ProjectStatus.COMPLETED) SolarEmerald else SolarAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoPill(
                    label = String.format(Locale.FRANCE, "%.1f m²", summary.netSurfaceM2),
                    sub = "${summary.panelCount} pan."
                )
                val cfgSub = if (summary.mode == InstallationMode.GRID_TIED) {
                    "${summary.mode.shortLabel} • ${summary.loadRegime.shortLabel}"
                } else {
                    "${summary.mode.shortLabel} • ${summary.systemVoltageV}V"
                }
                InfoPill(
                    label = String.format(Locale.FRANCE, "%.2f kWc", summary.installedPeakPowerKwc),
                    sub = cfgSub
                )
                InfoPill(
                    label = "ROI ${summary.paybackFormatted}",
                    sub = "${summary.annualConsumptionKwh.roundToInt()} kWh/an"
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onOpen) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ouvrir")
                    }
                    TextButton(
                        onClick = onOpenInExpertMode,
                        modifier = Modifier.testTag("open_expert_${summary.id}")
                    ) {
                        Icon(Icons.Default.Engineering, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Expert")
                    }
                }

                Row {
                    IconButton(
                        onClick = onExportPdf,
                        modifier = Modifier.testTag("export_pdf_${summary.id}")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Voir le rapport PDF")
                    }
                    IconButton(
                        onClick = onExportCsv,
                        modifier = Modifier.testTag("export_csv_${summary.id}")
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = "Exporter CSV")
                    }
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("project_history_${summary.id}")
                    ) {
                        Icon(Icons.Default.History, contentDescription = "Historique des versions")
                    }
                    IconButton(onClick = onDuplicate) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Dupliquer")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Supprimer",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPill(label: String, sub: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CloudSyncBanner(
    cloudSyncState: CloudSyncUiState,
    projectCount: Int,
    pendingSyncCount: Int,
    onSyncNow: () -> Unit
) {
    val pendingSuffix = if (pendingSyncCount > 0) {
        " • $pendingSyncCount en attente"
    } else {
        ""
    }
    val (icon, tint, label) = when (cloudSyncState) {
        is CloudSyncUiState.Synced -> if (pendingSyncCount > 0) {
            Triple(
                Icons.Default.CloudSync,
                SolarAmber,
                "$pendingSyncCount modification(s) locale(s) en attente d'envoi"
            )
        } else {
            Triple(
                Icons.Default.CloudDone,
                SolarEmerald,
                "Cloud Firestore synchronisé ($projectCount projet${if (projectCount > 1) "s" else ""})"
            )
        }
        is CloudSyncUiState.Syncing -> Triple(
            Icons.Default.CloudSync,
            MaterialTheme.colorScheme.primary,
            "Synchronisation Room <-> Firestore$pendingSuffix..."
        )
        is CloudSyncUiState.Error -> Triple(
            Icons.Default.SyncProblem,
            MaterialTheme.colorScheme.error,
            "Sync en attente$pendingSuffix : ${cloudSyncState.message}"
        )
        is CloudSyncUiState.Offline -> Triple(
            Icons.Default.CloudOff,
            if (pendingSyncCount > 0) SolarAmber else MaterialTheme.colorScheme.onSurfaceVariant,
            if (pendingSyncCount > 0) {
                "Hors-ligne : $pendingSyncCount modification(s) prête(s) à synchroniser"
            } else {
                "Mode Hors-Ligne (Room locale active)"
            }
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tint.copy(alpha = 0.10f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            TextButton(onClick = onSyncNow, modifier = Modifier.testTag("projects_sync_now_btn")) {
                Text("Synchroniser")
            }
        }
    }
}
