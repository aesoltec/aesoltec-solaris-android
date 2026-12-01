package com.example

import com.example.domain.engine.OfflineIrradiationEstimator
import com.example.domain.engine.SolarAdvisorEngine
import com.example.domain.engine.SolarSizingCalculator
import com.example.domain.model.ApplianceItem
import com.example.domain.model.ConsumptionInputMode
import com.example.domain.model.InstallationMode
import com.example.domain.model.LoadRegime
import com.example.domain.model.MeterPhase
import com.example.domain.model.SolarProjectInput
import kotlinx.coroutines.flow.first
import com.example.data.remote.applyToProject
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SolarSizingTest {

    @Test
    fun `grid tied sizing calculates valid panel count and surface`() {
        val input = SolarProjectInput(
            mode = InstallationMode.GRID_TIED,
            consumptionInputMode = ConsumptionInputMode.ANNUAL,
            annualConsumptionKwh = 4800.0,
            dailyHsp = 4.5,
            panelPowerWp = 450,
            panelAreaM2 = 2.05,
            spacingMarginPercent = 15.0
        )
        val result = SolarSizingCalculator.calculate(input)

        assertTrue(result.panelCount >= 6)
        assertEquals(result.panelCount * 2.05, result.netPanelSurfaceM2, 0.01)
        assertEquals(result.netPanelSurfaceM2 * 1.15, result.totalSurfaceWithMarginM2, 0.01)
        assertTrue(result.estimatedAnnualProductionKwh > 4000.0)
        assertTrue(result.profitability.annualNetSavings > 0.0)
        assertTrue(result.profitability.paybackYears in 1.0..20.0)
        assertEquals(26, result.profitability.yearlyComparison.size)
    }

    @Test
    fun `off grid sizing calculates battery unit count series parallel and ideal regulator`() {
        val input = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            loadRegime = LoadRegime.AC_230V,
            consumptionInputMode = ConsumptionInputMode.APPLIANCES,
            appliances = listOf(
                ApplianceItem("fridge", "Réfrigérateur", 100, 10.0, 2),
                ApplianceItem("led", "Éclairage", 60, 5.0, 2)
            ),
            dailyHsp = 4.2,
            autonomyDays = 3,
            batteryUnitVoltageV = 12,
            batteryUnitCapacityAh = 150,
            systemVoltageV = 24
        )
        val result = SolarSizingCalculator.calculate(input)

        assertEquals(2.6, result.dailyEnergyKwh, 0.01)
        assertEquals(24, result.resolvedSystemVoltageV)
        assertEquals(2, result.batterySeriesCount)
        assertTrue(result.batteryParallelCount >= 2)
        assertEquals(result.batterySeriesCount * result.batteryParallelCount, result.totalBatteryCount)
        assertTrue(result.idealRegulatorAmps >= 30)
        assertTrue(result.recommendedInverterVa >= 500)
        assertTrue(result.idealRegulatorLabel.contains("MPPT"))
        assertTrue(result.recommendedInverterLabel.contains("Convertisseur"))
    }

    @Test
    fun `dc and three phase regimes adjust bus voltage inverter and efficiency automatically`() {
        val dc12Input = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            loadRegime = LoadRegime.DC_12V,
            annualConsumptionKwh = 1200.0,
            peakLoadWatts = 600,
            batteryUnitVoltageV = 24 // Should automatically adjust down to <= 12V bus
        )
        val dc12Res = SolarSizingCalculator.calculate(dc12Input)
        assertEquals(12, dc12Res.resolvedSystemVoltageV)
        assertEquals(0, dc12Res.recommendedInverterVa)
        assertTrue(dc12Res.recommendedInverterLabel.contains("Aucun onduleur requis"))
        assertEquals(50.0, dc12Res.estimatedLoadCurrentA, 0.1)
        assertTrue(dc12Res.performanceRatio > 0.72)

        val triInput = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            loadRegime = LoadRegime.AC_400V_TRI,
            annualConsumptionKwh = 6000.0,
            peakLoadWatts = 4000,
            systemVoltageV = 12 // Should automatically upgrade to 48V for 3-phase
        )
        val triRes = SolarSizingCalculator.calculate(triInput)
        assertEquals(48, triRes.resolvedSystemVoltageV)
        assertTrue(triRes.recommendedInverterVa >= 3000)
        assertTrue(triRes.recommendedInverterLabel.contains("Triphasé"))
    }

    @Test
    fun `meter mode calculates subscribed kva and daily consumption for mono and triphase`() {
        val monoInput = SolarProjectInput(
            mode = InstallationMode.GRID_TIED,
            loadRegime = LoadRegime.AC_230V,
            consumptionInputMode = ConsumptionInputMode.METER,
            meterPhase = MeterPhase.MONO,
            meterAmperageA = 30,
            meterLoadFactorPercent = 10.0
        )
        val triInput = monoInput.copy(
            loadRegime = LoadRegime.AC_400V_TRI,
            meterPhase = MeterPhase.TRIPHASE,
            meterAmperageA = 30
        )

        val monoRes = SolarSizingCalculator.calculate(monoInput)
        val triRes = SolarSizingCalculator.calculate(triInput)

        assertEquals(6.9, monoRes.meterSubscribedKva, 0.05)
        assertTrue(triRes.meterSubscribedKva > 20.0)
        assertTrue(triRes.dailyEnergyKwh > monoRes.dailyEnergyKwh * 2.5)
        assertTrue(triRes.recommendedInverterLabel.contains("Triphasé"))
    }

    @Test
    fun `offline irradiation estimator gives realistic values for Marseille and Dakar`() {
        val marseille = OfflineIrradiationEstimator.estimateFromCoordinates(43.30, 5.37)
        val dakar = OfflineIrradiationEstimator.estimateFromCoordinates(14.72, -17.47)

        assertTrue(marseille.dailyAverageHsp in 3.5..6.0)
        assertTrue(dakar.dailyAverageHsp in 4.5..7.0)
        assertTrue(dakar.dailyAverageHsp > marseille.dailyAverageHsp)
        assertEquals(12, marseille.monthlyHsp.size)
    }

    @Test
    fun `wiring spec computes valid pv strings cable sections and protections`() {
        val input = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            loadRegime = LoadRegime.DC_24V,
            annualConsumptionKwh = 3200.0,
            peakLoadWatts = 1800,
            batteryUnitVoltageV = 12,
            batteryUnitCapacityAh = 200,
            systemVoltageV = 24
        )
        val result = SolarSizingCalculator.calculate(input)
        val wiring = result.wiringSpec

        assertEquals(result.panelCount, wiring.pvStrings.sum())
        assertTrue(wiring.pvStrings.size == wiring.pvParallelCount)
        assertTrue(wiring.pvStringVocColdV > wiring.pvStringVocV)
        assertTrue(wiring.pvCableSectionMm2 >= 4)
        assertTrue(wiring.batteryCableSectionMm2 >= 10)
        assertTrue(wiring.batteryFuseAmps >= 32)
        assertTrue(wiring.acBreakerAmps >= 10)
        assertTrue(wiring.earthCableSectionMm2 >= 6)
    }

    @Test
    fun `advisor engine produces contextual advice and dc cable section recommendation`() {
        val input = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            loadRegime = LoadRegime.DC_12V,
            annualConsumptionKwh = 2400.0,
            peakLoadWatts = 900
        )
        val result = SolarSizingCalculator.calculate(input)
        val advice = SolarAdvisorEngine.analyzeProject(input, result)

        assertTrue(advice.isNotEmpty())
        assertTrue(advice.any { it.id == "high_curr_12v" })
        assertTrue(SolarAdvisorEngine.staticModules.size >= 4)

        val section12V = SolarAdvisorEngine.computeRecommendedDcCableMm2(
            currentAmps = 40.0,
            oneWayLengthMeters = 10.0,
            voltageV = 12
        )
        val section48V = SolarAdvisorEngine.computeRecommendedDcCableMm2(
            currentAmps = 40.0,
            oneWayLengthMeters = 10.0,
            voltageV = 48
        )
        assertTrue(section12V > section48V)
    }

    @Test
    fun `appliance item with voltage computes current daily kwh and supports update or removal`() {
        val pump = ApplianceItem(
            id = "p1",
            name = "Pompe Solaire",
            powerWatts = 480,
            hoursPerDay = 2.5,
            quantity = 2,
            voltageV = 24
        )
        assertEquals(960, pump.totalPowerWatts)
        assertEquals(40.0, pump.estimatedCurrentA, 0.01)
        assertEquals(2.4, pump.dailyKwh, 0.001)

        val updatedPump = pump.copy(quantity = 1, hoursPerDay = 5.0, voltageV = 48)
        assertEquals(480, updatedPump.totalPowerWatts)
        assertEquals(10.0, updatedPump.estimatedCurrentA, 0.01)
        assertEquals(2.4, updatedPump.dailyKwh, 0.001)
    }

    @Test
    fun `advisor engine flags undersized panels, tiny batteries, long reg-bat distance and rigid cables`() {
        val badInput = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            annualConsumptionKwh = 14000.0, // ~10 kWc needed
            panelPowerWp = 50,
            panelAreaM2 = 0.35,
            autonomyDays = 3,
            batteryUnitVoltageV = 12,
            batteryUnitCapacityAh = 7, // 12V 7Ah for large bank!
            systemVoltageV = 48,
            pvToRegulatorDistanceM = 15.0,
            pvToRegulatorCableMm2 = 2.5,
            pvCableKind = com.example.domain.model.CableKind.RIGID_CU,
            regToBatteryDistanceM = 20.0,
            regToBatteryCableMm2 = 1.5,
            regToBatteryCableKind = com.example.domain.model.CableKind.RIGID_CU
        )
        val result = SolarSizingCalculator.calculate(badInput)
        val warnings = SolarAdvisorEngine.analyzeProject(badInput, result)
        val warningIds = warnings.map { it.id }.toSet()

        assertTrue(warningIds.contains("bad_panel_power_choice"))
        assertTrue(warningIds.contains("bad_battery_unit_choice"))
        assertTrue(warningIds.contains("bad_reg_bat_distance"))
        assertTrue(warningIds.contains("bad_reg_bat_cable"))
        assertTrue(warningIds.contains("bad_pv_cable"))
    }

    @Test
    fun `normative engine accepts compliant 2_5mm2 flexible solar cable on small system without false positives`() {
        val smallCompliantInput = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            loadRegime = LoadRegime.DC_12V,
            consumptionInputMode = ConsumptionInputMode.APPLIANCES,
            appliances = listOf(
                ApplianceItem("led", "Éclairage LED", 20, 4.0, 2, 12)
            ),
            dailyHsp = 4.5,
            autonomyDays = 2,
            panelPowerWp = 100,
            panelAreaM2 = 0.65,
            batteryUnitVoltageV = 12,
            batteryUnitCapacityAh = 100,
            systemVoltageV = 12,
            pvToRegulatorDistanceM = 3.0,
            pvToRegulatorCableMm2 = 2.5,
            pvCableKind = com.example.domain.model.CableKind.SOLAR_FLEX_H1Z2Z2,
            regToBatteryDistanceM = 1.0,
            regToBatteryCableMm2 = 4.0,
            regToBatteryCableKind = com.example.domain.model.CableKind.FLEXIBLE_CU
        )
        val result = SolarSizingCalculator.calculate(smallCompliantInput)
        val warnings = SolarAdvisorEngine.analyzeProject(smallCompliantInput, result)
        val warningIds = warnings.map { it.id }.toSet()

        assertTrue(!warningIds.contains("bad_pv_cable"))
        assertTrue(!warningIds.contains("bad_reg_bat_cable"))
        assertTrue(!warningIds.contains("bad_reg_bat_distance"))
        assertTrue(!warningIds.contains("bad_panel_power_choice"))
        assertTrue(!warningIds.contains("bad_battery_unit_choice"))

        // Same 4.0mm2 flexible cable over a longer 2.0m run exceeds 1.5% at 12V 15A
        val longerRunInput = smallCompliantInput.copy(regToBatteryDistanceM = 2.0)
        val longerWarnings = SolarAdvisorEngine.analyzeProject(longerRunInput, result).map { it.id }.toSet()
        assertTrue(longerWarnings.contains("bad_reg_bat_cable"))
    }

    @Test
    fun `advisor engine flags Peukert C5 discharge overload on Lead Gel battery bank`() {
        val highCrateLeadInput = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            loadRegime = LoadRegime.AC_230V,
            consumptionInputMode = ConsumptionInputMode.ANNUAL,
            annualConsumptionKwh = 1200.0,
            peakLoadWatts = 2400,
            autonomyDays = 1,
            batteryType = com.example.domain.model.BatteryType.LEAD_GEL,
            batteryUnitVoltageV = 12,
            batteryUnitCapacityAh = 100,
            systemVoltageV = 24
        )
        val result = SolarSizingCalculator.calculate(highCrateLeadInput)
        val warnings = SolarAdvisorEngine.analyzeProject(highCrateLeadInput, result)
        assertTrue(warnings.any { it.id == "battery_crate_lead" })
    }

    @Test
    fun `relational room mapper round-trips project appliances and system configuration`() {
        val input = SolarProjectInput(
            id = 42L,
            name = "Atelier Solaire",
            clientLocationName = "Toulouse",
            mode = InstallationMode.OFF_GRID,
            loadRegime = LoadRegime.DC_24V,
            consumptionInputMode = ConsumptionInputMode.APPLIANCES,
            appliances = listOf(
                ApplianceItem("a1", "Pompe", 360, 3.0, 2, 24),
                ApplianceItem("a2", "Éclairage", 40, 6.0, 4, 24)
            ),
            panelPowerWp = 450,
            batteryUnitVoltageV = 12,
            batteryUnitCapacityAh = 200,
            systemVoltageV = 24,
            pvToRegulatorDistanceM = 12.0,
            pvToRegulatorCableMm2 = 6.0,
            regToBatteryDistanceM = 1.5,
            regToBatteryCableMm2 = 25.0,
            createdAt = 1700000000000L,
            updatedAt = 1700000500000L,
            cloudId = "cloud-uuid-42",
            ownerUserId = "uid_alice_123",
            lastSyncedAt = 1700000500000L
        )
        val result = SolarSizingCalculator.calculate(input)
        val mapped = com.example.data.local.SolarProjectMapper.toEntities(input, result, preserveTimestamps = true)
        val details = com.example.data.local.SolarProjectWithDetails(
            project = mapped.project,
            appliances = mapped.appliances,
            systemConfig = mapped.systemConfig
        )
        val restored = com.example.data.local.SolarProjectMapper.toInput(details)
        val summary = com.example.data.local.SolarProjectMapper.toSummary(details)

        assertEquals(input.id, restored.id)
        assertEquals(input.name, restored.name)
        assertEquals(input.loadRegime, restored.loadRegime)
        assertEquals(input.systemVoltageV, restored.systemVoltageV)
        assertEquals(2, restored.appliances.size)
        assertEquals(24, restored.appliances[0].voltageV)
        assertEquals(12.0, restored.pvToRegulatorDistanceM, 0.01)
        assertEquals(25.0, restored.regToBatteryCableMm2, 0.01)
        assertEquals("cloud-uuid-42", restored.cloudId)
        assertEquals("uid_alice_123", restored.ownerUserId)
        assertEquals(1700000500000L, restored.updatedAt)
        assertEquals(true, summary.isSynced)
    }

    @Test
    fun `itext pdf exporter generates valid pdf directly from room project details`() = kotlinx.coroutines.runBlocking {
        val input = SolarProjectInput(
            id = 99L,
            name = "Clinique Solaire Finalisée",
            clientLocationName = "Lyon",
            mode = InstallationMode.OFF_GRID,
            status = com.example.domain.model.ProjectStatus.COMPLETED,
            loadRegime = LoadRegime.AC_230V,
            consumptionInputMode = ConsumptionInputMode.APPLIANCES,
            appliances = listOf(
                ApplianceItem("frigo", "Réfrigérateur vaccins", 120, 12.0, 2, 24),
                ApplianceItem("light", "Éclairage LED", 45, 6.0, 4, 230)
            ),
            panelPowerWp = 450,
            batteryUnitVoltageV = 12,
            batteryUnitCapacityAh = 200,
            systemVoltageV = 48
        )
        val result = SolarSizingCalculator.calculate(input)
        val mapped = com.example.data.local.SolarProjectMapper.toEntities(input, result)
        val details = com.example.data.local.SolarProjectWithDetails(
            project = mapped.project,
            appliances = mapped.appliances,
            systemConfig = mapped.systemConfig
        )

        val baos = java.io.ByteArrayOutputStream()
        val exportResult = com.example.export.SolarPdfExporter.writeRoomDetailsToStream(details, result, baos)
        assertTrue(exportResult.isSuccess)

        val bytes = baos.toByteArray()
        assertTrue(bytes.size > 1024)
        val header = String(bytes.copyOfRange(0, 5), Charsets.US_ASCII)
        assertEquals("%PDF-", header)
    }

    @Test
    fun `autonomy simulator scales batteries for sunless days and computes exact autonomy from battery slider`() {
        val input = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            loadRegime = LoadRegime.AC_230V,
            consumptionInputMode = ConsumptionInputMode.ANNUAL,
            annualConsumptionKwh = 3650.0, // 10 kWh/jour
            autonomyDays = 2,
            batteryType = com.example.domain.model.BatteryType.LIFEPO4,
            batteryUnitVoltageV = 12,
            batteryUnitCapacityAh = 200,
            systemVoltageV = 48
        )
        val result = SolarSizingCalculator.calculate(input)

        val sim2Days = SolarSizingCalculator.simulateAutonomy(input, result, simulatedDaysWithoutSun = 2)
        val sim5Days = SolarSizingCalculator.simulateAutonomy(input, result, simulatedDaysWithoutSun = 5)

        assertEquals(4, sim2Days.requiredSeriesCount)
        assertTrue(sim5Days.requiredBatteryCount > sim2Days.requiredBatteryCount)
        assertTrue(sim5Days.exactAutonomyDays >= 4.9)
        assertTrue(sim5Days.exactAutonomyHours >= 117.0)
        assertTrue(sim5Days.dayByDayReserve.size >= 6) // J0..J5 or higher
        assertEquals(0, sim5Days.dayByDayReserve.first().day)
        assertTrue(sim5Days.dayByDayReserve.last().day >= 5)

        // Direct battery slider override to 12 units (3 branches of 48V 200Ah = 28.8 kWh total, 24.48 kWh usable)
        val simOverride = SolarSizingCalculator.simulateAutonomy(
            input = input,
            result = result,
            simulatedDaysWithoutSun = 2,
            simulatedBatteryCountOverride = 12
        )
        assertEquals(12, simOverride.requiredBatteryCount)
        assertEquals(3, simOverride.requiredParallelCount)
        assertEquals(2.448, simOverride.exactAutonomyDays, 0.05)
    }

    @Test
    fun `offline irradiation estimator computes distinct GHI and tilted HSP from GPS coordinates`() {
        val paris = OfflineIrradiationEstimator.estimateFromCoordinates(48.86, 2.35)
        assertEquals(12, paris.monthlyGhi.size)
        assertTrue(paris.dailyAverageGhi in 2.5..4.5)
        assertTrue(paris.dailyAverageHsp > paris.dailyAverageGhi)
        assertTrue(paris.optimalTiltDeg in 30..45)
    }

    @Test
    fun `offline saves and deletes queue locally and flush to cloud upon reconnection`() = kotlinx.coroutines.runBlocking {
        val dao = InMemorySolarProjectDao()
        val cloud = FakeCloudSyncDataSource()
        var isOnline = false
        val repo = com.example.data.repository.SolarRepository(
            dao = dao,
            irradiationService = null,
            firestoreRepository = cloud,
            networkMonitor = null,
            onlineOverrideForTest = { isOnline }
        )

        val uid = "user_offline_test"
        // Pre-populate a synced project while online
        isOnline = true
        val syncedId = repo.saveProject(
            SolarProjectInput(name = "Projet Déjà Synchro", clientLocationName = "Nice"),
            userId = uid,
            allowCloudSync = true
        )
        assertEquals(1, cloud.docs.size)
        assertEquals(0, repo.observePendingSyncCount(uid).first())

        // Go offline -> create new project, update status, delete existing synced project
        isOnline = false
        val offlineNewId = repo.saveProject(
            SolarProjectInput(name = "Chalet Créé Hors-Ligne", clientLocationName = "Gap"),
            userId = uid,
            allowCloudSync = true
        )
        repo.updateStatus(offlineNewId, com.example.domain.model.ProjectStatus.COMPLETED, userId = uid, allowCloudSync = true)
        repo.deleteProject(syncedId, userId = uid, allowCloudSync = true)

        // Cloud must NOT have been touched while offline
        assertEquals(1, cloud.docs.size)
        // Pending count = 1 offline created/edited project + 1 pending delete = 2
        assertEquals(2, repo.observePendingSyncCount(uid).first())

        // Reconnect -> pushPendingChangesAndFlushDeletes flushes both!
        isOnline = true
        val pushRes = repo.pushPendingChangesAndFlushDeletes(uid)
        assertTrue(pushRes.isSuccess)
        assertEquals(2, pushRes.getOrNull())
        assertEquals(0, repo.observePendingSyncCount(uid).first())

        val offlineProjCloudId = dao.getProjectWithDetailsById(offlineNewId)!!.project.cloudId
        assertTrue(cloud.docs.containsKey(offlineProjCloudId))
        assertEquals(1, cloud.docs.size)
        assertEquals(com.example.domain.model.ProjectStatus.COMPLETED, cloud.docs[offlineProjCloudId]!!.input.status)
    }

    @Test
    fun `bidirectional reconciliation merges newer remote edits preserves newer offline edits and cleans remote deletes`() = kotlinx.coroutines.runBlocking {
        val dao = InMemorySolarProjectDao()
        val cloud = FakeCloudSyncDataSource()
        var isOnline = true
        val repo = com.example.data.repository.SolarRepository(
            dao = dao,
            irradiationService = null,
            firestoreRepository = cloud,
            networkMonitor = null,
            onlineOverrideForTest = { isOnline }
        )

        val uid = "user_merge_test"
        val baseTime = 1_700_000_000_000L

        // 1. Local project synced earlier, then edited OFFLINE more recently than remote
        val idLocalNewer = dao.saveProjectWithDetails(
            com.example.data.local.SolarProjectMapper.toEntities(
                SolarProjectInput(
                    name = "Local Plus Récent",
                    clientLocationName = "Bordeaux",
                    cloudId = "cloud_local_wins",
                    ownerUserId = uid,
                    createdAt = baseTime,
                    updatedAt = baseTime + 20_000L,
                    lastSyncedAt = baseTime + 5_000L
                ),
                SolarSizingCalculator.calculate(SolarProjectInput()),
                preserveTimestamps = true
            ).let { it.project },
            emptyList(),
            com.example.data.local.SolarProjectMapper.toEntities(
                SolarProjectInput(),
                SolarSizingCalculator.calculate(SolarProjectInput())
            ).systemConfig
        )

        // 2. Local project synced earlier, remote is newer
        val idRemoteNewer = dao.saveProjectWithDetails(
            com.example.data.local.SolarProjectMapper.toEntities(
                SolarProjectInput(
                    name = "Ancien Nom Local",
                    clientLocationName = "Nantes",
                    cloudId = "cloud_remote_wins",
                    ownerUserId = uid,
                    createdAt = baseTime,
                    updatedAt = baseTime + 1_000L,
                    lastSyncedAt = baseTime + 1_000L
                ),
                SolarSizingCalculator.calculate(SolarProjectInput()),
                preserveTimestamps = true
            ).project,
            emptyList(),
            com.example.data.local.SolarProjectMapper.toEntities(
                SolarProjectInput(),
                SolarSizingCalculator.calculate(SolarProjectInput())
            ).systemConfig
        )

        // 3. Local project deleted on another device (synced before, absent in server snapshot)
        val idDeletedRemotely = dao.saveProjectWithDetails(
            com.example.data.local.SolarProjectMapper.toEntities(
                SolarProjectInput(
                    name = "Supprimé Sur Autre Appareil",
                    cloudId = "cloud_deleted_other_device",
                    ownerUserId = uid,
                    createdAt = baseTime,
                    updatedAt = baseTime + 1_000L,
                    lastSyncedAt = baseTime + 1_000L
                ),
                SolarSizingCalculator.calculate(SolarProjectInput()),
                preserveTimestamps = true
            ).project,
            emptyList(),
            com.example.data.local.SolarProjectMapper.toEntities(
                SolarProjectInput(),
                SolarSizingCalculator.calculate(SolarProjectInput())
            ).systemConfig
        )

        // 4. Newly created offline project (never synced yet -> must survive remote snapshot!)
        val idNewOffline = dao.saveProjectWithDetails(
            com.example.data.local.SolarProjectMapper.toEntities(
                SolarProjectInput(
                    name = "Nouveau Hors-Ligne Jamais Synchro",
                    cloudId = "cloud_never_synced",
                    ownerUserId = uid,
                    createdAt = baseTime,
                    updatedAt = baseTime + 5_000L,
                    lastSyncedAt = 0L
                ),
                SolarSizingCalculator.calculate(SolarProjectInput()),
                preserveTimestamps = true
            ).project,
            emptyList(),
            com.example.data.local.SolarProjectMapper.toEntities(
                SolarProjectInput(),
                SolarSizingCalculator.calculate(SolarProjectInput())
            ).systemConfig
        )

        val snapshot = com.example.data.remote.RemoteProjectsSnapshot(
            projects = listOf(
                com.example.data.remote.RemoteSolarProject(
                    cloudId = "cloud_local_wins",
                    userId = uid,
                    input = SolarProjectInput(
                        name = "Ancien Cloud Écrasable",
                        clientLocationName = "Bordeaux",
                        cloudId = "cloud_local_wins",
                        ownerUserId = uid,
                        updatedAt = baseTime + 2_000L
                    ),
                    serverUpdatedAtMs = baseTime + 2_000L
                ),
                com.example.data.remote.RemoteSolarProject(
                    cloudId = "cloud_remote_wins",
                    userId = uid,
                    input = SolarProjectInput(
                        name = "Nouveau Nom Cloud",
                        clientLocationName = "Nantes",
                        cloudId = "cloud_remote_wins",
                        ownerUserId = uid,
                        updatedAt = baseTime + 30_000L
                    ),
                    serverUpdatedAtMs = baseTime + 30_000L
                ),
                com.example.data.remote.RemoteSolarProject(
                    cloudId = "cloud_brand_new_remote",
                    userId = uid,
                    input = SolarProjectInput(
                        name = "Créé Sur Autre Téléphone",
                        clientLocationName = "Lyon",
                        cloudId = "cloud_brand_new_remote",
                        ownerUserId = uid,
                        updatedAt = baseTime + 15_000L
                    ),
                    serverUpdatedAtMs = baseTime + 15_000L
                )
            ),
            isFromCache = false
        )

        repo.reconcileRemoteSnapshot(uid, snapshot)

        // Local newer edit stayed intact AND got pushed to cloud
        assertEquals("Local Plus Récent", dao.getProjectWithDetailsById(idLocalNewer)!!.project.name)
        assertEquals("Local Plus Récent", cloud.docs["cloud_local_wins"]!!.input.name)

        // Remote newer edit updated local Room preserving same local ID
        assertEquals("Nouveau Nom Cloud", dao.getProjectWithDetailsById(idRemoteNewer)!!.project.name)

        // Remotely deleted synced project was removed locally
        assertEquals(null, dao.getProjectWithDetailsById(idDeletedRemotely))

        // Never-synced offline project was preserved
        assertEquals("Nouveau Hors-Ligne Jamais Synchro", dao.getProjectWithDetailsById(idNewOffline)!!.project.name)

        // Brand-new remote project was inserted locally
        val imported = dao.getProjectByCloudId("cloud_brand_new_remote", uid)
        assertTrue(imported != null && imported.project.name == "Créé Sur Autre Téléphone")
    }

    @Test
    fun `unit converter handles metric imperial conversions and thermal derating kt accurately`() {
        assertEquals(32.81, com.example.domain.model.UnitConverter.metersToFeet(10.0), 0.05)
        assertEquals(10.0, com.example.domain.model.UnitConverter.feetToMeters(32.8084), 0.01)
        assertEquals(140, com.example.domain.model.UnitConverter.celsiusToFahrenheitInt(60))
        assertEquals(-10.0, com.example.domain.model.UnitConverter.fahrenheitToCelsius(14.0), 0.01)

        assertEquals(1.00, com.example.domain.model.UnitConverter.rooftopDeratingKt(30), 0.001)
        assertEquals(0.91, com.example.domain.model.UnitConverter.rooftopDeratingKt(40), 0.001)
        assertEquals(0.82, com.example.domain.model.UnitConverter.rooftopDeratingKt(50), 0.001)
        assertEquals(0.71, com.example.domain.model.UnitConverter.rooftopDeratingKt(60), 0.001)
        assertEquals(0.58, com.example.domain.model.UnitConverter.rooftopDeratingKt(70), 0.001)

        val formattedImperialLen = com.example.domain.model.UnitConverter.formatLength(
            10.0,
            com.example.domain.model.MeasurementUnitSystem.IMPERIAL,
            1
        )
        assertTrue(formattedImperialLen.endsWith("ft") && formattedImperialLen.contains("32"))
        assertEquals(
            "140°F",
            com.example.domain.model.UnitConverter.formatTemperature(
                60,
                com.example.domain.model.MeasurementUnitSystem.IMPERIAL
            )
        )
    }

    @Test
    fun `advisor engine applies rooftop temperature derating and renders imperial units when selected`() {
        val input = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            annualConsumptionKwh = 3200.0,
            pvToRegulatorDistanceM = 15.0,
            pvToRegulatorCableMm2 = 4.0,
            regToBatteryDistanceM = 8.0,
            regToBatteryCableMm2 = 6.0,
            systemVoltageV = 24
        )
        val result = SolarSizingCalculator.calculate(input)

        val pvAt40C = SolarAdvisorEngine.evaluatePvCable(input, result, rooftopAmbientTempC = 40)
        val pvAt70C = SolarAdvisorEngine.evaluatePvCable(input, result, rooftopAmbientTempC = 70)
        assertTrue(pvAt40C.effectiveIzA > pvAt70C.effectiveIzA)

        val imperialAdvice = SolarAdvisorEngine.analyzeProject(
            input = input,
            result = result,
            unitSystem = com.example.domain.model.MeasurementUnitSystem.IMPERIAL,
            rooftopAmbientTempC = 70
        )
        val combinedText = imperialAdvice.joinToString(" ") { "${it.title} ${it.body}" }
        assertTrue(combinedText.contains("ft"))
        assertTrue(combinedText.contains("°F"))
    }

    @Test
    fun `annual financial savings compare solar installation accurately against classic grid consumption`() {
        val gridTiedInput = SolarProjectInput(
            mode = InstallationMode.GRID_TIED,
            consumptionInputMode = ConsumptionInputMode.ANNUAL,
            annualConsumptionKwh = 4000.0,
            dailyHsp = 4.5,
            electricityRatePerKwh = 0.25,
            feedInTariffPerKwh = 0.12,
            selfConsumptionPercent = 70.0,
            annualMaintenanceCost = 50.0
        )
        val gridResult = SolarSizingCalculator.calculate(gridTiedInput, classicGridSubscriptionAnnual = 160.0)
        val gridRoi = gridResult.profitability

        // Classic grid bill = 4000 * 0.25 + 160 = 1160 €/an
        assertEquals(1000.0, gridRoi.classicGridEnergyCostEur, 0.1)
        assertEquals(160.0, gridRoi.classicGridSubscriptionEur, 0.1)
        assertEquals(1160.0, gridRoi.annualBillBeforeSolar, 0.1)
        assertEquals(0.0, gridRoi.gridAvoidedSubscriptionEur, 0.1)
        assertTrue(gridRoi.annualNetSavings > 400.0)
        assertEquals(gridRoi.annualNetSavings / 12.0, gridRoi.monthlyNetSavings, 0.01)
        assertTrue(gridRoi.billReductionPercent in 35.0..100.0)
        assertTrue(gridRoi.savings10Years > gridRoi.savings5Years)

        val offGridInput = gridTiedInput.copy(mode = InstallationMode.OFF_GRID)
        val offGridResult = SolarSizingCalculator.calculate(offGridInput, classicGridSubscriptionAnnual = 160.0)
        val offRoi = offGridResult.profitability

        // Off-grid eliminates both classic grid kWh bill AND annual subscription, leaving only maintenance
        assertEquals(160.0, offRoi.gridAvoidedSubscriptionEur, 0.1)
        assertEquals(50.0, offRoi.annualBillAfterSolar, 0.1)
        assertEquals(1110.0, offRoi.annualNetSavings, 0.1)
        assertEquals(1110.0 / 12.0, offRoi.monthlyNetSavings, 0.01)
    }

    @Test
    fun `csv exporter builds utf8 bom spreadsheet with escaped fields, 12 monthly rows, 25y roi and appliances`() {
        val input = SolarProjectInput(
            name = "Ferme \"Soleil\", Sud",
            clientLocationName = "Aix, Provence",
            mode = InstallationMode.OFF_GRID,
            loadRegime = LoadRegime.AC_230V,
            consumptionInputMode = ConsumptionInputMode.APPLIANCES,
            appliances = listOf(
                ApplianceItem("p1", "Pompe \"Haute Pression\", 230V", 750, 2.0, 1, 230),
                ApplianceItem("f1", "Frigo A++", 100, 10.0, 1, 230)
            ),
            autonomyDays = 3,
            pvToRegulatorDistanceM = 12.0,
            regToBatteryDistanceM = 2.0,
            notes = "Toiture inclinée, accès facile"
        )
        val settings = com.example.data.local.AppSettings(
            unitSystem = com.example.domain.model.MeasurementUnitSystem.IMPERIAL,
            rooftopAmbientTempC = 60,
            defaultGridSubscriptionAnnual = 160.0
        )
        val result = SolarSizingCalculator.calculate(input, settings.defaultGridSubscriptionAnnual)
        val csv = com.example.export.SolarCsvExporter.buildCsvString(input, result, settings)

        // UTF-8 BOM + proper RFC 4180 quote escaping
        assertTrue(csv.startsWith("\uFEFFSECTION,PARAMETRE,VALEUR,UNITE,COMMENTAIRE"))
        assertTrue(csv.contains("\"Ferme \"\"Soleil\"\", Sud\""))
        assertTrue(csv.contains("\"Pompe \"\"Haute Pression\"\", 230V\""))
        // All major analytical sections present
        assertTrue(csv.contains("DIMENSIONNEMENT_PV,"))
        assertTrue(csv.contains("CABLAGE_ET_STOCKAGE,"))
        assertTrue(csv.contains("RENTABILITE_ROI,"))
        assertTrue(csv.contains("BILAN_MENSUEL,"))
        assertTrue(csv.contains("PROJECTION_25_ANS,"))
        assertTrue(csv.contains("EQUIPEMENTS,"))
        // Imperial units applied
        assertTrue(csv.contains(",ft,"))
        assertTrue(csv.contains(",°F,"))

        val lines = csv.lines()
        val monthlyDataLines = lines.count { it.startsWith("BILAN_MENSUEL,") && !it.startsWith("BILAN_MENSUEL,Mois,") }
        val projectionLines = lines.count { it.startsWith("PROJECTION_25_ANS,") && !it.startsWith("PROJECTION_25_ANS,Annee,") }
        assertEquals(12, monthlyDataLines)
        assertEquals(26, projectionLines)
    }

    @Test
    fun `project version history records snapshots on save and restores previous version with pre-restore backup`() = kotlinx.coroutines.runBlocking {
        val dao = InMemorySolarProjectDao()
        val cloud = FakeCloudSyncDataSource()
        val repo = com.example.data.repository.SolarRepository(
            dao = dao,
            irradiationService = null,
            firestoreRepository = cloud,
            networkMonitor = null,
            onlineOverrideForTest = { true }
        )
        val uid = "user_history_test"

        // Save v1 (3 kW-scale off-grid with 2 days autonomy)
        val id = repo.saveProject(
            SolarProjectInput(
                name = "Chalet V1",
                mode = InstallationMode.OFF_GRID,
                annualConsumptionKwh = 2400.0,
                autonomyDays = 2
            ),
            userId = uid,
            allowCloudSync = true
        )
        val savedV1 = repo.getProjectInput(id)!!
        val cloudId = savedV1.cloudId
        assertTrue(cloudId.isNotBlank())

        // Update & save v2 (renamed, 5 days autonomy, higher consumption)
        Thread.sleep(5)
        repo.saveProject(
            savedV1.copy(
                name = "Chalet V2 Modifié",
                annualConsumptionKwh = 4800.0,
                autonomyDays = 5
            ),
            userId = uid,
            allowCloudSync = true
        )

        val versionsBeforeRestore = repo.getProjectVersions(uid, cloudId).getOrThrow()
        assertEquals(2, versionsBeforeRestore.size)
        val v1Snapshot = versionsBeforeRestore.first { it.input.name == "Chalet V1" }

        // Restore v1 -> should create PRE_RESTORE of v2 and RESTORE of v1, updating Room & Firestore
        Thread.sleep(5)
        val restoreRes = repo.restoreProjectVersion(
            localProjectId = id,
            version = v1Snapshot,
            userId = uid,
            allowCloudSync = true
        )
        assertTrue(restoreRes.isSuccess)
        val restoredInput = repo.getProjectInput(restoreRes.getOrThrow())!!
        assertEquals("Chalet V1", restoredInput.name)
        assertEquals(2, restoredInput.autonomyDays)
        assertEquals(2400.0, restoredInput.annualConsumptionKwh, 0.1)

        val versionsAfterRestore = repo.getProjectVersions(uid, cloudId).getOrThrow()
        assertEquals(4, versionsAfterRestore.size)
        assertTrue(versionsAfterRestore.any { it.snapshotReason == com.example.data.remote.ProjectVersionReason.PRE_RESTORE })
        assertTrue(versionsAfterRestore.any { it.snapshotReason == com.example.data.remote.ProjectVersionReason.RESTORE })
    }

    private class FakeCloudSyncDataSource : com.example.data.remote.CloudProjectSyncDataSource {
        val docs = linkedMapOf<String, com.example.data.remote.RemoteSolarProject>()

        override fun observeProjects(userId: String): kotlinx.coroutines.flow.Flow<com.example.data.remote.RemoteProjectsSnapshot> {
            return kotlinx.coroutines.flow.flowOf(
                com.example.data.remote.RemoteProjectsSnapshot(
                    projects = docs.values.filter { it.userId == userId },
                    isFromCache = false
                )
            )
        }

        override suspend fun upsertProject(
            userId: String,
            cloudId: String,
            input: SolarProjectInput
        ): Result<Unit> {
            docs[cloudId] = com.example.data.remote.RemoteSolarProject(
                cloudId = cloudId,
                userId = userId,
                input = input.copy(cloudId = cloudId, ownerUserId = userId),
                serverUpdatedAtMs = input.updatedAt
            )
            return Result.success(Unit)
        }

        override suspend fun updateProjectStatus(
            userId: String,
            cloudId: String,
            status: com.example.domain.model.ProjectStatus,
            clientUpdatedAtMs: Long
        ): Result<Unit> {
            val existing = docs[cloudId] ?: return Result.failure(IllegalStateException("Not found"))
            docs[cloudId] = existing.copy(
                input = existing.input.copy(status = status, updatedAt = clientUpdatedAtMs),
                serverUpdatedAtMs = clientUpdatedAtMs
            )
            return Result.success(Unit)
        }

        override suspend fun deleteProject(userId: String, cloudId: String): Result<Unit> {
            docs.remove(cloudId)
            return Result.success(Unit)
        }

        val versions = linkedMapOf<String, MutableList<com.example.data.remote.SolarProjectVersion>>()

        override fun observeProjectVersions(
            userId: String,
            cloudId: String,
            limit: Int
        ): kotlinx.coroutines.flow.Flow<List<com.example.data.remote.SolarProjectVersion>> {
            return kotlinx.coroutines.flow.flowOf(
                versions[cloudId].orEmpty().sortedByDescending { it.createdAtMs }.take(limit)
            )
        }

        override suspend fun listProjectVersions(
            userId: String,
            cloudId: String,
            limit: Int
        ): Result<List<com.example.data.remote.SolarProjectVersion>> {
            return Result.success(
                versions[cloudId].orEmpty().sortedByDescending { it.createdAtMs }.take(limit)
            )
        }

        override suspend fun saveProjectVersion(
            userId: String,
            cloudId: String,
            versionId: String,
            input: SolarProjectInput,
            reason: com.example.data.remote.ProjectVersionReason,
            changeSummary: String,
            installedPeakPowerKwc: Double,
            panelCount: Int,
            annualConsumptionKwh: Double
        ): Result<Unit> {
            val list = versions.getOrPut(cloudId) { mutableListOf() }
            list.add(
                com.example.data.remote.SolarProjectVersion(
                    versionId = versionId,
                    projectId = cloudId,
                    userId = userId,
                    snapshotReason = reason,
                    changeSummary = changeSummary,
                    input = input.copy(cloudId = cloudId, ownerUserId = userId),
                    installedPeakPowerKwc = installedPeakPowerKwc,
                    panelCount = panelCount,
                    annualConsumptionKwh = annualConsumptionKwh,
                    createdAtMs = System.currentTimeMillis()
                )
            )
            return Result.success(Unit)
        }

        override suspend fun deleteProjectVersion(
            userId: String,
            cloudId: String,
            versionId: String
        ): Result<Unit> {
            versions[cloudId]?.removeAll { it.versionId == versionId }
            return Result.success(Unit)
        }
    }

    private class InMemorySolarProjectDao : com.example.data.local.SolarProjectDao {
        private var nextProjectId = 1L
        private var nextConfigId = 1L
        private var nextApplianceRowId = 1L

        private val projects = linkedMapOf<Long, com.example.data.local.SolarProjectEntity>()
        private val appliances = linkedMapOf<Long, List<com.example.data.local.ApplianceEntity>>()
        private val configs = linkedMapOf<Long, com.example.data.local.SystemConfigurationEntity>()
        private val pendingDeletes = linkedMapOf<String, com.example.data.local.PendingCloudDeleteEntity>()

        private val changeSignal = kotlinx.coroutines.flow.MutableStateFlow(0)

        private fun notifyChanged() {
            changeSignal.value += 1
        }

        private fun buildDetails(id: Long): com.example.data.local.SolarProjectWithDetails? {
            val p = projects[id] ?: return null
            return com.example.data.local.SolarProjectWithDetails(
                project = p,
                appliances = appliances[id].orEmpty(),
                systemConfig = configs[id]
            )
        }

        override fun observeAllProjectsWithDetails(): kotlinx.coroutines.flow.Flow<List<com.example.data.local.SolarProjectWithDetails>> =
            changeSignal.map {
                projects.keys.mapNotNull(::buildDetails).sortedByDescending { it.project.updatedAt }
            }

        override fun observeProjectsWithDetailsForUser(ownerUserId: String): kotlinx.coroutines.flow.Flow<List<com.example.data.local.SolarProjectWithDetails>> =
            changeSignal.map {
                projects.keys.mapNotNull(::buildDetails)
                    .filter { it.project.ownerUserId == ownerUserId || it.project.ownerUserId.isBlank() }
                    .sortedByDescending { it.project.updatedAt }
            }

        override suspend fun getProjectsWithDetailsForUser(ownerUserId: String): List<com.example.data.local.SolarProjectWithDetails> =
            projects.keys.mapNotNull(::buildDetails)
                .filter { it.project.ownerUserId == ownerUserId || it.project.ownerUserId.isBlank() }

        override suspend fun getProjectByCloudId(cloudId: String, ownerUserId: String): com.example.data.local.SolarProjectWithDetails? =
            projects.values.firstOrNull {
                it.cloudId == cloudId && (it.ownerUserId == ownerUserId || it.ownerUserId.isBlank())
            }?.let { buildDetails(it.id) }

        override fun observeProjectWithDetailsById(id: Long): kotlinx.coroutines.flow.Flow<com.example.data.local.SolarProjectWithDetails?> =
            changeSignal.map { buildDetails(id) }

        override suspend fun getProjectWithDetailsById(id: Long): com.example.data.local.SolarProjectWithDetails? =
            buildDetails(id)

        override suspend fun upsertProject(project: com.example.data.local.SolarProjectEntity): Long {
            val id = if (project.id == 0L) nextProjectId++ else project.id
            projects[id] = project.copy(id = id)
            notifyChanged()
            return id
        }

        override suspend fun insertAppliances(appliances: List<com.example.data.local.ApplianceEntity>) {
            appliances.groupBy { it.projectId }.forEach { (pid, list) ->
                val existing = this.appliances[pid].orEmpty()
                this.appliances[pid] = existing + list.map { it.copy(rowId = nextApplianceRowId++) }
            }
            notifyChanged()
        }

        override suspend fun deleteAppliancesForProject(projectId: Long) {
            appliances.remove(projectId)
            notifyChanged()
        }

        override suspend fun getSystemConfigurationByProjectId(projectId: Long): com.example.data.local.SystemConfigurationEntity? =
            configs[projectId]

        override suspend fun upsertSystemConfiguration(config: com.example.data.local.SystemConfigurationEntity): Long {
            val cfgId = if (config.configId == 0L) nextConfigId++ else config.configId
            configs[config.projectId] = config.copy(configId = cfgId)
            notifyChanged()
            return cfgId
        }

        override suspend fun deleteProjectById(id: Long) {
            projects.remove(id)
            appliances.remove(id)
            configs.remove(id)
            notifyChanged()
        }

        override suspend fun updateProjectStatus(id: Long, status: String, updatedAt: Long) {
            val p = projects[id] ?: return
            projects[id] = p.copy(status = status, updatedAt = updatedAt)
            notifyChanged()
        }

        override suspend fun markProjectSynced(id: Long, cloudId: String, ownerUserId: String, lastSyncedAt: Long) {
            val p = projects[id] ?: return
            projects[id] = p.copy(cloudId = cloudId, ownerUserId = ownerUserId, lastSyncedAt = lastSyncedAt)
            notifyChanged()
        }

        override suspend fun updateCloudIdentity(id: Long, cloudId: String, ownerUserId: String) {
            val p = projects[id] ?: return
            projects[id] = p.copy(cloudId = cloudId, ownerUserId = ownerUserId)
            notifyChanged()
        }

        override suspend fun insertPendingCloudDelete(item: com.example.data.local.PendingCloudDeleteEntity) {
            pendingDeletes[item.cloudId] = item
            notifyChanged()
        }

        override fun observePendingCloudDeletes(ownerUserId: String): kotlinx.coroutines.flow.Flow<List<com.example.data.local.PendingCloudDeleteEntity>> =
            changeSignal.map {
                pendingDeletes.values.filter { it.ownerUserId == ownerUserId }
            }

        override suspend fun getPendingCloudDeletes(ownerUserId: String): List<com.example.data.local.PendingCloudDeleteEntity> =
            pendingDeletes.values.filter { it.ownerUserId == ownerUserId }

        override suspend fun deletePendingCloudDelete(cloudId: String) {
            pendingDeletes.remove(cloudId)
            notifyChanged()
        }
    }

    @Test
    fun `simple mode summary returns zeros when appliances list is empty`() {
        val emptyInput = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            consumptionInputMode = ConsumptionInputMode.APPLIANCES,
            appliances = emptyList()
        )
        val result = SolarSizingCalculator.calculate(emptyInput)
        val summary = SolarSizingCalculator.computeSimpleSummary(emptyInput, result)

        assertTrue(!summary.hasAppliances)
        assertEquals(0, summary.totalAppliancePowerW)
        assertEquals(0, summary.panelCount)
        assertEquals(0, summary.batteryCount)
        assertEquals(0, summary.regulatorCount)
        assertEquals(0, summary.inverterPowerWatts)
    }

    @Test
    fun `simple mode summary computes panels batteries charge current regulator and inverter`() {
        val input = SolarProjectInput(
            mode = InstallationMode.OFF_GRID,
            loadRegime = LoadRegime.AC_230V,
            consumptionInputMode = ConsumptionInputMode.APPLIANCES,
            appliances = listOf(
                ApplianceItem("led", "LED", 50, 4.0, 2, 230),
                ApplianceItem("fridge", "Frigo", 100, 8.0, 1, 230)
            ),
            panelPowerWp = 100,
            panelAreaM2 = 0.65,
            systemVoltageV = 24,
            batteryUnitVoltageV = 12,
            batteryUnitCapacityAh = 100,
            dailyHsp = 4.0,
            autonomyDays = 2
        )
        val result = SolarSizingCalculator.calculate(input)
        val summary = SolarSizingCalculator.computeSimpleSummary(input, result)

        assertTrue(summary.hasAppliances)
        assertEquals(200, summary.totalAppliancePowerW)
        assertEquals(1200.0, summary.totalApplianceEnergyWh, 0.1)
        assertTrue(summary.panelCount >= 4)
        assertEquals(summary.panelCount * 100, summary.pvArrayPowerWp)
        assertTrue(summary.chargeCurrentAmps > 0.0)
        assertEquals(2, summary.batteriesPerSeries)
        assertTrue(summary.batteryParallelStrings >= 1)
        assertEquals(summary.batteriesPerSeries * summary.batteryParallelStrings, summary.batteryCount)
        assertTrue(summary.regulatorCount >= 1)
        assertTrue(summary.inverterPowerWatts > 0)
    }

    @Test
    fun `ai setup recommendation maps location appliances and hardware cleanly onto project`() {
        val rec = com.example.data.remote.AiSetupRecommendation(
            projectName = "Maison Autonome Marseille",
            resolvedLocationName = "Marseille, France",
            dailyHsp = 4.8,
            estimatedAnnualConsumptionKwh = 4200.0,
            recommendedMode = InstallationMode.OFF_GRID,
            recommendedPanelPowerWp = 450,
            recommendedSystemVoltageV = 24,
            recommendedBatteryUnitVoltageV = 12,
            recommendedBatteryUnitCapacityAh = 200,
            recommendedAutonomyDays = 3,
            suggestedAppliances = listOf(
                ApplianceItem("a1", "Réfrigérateur A++", 110, 10.0, 1, 230),
                ApplianceItem("a2", "Éclairage LED", 15, 5.0, 8, 230),
                ApplianceItem("a3", "Box & TV", 90, 4.0, 1, 230)
            ),
            rationale = "Ensoleillement généreux à Marseille permettant un système 24V autonome."
        )

        val prefilled = rec.applyToProject(
            base = SolarProjectInput(id = 7L),
            electricityRatePerKwh = 0.25
        )

        assertEquals(7L, prefilled.id)
        assertEquals("Maison Autonome Marseille", prefilled.name)
        assertEquals("Marseille, France", prefilled.clientLocationName)
        assertEquals(InstallationMode.OFF_GRID, prefilled.mode)
        assertEquals(ConsumptionInputMode.APPLIANCES, prefilled.consumptionInputMode)
        assertEquals(4.8, prefilled.dailyHsp, 0.01)
        assertEquals(450, prefilled.panelPowerWp)
        assertEquals(24, prefilled.systemVoltageV)
        assertEquals(12, prefilled.batteryUnitVoltageV)
        assertEquals(200, prefilled.batteryUnitCapacityAh)
        assertEquals(3, prefilled.autonomyDays)
        assertEquals(3, prefilled.appliances.size)
        assertEquals(0.25, prefilled.electricityRatePerKwh, 0.001)
        assertTrue(prefilled.notes.contains("Assistant IA"))

        val simpleSummary = SolarSizingCalculator.computeSimpleSummary(
            prefilled,
            SolarSizingCalculator.calculate(prefilled)
        )
        assertTrue(simpleSummary.hasAppliances)
        assertTrue(simpleSummary.panelCount > 0)
        assertTrue(simpleSummary.batteryCount > 0)
    }
}
