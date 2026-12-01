package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Entité principale : Projet de dimensionnement solaire photovoltaïque.
 */
@Entity(tableName = "solar_projects")
data class SolarProjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val clientLocationName: String,
    val mode: String,
    val status: String,
    val annualConsumptionKwh: Double,
    val electricityRatePerKwh: Double,
    val feedInTariffPerKwh: Double,
    val selfConsumptionPercent: Double,
    val customInstallationCost: Double?,
    val subsidyAmount: Double,
    val annualInflationPercent: Double,
    val annualMaintenanceCost: Double,
    val notes: String,
    // Métriques de synthèse calculées pour affichage rapide dans la liste
    val installedPeakPowerKwc: Double,
    val panelCount: Int,
    val netSurfaceM2: Double,
    val totalSurfaceM2: Double,
    val paybackFormatted: String,
    val createdAt: Long,
    val updatedAt: Long,
    val cloudId: String = "",
    val ownerUserId: String = "",
    val lastSyncedAt: Long = 0L
)

/**
 * Entité liée : Équipement électrique saisi par l'utilisateur (relation 1-N avec SolarProjectEntity).
 */
@Entity(
    tableName = "project_appliances",
    foreignKeys = [
        ForeignKey(
            entity = SolarProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ApplianceEntity(
    @PrimaryKey(autoGenerate = true)
    val rowId: Long = 0L,
    val projectId: Long,
    val itemId: String,
    val name: String,
    val powerWatts: Int,
    val hoursPerDay: Double,
    val quantity: Int,
    val voltageV: Int,
    val isEssential: Boolean
)

/**
 * Entité liée : Configuration système choisie (régime de tension, site/irradiation, panneaux, batteries et câblage).
 */
@Entity(
    tableName = "system_configurations",
    foreignKeys = [
        ForeignKey(
            entity = SolarProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"], unique = true)]
)
data class SystemConfigurationEntity(
    @PrimaryKey(autoGenerate = true)
    val configId: Long = 0L,
    val projectId: Long,
    val loadRegime: String,
    val consumptionInputMode: String,
    val meterPhase: String,
    val meterAmperageA: Int,
    val meterLoadFactorPercent: Double,
    val zoneId: String,
    val dailyHsp: Double,
    val dailyGhiKwhM2: Double? = null,
    val optimalTiltDeg: Int? = null,
    val monthlyHspCsv: String,
    val irradiationSource: String,
    val latitude: Double?,
    val longitude: Double?,
    val orientation: String,
    val panelPowerWp: Int,
    val panelAreaM2: Double,
    val spacingMarginPercent: Double,
    val customPr: Double?,
    val autonomyDays: Int,
    val batteryType: String,
    val systemVoltageV: Int,
    val batteryUnitVoltageV: Int,
    val batteryUnitCapacityAh: Int,
    val peakLoadWatts: Int,
    val pvToRegulatorDistanceM: Double,
    val pvToRegulatorCableMm2: Double,
    val pvCableKind: String,
    val regToBatteryDistanceM: Double,
    val regToBatteryCableMm2: Double,
    val regToBatteryCableKind: String
)

/**
 * Projection relationnelle complète d'un projet avec ses équipements et sa configuration système.
 */
data class SolarProjectWithDetails(
    @Embedded
    val project: SolarProjectEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "projectId"
    )
    val appliances: List<ApplianceEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "projectId"
    )
    val systemConfig: SystemConfigurationEntity?
)

/**
 * File d'attente locale des suppressions de projets à propager vers Firestore dès reconnexion.
 */
@Entity(tableName = "pending_cloud_deletes")
data class PendingCloudDeleteEntity(
    @PrimaryKey
    val cloudId: String,
    val ownerUserId: String
)
