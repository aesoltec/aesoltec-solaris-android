package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.AppSettings
import com.example.data.local.SolarDatabase
import com.example.data.local.ThemeMode
import com.example.data.location.SolarIrradiationService
import com.example.data.remote.AiBillInputUnit
import com.example.data.remote.AiPrimaryGoal
import com.example.data.remote.AiSetupRecommendation
import com.example.data.remote.SolarAiSetupService
import com.example.data.remote.SolarFirestoreRepository
import com.example.data.remote.SolarProjectVersion
import com.example.data.remote.applyToProject
import com.example.data.repository.SolarRepository
import com.example.data.sync.NetworkMonitor
import com.example.domain.engine.AdviceSeverity
import com.example.domain.engine.CableAuditMetrics
import com.example.domain.engine.PracticalAdviceItem
import com.example.domain.engine.SolarAdvisorEngine
import com.example.domain.engine.SolarSizingCalculator
import com.example.domain.model.ApplianceItem
import com.example.domain.model.BatteryType
import com.example.domain.model.CableKind
import com.example.domain.model.ConsumptionInputMode
import com.example.domain.model.InstallationMode
import com.example.domain.model.IrradiationSource
import com.example.domain.model.LoadRegime
import com.example.domain.model.MeterPhase
import com.example.domain.model.OfflineSolarAtlas
import com.example.domain.model.OrientationPreset
import com.example.domain.model.PanelPreset
import com.example.domain.model.ProjectStatus
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarProjectSummary
import com.example.domain.model.SolarSizingResult
import com.example.domain.model.SolarZonePreset
import com.example.export.SolarCsvExporter
import com.example.export.SolarPdfExporter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed interface LocationFetchState {
    data object Idle : LocationFetchState
    data object Loading : LocationFetchState
    data class Success(val summary: String) : LocationFetchState
    data class Error(val message: String) : LocationFetchState
}

sealed interface CloudSyncUiState {
    data object Offline : CloudSyncUiState
    data object Syncing : CloudSyncUiState
    data class Synced(val lastSyncedAtMs: Long) : CloudSyncUiState
    data class Error(val message: String) : CloudSyncUiState
}

sealed interface ProjectHistoryUiState {
    data object Idle : ProjectHistoryUiState
    data class Loading(val projectName: String, val cloudId: String, val localProjectId: Long) : ProjectHistoryUiState
    data class Loaded(
        val projectName: String,
        val cloudId: String,
        val localProjectId: Long,
        val versions: List<SolarProjectVersion>,
        val isRestoring: Boolean = false
    ) : ProjectHistoryUiState
    data class Error(val projectName: String, val cloudId: String, val localProjectId: Long, val message: String) : ProjectHistoryUiState
}

data class ProjectCableAuditState(
    val pvAudit: CableAuditMetrics,
    val regBatteryAudit: CableAuditMetrics,
    val adviceItems: List<PracticalAdviceItem>,
    val hasSafetyWarning: Boolean,
    val recommendedPvSectionMm2: Double,
    val recommendedBatterySectionMm2: Double
)

sealed interface AiSetupUiState {
    data object Idle : AiSetupUiState
    data object Loading : AiSetupUiState
    data class Success(val recommendation: AiSetupRecommendation) : AiSetupUiState
    data class Error(val message: String) : AiSetupUiState
}

sealed interface SolarUiEvent {
    data class ShowMessage(val message: String) : SolarUiEvent
    data class SharePdfFile(val file: File) : SolarUiEvent
    data class ShareCsvFile(val file: File) : SolarUiEvent
}

private const val TAG = "SolarViewModel"

