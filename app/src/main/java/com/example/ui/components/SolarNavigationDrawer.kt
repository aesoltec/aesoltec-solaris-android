package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SolarPower
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.ThemeMode
import com.example.domain.model.InstallationMode
import com.example.domain.model.MeasurementUnitSystem
import com.example.domain.model.SolarProjectInput
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.theme.SolarNavy
import com.example.ui.viewmodel.CloudSyncUiState

@Composable
fun SolarNavigationDrawerContent(
    currentRoute: String?,
    currentProject: SolarProjectInput,
    settings: AppSettings,
    isNetworkAvailable: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    cloudSyncState: CloudSyncUiState,
    pendingSyncCount: Int = 0,
    onNavigateToRoute: (String) -> Unit,
    onCreateNewProject: (InstallationMode) -> Unit,
    onOpenPdfExport: () -> Unit,
    onOpenCsvExport: () -> Unit = {},
    onOpenProjectHistory: () -> Unit = {},
    onToggleOfflineMode: (Boolean) -> Unit,
    onToggleAutoGps: (Boolean) -> Unit,
    onToggleImperialUnits: (Boolean) -> Unit = {},
    onToggleExpertMode: (Boolean) -> Unit = {},
    onCycleThemeDark: (Boolean) -> Unit,
    onNavigateToSettingsSection: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onCloseDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandCalcSubmenu by remember { mutableStateOf(true) }
    var expandTechSubmenu by remember { mutableStateOf(false) }
    var expandSettingsSubmenu by remember { mutableStateOf(true) }
    var expandOtherSettingsSubmenu by remember { mutableStateOf(true) }

    ModalDrawerSheet(
        modifier = modifier
            .width(310.dp)
            .testTag("navigation_drawer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            // Branded Drawer Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SolarNavy)
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SolarPower,
                        contentDescription = null,
                        tint = SolarAmber,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text(
                            text = "AESOLTEC Solaris",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Dimensionnement PV Normatif",
                            style = MaterialTheme.typography.labelSmall,
                            color = SolarAmber
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Projet actif : ${currentProject.name}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        Text(
                            text = "${if (settings.isExpertMode) "Mode Expert" else "Mode Facile"} • ${currentProject.mode.shortLabel} • ${if (settings.forceOfflineMode || !isNetworkAvailable) "Hors-ligne" else "Connecté"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        if (!userEmail.isNullOrBlank() || !userDisplayName.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    tint = SolarEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = userEmail ?: userDisplayName.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Primary section
            DrawerSectionHeader("ESPACE DE TRAVAIL")

            NavigationDrawerItem(
                label = { Text("Mes Projets (Base Room)") },
                icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                selected = currentRoute == "projects",
                onClick = {
                    onNavigateToRoute("projects")
                    onCloseDrawer()
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_projects")
            )

            NavigationDrawerItem(
                label = { Text("Assistant IA (3 questions)") },
                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                selected = currentRoute == "ai_assistant",
                onClick = {
                    onNavigateToRoute("ai_assistant")
                    onCloseDrawer()
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_ai_assistant")
            )

            // Calculateur + Expandable Submenu
            DrawerExpandableGroupHeader(
                title = "Calcul & Dimensionnement",
                icon = Icons.Default.Calculate,
                expanded = expandCalcSubmenu,
                selected = currentRoute == "calculator",
                onClick = { expandCalcSubmenu = !expandCalcSubmenu },
                testTag = "drawer_calc_group"
            )
            AnimatedVisibility(visible = expandCalcSubmenu) {
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    DrawerSubMenuItem(
                        label = "Ouvrir le calculateur actif",
                        icon = Icons.Default.Calculate,
                        selected = currentRoute == "calculator",
                        onClick = {
                            onNavigateToRoute("calculator")
                            onCloseDrawer()
                        },
                        testTag = "drawer_sub_calc_open"
                    )
                    DrawerSubMenuItem(
                        label = "Nouveau : Site isolé (Batteries)",
                        icon = Icons.Default.AddCircleOutline,
                        selected = false,
                        onClick = {
                            onCreateNewProject(InstallationMode.OFF_GRID)
                            onNavigateToRoute("calculator")
                            onCloseDrawer()
                        },
                        testTag = "drawer_sub_new_offgrid"
                    )
                    DrawerSubMenuItem(
                        label = "Nouveau : Raccordé réseau",
                        icon = Icons.Default.AddCircleOutline,
                        selected = false,
                        onClick = {
                            onCreateNewProject(InstallationMode.GRID_TIED)
                            onNavigateToRoute("calculator")
                            onCloseDrawer()
                        },
                        testTag = "drawer_sub_new_grid"
                    )
                    DrawerSubMenuItem(
                        label = "Simulateur d'autonomie & GHI",
                        icon = Icons.Default.BatteryChargingFull,
                        selected = false,
                        onClick = {
                            onNavigateToRoute("calculator")
                            onCloseDrawer()
                        },
                        testTag = "drawer_sub_autonomy"
                    )
                }
            }

            // Schémas + Rentabilité
            NavigationDrawerItem(
                label = { Text("Schémas & Câblage") },
                icon = { Icon(Icons.Default.AccountTree, contentDescription = null) },
                selected = currentRoute == "schematics",
                onClick = {
                    onNavigateToRoute("schematics")
                    onCloseDrawer()
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_schematics")
            )

            NavigationDrawerItem(
                label = { Text("Rentabilité & ROI (25 ans)") },
                icon = { Icon(Icons.Default.TrendingUp, contentDescription = null) },
                selected = currentRoute == "profitability",
                onClick = {
                    onNavigateToRoute("profitability")
                    onCloseDrawer()
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_profitability")
            )

            // Outils & Conseils + Expandable Submenu
            DrawerExpandableGroupHeader(
                title = "Outils Terrain & Conseils",
                icon = Icons.Default.Lightbulb,
                expanded = expandTechSubmenu,
                selected = currentRoute == "offline",
                onClick = { expandTechSubmenu = !expandTechSubmenu },
                testTag = "drawer_tools_group"
            )
            AnimatedVisibility(visible = expandTechSubmenu) {
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    DrawerSubMenuItem(
                        label = "Conseils Techniques & Normes",
                        icon = Icons.Default.Lightbulb,
                        selected = currentRoute == "offline",
                        onClick = {
                            onNavigateToRoute("offline")
                            onCloseDrawer()
                        }
                    )
                    DrawerSubMenuItem(
                        label = "Calculateur section câble DC",
                        icon = Icons.Default.Straighten,
                        selected = false,
                        onClick = {
                            onNavigateToRoute("offline")
                            onCloseDrawer()
                        }
                    )
                    DrawerSubMenuItem(
                        label = "Atlas d'irradiation hors-ligne",
                        icon = Icons.Default.Explore,
                        selected = false,
                        onClick = {
                            onNavigateToRoute("offline")
                            onCloseDrawer()
                        }
                    )
                }
            }

            NavigationDrawerItem(
                label = { Text("Exporter fiche PDF (iText)") },
                icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                selected = false,
                onClick = {
                    onCloseDrawer()
                    onOpenPdfExport()
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_export_pdf")
            )

            NavigationDrawerItem(
                label = { Text("Exporter données tableur (CSV)") },
                icon = { Icon(Icons.Default.TableChart, contentDescription = null) },
                selected = false,
                onClick = {
                    onCloseDrawer()
                    onOpenCsvExport()
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_export_csv")
            )

            NavigationDrawerItem(
                label = { Text("Historique & Versions (Cloud)") },
                icon = { Icon(Icons.Default.History, contentDescription = null) },
                selected = false,
                onClick = {
                    onCloseDrawer()
                    onOpenProjectHistory()
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_project_history")
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp, horizontal = 16.dp))

            // Settings & Other Adjustments Section
            DrawerSectionHeader("PARAMÈTRES & RÉGLAGES")

            DrawerExpandableGroupHeader(
                title = "Paramètres",
                icon = Icons.Default.Settings,
                expanded = expandSettingsSubmenu,
                selected = currentRoute == "settings",
                onClick = { expandSettingsSubmenu = !expandSettingsSubmenu },
                testTag = "drawer_settings_group"
            )
            AnimatedVisibility(visible = expandSettingsSubmenu) {
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    DrawerSubMenuItem(
                        label = "Tous les paramètres",
                        icon = Icons.Default.Settings,
                        selected = currentRoute == "settings",
                        onClick = {
                            onNavigateToSettingsSection()
                            onCloseDrawer()
                        },
                        testTag = "drawer_sub_all_settings"
                    )
                    DrawerSubMenuItem(
                        label = "Valeurs par défaut (PV & Bat.)",
                        icon = Icons.Default.Tune,
                        selected = false,
                        onClick = {
                            onNavigateToSettingsSection()
                            onCloseDrawer()
                        },
                        testTag = "drawer_sub_defaults"
                    )
                    DrawerToggleRow(
                        label = "Mode Expert (Fonctions avancées)",
                        icon = Icons.Default.Engineering,
                        checked = settings.isExpertMode,
                        onCheckedChange = onToggleExpertMode,
                        testTag = "drawer_toggle_expert_mode"
                    )
                    DrawerToggleRow(
                        label = "Thème Sombre Terrain",
                        icon = Icons.Default.Contrast,
                        checked = settings.themeMode == ThemeMode.DARK,
                        onCheckedChange = onCycleThemeDark,
                        testTag = "drawer_toggle_dark"
                    )
                }
            }

            DrawerExpandableGroupHeader(
                title = "Autres réglages",
                icon = Icons.Default.Tune,
                expanded = expandOtherSettingsSubmenu,
                selected = false,
                onClick = { expandOtherSettingsSubmenu = !expandOtherSettingsSubmenu },
                testTag = "drawer_other_settings_group"
            )
            AnimatedVisibility(visible = expandOtherSettingsSubmenu) {
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    DrawerToggleRow(
                        label = "Auto-GPS & GHI locale",
                        icon = Icons.Default.MyLocation,
                        checked = settings.autoDetectGpsGhi,
                        onCheckedChange = onToggleAutoGps,
                        testTag = "drawer_toggle_autogps"
                    )
                    DrawerToggleRow(
                        label = "Mode Hors-Ligne forcé",
                        icon = Icons.Default.CloudOff,
                        checked = settings.forceOfflineMode,
                        onCheckedChange = onToggleOfflineMode,
                        testTag = "drawer_toggle_offline"
                    )
                    DrawerToggleRow(
                        label = "Unités impériales (ft, °F)",
                        icon = Icons.Default.Straighten,
                        checked = settings.unitSystem == MeasurementUnitSystem.IMPERIAL,
                        onCheckedChange = onToggleImperialUnits,
                        testTag = "drawer_toggle_imperial"
                    )
                    DrawerSubMenuItem(
                        label = "Normes & Seuils câblage (UTE)",
                        icon = Icons.Default.Info,
                        selected = false,
                        onClick = {
                            onNavigateToSettingsSection()
                            onCloseDrawer()
                        },
                        testTag = "drawer_sub_norms"
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp, horizontal = 16.dp))
            DrawerSectionHeader("CLOUD FIRESTORE & COMPTE")

            val (syncLabel, syncIcon) = when (cloudSyncState) {
                is CloudSyncUiState.Synced -> if (pendingSyncCount > 0) {
                    "$pendingSyncCount modif. en attente • Synchroniser" to Icons.Default.CloudSync
                } else {
                    "Firestore synchronisé • Mettre à jour" to Icons.Default.CloudDone
                }
                is CloudSyncUiState.Syncing -> "Synchronisation Firestore en cours..." to Icons.Default.CloudSync
                is CloudSyncUiState.Error -> "Sync Cloud en erreur • Réessayer" to Icons.Default.SyncProblem
                is CloudSyncUiState.Offline -> if (pendingSyncCount > 0) {
                    "Hors-ligne ($pendingSyncCount modif. en file)" to Icons.Default.CloudOff
                } else {
                    "Sync en pause (Hors-ligne)" to Icons.Default.CloudOff
                }
            }

            NavigationDrawerItem(
                label = { Text(syncLabel) },
                icon = { Icon(syncIcon, contentDescription = null) },
                selected = false,
                onClick = {
                    onSyncNow()
                    onCloseDrawer()
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_sync_now")
            )

            NavigationDrawerItem(
                label = { Text("Se déconnecter (${userDisplayName ?: "Compte Google"})") },
                icon = { Icon(Icons.Default.Logout, contentDescription = null) },
                selected = false,
                onClick = {
                    onCloseDrawer()
                    onSignOut()
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_sign_out")
            )

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun DrawerSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
    )
}

@Composable
private fun DrawerExpandableGroupHeader(
    title: String,
    icon: ImageVector,
    expanded: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    NavigationDrawerItem(
        label = {
            Text(
                text = title,
                fontWeight = if (selected || expanded) FontWeight.SemiBold else FontWeight.Normal
            )
        },
        icon = { Icon(icon, contentDescription = null) },
        badge = {
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Réduire" else "Déplier",
                modifier = Modifier.size(18.dp)
            )
        },
        selected = selected,
        onClick = onClick,
        modifier = Modifier
            .padding(NavigationDrawerItemDefaults.ItemPadding)
            .testTag(testTag)
    )
}

@Composable
private fun DrawerSubMenuItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val mod = if (testTag != null) {
        Modifier
            .padding(NavigationDrawerItemDefaults.ItemPadding)
            .testTag(testTag)
    } else {
        Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
    }
    NavigationDrawerItem(
        label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp)) },
        selected = selected,
        onClick = onClick,
        modifier = mod
    )
}

@Composable
private fun DrawerToggleRow(
    label: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp)
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
