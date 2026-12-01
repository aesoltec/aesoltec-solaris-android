package com.example.data.remote

import com.example.domain.model.ProjectStatus
import com.example.domain.model.SolarProjectInput
import kotlinx.coroutines.flow.Flow

enum class ProjectVersionReason(val label: String) {
    MANUAL_SAVE("Sauvegarde"),
    AUTO_SYNC("Synchro auto"),
    PRE_RESTORE("Sauvegarde avant restauration"),
    RESTORE("Restauration")
}

data class SolarProjectVersion(
    val versionId: String,
    val projectId: String,
    val userId: String,
    val snapshotReason: ProjectVersionReason,
    val changeSummary: String,
    val input: SolarProjectInput,
    val installedPeakPowerKwc: Double,
    val panelCount: Int,
    val annualConsumptionKwh: Double,
    val createdAtMs: Long
)

interface CloudProjectSyncDataSource {
    fun observeProjects(userId: String): Flow<RemoteProjectsSnapshot>

    suspend fun upsertProject(
        userId: String,
        cloudId: String,
        input: SolarProjectInput
    ): Result<Unit>

    suspend fun updateProjectStatus(
        userId: String,
        cloudId: String,
        status: ProjectStatus,
        clientUpdatedAtMs: Long
    ): Result<Unit>

    suspend fun deleteProject(
        userId: String,
        cloudId: String
    ): Result<Unit>

    fun observeProjectVersions(
        userId: String,
        cloudId: String,
        limit: Int = 30
    ): Flow<List<SolarProjectVersion>>

    suspend fun listProjectVersions(
        userId: String,
        cloudId: String,
        limit: Int = 30
    ): Result<List<SolarProjectVersion>>

    suspend fun saveProjectVersion(
        userId: String,
        cloudId: String,
        versionId: String,
        input: SolarProjectInput,
        reason: ProjectVersionReason,
        changeSummary: String,
        installedPeakPowerKwc: Double,
        panelCount: Int,
        annualConsumptionKwh: Double
    ): Result<Unit>

    suspend fun deleteProjectVersion(
        userId: String,
        cloudId: String,
        versionId: String
    ): Result<Unit>
}
