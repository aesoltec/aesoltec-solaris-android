package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SolarProjectDao {
    @Transaction
    @Query("SELECT * FROM solar_projects ORDER BY updatedAt DESC")
    fun observeAllProjectsWithDetails(): Flow<List<SolarProjectWithDetails>>

    @Transaction
    @Query("SELECT * FROM solar_projects WHERE ownerUserId = :ownerUserId OR ownerUserId = '' ORDER BY updatedAt DESC")
    fun observeProjectsWithDetailsForUser(ownerUserId: String): Flow<List<SolarProjectWithDetails>>

    @Transaction
    @Query("SELECT * FROM solar_projects WHERE ownerUserId = :ownerUserId OR ownerUserId = ''")
    suspend fun getProjectsWithDetailsForUser(ownerUserId: String): List<SolarProjectWithDetails>

    @Transaction
    @Query("SELECT * FROM solar_projects WHERE cloudId = :cloudId AND (ownerUserId = :ownerUserId OR ownerUserId = '') LIMIT 1")
    suspend fun getProjectByCloudId(cloudId: String, ownerUserId: String): SolarProjectWithDetails?

    @Transaction
    @Query("SELECT * FROM solar_projects WHERE id = :id")
    fun observeProjectWithDetailsById(id: Long): Flow<SolarProjectWithDetails?>

    @Transaction
    @Query("SELECT * FROM solar_projects WHERE id = :id")
    suspend fun getProjectWithDetailsById(id: Long): SolarProjectWithDetails?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: SolarProjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppliances(appliances: List<ApplianceEntity>)

    @Query("DELETE FROM project_appliances WHERE projectId = :projectId")
    suspend fun deleteAppliancesForProject(projectId: Long)

    @Query("SELECT * FROM system_configurations WHERE projectId = :projectId LIMIT 1")
    suspend fun getSystemConfigurationByProjectId(projectId: Long): SystemConfigurationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSystemConfiguration(config: SystemConfigurationEntity): Long

    @Transaction
    suspend fun saveProjectWithDetails(
        project: SolarProjectEntity,
        appliances: List<ApplianceEntity>,
        systemConfig: SystemConfigurationEntity
    ): Long {
        val projectId = if (project.id == 0L) {
            upsertProject(project)
        } else {
            upsertProject(project)
            project.id
        }

        deleteAppliancesForProject(projectId)
        if (appliances.isNotEmpty()) {
            insertAppliances(appliances.map { it.copy(rowId = 0L, projectId = projectId) })
        }

        val existingConfigId = getSystemConfigurationByProjectId(projectId)?.configId ?: 0L
        upsertSystemConfiguration(
            systemConfig.copy(
                configId = existingConfigId,
                projectId = projectId
            )
        )
        return projectId
    }

    @Query("DELETE FROM solar_projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long)

    @Query("UPDATE solar_projects SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateProjectStatus(id: Long, status: String, updatedAt: Long)

    @Query("UPDATE solar_projects SET cloudId = :cloudId, ownerUserId = :ownerUserId, lastSyncedAt = :lastSyncedAt WHERE id = :id")
    suspend fun markProjectSynced(id: Long, cloudId: String, ownerUserId: String, lastSyncedAt: Long)

    @Query("UPDATE solar_projects SET cloudId = :cloudId, ownerUserId = :ownerUserId WHERE id = :id")
    suspend fun updateCloudIdentity(id: Long, cloudId: String, ownerUserId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingCloudDelete(item: PendingCloudDeleteEntity)

    @Query("SELECT * FROM pending_cloud_deletes WHERE ownerUserId = :ownerUserId")
    fun observePendingCloudDeletes(ownerUserId: String): Flow<List<PendingCloudDeleteEntity>>

    @Query("SELECT * FROM pending_cloud_deletes WHERE ownerUserId = :ownerUserId")
    suspend fun getPendingCloudDeletes(ownerUserId: String): List<PendingCloudDeleteEntity>

    @Query("DELETE FROM pending_cloud_deletes WHERE cloudId = :cloudId")
    suspend fun deletePendingCloudDelete(cloudId: String)
}