class SolarViewModel(
    private val repository: SolarRepository,
    private val appPreferences: AppPreferences? = null,
    private val currentUserId: String = "",
    private val networkMonitor: NetworkMonitor? = null,
    private val aiSetupService: SolarAiSetupService = SolarAiSetupService()
) : ViewModel() {

    private val _appSettings = MutableStateFlow(appPreferences?.settings?.value ?: AppSettings())
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    private val _currentProject = MutableStateFlow(SolarProjectInput())
    val currentProject: StateFlow<SolarProjectInput> = _currentProject.asStateFlow()

    val sizingResult: StateFlow<SolarSizingResult> = combine(
        _currentProject,
        _appSettings
    ) { project, settings ->
        SolarSizingCalculator.calculate(project, settings.defaultGridSubscriptionAnnual)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SolarSizingCalculator.calculate(
            _currentProject.value,
            _appSettings.value.defaultGridSubscriptionAnnual
        )
    )

    val cableAuditState: StateFlow<ProjectCableAuditState> = combine(
        _currentProject,
        sizingResult,
        _appSettings
    ) { project, result, settings ->
        buildCableAuditState(project, result, settings)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = buildCableAuditState(
            _currentProject.value,
            SolarSizingCalculator.calculate(
                _currentProject.value,
                _appSettings.value.defaultGridSubscriptionAnnual
            ),
            _appSettings.value
        )
    )

    private fun buildCableAuditState(
        project: SolarProjectInput,
        result: SolarSizingResult,
        settings: AppSettings
    ): ProjectCableAuditState {
        val pvAudit = SolarAdvisorEngine.evaluatePvCable(
            input = project,
            result = result,
            rooftopAmbientTempC = settings.rooftopAmbientTempC,
            maxPvDropPct = settings.maxPvVoltageDropPercent,
            safetyCurrentFactor = settings.safetyCurrentFactor
        )
        val regBatAudit = SolarAdvisorEngine.evaluateRegBatteryCable(
            input = project,
            result = result,
            maxBatDropPct = settings.maxBatteryVoltageDropPercent,
            safetyCurrentFactor = settings.safetyCurrentFactor
        )
        val advice = SolarAdvisorEngine.analyzeProject(
            input = project,
            result = result,
            unitSystem = settings.unitSystem,
            rooftopAmbientTempC = settings.rooftopAmbientTempC,
            maxPvDropPct = settings.maxPvVoltageDropPercent,
            maxBatDropPct = settings.maxBatteryVoltageDropPercent,
            safetyCurrentFactor = settings.safetyCurrentFactor
        )
        val recPv = if (pvAudit.recommendedMm2 == 2) 2.5 else pvAudit.recommendedMm2.toDouble()
        val recBat = if (regBatAudit.recommendedMm2 == 2) 2.5 else regBatAudit.recommendedMm2.toDouble()
        return ProjectCableAuditState(
            pvAudit = pvAudit,
            regBatteryAudit = regBatAudit,
            adviceItems = advice,
            hasSafetyWarning = advice.any { it.severity == AdviceSeverity.WARNING },
            recommendedPvSectionMm2 = recPv,
            recommendedBatterySectionMm2 = recBat
        )
    }

    val projects: StateFlow<List<SolarProjectSummary>> = repository
        .observeProjectSummariesForUser(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val pendingSyncCount: StateFlow<Int> = repository
        .observePendingSyncCount(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val isNetworkConnected: StateFlow<Boolean> = (networkMonitor?.observeOnlineState()
        ?: flowOf(repository.isNetworkAvailable()))
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = repository.isNetworkAvailable()
        )

    private val _isOfflineMode = MutableStateFlow(_appSettings.value.forceOfflineMode)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    private val _isHighContrastFieldMode = MutableStateFlow(_appSettings.value.themeMode == ThemeMode.DARK)
    val isHighContrastFieldMode: StateFlow<Boolean> = _isHighContrastFieldMode.asStateFlow()

    private val _locationState = MutableStateFlow<LocationFetchState>(LocationFetchState.Idle)
    val locationState: StateFlow<LocationFetchState> = _locationState.asStateFlow()

    private val _cloudSyncState = MutableStateFlow<CloudSyncUiState>(
        if (_isOfflineMode.value || currentUserId.isBlank() || !repository.isNetworkAvailable()) {
            CloudSyncUiState.Offline
        } else {
            CloudSyncUiState.Syncing
        }
    )
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    private var syncJob: Job? = null
    private var networkWatcherJob: Job? = null

    private val _hasUnsavedChanges = MutableStateFlow(false)
    val hasUnsavedChanges: StateFlow<Boolean> = _hasUnsavedChanges.asStateFlow()

    private val _historyState = MutableStateFlow<ProjectHistoryUiState>(ProjectHistoryUiState.Idle)
    val historyState: StateFlow<ProjectHistoryUiState> = _historyState.asStateFlow()

    private val _aiSetupState = MutableStateFlow<AiSetupUiState>(AiSetupUiState.Idle)
    val aiSetupState: StateFlow<AiSetupUiState> = _aiSetupState.asStateFlow()

    private val _events = MutableSharedFlow<SolarUiEvent>()
    val events = _events.asSharedFlow()

    init {
        if (currentUserId.isNotBlank() && !_isOfflineMode.value && repository.isNetworkAvailable()) {
            startCloudSync()
        }
        startNetworkRecoveryObserver()
    }

    private fun startNetworkRecoveryObserver() {
        val monitor = networkMonitor ?: return
        if (currentUserId.isBlank()) return
        networkWatcherJob?.cancel()
        networkWatcherJob = viewModelScope.launch {
            monitor.observeOnlineState()
                .distinctUntilChanged()
                .collect { online ->
                    if (!online || _isOfflineMode.value) {
                        _cloudSyncState.value = CloudSyncUiState.Offline
                    } else {
                        _cloudSyncState.value = CloudSyncUiState.Syncing
                        val pushRes = repository.pushPendingChangesAndFlushDeletes(currentUserId)
                        if (syncJob == null || syncJob?.isActive != true) {
                            startCloudSync()
                        }
                        pushRes.onSuccess { flushedCount ->
                            _cloudSyncState.value = CloudSyncUiState.Synced(System.currentTimeMillis())
                            if (flushedCount > 0) {
                                _events.emit(
                                    SolarUiEvent.ShowMessage(
                                        "Connexion rétablie : $flushedCount modification(s) synchronisée(s) vers Firestore"
                                    )
                                )
                            }
                        }.onFailure { err ->
                            _cloudSyncState.value = CloudSyncUiState.Error(
                                err.localizedMessage ?: "Synchronisation en attente"
                            )
                        }
                    }
                }
        }
    }

    fun startCloudSync() {
        if (currentUserId.isBlank() || _isOfflineMode.value) {
            _cloudSyncState.value = CloudSyncUiState.Offline
            return
        }
        if (!repository.isNetworkAvailable()) {
            _cloudSyncState.value = CloudSyncUiState.Offline
            return
        }
        syncJob?.cancel()
        _cloudSyncState.value = CloudSyncUiState.Syncing
        syncJob = viewModelScope.launch {
            repository.pushPendingChangesAndFlushDeletes(currentUserId)
            repository.observeRemoteProjects(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (!repository.isNetworkAvailable() || _isOfflineMode.value) {
                        _cloudSyncState.value = CloudSyncUiState.Offline
                    } else {
                        val rootError = firestoreError ?: error
                        _cloudSyncState.value = CloudSyncUiState.Error(
                            rootError.localizedMessage ?: "Erreur de synchronisation Firestore"
                        )
                    }
                }
                .collect { snapshot ->
                    repository.reconcileRemoteSnapshot(currentUserId, snapshot)
                    if (!snapshot.isFromCache || repository.isNetworkAvailable()) {
                        _cloudSyncState.value = CloudSyncUiState.Synced(System.currentTimeMillis())
                    }
                }
        }
    }

    fun stopCloudSync() {
        syncJob?.cancel()
        syncJob = null
        _cloudSyncState.value = CloudSyncUiState.Offline
    }

    fun syncNow() {
        if (currentUserId.isBlank()) return
        if (_isOfflineMode.value) {
            viewModelScope.launch {
                _events.emit(SolarUiEvent.ShowMessage("Désactivez le mode hors-ligne pour synchroniser avec Firestore."))
            }
            return
        }
        if (!repository.isNetworkAvailable()) {
            _cloudSyncState.value = CloudSyncUiState.Offline
            viewModelScope.launch {
                _events.emit(SolarUiEvent.ShowMessage("Aucune connexion Internet : les modifications seront envoyées dès le retour du réseau."))
            }
            return
        }
        viewModelScope.launch {
            _cloudSyncState.value = CloudSyncUiState.Syncing
            val res = repository.pushPendingChangesAndFlushDeletes(currentUserId)
            if (syncJob == null || syncJob?.isActive != true) {
                startCloudSync()
            }
            res.onSuccess { count ->
                _cloudSyncState.value = CloudSyncUiState.Synced(System.currentTimeMillis())
                val msg = if (count > 0) {
                    "$count modification(s) synchronisée(s) vers Firestore"
                } else {
                    "Synchronisation Firestore à jour"
                }
                _events.emit(SolarUiEvent.ShowMessage(msg))
            }.onFailure { err ->
                _cloudSyncState.value = CloudSyncUiState.Error(err.localizedMessage ?: "Échec de synchronisation")
                _events.emit(SolarUiEvent.ShowMessage("Synchronisation impossible : vérifiez votre connexion"))
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        syncJob?.cancel()
        networkWatcherJob?.cancel()
    }

    fun isDeviceOnline(): Boolean = !_isOfflineMode.value && isNetworkConnected.value

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val wasOffline = _isOfflineMode.value
        val next = if (appPreferences != null) {
            appPreferences.update(transform)
        } else {
            transform(_appSettings.value)
        }
        _appSettings.value = next
        _isOfflineMode.value = next.forceOfflineMode
        _isHighContrastFieldMode.value = next.themeMode == ThemeMode.DARK
        if (next.forceOfflineMode && !wasOffline) {
            stopCloudSync()
        } else if (!next.forceOfflineMode && wasOffline) {
            startCloudSync()
        }
    }

    fun resetSettings() {
        val defaults = appPreferences?.reset() ?: AppSettings()
        _appSettings.value = defaults
        _isOfflineMode.value = defaults.forceOfflineMode
        _isHighContrastFieldMode.value = defaults.themeMode == ThemeMode.DARK
        viewModelScope.launch {
            _events.emit(SolarUiEvent.ShowMessage("Paramètres réinitialisés par défaut"))
        }
    }

    fun applyDefaultsToCurrentProject() {
        val s = _appSettings.value
        val estArea = (s.defaultPanelPowerWp / 215.0).coerceIn(0.25, 3.5)
        updateProject { current ->
            current.copy(
                panelPowerWp = s.defaultPanelPowerWp,
                panelAreaM2 = estArea,
                spacingMarginPercent = s.defaultSpacingMarginPercent,
                autonomyDays = s.defaultAutonomyDays,
                batteryType = s.defaultBatteryType,
                electricityRatePerKwh = s.defaultElectricityRate
            )
        }
        viewModelScope.launch {
            _events.emit(SolarUiEvent.ShowMessage("Paramètres par défaut appliqués au projet actif"))
        }
    }

    fun toggleOfflineMode(enabled: Boolean) {
        updateSettings { it.copy(forceOfflineMode = enabled) }
        viewModelScope.launch {
            val msg = if (enabled) {
                "Mode Hors-Ligne Terrain activé : calculs 100% locaux sans requête réseau."
            } else {
                "Mode Standard activé : interrogation PVGIS / satellite autorisée si réseau disponible."
            }
            _events.emit(SolarUiEvent.ShowMessage(msg))
        }
    }

    fun toggleHighContrastFieldMode(enabled: Boolean) {
        updateSettings {
            it.copy(themeMode = if (enabled) ThemeMode.DARK else ThemeMode.LIGHT)
        }
    }

    fun toggleExpertMode(enabled: Boolean) {
        updateSettings { it.copy(isExpertMode = enabled) }
        viewModelScope.launch {
            val msg = if (enabled) {
                "Mode Expert activé : toutes les fonctions avancées sont disponibles."
            } else {
                "Mode Facile activé : dimensionnement rapide simplifié."
            }
            _events.emit(SolarUiEvent.ShowMessage(msg))
        }
    }

    fun updateProject(transform: (SolarProjectInput) -> SolarProjectInput) {
        _currentProject.update { transform(it) }
        _hasUnsavedChanges.value = true
    }

    fun selectMode(mode: InstallationMode) {
        updateProject { current ->
            val shouldUpdateSelfCons = current.selfConsumptionPercent == current.mode.defaultSelfConsumption
            val nextConsMode = if (mode == InstallationMode.OFF_GRID && current.consumptionInputMode == ConsumptionInputMode.METER) {
                ConsumptionInputMode.APPLIANCES
            } else {
                current.consumptionInputMode
            }
            val nextRegime = if (mode == InstallationMode.GRID_TIED && current.loadRegime.isDc) {
                LoadRegime.AC_230V
            } else {
                current.loadRegime
            }
            current.copy(
                mode = mode,
                loadRegime = nextRegime,
                consumptionInputMode = nextConsMode,
                selfConsumptionPercent = if (shouldUpdateSelfCons) mode.defaultSelfConsumption else current.selfConsumptionPercent
            )
        }
    }

    fun selectLoadRegime(regime: LoadRegime) {
        updateProject { current ->
            val nextMeterPhase = when (regime) {
                LoadRegime.AC_400V_TRI -> MeterPhase.TRIPHASE
                LoadRegime.AC_230V -> MeterPhase.MONO
                else -> current.meterPhase
            }
            val nextSystemVoltage = when {
                regime.isDc -> regime.nominalVoltageV
                regime == LoadRegime.AC_400V_TRI -> 48
                else -> current.systemVoltageV
            }
            val nextUnitVoltage = if (regime.isDc && current.batteryUnitVoltageV > regime.nominalVoltageV) {
                when {
                    regime.nominalVoltageV >= 24 -> 24
                    else -> 12
                }.coerceAtMost(regime.nominalVoltageV)
            } else {
                current.batteryUnitVoltageV
            }
            // Pure DC regimes are for Off-Grid or Hybrid DC distribution
            val nextMode = if (regime.isDc && current.mode == InstallationMode.GRID_TIED) {
                InstallationMode.OFF_GRID
            } else {
                current.mode
            }
            val nextConsMode = if (nextMode == InstallationMode.OFF_GRID && current.consumptionInputMode == ConsumptionInputMode.METER) {
                ConsumptionInputMode.APPLIANCES
            } else {
                current.consumptionInputMode
            }
            current.copy(
                mode = nextMode,
                loadRegime = regime,
                meterPhase = nextMeterPhase,
                systemVoltageV = nextSystemVoltage,
                batteryUnitVoltageV = nextUnitVoltage,
                consumptionInputMode = nextConsMode
            )
        }
    }

    fun selectZonePreset(zone: SolarZonePreset) {
        updateProject {
            it.copy(
                zoneId = zone.id,
                clientLocationName = zone.name,
                dailyHsp = zone.dailyHsp,
                dailyGhiKwhM2 = (zone.dailyHsp * 0.91),
                optimalTiltDeg = zone.optimalTiltDeg,
                monthlyHsp = emptyList(),
                latitude = zone.latitude,
                longitude = zone.longitude,
                irradiationSource = IrradiationSource.PRESET
            )
        }
        _locationState.value = LocationFetchState.Idle
    }

    fun updateManualHsp(hsp: Double) {
        updateProject {
            it.copy(
                dailyHsp = hsp.coerceIn(1.0, 8.5),
                dailyGhiKwhM2 = null,
                monthlyHsp = emptyList(),
                irradiationSource = IrradiationSource.MANUAL
            )
        }
    }

    fun applySimulatedAutonomyDays(days: Int, switchToHybridIfGridTied: Boolean = false) {
        val clamped = days.coerceIn(1, 14)
        updateProject { current ->
            val nextMode = if (switchToHybridIfGridTied && current.mode == InstallationMode.GRID_TIED) {
                InstallationMode.HYBRID
            } else {
                current.mode
            }
            val nextSelfCons = if (nextMode != current.mode && current.selfConsumptionPercent == current.mode.defaultSelfConsumption) {
                nextMode.defaultSelfConsumption
            } else {
                current.selfConsumptionPercent
            }
            current.copy(
                mode = nextMode,
                selfConsumptionPercent = nextSelfCons,
                autonomyDays = clamped
            )
        }
        viewModelScope.launch {
            val suffix = if (switchToHybridIfGridTied) " (mode Hybride activé)" else ""
            _events.emit(SolarUiEvent.ShowMessage("Autonomie appliquée : $clamped jour${if (clamped > 1) "s" else ""} sans soleil$suffix"))
        }
    }

    fun selectPanelPreset(preset: PanelPreset) {
        updateProject {
            it.copy(
                panelPowerWp = preset.powerWp,
                panelAreaM2 = preset.areaM2
            )
        }
    }

    fun selectOrientation(orientation: OrientationPreset) {
        updateProject { it.copy(orientation = orientation) }
    }

    fun selectBatteryType(batteryType: BatteryType) {
        updateProject { it.copy(batteryType = batteryType) }
    }

    fun addOrUpdateAppliance(item: ApplianceItem) {
        updateProject { current ->
            val existingIdx = current.appliances.indexOfFirst { it.id == item.id }
            val updatedList = if (existingIdx >= 0) {
                current.appliances.toMutableList().apply { set(existingIdx, item) }
            } else {
                current.appliances + item
            }
            current.copy(
                consumptionInputMode = ConsumptionInputMode.APPLIANCES,
                appliances = updatedList
            )
        }
    }

    fun removeAppliance(id: String) {
        updateProject { current ->
            val updated = current.appliances.filterNot { it.id == id }
            current.copy(appliances = updated)
        }
    }

    fun updatePvCableSizing(
        distanceM: Double = _currentProject.value.pvToRegulatorDistanceM,
        sectionMm2: Double = _currentProject.value.pvToRegulatorCableMm2,
        cableKind: CableKind = _currentProject.value.pvCableKind
    ) {
        updateProject {
            it.copy(
                pvToRegulatorDistanceM = distanceM.coerceIn(1.0, 100.0),
                pvToRegulatorCableMm2 = sectionMm2,
                pvCableKind = cableKind
            )
        }
    }

    fun updateBatteryCableSizing(
        distanceM: Double = _currentProject.value.regToBatteryDistanceM,
        sectionMm2: Double = _currentProject.value.regToBatteryCableMm2,
        cableKind: CableKind = _currentProject.value.regToBatteryCableKind
    ) {
        updateProject {
            it.copy(
                regToBatteryDistanceM = distanceM.coerceIn(0.5, 50.0),
                regToBatteryCableMm2 = sectionMm2,
                regToBatteryCableKind = cableKind
            )
        }
    }

    fun applyRecommendedCableSections() {
        val audit = cableAuditState.value
        updateProject { current ->
            current.copy(
                pvCableKind = CableKind.SOLAR_FLEX_H1Z2Z2,
                pvToRegulatorCableMm2 = audit.recommendedPvSectionMm2,
                regToBatteryCableKind = CableKind.FLEXIBLE_CU,
                regToBatteryCableMm2 = audit.recommendedBatterySectionMm2
            )
        }
        viewModelScope.launch {
            _events.emit(
                SolarUiEvent.ShowMessage(
                    "Sections normatives appliquées : PV ${audit.recommendedPvSectionMm2} mm² H1Z2Z2-K • Bat. ${audit.recommendedBatterySectionMm2} mm² Souple"
                )
            )
        }
    }

    private var hasAttemptedAutoGps = false

    fun autoFetchGpsIfNeeded(hasLocationPermission: Boolean) {
        if (!hasLocationPermission || hasAttemptedAutoGps || _isOfflineMode.value || !_appSettings.value.autoDetectGpsGhi) return
        val current = _currentProject.value
        if (current.id == 0L && current.irradiationSource == IrradiationSource.PRESET) {
            hasAttemptedAutoGps = true
            fetchGpsIrradiation(silentOnFailure = true)
        }
    }

    fun fetchGpsIrradiation(silentOnFailure: Boolean = false) {
        viewModelScope.launch {
            _locationState.value = LocationFetchState.Loading
            val res = repository.fetchLocalIrradiation(_isOfflineMode.value)
            res.onSuccess { data ->
                updateProject {
                    it.copy(
                        clientLocationName = data.locationLabel,
                        dailyHsp = data.dailyAverageHsp,
                        dailyGhiKwhM2 = data.dailyAverageGhi,
                        optimalTiltDeg = data.optimalTiltDeg,
                        monthlyHsp = data.monthlyHsp,
                        latitude = data.latitude,
                        longitude = data.longitude,
                        irradiationSource = data.source
                    )
                }
                val formattedHsp = String.format(java.util.Locale.FRANCE, "%.2f", data.dailyAverageHsp)
                val formattedGhi = String.format(java.util.Locale.FRANCE, "%.2f", data.dailyAverageGhi)
                val summary = "${data.locationLabel} • GHI $formattedGhi / HSP $formattedHsp kWh/m²/j (${data.source.label})"
                _locationState.value = LocationFetchState.Success(summary)
                _events.emit(
                    SolarUiEvent.ShowMessage(
                        "Position détectée (${data.locationLabel}) : GHI $formattedGhi kWh/m²/j • HSP $formattedHsp kWh/m²/j"
                    )
                )
            }.onFailure { err ->
                if (silentOnFailure) {
                    _locationState.value = LocationFetchState.Idle
                } else {
                    val msg = err.message ?: "Impossible d'obtenir la position GPS."
                    _locationState.value = LocationFetchState.Error(msg)
                    _events.emit(SolarUiEvent.ShowMessage(msg))
                }
            }
        }
    }

    fun saveCurrentProject(status: ProjectStatus = _currentProject.value.status) {
        viewModelScope.launch {
            val toSave = _currentProject.value.copy(status = status)
            val savedId = repository.saveProject(
                input = toSave,
                userId = currentUserId,
                allowCloudSync = !_isOfflineMode.value
            )
            val reloaded = repository.getProjectInput(savedId)
            val savedProject = reloaded ?: toSave.copy(id = savedId, updatedAt = System.currentTimeMillis())
            _currentProject.value = savedProject
            _hasUnsavedChanges.value = false
            val isSyncedNow = savedProject.lastSyncedAt >= savedProject.updatedAt && savedProject.lastSyncedAt > 0L
            val syncSuffix = when {
                isSyncedNow -> " & synchronisé"
                currentUserId.isNotBlank() -> " (en attente de sync Cloud)"
                else -> ""
            }
            _events.emit(SolarUiEvent.ShowMessage("Projet « ${toSave.name} » enregistré$syncSuffix (${status.label})"))
        }
    }

    fun loadProject(id: Long) {
        viewModelScope.launch {
            val loaded = repository.getProjectInput(id)
            if (loaded != null) {
                _currentProject.value = loaded
                _hasUnsavedChanges.value = false
                _locationState.value = LocationFetchState.Idle
            } else {
                _events.emit(SolarUiEvent.ShowMessage("Projet introuvable dans la base locale"))
            }
        }
    }

    fun createNewProject(
        presetMode: InstallationMode = if (_appSettings.value.isExpertMode) {
            InstallationMode.GRID_TIED
        } else {
            InstallationMode.OFF_GRID
        }
    ) {
        val defaultZone = OfflineSolarAtlas.findById("fr_sud")
        val s = _appSettings.value
        val estArea = (s.defaultPanelPowerWp / 215.0).coerceIn(0.25, 3.5)
        _currentProject.value = SolarProjectInput(
            name = if (presetMode == InstallationMode.OFF_GRID) "Refuge / Site Isolé" else "Installation Résidentielle",
            mode = presetMode,
            status = ProjectStatus.IN_PROGRESS,
            consumptionInputMode = if (presetMode == InstallationMode.OFF_GRID) {
                ConsumptionInputMode.APPLIANCES
            } else {
                ConsumptionInputMode.METER
            },
            annualConsumptionKwh = if (presetMode == InstallationMode.OFF_GRID) 2400.0 else 5200.0,
            zoneId = defaultZone.id,
            clientLocationName = defaultZone.name,
            dailyHsp = defaultZone.dailyHsp,
            dailyGhiKwhM2 = defaultZone.dailyHsp * 0.91,
            optimalTiltDeg = defaultZone.optimalTiltDeg,
            latitude = defaultZone.latitude,
            longitude = defaultZone.longitude,
            panelPowerWp = s.defaultPanelPowerWp,
            panelAreaM2 = estArea,
            spacingMarginPercent = s.defaultSpacingMarginPercent,
            autonomyDays = s.defaultAutonomyDays,
            batteryType = s.defaultBatteryType,
            electricityRatePerKwh = s.defaultElectricityRate,
            selfConsumptionPercent = presetMode.defaultSelfConsumption
        )
        _hasUnsavedChanges.value = false
        _locationState.value = LocationFetchState.Idle
    }

    fun loadSampleProject(offGrid: Boolean) {
        if (offGrid) {
            val zone = OfflineSolarAtlas.findById("fr_alpes")
            _currentProject.value = SolarProjectInput(
                name = "Chalet Autonome Alpin",
                clientLocationName = zone.name,
                mode = InstallationMode.OFF_GRID,
                status = ProjectStatus.IN_PROGRESS,
                consumptionInputMode = ConsumptionInputMode.APPLIANCES,
                appliances = listOf(
                    ApplianceItem("led", "Éclairage LED (maison)", 60, 5.0, 2),
                    ApplianceItem("fridge", "Réfrigérateur A++", 95, 8.0, 1),
                    ApplianceItem("pump", "Pompe à eau immergée", 750, 1.5, 1),
                    ApplianceItem("router", "Box Internet / Routeur 4G", 18, 24.0, 1),
                    ApplianceItem("laptop", "Ordinateur portable / Bureau", 65, 5.0, 1)
                ),
                zoneId = zone.id,
                dailyHsp = zone.dailyHsp,
                latitude = zone.latitude,
                longitude = zone.longitude,
                autonomyDays = 3,
                batteryType = BatteryType.LIFEPO4,
                batteryUnitVoltageV = 12,
                batteryUnitCapacityAh = 150,
                selfConsumptionPercent = 100.0,
                electricityRatePerKwh = 0.28,
                notes = "Site isolé sans raccordement Enedis"
            )
        } else {
            val zone = OfflineSolarAtlas.findById("fr_sud")
            _currentProject.value = SolarProjectInput(
                name = "Villa Méditerranée 6 kWc",
                clientLocationName = zone.name,
                mode = InstallationMode.GRID_TIED,
                status = ProjectStatus.IN_PROGRESS,
                consumptionInputMode = ConsumptionInputMode.METER,
                meterPhase = MeterPhase.MONO,
                meterAmperageA = 30,
                meterLoadFactorPercent = 10.0,
                annualConsumptionKwh = 6500.0,
                zoneId = zone.id,
                dailyHsp = zone.dailyHsp,
                latitude = zone.latitude,
                longitude = zone.longitude,
                selfConsumptionPercent = 65.0,
                electricityRatePerKwh = 0.25,
                feedInTariffPerKwh = 0.13,
                subsidyAmount = 1200.0
            )
        }
        _hasUnsavedChanges.value = true
    }

    fun duplicateProject(id: Long) {
        viewModelScope.launch {
            repository.duplicateProject(
                id = id,
                userId = currentUserId,
                allowCloudSync = !_isOfflineMode.value
            )
            _events.emit(SolarUiEvent.ShowMessage("Projet dupliqué"))
        }
    }

    fun deleteProject(id: Long) {
        viewModelScope.launch {
            repository.deleteProject(
                id = id,
                userId = currentUserId,
                allowCloudSync = !_isOfflineMode.value
            )
            if (_currentProject.value.id == id) {
                _currentProject.update { it.copy(id = 0L, cloudId = "", lastSyncedAt = 0L) }
            }
            _events.emit(SolarUiEvent.ShowMessage("Projet supprimé"))
        }
    }

    fun toggleProjectStatus(summary: SolarProjectSummary) {
        viewModelScope.launch {
            val next = if (summary.status == ProjectStatus.IN_PROGRESS) {
                ProjectStatus.COMPLETED
            } else {
                ProjectStatus.IN_PROGRESS
            }
            repository.updateStatus(
                id = summary.id,
                status = next,
                userId = currentUserId,
                allowCloudSync = !_isOfflineMode.value
            )
            if (_currentProject.value.id == summary.id) {
                _currentProject.update { it.copy(status = next) }
            }
        }
    }

    fun exportAndSharePdf(context: Context, projectId: Long? = null) {
        viewModelScope.launch {
            val targetId = projectId ?: _currentProject.value.id.takeIf { it != 0L && !_hasUnsavedChanges.value }
            val details = targetId?.let { repository.getProjectWithDetails(it) }
            val settings = _appSettings.value
            val exportResult = if (details != null) {
                val input = com.example.data.local.SolarProjectMapper.toInput(details)
                val sizing = SolarSizingCalculator.calculate(input, settings.defaultGridSubscriptionAnnual)
                SolarPdfExporter.exportFromRoomDetails(context, details, sizing, settings)
            } else {
                val input = _currentProject.value
                val sizing = SolarSizingCalculator.calculate(input, settings.defaultGridSubscriptionAnnual)
                SolarPdfExporter.exportToCacheFile(context, input, sizing, settings)
            }
            exportResult
                .onSuccess { file ->
                    _events.emit(SolarUiEvent.SharePdfFile(file))
                }
                .onFailure {
                    _events.emit(SolarUiEvent.ShowMessage("Erreur lors de la génération du PDF"))
                }
        }
    }

    fun finalizeAndExportPdf(context: Context) {
        viewModelScope.launch {
            val finalized = _currentProject.value.copy(status = ProjectStatus.COMPLETED)
            val savedId = repository.saveProject(
                input = finalized,
                userId = currentUserId,
                allowCloudSync = !_isOfflineMode.value
            )
            _currentProject.value = repository.getProjectInput(savedId)
                ?: finalized.copy(id = savedId, updatedAt = System.currentTimeMillis())
            _hasUnsavedChanges.value = false

            val details = repository.getProjectWithDetails(savedId)
            val settings = _appSettings.value
            val sizing = SolarSizingCalculator.calculate(_currentProject.value, settings.defaultGridSubscriptionAnnual)
            val exportResult = if (details != null) {
                SolarPdfExporter.exportFromRoomDetails(context, details, sizing, settings)
            } else {
                SolarPdfExporter.exportToCacheFile(context, _currentProject.value, sizing, settings)
            }
            exportResult
                .onSuccess { file ->
                    _events.emit(SolarUiEvent.ShowMessage("Fiche « ${finalized.name} » finalisée et PDF généré"))
                    _events.emit(SolarUiEvent.SharePdfFile(file))
                }
                .onFailure {
                    _events.emit(SolarUiEvent.ShowMessage("Projet finalisé, mais erreur lors de la génération du PDF"))
                }
        }
    }

    fun savePdfToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val current = _currentProject.value
            val details = if (current.id != 0L && !_hasUnsavedChanges.value) {
                repository.getProjectWithDetails(current.id)
            } else {
                null
            }
            val settings = _appSettings.value
            val result = SolarSizingCalculator.calculate(current, settings.defaultGridSubscriptionAnnual)
            val writeResult = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    if (details != null) {
                        SolarPdfExporter.writeRoomDetailsToStream(details, result, out, settings).getOrThrow()
                    } else {
                        SolarPdfExporter.writePdfToStream(current, result, out, settings).getOrThrow()
                    }
                } ?: error("Flux de sortie indisponible")
            }
            writeResult.onSuccess {
                _events.emit(SolarUiEvent.ShowMessage("Rapport PDF enregistré avec succès"))
            }.onFailure {
                _events.emit(SolarUiEvent.ShowMessage("Impossible d'enregistrer le PDF"))
            }
        }
    }

    fun exportAndShareCsv(context: Context, projectId: Long? = null) {
        viewModelScope.launch {
            val targetId = projectId ?: _currentProject.value.id.takeIf { it != 0L && !_hasUnsavedChanges.value }
            val details = targetId?.let { repository.getProjectWithDetails(it) }
            val settings = _appSettings.value
            val exportResult = if (details != null) {
                val input = com.example.data.local.SolarProjectMapper.toInput(details)
                val sizing = SolarSizingCalculator.calculate(input, settings.defaultGridSubscriptionAnnual)
                SolarCsvExporter.exportFromRoomDetails(context, details, sizing, settings)
            } else {
                val input = _currentProject.value
                val sizing = SolarSizingCalculator.calculate(input, settings.defaultGridSubscriptionAnnual)
                SolarCsvExporter.exportToCacheFile(context, input, sizing, settings)
            }
            exportResult
                .onSuccess { file ->
                    _events.emit(SolarUiEvent.ShareCsvFile(file))
                }
                .onFailure {
                    _events.emit(SolarUiEvent.ShowMessage("Erreur lors de la génération du fichier CSV"))
                }
        }
    }

    fun saveCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val current = _currentProject.value
            val details = if (current.id != 0L && !_hasUnsavedChanges.value) {
                repository.getProjectWithDetails(current.id)
            } else {
                null
            }
            val settings = _appSettings.value
            val result = SolarSizingCalculator.calculate(current, settings.defaultGridSubscriptionAnnual)
            val writeResult = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    if (details != null) {
                        SolarCsvExporter.writeRoomDetailsToStream(details, result, out, settings).getOrThrow()
                    } else {
                        SolarCsvExporter.writeCsvToStream(current, result, out, settings).getOrThrow()
                    }
                } ?: error("Flux de sortie indisponible")
            }
            writeResult.onSuccess {
                _events.emit(SolarUiEvent.ShowMessage("Fichier CSV enregistré avec succès"))
            }.onFailure {
                _events.emit(SolarUiEvent.ShowMessage("Impossible d'enregistrer le fichier CSV"))
            }
        }
    }

    fun openProjectHistory(localProjectId: Long? = null) {
        viewModelScope.launch {
            val targetProject = if (localProjectId != null && localProjectId != 0L) {
                repository.getProjectInput(localProjectId)
            } else {
                _currentProject.value
            }
            if (targetProject == null) {
                _events.emit(SolarUiEvent.ShowMessage("Projet introuvable"))
                return@launch
            }
            val effectiveLocalId = targetProject.id
            val effectiveCloudId = targetProject.cloudId
            if (effectiveCloudId.isBlank()) {
                _historyState.value = ProjectHistoryUiState.Error(
                    projectName = targetProject.name,
                    cloudId = "",
                    localProjectId = effectiveLocalId,
                    message = "Sauvegardez d'abord ce projet pour activer l'historique des versions dans Firestore."
                )
                return@launch
            }
            if (_isOfflineMode.value) {
                _historyState.value = ProjectHistoryUiState.Error(
                    projectName = targetProject.name,
                    cloudId = effectiveCloudId,
                    localProjectId = effectiveLocalId,
                    message = "Mode hors-ligne activé : désactivez-le pour consulter et restaurer l'historique Firestore."
                )
                return@launch
            }
            loadProjectHistoryInternal(
                projectName = targetProject.name,
                cloudId = effectiveCloudId,
                localProjectId = effectiveLocalId
            )
        }
    }

    fun refreshProjectHistory() {
        val state = _historyState.value
        val (name, cloudId, localId) = when (state) {
            is ProjectHistoryUiState.Loaded -> Triple(state.projectName, state.cloudId, state.localProjectId)
            is ProjectHistoryUiState.Error -> Triple(state.projectName, state.cloudId, state.localProjectId)
            is ProjectHistoryUiState.Loading -> Triple(state.projectName, state.cloudId, state.localProjectId)
            ProjectHistoryUiState.Idle -> return
        }
        if (cloudId.isBlank()) return
        viewModelScope.launch {
            loadProjectHistoryInternal(name, cloudId, localId)
        }
    }

    private suspend fun loadProjectHistoryInternal(
        projectName: String,
        cloudId: String,
        localProjectId: Long
    ) {
        _historyState.value = ProjectHistoryUiState.Loading(projectName, cloudId, localProjectId)
        repository.getProjectVersions(currentUserId, cloudId, limit = 30)
            .onSuccess { versions ->
                _historyState.value = ProjectHistoryUiState.Loaded(
                    projectName = projectName,
                    cloudId = cloudId,
                    localProjectId = localProjectId,
                    versions = versions
                )
            }
            .onFailure { err ->
                _historyState.value = ProjectHistoryUiState.Error(
                    projectName = projectName,
                    cloudId = cloudId,
                    localProjectId = localProjectId,
                    message = err.message ?: "Impossible de charger l'historique Firestore."
                )
            }
    }

    fun restoreProjectVersion(version: SolarProjectVersion) {
        val currentHistory = _historyState.value
        val targetLocalId = when (currentHistory) {
            is ProjectHistoryUiState.Loaded -> currentHistory.localProjectId
            is ProjectHistoryUiState.Error -> currentHistory.localProjectId
            is ProjectHistoryUiState.Loading -> currentHistory.localProjectId
            ProjectHistoryUiState.Idle -> _currentProject.value.id
        }
        viewModelScope.launch {
            if (currentHistory is ProjectHistoryUiState.Loaded) {
                _historyState.value = currentHistory.copy(isRestoring = true)
            }
            val res = repository.restoreProjectVersion(
                localProjectId = targetLocalId.takeIf { it != 0L },
                version = version,
                userId = currentUserId,
                allowCloudSync = !_isOfflineMode.value
            )
            res.onSuccess { restoredId ->
                val reloaded = repository.getProjectInput(restoredId)
                if (reloaded != null) {
                    _currentProject.value = reloaded
                    _hasUnsavedChanges.value = false
                }
                _historyState.value = ProjectHistoryUiState.Idle
                _events.emit(SolarUiEvent.ShowMessage("Version du projet « ${version.input.name} » restaurée"))
            }.onFailure { err ->
                if (currentHistory is ProjectHistoryUiState.Loaded) {
                    _historyState.value = currentHistory.copy(isRestoring = false)
                }
                _events.emit(SolarUiEvent.ShowMessage(err.message ?: "Échec de la restauration"))
            }
        }
    }

    fun deleteProjectVersion(version: SolarProjectVersion) {
        val currentHistory = _historyState.value as? ProjectHistoryUiState.Loaded ?: return
        viewModelScope.launch {
            repository.deleteProjectVersion(currentUserId, version.projectId, version.versionId)
                .onSuccess {
                    val remaining = currentHistory.versions.filterNot { it.versionId == version.versionId }
                    _historyState.value = currentHistory.copy(versions = remaining)
                    _events.emit(SolarUiEvent.ShowMessage("Instantané supprimé de l'historique"))
                }
                .onFailure { err ->
                    _events.emit(SolarUiEvent.ShowMessage(err.message ?: "Impossible de supprimer cette version"))
                }
        }
    }

    fun closeProjectHistory() {
        _historyState.value = ProjectHistoryUiState.Idle
    }

    fun openProjectInExpertMode(id: Long) {
        viewModelScope.launch {
            val loaded = repository.getProjectInput(id)
            if (loaded != null) {
                _currentProject.value = loaded
                _hasUnsavedChanges.value = false
                _locationState.value = LocationFetchState.Idle
                if (!_appSettings.value.isExpertMode) {
                    updateSettings { it.copy(isExpertMode = true) }
                }
            } else {
                _events.emit(SolarUiEvent.ShowMessage("Projet introuvable dans la base locale"))
            }
        }
    }

    fun runAiSetupAssistant(
        location: String,
        billAmount: Double,
        billUnit: AiBillInputUnit,
        goal: AiPrimaryGoal
    ) {
        if (location.isBlank()) {
            _aiSetupState.value = AiSetupUiState.Error("Veuillez indiquer votre ville ou région.")
            return
        }
        if (billAmount <= 0.0) {
            _aiSetupState.value = AiSetupUiState.Error("Veuillez saisir une estimation positive de votre facture ou consommation.")
            return
        }
        viewModelScope.launch {
            _aiSetupState.value = AiSetupUiState.Loading
            try {
                val settings = _appSettings.value
                val recommendation = aiSetupService.generateSetupRecommendation(
                    location = location.trim(),
                    billAmount = billAmount,
                    billUnit = billUnit,
                    currencySymbol = settings.currencySymbol,
                    electricityRatePerKwh = settings.defaultElectricityRate,
                    goal = goal
                )
                val updated = recommendation.applyToProject(
                    base = SolarProjectInput(
                        electricityRatePerKwh = settings.defaultElectricityRate,
                        spacingMarginPercent = settings.defaultSpacingMarginPercent
                    ),
                    electricityRatePerKwh = settings.defaultElectricityRate
                )
                _currentProject.value = updated
                _hasUnsavedChanges.value = true
                _locationState.value = LocationFetchState.Idle
                _aiSetupState.value = AiSetupUiState.Success(recommendation)
                _events.emit(SolarUiEvent.ShowMessage("Champs pré-remplis par l'Assistant IA"))
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI setup generation timed out", e)
                _aiSetupState.value = AiSetupUiState.Error(
                    "L'assistant IA a mis trop de temps à répondre (dépassement de 60 s). Réessayez."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI setup generation failed", e)
                _aiSetupState.value = AiSetupUiState.Error(
                    e.localizedMessage ?: "Erreur lors de l'analyse par Firebase AI Logic."
                )
            }
        }
    }

    fun resetAiSetupState() {
        _aiSetupState.value = AiSetupUiState.Idle
    }

    class Factory(
        private val context: Context,
        private val currentUserId: String = ""
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            val db = SolarDatabase.getInstance(appCtx)
            val service = SolarIrradiationService(appCtx)
            val monitor = NetworkMonitor(appCtx)
            val firestoreRepo = if (currentUserId.isNotBlank()) {
                SolarFirestoreRepository(appCtx)
            } else {
                null
            }
            val repo = SolarRepository(db.solarProjectDao(), service, firestoreRepo, monitor)
            val prefs = AppPreferences(appCtx)
            return SolarViewModel(repo, prefs, currentUserId, monitor) as T
        }
    }
}
