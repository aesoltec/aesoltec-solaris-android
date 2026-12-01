package com.example.data.local

import com.example.domain.model.ApplianceItem
import com.example.domain.model.BatteryType
import com.example.domain.model.CableKind
import com.example.domain.model.ConsumptionInputMode
import com.example.domain.model.InstallationMode
import com.example.domain.model.IrradiationSource
import com.example.domain.model.LoadRegime
import com.example.domain.model.MeterPhase
import com.example.domain.model.OrientationPreset
import com.example.domain.model.ProjectStatus
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarProjectSummary
import com.example.domain.model.SolarSizingResult
import java.util.Locale

data class MappedProjectEntities(
    val project: SolarProjectEntity,
    val appliances: List<ApplianceEntity>,
    val systemConfig: SystemConfigurationEntity
)

object SolarProjectMapper {

    fun toEntities(
        input: SolarProjectInput,
        result: SolarSizingResult,
        preserveTimestamps: Boolean = false
    ): MappedProjectEntities {
        val now = System.currentTimeMillis()
        val projectEntity = SolarProjectEntity(
            id = input.id,
            name = input.name.ifBlank { "Projet Solaire" },
            clientLocationName = input.clientLocationName.ifBlank { "Site non précisé" },
            mode = input.mode.name,
            status = input.status.name,
            annualConsumptionKwh = result.effectiveAnnualConsumptionKwh,
            electricityRatePerKwh = input.electricityRatePerKwh,
            feedInTariffPerKwh = input.feedInTariffPerKwh,
            selfConsumptionPercent = input.selfConsumptionPercent,
            customInstallationCost = input.customInstallationCost,
            subsidyAmount = input.subsidyAmount,
            annualInflationPercent = input.annualInflationPercent,
            annualMaintenanceCost = input.annualMaintenanceCost,
            notes = input.notes,
            installedPeakPowerKwc = result.installedPeakPowerKwc,
            panelCount = result.panelCount,
            netSurfaceM2 = result.netPanelSurfaceM2,
            totalSurfaceM2 = result.totalSurfaceWithMarginM2,
            paybackFormatted = result.profitability.paybackFormatted,
            createdAt = if (input.id == 0L && !preserveTimestamps) now else input.createdAt,
            updatedAt = if (preserveTimestamps) input.updatedAt else now,
            cloudId = input.cloudId,
            ownerUserId = input.ownerUserId,
            lastSyncedAt = input.lastSyncedAt
        )

        val applianceEntities = input.appliances.map { item ->
            ApplianceEntity(
                projectId = input.id,
                itemId = item.id,
                name = item.name,
                powerWatts = item.powerWatts,
                hoursPerDay = item.hoursPerDay,
                quantity = item.quantity,
                voltageV = item.voltageV,
                isEssential = item.isEssential
            )
        }

        val systemConfigEntity = SystemConfigurationEntity(
            projectId = input.id,
            loadRegime = input.loadRegime.name,
            consumptionInputMode = input.consumptionInputMode.name,
            meterPhase = input.meterPhase.name,
            meterAmperageA = input.meterAmperageA,
            meterLoadFactorPercent = input.meterLoadFactorPercent,
            zoneId = input.zoneId,
            dailyHsp = input.dailyHsp,
            dailyGhiKwhM2 = input.dailyGhiKwhM2,
            optimalTiltDeg = input.optimalTiltDeg,
            monthlyHspCsv = input.monthlyHsp.joinToString(",") { String.format(Locale.US, "%.3f", it) },
            irradiationSource = input.irradiationSource.name,
            latitude = input.latitude,
            longitude = input.longitude,
            orientation = input.orientation.name,
            panelPowerWp = input.panelPowerWp,
            panelAreaM2 = input.panelAreaM2,
            spacingMarginPercent = input.spacingMarginPercent,
            customPr = input.customPr,
            autonomyDays = input.autonomyDays,
            batteryType = input.batteryType.name,
            systemVoltageV = input.systemVoltageV,
            batteryUnitVoltageV = input.batteryUnitVoltageV,
            batteryUnitCapacityAh = input.batteryUnitCapacityAh,
            peakLoadWatts = input.peakLoadWatts,
            pvToRegulatorDistanceM = input.pvToRegulatorDistanceM,
            pvToRegulatorCableMm2 = input.pvToRegulatorCableMm2,
            pvCableKind = input.pvCableKind.name,
            regToBatteryDistanceM = input.regToBatteryDistanceM,
            regToBatteryCableMm2 = input.regToBatteryCableMm2,
            regToBatteryCableKind = input.regToBatteryCableKind.name
        )

        return MappedProjectEntities(
            project = projectEntity,
            appliances = applianceEntities,
            systemConfig = systemConfigEntity
        )
    }

