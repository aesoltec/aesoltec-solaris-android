package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.AppPreferences
import com.example.data.local.ThemeMode
import com.example.data.remote.configureAppCheck
import com.example.domain.model.MeasurementUnitSystem
import com.example.ui.components.OfflineStatusPill
import com.example.ui.components.PdfExportSheet
import com.example.ui.components.ProjectHistorySheet
import com.example.ui.components.SolarNavigationDrawerContent
import com.example.ui.screens.AiSetupAssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.OfflineToolsScreen
import com.example.ui.screens.ProfitabilityScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WiringSchematicScreen
import com.example.ui.screens.signOutGoogleAndFirebase
import com.example.ui.theme.HelioPlanTheme
import com.example.ui.viewmodel.ProjectHistoryUiState
import com.example.ui.viewmodel.SolarUiEvent
import com.example.ui.viewmodel.SolarViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object AppRoutes {
    const val CALCULATOR = "calculator"
    const val SCHEMATICS = "schematics"
    const val PROFITABILITY = "profitability"
    const val PROJECTS = "projects"
    const val OFFLINE = "offline"
    const val SETTINGS = "settings"
    const val AI_ASSISTANT = "ai_assistant"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val appTabs = listOf(
    NavTab(AppRoutes.PROJECTS, "Projets", Icons.Filled.Folder, Icons.Outlined.Folder),
    NavTab(AppRoutes.CALCULATOR, "Calcul", Icons.Filled.Calculate, Icons.Outlined.Calculate),
    NavTab(AppRoutes.SCHEMATICS, "Schémas", Icons.Filled.AccountTree, Icons.Outlined.AccountTree),
    NavTab(AppRoutes.PROFITABILITY, "Rentabilité", Icons.Filled.TrendingUp, Icons.Outlined.TrendingUp),
    NavTab(AppRoutes.OFFLINE, "Conseils", Icons.Filled.CloudOff, Icons.Outlined.CloudOff)
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val appPrefs = remember(context) { AppPreferences(context.applicationContext) }
            val prefSettings by appPrefs.settings.collectAsStateWithLifecycle()
            val auth = remember { Firebase.auth }
            val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
            val systemDark = isSystemInDarkTheme()

            val activeUser = currentUser
            if (activeUser == null) {
                val darkTheme = when (prefSettings.themeMode) {
                    ThemeMode.SYSTEM -> systemDark
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
                HelioPlanTheme(darkTheme = darkTheme) {
                    AuthScreen(onAuthSuccess = {})
                }
            } else {
                val uid = activeUser.uid
                key(uid) {
                    val viewModel: SolarViewModel = viewModel(
                        key = uid,
                        factory = SolarViewModel.Factory(context, uid)
                    )
                    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
                    val darkTheme = when (appSettings.themeMode) {
                        ThemeMode.SYSTEM -> systemDark
                        ThemeMode.LIGHT -> false
                        ThemeMode.DARK -> true
                    }
                    HelioPlanTheme(darkTheme = darkTheme) {
                        SolarisAppRoot(
                            viewModel = viewModel,
                            userDisplayName = activeUser.displayName,
                            userEmail = activeUser.email
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolarisAppRoot(
    viewModel: SolarViewModel,
    userDisplayName: String? = null,
    userEmail: String? = null
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    val currentProject by viewModel.currentProject.collectAsStateWithLifecycle()
    val sizingResult by viewModel.sizingResult.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val isOfflineMode by viewModel.isOfflineMode.collectAsStateWithLifecycle()
    val isHighContrastDark by viewModel.isHighContrastFieldMode.collectAsStateWithLifecycle()
    val locationState by viewModel.locationState.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isNetworkConnected by viewModel.isNetworkConnected.collectAsStateWithLifecycle()
    val hasUnsavedChanges by viewModel.hasUnsavedChanges.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val aiSetupState by viewModel.aiSetupState.collectAsStateWithLifecycle()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val handleSignOut: () -> Unit = {
        scope.launch {
            withContext(NonCancellable) {
                viewModel.stopCloudSync()
                signOutGoogleAndFirebase(credentialManager)
            }
        }
    }

    var showPdfSheet by remember { mutableStateOf(false) }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.savePdfToUri(context, uri)
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.saveCsvToUri(context, uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SolarUiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is SolarUiEvent.SharePdfFile -> {
                    val authority = "${context.packageName}.fileprovider"
                    val uri = FileProvider.getUriForFile(context, authority, event.file)
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Rapport Solaire AESOLTEC Solaris - ${currentProject.name}")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(sendIntent, "Partager ou ouvrir le rapport PDF")
                    context.startActivity(chooser)
                }
                is SolarUiEvent.ShareCsvFile -> {
                    val authority = "${context.packageName}.fileprovider"
                    val uri = FileProvider.getUriForFile(context, authority, event.file)
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Données CSV AESOLTEC Solaris - ${currentProject.name}")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(sendIntent, "Partager ou ouvrir le fichier CSV")
                    context.startActivity(chooser)
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            SolarNavigationDrawerContent(
                currentRoute = currentDestination?.route,
                currentProject = currentProject,
                settings = appSettings,
                isNetworkAvailable = isNetworkConnected,
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                cloudSyncState = cloudSyncState,
                pendingSyncCount = pendingSyncCount,
                onNavigateToRoute = { route -> navigateToTab(route) },
                onCreateNewProject = { mode -> viewModel.createNewProject(mode) },
                onOpenPdfExport = { showPdfSheet = true },
                onOpenCsvExport = { viewModel.exportAndShareCsv(context) },
                onOpenProjectHistory = { viewModel.openProjectHistory() },
                onToggleOfflineMode = viewModel::toggleOfflineMode,
                onToggleAutoGps = { enabled ->
                    viewModel.updateSettings { it.copy(autoDetectGpsGhi = enabled) }
                },
                onToggleImperialUnits = { enabled ->
                    viewModel.updateSettings {
                        it.copy(
                            unitSystem = if (enabled) MeasurementUnitSystem.IMPERIAL else MeasurementUnitSystem.METRIC
                        )
                    }
                },
                onToggleExpertMode = viewModel::toggleExpertMode,
                onCycleThemeDark = viewModel::toggleHighContrastFieldMode,
                onNavigateToSettingsSection = { navigateToTab(AppRoutes.SETTINGS) },
                onSyncNow = viewModel::syncNow,
                onSignOut = handleSignOut,
                onCloseDrawer = { scope.launch { drawerState.close() } }
            )
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 720.dp

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.navigationBarsPadding()
                    )
                },
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("drawer_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "Ouvrir le menu latéral"
                                )
                            }
                        },
                        title = {
                            Text(
                                text = when (currentDestination?.route) {
                                    AppRoutes.SETTINGS -> "Paramètres & Réglages"
                                    AppRoutes.AI_ASSISTANT -> "Assistant IA"
                                    else -> "AESOLTEC Solaris"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        actions = {
                            OfflineStatusPill(
                                isOfflineMode = isOfflineMode,
                                isNetworkAvailable = isNetworkConnected,
                                onClick = { navigateToTab(AppRoutes.OFFLINE) }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = { showPdfSheet = true },
                                modifier = Modifier.testTag("topbar_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "Exporter en PDF"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        appTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentDestination?.route == AppRoutes.PROJECTS) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            viewModel.createNewProject()
                            navigateToTab(AppRoutes.CALCULATOR)
                        },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text("Nouveau projet") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_new_project")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail {
                        appTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.PROJECTS,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AppRoutes.CALCULATOR) {
                        CalculatorScreen(
                            project = currentProject,
                            result = sizingResult,
                            locationState = locationState,
                            hasUnsavedChanges = hasUnsavedChanges,
                            onUpdateProject = viewModel::updateProject,
                            onSelectMode = viewModel::selectMode,
                            onSelectLoadRegime = viewModel::selectLoadRegime,
                            onSelectZone = viewModel::selectZonePreset,
                            onUpdateManualHsp = viewModel::updateManualHsp,
                            onSelectPanelPreset = viewModel::selectPanelPreset,
                            onSelectOrientation = viewModel::selectOrientation,
                            onSelectBatteryType = viewModel::selectBatteryType,
                            onAddOrUpdateAppliance = viewModel::addOrUpdateAppliance,
                            onRemoveAppliance = viewModel::removeAppliance,
                            onFetchGpsIrradiation = { viewModel.fetchGpsIrradiation(silentOnFailure = false) },
                            onAutoFetchGpsIfNeeded = viewModel::autoFetchGpsIfNeeded,
                            onApplySimulatedAutonomy = viewModel::applySimulatedAutonomyDays,
                            onSaveProject = viewModel::saveCurrentProject,
                            onApplyRecommendedCables = viewModel::applyRecommendedCableSections,
                            onOpenSchematics = { navigateToTab(AppRoutes.SCHEMATICS) },
                            onOpenProfitability = { navigateToTab(AppRoutes.PROFITABILITY) },
                            onOpenPdfExport = { showPdfSheet = true },
                            onExportCsv = { viewModel.exportAndShareCsv(context) },
                            onOpenHistory = { viewModel.openProjectHistory() },
                            onPermissionDeniedMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onToggleExpertMode = viewModel::toggleExpertMode,
                            onOpenAiAssistant = { navigateToTab(AppRoutes.AI_ASSISTANT) },
                            appSettings = appSettings
                        )
                    }

                    composable(AppRoutes.SCHEMATICS) {
                        WiringSchematicScreen(
                            project = currentProject,
                            result = sizingResult,
                            onApplyRecommendedCables = viewModel::applyRecommendedCableSections,
                            onOpenPdfExport = { showPdfSheet = true },
                            appSettings = appSettings
                        )
                    }

                    composable(AppRoutes.PROFITABILITY) {
                        ProfitabilityScreen(
                            project = currentProject,
                            result = sizingResult,
                            onUpdateProject = viewModel::updateProject,
                            onOpenPdfExport = { showPdfSheet = true },
                            onExportCsv = { viewModel.exportAndShareCsv(context) },
                            appSettings = appSettings,
                            onUpdateSettings = viewModel::updateSettings
                        )
                    }

                    composable(AppRoutes.PROJECTS) {
                        ProjectsScreen(
                            projects = projects,
                            activeProjectId = currentProject.id,
                            cloudSyncState = cloudSyncState,
                            pendingSyncCount = pendingSyncCount,
                            onSyncNow = viewModel::syncNow,
                            onOpenProject = { id ->
                                viewModel.loadProject(id)
                                navigateToTab(AppRoutes.CALCULATOR)
                            },
                            onNewProject = {
                                viewModel.createNewProject()
                                navigateToTab(AppRoutes.CALCULATOR)
                            },
                            onLoadSample = { offGrid ->
                                viewModel.loadSampleProject(offGrid)
                                navigateToTab(AppRoutes.CALCULATOR)
                            },
                            onDuplicateProject = viewModel::duplicateProject,
                            onDeleteProject = viewModel::deleteProject,
                            onToggleStatus = viewModel::toggleProjectStatus,
                            onExportPdf = { id ->
                                viewModel.exportAndSharePdf(context, id)
                            },
                            onExportCsv = { id ->
                                viewModel.exportAndShareCsv(context, id)
                            },
                            onOpenHistory = { id ->
                                viewModel.openProjectHistory(id)
                            },
                            onOpenInExpertMode = { id ->
                                viewModel.openProjectInExpertMode(id)
                                navigateToTab(AppRoutes.CALCULATOR)
                            },
                            onOpenAiAssistant = {
                                navigateToTab(AppRoutes.AI_ASSISTANT)
                            }
                        )
                    }

                    composable(AppRoutes.AI_ASSISTANT) {
                        AiSetupAssistantScreen(
                            aiState = aiSetupState,
                            currencySymbol = appSettings.currencySymbol,
                            defaultLocation = currentProject.clientLocationName,
                            onGenerateSetup = viewModel::runAiSetupAssistant,
                            onResetState = viewModel::resetAiSetupState,
                            onOpenCalculator = {
                                navigateToTab(AppRoutes.CALCULATOR)
                            }
                        )
                    }

                    composable(AppRoutes.OFFLINE) {
                        OfflineToolsScreen(
                            project = currentProject,
                            result = sizingResult,
                            isOfflineMode = isOfflineMode,
                            isNetworkAvailable = isNetworkConnected,
                            isHighContrastDark = isHighContrastDark,
                            activeZoneId = currentProject.zoneId,
                            onToggleOfflineMode = viewModel::toggleOfflineMode,
                            onToggleHighContrast = viewModel::toggleHighContrastFieldMode,
                            onApplyZoneToProject = { zone ->
                                viewModel.selectZonePreset(zone)
                                navigateToTab(AppRoutes.CALCULATOR)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Zone appliquée : ${zone.name}")
                                }
                            },
                            onApplyRecommendedCables = viewModel::applyRecommendedCableSections,
                            appSettings = appSettings
                        )
                    }

                    composable(AppRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = appSettings,
                            userEmail = userEmail,
                            cloudSyncState = cloudSyncState,
                            onUpdateSettings = viewModel::updateSettings,
                            onApplyDefaultsToCurrentProject = viewModel::applyDefaultsToCurrentProject,
                            onResetSettings = viewModel::resetSettings,
                            onSyncNow = viewModel::syncNow,
                            onSignOut = handleSignOut
                        )
                    }
                }
            }
        }
        }
    }

    if (showPdfSheet) {
        PdfExportSheet(
            projectName = currentProject.name,
            isFinalized = currentProject.status == com.example.domain.model.ProjectStatus.COMPLETED,
            onFinalizeAndExportPdf = { viewModel.finalizeAndExportPdf(context) },
            onSharePdf = { viewModel.exportAndSharePdf(context) },
            onSavePdfToDevice = {
                val cleanName = currentProject.name
                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    .ifBlank { "projet_solaire" }
                createPdfLauncher.launch("AESOLTEC_Solaris_${cleanName}.pdf")
            },
            onShareCsv = { viewModel.exportAndShareCsv(context) },
            onSaveCsvToDevice = {
                val cleanName = currentProject.name
                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    .ifBlank { "projet_solaire" }
                createCsvLauncher.launch("AESOLTEC_Solaris_${cleanName}.csv")
            },
            onDismiss = { showPdfSheet = false }
        )
    }

    if (historyState !is ProjectHistoryUiState.Idle) {
        ProjectHistorySheet(
            historyState = historyState,
            currentProject = currentProject,
            onRefresh = viewModel::refreshProjectHistory,
            onRestoreVersion = viewModel::restoreProjectVersion,
            onDeleteVersion = viewModel::deleteProjectVersion,
            onDismiss = viewModel::closeProjectHistory
        )
    }
}
