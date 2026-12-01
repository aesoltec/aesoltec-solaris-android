package com.example.data.repository

import com.example.data.local.PendingCloudDeleteEntity
import com.example.data.local.SolarProjectDao
import com.example.data.local.SolarProjectMapper
import com.example.data.local.SolarProjectWithDetails
import com.example.data.location.LocalSolarIrradiationData
import com.example.data.location.SolarIrradiationService
import com.example.data.remote.CloudProjectSyncDataSource
import com.example.data.remote.ProjectVersionReason
import com.example.data.remote.RemoteProjectsSnapshot
import com.example.data.remote.SolarProjectVersion
import com.example.data.sync.NetworkMonitor
import com.example.domain.engine.SolarSizingCalculator
import com.example.domain.model.InstallationMode
import com.example.domain.model.ProjectStatus
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarProjectSummary
import com.example.domain.model.SolarSizingResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class SolarRepository(
    private val dao: SolarProjectDao,
    private val irradiationService: SolarIrradiationService? = null,
    private val firestoreRepository: CloudProjectSyncDataSource? = null,
    private val networkMonitor: NetworkMonitor? = null,
    private val onlineOverrideForTest: (() -> Boolean)? = null
) {
    private val cloudSyncTimeoutMs = 8_000L

    val allProjectSummaries: Flow<List<SolarProjectSummary>> = dao.observeAllProjectsWithDetails()
        .map { items -> items.map(SolarProjectMapper::toSummary) }

    fun observeProjectSummariesForUser(userId: String): Flow<List<SolarProjectSummary>> {
        if (userId.isBlank()) return allProjectSummaries
        return dao.observeProjectsWithDetailsForUser(userId)
            .map { items -> items.map(SolarProjectMapper::toSummary) }
    }

    fun observePendingSyncCount(userId: String): Flow<Int> {
        if (userId.isBlank()) return flowOf(0)
        return combine(
            dao.observeProjectsWithDetailsForUser(userId),
            dao.observePendingCloudDeletes(userId)
        ) { projects, pendingDeletes ->
            val pendingEdits = projects.count { details ->
                val p = details.project
                p.lastSyncedAt == 0L || p.updatedAt > p.lastSyncedAt
            }
            pendingEdits + pendingDeletes.size
        }
    }

    val completedProjectSummaries: Flow<List<SolarProjectSummary>> = allProjectSummaries
        .map { items -> items.filter { it.status == ProjectStatus.COMPLETED } }

    suspend fun getProjectWithDetails(id: Long): SolarProjectWithDetails? {
        return dao.getProjectWithDetailsById(id)
    }

    suspend fun getProjectInput(id: Long): SolarProjectInput? {
        return dao.getProjectWithDetailsById(id)?.let(SolarProjectMapper::toInput)
    }

    private fun isOnlineForSync(): Boolean {
        onlineOverrideForTest?.let { return it() }
        networkMonitor?.let { return it.isCurrentlyOnline() }
        return irradiationService?.isNetworkAvailable() ?: false
    }

    private suspend fun <T> withCloudTimeout(block: suspend () -> Result<T>): Result<T> {
        return withTimeoutOrNull(cloudSyncTimeoutMs) {
            block()
        } ?: Result.failure(IllegalStateException("Délai réseau Firestore dépassé — modification conservée hors-ligne"))
    }

    suspend fun saveProject(
        input: SolarProjectInput,
        userId: String = "",
        allowCloudSync: Boolean = true,
        recordVersionSnapshot: Boolean = true,
        versionReason: ProjectVersionReason = ProjectVersionReason.MANUAL_SAVE,
        customSummary: String? = null
    ): Long {
        val previousInput = if (input.id != 0L) getProjectInput(input.id) else null
        val now = System.currentTimeMillis()
        val effectiveUserId = userId.ifBlank { input.ownerUserId }
        val effectiveCloudId = input.cloudId.ifBlank { UUID.randomUUID().toString() }
        val prepared = input.copy(
            cloudId = effectiveCloudId,
            ownerUserId = effectiveUserId,
            updatedAt = now
        )
        val result = SolarSizingCalculator.calculate(prepared)
        val mapped = SolarProjectMapper.toEntities(prepared, result, preserveTimestamps = true)
        val savedId = dao.saveProjectWithDetails(
            project = mapped.project,
            appliances = mapped.appliances,
            systemConfig = mapped.systemConfig
        )

        if (allowCloudSync && firestoreRepository != null && effectiveUserId.isNotBlank() && isOnlineForSync()) {
            val savedInput = prepared.copy(id = savedId)
            val syncRes = withCloudTimeout {
                firestoreRepository.upsertProject(
                    userId = effectiveUserId,
                    cloudId = effectiveCloudId,
                    input = savedInput
                )
            }
            if (syncRes.isSuccess) {
                dao.markProjectSynced(savedId, effectiveCloudId, effectiveUserId, System.currentTimeMillis())
                if (recordVersionSnapshot) {
                    val summary = customSummary ?: buildChangeSummary(previousInput, savedInput, result)
                    recordVersionSnapshotInternal(
                        userId = effectiveUserId,
                        cloudId = effectiveCloudId,
                        input = savedInput,
                        result = result,
                        reason = versionReason,
                        changeSummary = summary
                    )
                }
            }
        }
        return savedId
    }

    suspend fun deleteProject(id: Long, userId: String = "", allowCloudSync: Boolean = true) {
        val existing = dao.getProjectWithDetailsById(id)
        val cloudId = existing?.project?.cloudId.orEmpty()
        val effectiveUserId = userId.ifBlank { existing?.project?.ownerUserId.orEmpty() }

        dao.deleteProjectById(id)

        if (cloudId.isNotBlank() && effectiveUserId.isNotBlank()) {
            dao.insertPendingCloudDelete(PendingCloudDeleteEntity(cloudId = cloudId, ownerUserId = effectiveUserId))
            if (allowCloudSync && firestoreRepository != null && isOnlineForSync()) {
                val res = withCloudTimeout {
                    firestoreRepository.deleteProject(effectiveUserId, cloudId)
                }
                if (res.isSuccess) {
                    dao.deletePendingCloudDelete(cloudId)
                }
            }
        }
    }

    suspend fun updateStatus(
        id: Long,
        status: ProjectStatus,
        userId: String = "",
        allowCloudSync: Boolean = true
    ) {
        val now = System.currentTimeMillis()
        dao.updateProjectStatus(id, status.name, now)

        val existing = dao.getProjectWithDetailsById(id) ?: return
        val cloudId = existing.project.cloudId
        val effectiveUserId = userId.ifBlank { existing.project.ownerUserId }
        if (allowCloudSync && firestoreRepository != null && cloudId.isNotBlank() && effectiveUserId.isNotBlank() && isOnlineForSync()) {
            val res = withCloudTimeout {
                firestoreRepository.updateProjectStatus(effectiveUserId, cloudId, status, now)
            }
            if (res.isSuccess) {
                dao.markProjectSynced(id, cloudId, effectiveUserId, System.currentTimeMillis())
            }
        }
    }

    suspend fun duplicateProject(id: Long, userId: String = "", allowCloudSync: Boolean = true): Long? {
        val original = getProjectInput(id) ?: return null
        val now = System.currentTimeMillis()
        val copy = original.copy(
            id = 0L,
            cloudId = UUID.randomUUID().toString(),
            ownerUserId = userId.ifBlank { original.ownerUserId },
            lastSyncedAt = 0L,
            name = "${original.name} (Copie)",
            status = ProjectStatus.IN_PROGRESS,
            createdAt = now,
            updatedAt = now
        )
        return saveProject(copy, userId = userId, allowCloudSync = allowCloudSync)
    }

    fun observeRemoteProjects(userId: String): Flow<RemoteProjectsSnapshot> {
        val remote = firestoreRepository ?: return emptyFlow()
        if (userId.isBlank()) return emptyFlow()
        return remote.observeProjects(userId)
    }

    suspend fun pushPendingChangesAndFlushDeletes(userId: String): Result<Int> {
        val remote = firestoreRepository ?: return Result.success(0)
        if (userId.isBlank()) return Result.success(0)
        if (!isOnlineForSync()) {
            return Result.failure(IllegalStateException("Hors-ligne : modifications en attente dans Room"))
        }

        return try {
            var syncedOperations = 0

            // 1. Flush pending deletions
            val pendingDeletes = dao.getPendingCloudDeletes(userId)
            for (item in pendingDeletes) {
                val res = withCloudTimeout {
                    remote.deleteProject(userId, item.cloudId)
                }
                if (res.isSuccess) {
                    dao.deletePendingCloudDelete(item.cloudId)
                    syncedOperations++
                }
            }

            // 2. Push un-synced local creations / edits
            val locals = dao.getProjectsWithDetailsForUser(userId)
            for (details in locals) {
                val proj = details.project
                val cloudId = proj.cloudId.ifBlank { UUID.randomUUID().toString() }
                if (proj.cloudId != cloudId || proj.ownerUserId != userId) {
                    dao.updateCloudIdentity(proj.id, cloudId, userId)
                }
                val needsPush = proj.lastSyncedAt == 0L || proj.updatedAt > proj.lastSyncedAt
                if (needsPush) {
                    val input = SolarProjectMapper.toInput(details).copy(
                        cloudId = cloudId,
                        ownerUserId = userId
                    )
                    val res = withCloudTimeout {
                        remote.upsertProject(userId, cloudId, input)
                    }
                    if (res.isSuccess) {
                        dao.markProjectSynced(proj.id, cloudId, userId, System.currentTimeMillis())
                        val sizing = SolarSizingCalculator.calculate(input)
                        recordVersionSnapshotInternal(
                            userId = userId,
                            cloudId = cloudId,
                            input = input,
                            result = sizing,
                            reason = ProjectVersionReason.AUTO_SYNC,
                            changeSummary = buildChangeSummary(null, input, sizing)
                        )
                        syncedOperations++
                    }
                }
            }
            Result.success(syncedOperations)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reconcileRemoteSnapshot(userId: String, snapshot: RemoteProjectsSnapshot) {
        if (userId.isBlank()) return
        val remote = firestoreRepository
        val pendingDeleteIds = dao.getPendingCloudDeletes(userId).map { it.cloudId }.toSet()
        val localProjects = dao.getProjectsWithDetailsForUser(userId)
        val localByCloudId = localProjects
            .filter { it.project.cloudId.isNotBlank() }
            .associateBy { it.project.cloudId }

        val now = System.currentTimeMillis()
        for (remoteProj in snapshot.projects) {
            if (remoteProj.cloudId in pendingDeleteIds) continue
            val local = localByCloudId[remoteProj.cloudId]
            if (local == null) {
                val incomingInput = remoteProj.input.copy(
                    id = 0L,
                    cloudId = remoteProj.cloudId,
                    ownerUserId = userId,
                    lastSyncedAt = now
                )
                val sizing = SolarSizingCalculator.calculate(incomingInput)
                val mapped = SolarProjectMapper.toEntities(incomingInput, sizing, preserveTimestamps = true)
                dao.saveProjectWithDetails(mapped.project, mapped.appliances, mapped.systemConfig)
            } else {
                val localUpdated = local.project.updatedAt
                val remoteUpdated = remoteProj.input.updatedAt
                when {
                    remoteUpdated > localUpdated + 500L -> {
                        val updatedInput = remoteProj.input.copy(
                            id = local.project.id,
                            cloudId = remoteProj.cloudId,
                            ownerUserId = userId,
                            lastSyncedAt = now
                        )
                        val sizing = SolarSizingCalculator.calculate(updatedInput)
                        val mapped = SolarProjectMapper.toEntities(updatedInput, sizing, preserveTimestamps = true)
                        dao.saveProjectWithDetails(mapped.project, mapped.appliances, mapped.systemConfig)
                    }
                    localUpdated > local.project.lastSyncedAt &&
                        localUpdated > remoteUpdated + 500L &&
                        remote != null &&
                        isOnlineForSync() -> {
                        val localInput = SolarProjectMapper.toInput(local).copy(
                            cloudId = remoteProj.cloudId,
                            ownerUserId = userId
                        )
                        val pushRes = withCloudTimeout {
                            remote.upsertProject(userId, remoteProj.cloudId, localInput)
                        }
                        if (pushRes.isSuccess) {
                            dao.markProjectSynced(local.project.id, remoteProj.cloudId, userId, System.currentTimeMillis())
                            val sizing = SolarSizingCalculator.calculate(localInput)
                            recordVersionSnapshotInternal(
                                userId = userId,
                                cloudId = remoteProj.cloudId,
                                input = localInput,
                                result = sizing,
                                reason = ProjectVersionReason.AUTO_SYNC,
                                changeSummary = buildChangeSummary(remoteProj.input, localInput, sizing)
                            )
                        }
                    }
                    local.project.lastSyncedAt == 0L && localUpdated <= remoteUpdated + 500L -> {
                        dao.markProjectSynced(local.project.id, remoteProj.cloudId, userId, now)
                    }
                }
            }
        }

        // Handle deletions performed on other devices once server snapshot confirms absence
        if (!snapshot.isFromCache) {
            val remoteIds = snapshot.projects.map { it.cloudId }.toSet()
            for (local in localProjects) {
                val p = local.project
                if (p.cloudId.isNotBlank() &&
                    p.ownerUserId == userId &&
                    p.lastSyncedAt > 0L &&
                    p.updatedAt <= p.lastSyncedAt &&
                    p.cloudId !in remoteIds
                ) {
                    dao.deleteProjectById(p.id)
                }
            }
        }
    }

    fun observeProjectVersions(
        userId: String,
        cloudId: String,
        limit: Int = 30
    ): Flow<List<SolarProjectVersion>> {
        val remote = firestoreRepository ?: return emptyFlow()
        if (userId.isBlank() || cloudId.isBlank()) return emptyFlow()
        return remote.observeProjectVersions(userId, cloudId, limit)
    }

    suspend fun getProjectVersions(
        userId: String,
        cloudId: String,
        limit: Int = 30
    ): Result<List<SolarProjectVersion>> {
        val remote = firestoreRepository
            ?: return Result.failure(IllegalStateException("Historique Firestore indisponible"))
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("Connectez-vous pour consulter l'historique Cloud"))
        }
        if (cloudId.isBlank()) {
            return Result.failure(IllegalStateException("Sauvegardez d'abord le projet pour activer son historique Cloud"))
        }
        if (!isOnlineForSync()) {
            return Result.failure(IllegalStateException("Connexion réseau requise pour charger l'historique Firestore"))
        }
        return withCloudTimeout {
            remote.listProjectVersions(userId, cloudId, limit)
        }
    }

    suspend fun restoreProjectVersion(
        localProjectId: Long?,
        version: SolarProjectVersion,
        userId: String,
        allowCloudSync: Boolean = true
    ): Result<Long> {
        val effectiveUserId = userId.ifBlank { version.userId }
        if (effectiveUserId.isBlank()) {
            return Result.failure(IllegalStateException("Utilisateur requis pour restaurer une version"))
        }
        val existingDetails = when {
            localProjectId != null && localProjectId != 0L -> dao.getProjectWithDetailsById(localProjectId)
            version.projectId.isNotBlank() -> dao.getProjectByCloudId(version.projectId, effectiveUserId)
            else -> null
        }

        // Sauvegarde automatique de l'état courant avant écrasement (PRE_RESTORE)
        if (allowCloudSync && firestoreRepository != null && existingDetails != null && isOnlineForSync()) {
            val currentInput = SolarProjectMapper.toInput(existingDetails)
            val currentCloudId = currentInput.cloudId.ifBlank { version.projectId }
            if (currentCloudId.isNotBlank()) {
                val currentSizing = SolarSizingCalculator.calculate(currentInput)
                recordVersionSnapshotInternal(
                    userId = effectiveUserId,
                    cloudId = currentCloudId,
                    input = currentInput,
                    result = currentSizing,
                    reason = ProjectVersionReason.PRE_RESTORE,
                    changeSummary = "État avant restauration (${buildChangeSummary(null, currentInput, currentSizing)})"
                )
            }
        }

        val targetLocalId = existingDetails?.project?.id ?: 0L
        val restoredDate = SimpleDateFormat("dd/MM HH:mm", Locale.FRANCE).format(Date(version.createdAtMs))
        val restoredInput = version.input.copy(
            id = targetLocalId,
            cloudId = existingDetails?.project?.cloudId?.ifBlank { version.projectId } ?: version.projectId,
            ownerUserId = effectiveUserId,
            createdAt = existingDetails?.project?.createdAt ?: version.input.createdAt
        )
        val savedId = saveProject(
            input = restoredInput,
            userId = effectiveUserId,
            allowCloudSync = allowCloudSync,
            recordVersionSnapshot = true,
            versionReason = ProjectVersionReason.RESTORE,
            customSummary = "Restauré depuis version du $restoredDate"
        )
        return Result.success(savedId)
    }

    suspend fun deleteProjectVersion(
        userId: String,
        cloudId: String,
        versionId: String
    ): Result<Unit> {
        val remote = firestoreRepository
            ?: return Result.failure(IllegalStateException("Firestore indisponible"))
        if (userId.isBlank() || cloudId.isBlank() || versionId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiants de version invalides"))
        }
        if (!isOnlineForSync()) {
            return Result.failure(IllegalStateException("Connexion réseau requise pour supprimer une version"))
        }
        return withCloudTimeout {
            remote.deleteProjectVersion(userId, cloudId, versionId)
        }
    }

    private suspend fun recordVersionSnapshotInternal(
        userId: String,
        cloudId: String,
        input: SolarProjectInput,
        result: SolarSizingResult,
        reason: ProjectVersionReason,
        changeSummary: String
    ) {
        val remote = firestoreRepository ?: return
        if (userId.isBlank() || cloudId.isBlank() || !isOnlineForSync()) return
        val versionId = "v_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        withCloudTimeout {
            remote.saveProjectVersion(
                userId = userId,
                cloudId = cloudId,
                versionId = versionId,
                input = input,
                reason = reason,
                changeSummary = changeSummary,
                installedPeakPowerKwc = result.installedPeakPowerKwc,
                panelCount = result.panelCount,
                annualConsumptionKwh = result.effectiveAnnualConsumptionKwh
            )
        }
    }

    private fun buildChangeSummary(
        previous: SolarProjectInput?,
        next: SolarProjectInput,
        sizing: SolarSizingResult
    ): String {
        val parts = mutableListOf<String>()
        if (previous == null) {
            parts.add("Création / Snapshot initial")
        } else {
            if (previous.name != next.name) parts.add("Nom modifié")
            if (previous.mode != next.mode) parts.add("Mode -> ${next.mode.shortLabel}")
            if (previous.status != next.status) parts.add("Statut -> ${next.status.label}")
            if (previous.clientLocationName != next.clientLocationName || kotlin.math.abs(previous.dailyHsp - next.dailyHsp) > 0.05) {
                parts.add("Site/HSP ${String.format(Locale.FRANCE, "%.2f", next.dailyHsp)}")
            }
            if (previous.autonomyDays != next.autonomyDays) {
                parts.add("Autonomie ${next.autonomyDays} j")
            }
            if (previous.panelPowerWp != next.panelPowerWp) {
                parts.add("Panneaux ${next.panelPowerWp} Wc")
            }
            if (previous.appliances.size != next.appliances.size ||
                kotlin.math.abs(previous.annualConsumptionKwh - next.annualConsumptionKwh) > 10.0
            ) {
                parts.add("Conso ${sizing.effectiveAnnualConsumptionKwh.toInt()} kWh/an")
            }
            if (previous.pvToRegulatorCableMm2 != next.pvToRegulatorCableMm2 ||
                previous.regToBatteryCableMm2 != next.regToBatteryCableMm2
            ) {
                parts.add("Câblage modifié")
            }
        }
        val baseMetrics = String.format(
            Locale.FRANCE,
            "%s • %d pan. (%.2f kWc)",
            next.mode.shortLabel,
            sizing.panelCount,
            sizing.installedPeakPowerKwc
        ) + if (next.mode != InstallationMode.GRID_TIED) {
            " • ${sizing.totalBatteryCount} bat."
        } else {
            ""
        }
        val prefix = if (parts.isEmpty()) "Mise à jour" else parts.take(3).joinToString(", ")
        return "$prefix — $baseMetrics".take(240)
    }

    fun isNetworkAvailable(): Boolean = isOnlineForSync()

    suspend fun fetchLocalIrradiation(forceOffline: Boolean): Result<LocalSolarIrradiationData> {
        return irradiationService?.fetchLocalSolarIrradiation(forceOffline)
            ?: Result.failure(IllegalStateException("Service d'irradiation indisponible"))
    }
}