    fun toInput(details: SolarProjectWithDetails): SolarProjectInput {
        val project = details.project
        val cfg = details.systemConfig
        val appliances = details.appliances.map { app ->
            ApplianceItem(
                id = app.itemId,
                name = app.name,
                powerWatts = app.powerWatts,
                hoursPerDay = app.hoursPerDay,
                quantity = app.quantity,
                voltageV = app.voltageV,
                isEssential = app.isEssential
            )
        }

        return SolarProjectInput(
            id = project.id,
            name = project.name,
            clientLocationName = project.clientLocationName,
            mode = enumValueOrDefault(project.mode, InstallationMode.GRID_TIED),
            status = enumValueOrDefault(project.status, ProjectStatus.IN_PROGRESS),
            loadRegime = enumValueOrDefault(cfg?.loadRegime ?: "", LoadRegime.AC_230V),
            consumptionInputMode = enumValueOrDefault(cfg?.consumptionInputMode ?: "", ConsumptionInputMode.ANNUAL),
            annualConsumptionKwh = project.annualConsumptionKwh,
            appliances = appliances,
            meterPhase = enumValueOrDefault(cfg?.meterPhase ?: "", MeterPhase.MONO),
            meterAmperageA = cfg?.meterAmperageA ?: 30,
            meterLoadFactorPercent = cfg?.meterLoadFactorPercent ?: 12.0,
            zoneId = cfg?.zoneId ?: "fr_sud",
            dailyHsp = cfg?.dailyHsp ?: 4.85,
            dailyGhiKwhM2 = cfg?.dailyGhiKwhM2,
            optimalTiltDeg = cfg?.optimalTiltDeg,
            monthlyHsp = cfg?.monthlyHspCsv
                ?.split(",")
                ?.mapNotNull { it.trim().toDoubleOrNull() }
                ?.takeIf { it.size == 12 } ?: emptyList(),
            irradiationSource = enumValueOrDefault(cfg?.irradiationSource ?: "", IrradiationSource.PRESET),
            latitude = cfg?.latitude,
            longitude = cfg?.longitude,
            orientation = enumValueOrDefault(cfg?.orientation ?: "", OrientationPreset.SOUTH_30),
            panelPowerWp = cfg?.panelPowerWp ?: 450,
            panelAreaM2 = cfg?.panelAreaM2 ?: 2.05,
            spacingMarginPercent = cfg?.spacingMarginPercent ?: 15.0,
            customPr = cfg?.customPr,
            autonomyDays = cfg?.autonomyDays ?: 2,
            batteryType = enumValueOrDefault(cfg?.batteryType ?: "", BatteryType.LIFEPO4),
            systemVoltageV = cfg?.systemVoltageV ?: 48,
            batteryUnitVoltageV = cfg?.batteryUnitVoltageV ?: 12,
            batteryUnitCapacityAh = cfg?.batteryUnitCapacityAh ?: 150,
            peakLoadWatts = cfg?.peakLoadWatts ?: 3000,
            pvToRegulatorDistanceM = cfg?.pvToRegulatorDistanceM ?: 10.0,
            pvToRegulatorCableMm2 = cfg?.pvToRegulatorCableMm2 ?: 6.0,
            pvCableKind = enumValueOrDefault(cfg?.pvCableKind ?: "", CableKind.SOLAR_FLEX_H1Z2Z2),
            regToBatteryDistanceM = cfg?.regToBatteryDistanceM ?: 1.5,
            regToBatteryCableMm2 = cfg?.regToBatteryCableMm2 ?: 25.0,
            regToBatteryCableKind = enumValueOrDefault(cfg?.regToBatteryCableKind ?: "", CableKind.FLEXIBLE_CU),
            electricityRatePerKwh = project.electricityRatePerKwh,
            feedInTariffPerKwh = project.feedInTariffPerKwh,
            selfConsumptionPercent = project.selfConsumptionPercent,
            customInstallationCost = project.customInstallationCost,
            subsidyAmount = project.subsidyAmount,
            annualInflationPercent = project.annualInflationPercent,
            annualMaintenanceCost = project.annualMaintenanceCost,
            notes = project.notes,
            createdAt = project.createdAt,
            updatedAt = project.updatedAt,
            cloudId = project.cloudId,
            ownerUserId = project.ownerUserId,
            lastSyncedAt = project.lastSyncedAt
        )
    }

    fun toSummary(details: SolarProjectWithDetails): SolarProjectSummary {
        val entity = details.project
        val cfg = details.systemConfig
        return SolarProjectSummary(
            id = entity.id,
            name = entity.name,
            locationName = entity.clientLocationName,
            mode = enumValueOrDefault(entity.mode, InstallationMode.GRID_TIED),
            status = enumValueOrDefault(entity.status, ProjectStatus.IN_PROGRESS),
            annualConsumptionKwh = entity.annualConsumptionKwh,
            installedPeakPowerKwc = entity.installedPeakPowerKwc,
            panelCount = entity.panelCount,
            netSurfaceM2 = entity.netSurfaceM2,
            totalSurfaceM2 = entity.totalSurfaceM2,
            paybackFormatted = entity.paybackFormatted,
            updatedAt = entity.updatedAt,
            loadRegime = enumValueOrDefault(cfg?.loadRegime ?: "", LoadRegime.AC_230V),
            systemVoltageV = cfg?.systemVoltageV ?: 48,
            cloudId = entity.cloudId,
            isSynced = entity.lastSyncedAt > 0L && entity.updatedAt <= entity.lastSyncedAt
        )
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String, default: T): T {
        if (value.isBlank()) return default
        return runCatching { enumValueOf<T>(value) }.getOrDefault(default)
    }
}
