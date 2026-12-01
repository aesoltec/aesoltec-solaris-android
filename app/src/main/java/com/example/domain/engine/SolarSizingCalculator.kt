package com.example.domain.engine

import com.example.domain.model.AutonomyDayPoint
import com.example.domain.model.AutonomySimulationResult
import com.example.domain.model.BatteryType
import com.example.domain.model.ConsumptionInputMode
import com.example.domain.model.InstallationMode
import com.example.domain.model.LoadRegime
import com.example.domain.model.MeterPhase
import com.example.domain.model.OfflineSolarAtlas
import com.example.domain.model.ProfitabilityResult
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.domain.model.WiringSpec
import com.example.domain.model.YearlyCostPoint
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object SolarSizingCalculator {

    private val daysInMonth = listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    private val standardMpptRatingsA = listOf(10, 15, 20, 30, 40, 50, 60, 80, 100, 120)
    private val standardInverterRatingsVa = listOf(
        500, 800, 1000, 1200, 1500, 2000, 2500, 3000, 4000, 5000,
        6000, 8000, 10000, 12000, 15000, 20000, 25000, 30000
    )

    fun computeMeterSubscribedKva(phase: MeterPhase, amperageA: Int): Double {
        val amps = amperageA.coerceAtLeast(5)
        return when (phase) {
            MeterPhase.MONO -> (230.0 * amps) / 1000.0
            MeterPhase.TRIPHASE -> (sqrt(3.0) * 400.0 * amps) / 1000.0
        }
    }

    /**
     * Simule l'autonomie du parc batteries en cas de jours consécutifs sans soleil,
     * soit à partir du nombre de jours visés, soit en ajustant directement le nombre de batteries.
     */
    fun simulateAutonomy(
        input: SolarProjectInput,
        result: SolarSizingResult,
        simulatedDaysWithoutSun: Int,
        simulatedBatteryCountOverride: Int? = null
    ): AutonomySimulationResult {
        val targetDays = simulatedDaysWithoutSun.coerceIn(1, 14)
        val dailyKwh = result.dailyEnergyKwh.coerceAtLeast(0.1)
        val maxDod = input.batteryType.maxDod
        val resolvedV = result.resolvedSystemVoltageV.coerceAtLeast(12)
        val unitV = result.batteryUnitVoltageV.coerceAtLeast(2)
        val unitAh = result.batteryUnitCapacityAh.coerceAtLeast(5)
        val seriesCount = result.batterySeriesCount.coerceAtLeast(ceil(resolvedV.toDouble() / unitV).toInt().coerceAtLeast(1))

        val parallelCount = if (simulatedBatteryCountOverride != null) {
            ceil(simulatedBatteryCountOverride.toDouble() / seriesCount).toInt().coerceIn(1, 24)
        } else {
            val neededUsableKwh = dailyKwh * targetDays
            val neededTotalKwh = neededUsableKwh / maxDod
            val neededAh = (neededTotalKwh * 1000.0) / resolvedV
            ceil(neededAh / unitAh).toInt().coerceIn(1, 24)
        }

        val batteryCount = seriesCount * parallelCount
        val bankAh = parallelCount * unitAh.toDouble()
        val bankKwh = (batteryCount * unitV * unitAh) / 1000.0
        val usableKwh = bankKwh * maxDod
        val exactDays = usableKwh / dailyKwh
        val exactHours = exactDays * 24.0
        val minSafeSoc = ((1.0 - maxDod) * 100.0).coerceIn(5.0, 60.0)

        val currentBats = if (input.mode == InstallationMode.GRID_TIED) 0 else result.totalBatteryCount
        val deltaBats = batteryCount - currentBats
        val currentBankKwh = if (input.mode == InstallationMode.GRID_TIED) 0.0 else result.installedBatteryBankKwh
        val costDeltaEur = (bankKwh - currentBankKwh) * input.batteryType.costPerKwh

        val chartMaxDay = max(targetDays, ceil(exactDays).toInt()).coerceIn(1, 14)
        val dayPoints = (0..chartMaxDay).map { day ->
            val consumed = day * dailyKwh
            val remainingKwh = (bankKwh - consumed).coerceAtLeast(0.0)
            val remainingPct = ((remainingKwh / bankKwh) * 100.0).coerceIn(0.0, 100.0)
            AutonomyDayPoint(
                day = day,
                remainingPercent = remainingPct,
                remainingKwh = remainingKwh,
                isAboveDodLimit = remainingPct >= (minSafeSoc - 0.5)
            )
        }

        return AutonomySimulationResult(
            simulatedDaysWithoutSun = targetDays,
            requiredBatteryCount = batteryCount,
            requiredSeriesCount = seriesCount,
            requiredParallelCount = parallelCount,
            requiredBankKwh = bankKwh,
            requiredBankAh = bankAh,
            usableEnergyKwh = usableKwh,
            exactAutonomyHours = exactHours,
            exactAutonomyDays = exactDays,
            deltaBatteriesVsCurrent = deltaBats,
            estimatedBatteryCostDeltaEur = costDeltaEur,
            minSafeSocPercent = minSafeSoc,
            dayByDayReserve = dayPoints
        )
    }

    fun calculate(
        input: SolarProjectInput,
        classicGridSubscriptionAnnual: Double = 0.0
    ): SolarSizingResult {
        val effectiveMeterPhase = when {
            input.loadRegime == LoadRegime.AC_400V_TRI -> MeterPhase.TRIPHASE
            input.loadRegime == LoadRegime.AC_230V && input.mode != InstallationMode.OFF_GRID -> input.meterPhase
            else -> input.meterPhase
        }
        val meterKva = computeMeterSubscribedKva(effectiveMeterPhase, input.meterAmperageA)
        val applianceDailyKwh = input.appliances.sumOf { it.dailyKwh }
        val applianceAnnualKwh = applianceDailyKwh * 365.0

        val effectiveAnnualKwh: Double
        val dailyEnergyKwh: Double

        when (input.consumptionInputMode) {
            ConsumptionInputMode.APPLIANCES -> {
                if (applianceAnnualKwh > 0.0) {
                    dailyEnergyKwh = applianceDailyKwh
                    effectiveAnnualKwh = applianceAnnualKwh
                } else {
                    effectiveAnnualKwh = input.annualConsumptionKwh.coerceAtLeast(100.0)
                    dailyEnergyKwh = effectiveAnnualKwh / 365.0
                }
            }
            ConsumptionInputMode.METER -> {
                val loadFactor = (input.meterLoadFactorPercent / 100.0).coerceIn(0.02, 0.85)
                dailyEnergyKwh = (meterKva * 0.95 * 24.0 * loadFactor).coerceAtLeast(0.5)
                effectiveAnnualKwh = dailyEnergyKwh * 365.0
            }
            ConsumptionInputMode.ANNUAL -> {
                effectiveAnnualKwh = input.annualConsumptionKwh.coerceAtLeast(100.0)
                dailyEnergyKwh = effectiveAnnualKwh / 365.0
            }
        }

        // Adjust Performance Ratio automatically according to equipment regime:
        // Pure DC loads avoid inverter conversion losses (+7% to +8% efficiency)
        // 400V Three-phase inverters have slightly higher standby/conversion overhead (-2%)
        val basePr = input.customPr ?: input.mode.defaultPr
        val regimePrDelta = if (input.mode == InstallationMode.GRID_TIED && input.loadRegime.isDc) {
            0.0 // Grid-tied always injects/synchronizes on AC grid
        } else {
            input.loadRegime.prBonus
        }
        val pr = (basePr + regimePrDelta).coerceIn(0.45, 0.92)
        val effectiveDailyHsp = (input.dailyHsp * input.orientation.factor).coerceAtLeast(0.8)

        // Peak power required in kWc
        val requiredPeakPowerKwc = dailyEnergyKwh / (effectiveDailyHsp * pr)
        val panelWp = input.panelPowerWp.coerceAtLeast(50)
        val panelArea = input.panelAreaM2.coerceAtLeast(0.4)

        val panelCount = ceil((requiredPeakPowerKwc * 1000.0) / panelWp).toInt().coerceAtLeast(1)
        val installedPeakPowerKwc = (panelCount * panelWp) / 1000.0

        val netPanelSurfaceM2 = panelCount * panelArea
        val marginMultiplier = 1.0 + (input.spacingMarginPercent.coerceIn(0.0, 50.0) / 100.0)
        val totalSurfaceWithMarginM2 = netPanelSurfaceM2 * marginMultiplier

        // Monthly irradiation profile
        val monthlyBaseHsp = resolveMonthlyHsp(input)
        val monthlyProductionKwh = monthlyBaseHsp.mapIndexed { idx, monthHsp ->
            installedPeakPowerKwc * monthHsp * input.orientation.factor * pr * daysInMonth[idx]
        }
        val monthlyConsumptionKwh = daysInMonth.map { days -> dailyEnergyKwh * days }

        val estimatedAnnualProductionKwh = monthlyProductionKwh.sum()
        val coverageRatioPercent = ((estimatedAnnualProductionKwh / effectiveAnnualKwh) * 100.0)
            .coerceIn(0.0, 300.0)

        // Battery & BOS calculations adjusted by LoadRegime
        val isStorageSystem = input.mode == InstallationMode.OFF_GRID || input.mode == InstallationMode.HYBRID
        val effectiveAutonomyDays = input.autonomyDays.coerceIn(1, 14)

        val usableBatteryKwh = if (isStorageSystem) dailyEnergyKwh * effectiveAutonomyDays else 0.0
        val totalBatteryKwh = if (isStorageSystem) usableBatteryKwh / input.batteryType.maxDod else 0.0

        val autoSystemVoltage = when (input.loadRegime) {
            LoadRegime.DC_12V -> 12
            LoadRegime.DC_24V -> 24
            LoadRegime.DC_48V, LoadRegime.AC_400V_TRI -> 48
            LoadRegime.AC_230V -> when {
                installedPeakPowerKwc <= 1.2 && input.peakLoadWatts <= 1200 -> 12
                installedPeakPowerKwc <= 3.6 && input.peakLoadWatts <= 3000 -> 24
                else -> 48
            }
        }
        val baseSystemVoltage = when {
            input.loadRegime.isDc -> input.loadRegime.nominalVoltageV
            input.loadRegime == LoadRegime.AC_400V_TRI -> 48
            input.systemVoltageV in listOf(12, 24, 48) -> input.systemVoltageV
            else -> autoSystemVoltage
        }

        // Unit battery voltage cannot exceed system DC bus voltage when bus is fixed by DC/3-phase regime
        val rawUnitVoltage = input.batteryUnitVoltageV.coerceIn(2, 48)
        val unitVoltage = if (rawUnitVoltage > baseSystemVoltage) {
            when {
                baseSystemVoltage >= 24 -> 24
                baseSystemVoltage >= 12 -> 12
                else -> 12
            }.coerceAtMost(baseSystemVoltage)
        } else {
            rawUnitVoltage
        }
        val resolvedVoltageV = max(baseSystemVoltage, unitVoltage)
        val unitCapacityAh = input.batteryUnitCapacityAh.coerceIn(5, 3000)

        val batteryCapacityAh = if (isStorageSystem) (totalBatteryKwh * 1000.0) / resolvedVoltageV else 0.0

        val batterySeriesCount = if (isStorageSystem) {
            ceil(resolvedVoltageV.toDouble() / unitVoltage).toInt().coerceAtLeast(1)
        } else {
            0
        }
        val batteryParallelCount = if (isStorageSystem) {
            ceil(batteryCapacityAh / unitCapacityAh).toInt().coerceAtLeast(1)
        } else {
            0
        }
        val totalBatteryCount = batterySeriesCount * batteryParallelCount
        val installedBatteryBankAh = batteryParallelCount * unitCapacityAh.toDouble()
        val installedBatteryBankKwh = (totalBatteryCount * unitVoltage * unitCapacityAh) / 1000.0

        // Peak load & Current calculation under selected regime
        val appliancePeakWatts = if (input.appliances.isNotEmpty() &&
            input.consumptionInputMode == ConsumptionInputMode.APPLIANCES
        ) {
            input.appliances.sumOf { it.totalPowerWatts }
        } else if (input.mode != InstallationMode.OFF_GRID && input.consumptionInputMode == ConsumptionInputMode.METER) {
            (meterKva * 950.0).roundToInt()
        } else {
            input.peakLoadWatts
        }

        val estimatedLoadCurrentA = when (input.loadRegime) {
            LoadRegime.DC_12V -> appliancePeakWatts / 12.0
            LoadRegime.DC_24V -> appliancePeakWatts / 24.0
            LoadRegime.DC_48V -> appliancePeakWatts / 48.0
            LoadRegime.AC_230V -> appliancePeakWatts / (230.0 * 0.92)
            LoadRegime.AC_400V_TRI -> appliancePeakWatts / (sqrt(3.0) * 400.0 * 0.90)
        }

        // Inverter / Convertisseur proposal adapted to regime
        val minInverterFromPv = (installedPeakPowerKwc * 1000.0 * 1.05).roundToInt()
        val minInverterFromLoad = (appliancePeakWatts.coerceAtLeast(300) * 1.25).roundToInt()
        val rawInverterVa = when {
            input.loadRegime.isDc && input.mode == InstallationMode.OFF_GRID -> 0
            input.loadRegime == LoadRegime.AC_400V_TRI -> max(3000, max(minInverterFromPv, minInverterFromLoad))
            isStorageSystem -> max(minInverterFromPv, minInverterFromLoad)
            else -> (installedPeakPowerKwc * 1000.0 * 0.95).roundToInt().coerceAtLeast(500)
        }

        val commercialInverterVa = if (rawInverterVa == 0) {
            0
        } else {
            standardInverterRatingsVa.firstOrNull { it >= rawInverterVa }
                ?: (((rawInverterVa + 4999) / 5000) * 5000)
        }

        val recommendedInverterLabel = when {
            input.loadRegime.isDc && input.mode == InstallationMode.OFF_GRID ->
                "Aucun onduleur requis • Distribution directe ${input.loadRegime.shortLabel} (Protection ${ceil(estimatedLoadCurrentA * 1.25).toInt()} A)"
            input.loadRegime == LoadRegime.AC_400V_TRI && input.mode == InstallationMode.OFF_GRID ->
                "Onduleur Triphasé ${formatVaOrKva(commercialInverterVa)} • ${resolvedVoltageV}V DC -> 3×400V AC"
            input.loadRegime == LoadRegime.AC_400V_TRI && input.mode == InstallationMode.HYBRID ->
                "Onduleur Hybride Triphasé ${formatVaOrKva(commercialInverterVa)} • ${resolvedVoltageV}V / 400V Tri"
            input.loadRegime == LoadRegime.AC_400V_TRI ->
                "Onduleur réseau Triphasé ${formatVaOrKva(commercialInverterVa)} • 400V AC"
            input.mode == InstallationMode.OFF_GRID ->
                "Convertisseur / Onduleur Pur Sinus ${formatVaOrKva(commercialInverterVa)} • ${resolvedVoltageV}V DC -> 230V AC"
            input.mode == InstallationMode.HYBRID ->
                "Onduleur-Chargeur Hybride ${formatVaOrKva(commercialInverterVa)} • ${resolvedVoltageV}V / 230V Mono"
            else ->
                "Onduleur réseau ${formatVaOrKva(commercialInverterVa)} • 230V Monophasé"
        }

        // Ideal MPPT Charge Controller calculation
        val rawMpptAmps = if (isStorageSystem) {
            ceil((installedPeakPowerKwc * 1000.0 * 1.25) / resolvedVoltageV).toInt().coerceAtLeast(10)
        } else {
            0
        }
        val idealRegulatorAmps = if (isStorageSystem) {
            standardMpptRatingsA.firstOrNull { it >= rawMpptAmps } ?: (((rawMpptAmps + 19) / 20) * 20)
        } else {
            0
        }
        val idealRegulatorMaxPvV = when {
            !isStorageSystem -> 0
            resolvedVoltageV <= 12 && installedPeakPowerKwc <= 1.2 -> 100
            installedPeakPowerKwc <= 4.5 -> 150
            else -> 250
        }
        val idealRegulatorLabel = when {
            !isStorageSystem -> "MPPT intégré dans l'onduleur réseau"
            idealRegulatorAmps > 120 -> {
                val units = ceil(idealRegulatorAmps / 80.0).toInt()
                "${units}× Régulateur MPPT 80 A • ${idealRegulatorMaxPvV}V PV (${resolvedVoltageV}V)"
            }
            else -> "Régulateur MPPT $idealRegulatorAmps A • ${idealRegulatorMaxPvV}V PV (${resolvedVoltageV}V)"
        }

        val regimeAdjustmentNote = when (input.loadRegime) {
            LoadRegime.DC_12V, LoadRegime.DC_24V, LoadRegime.DC_48V -> if (input.mode == InstallationMode.OFF_GRID) {
                "Régime ${input.loadRegime.shortLabel} : bus batteries verrouillé à ${resolvedVoltageV}V, sans perte onduleur (PR ${(pr * 100).roundToInt()}%)."
            } else {
                "Régime ${input.loadRegime.shortLabel} : bus DC aligné à ${resolvedVoltageV}V pour le stockage."
            }
            LoadRegime.AC_230V ->
                "Régime 230V AC Monophasé : pertes convertisseur intégrées (PR ${(pr * 100).roundToInt()}%), sortie 230V."
            LoadRegime.AC_400V_TRI ->
                "Régime 400V Triphasé : parc batterie optimisé en 48V DC et onduleur triphasé équilibré (PR ${(pr * 100).roundToInt()}%)."
        }

        val wiringSpec = computeWiringSpec(
            input = input,
            panelCount = panelCount,
            panelWp = panelWp,
            installedPeakPowerKwc = installedPeakPowerKwc,
            isStorageSystem = isStorageSystem,
            resolvedVoltageV = resolvedVoltageV,
            idealRegulatorMaxPvV = idealRegulatorMaxPvV,
            commercialInverterVa = commercialInverterVa,
            estimatedLoadCurrentA = estimatedLoadCurrentA
        )

        val co2AvoidedKgPerYear = estimatedAnnualProductionKwh * 0.28

        val effectiveCostBatteryKwh = if (isStorageSystem) installedBatteryBankKwh else 0.0
        val profitability = calculateProfitability(
            input = input,
            effectiveAnnualKwh = effectiveAnnualKwh,
            installedPeakPowerKwc = installedPeakPowerKwc,
            estimatedAnnualProductionKwh = estimatedAnnualProductionKwh,
            totalBatteryKwh = effectiveCostBatteryKwh,
            classicGridSubscriptionAnnual = classicGridSubscriptionAnnual
        )

        return SolarSizingResult(
            effectiveAnnualConsumptionKwh = effectiveAnnualKwh,
            dailyEnergyKwh = dailyEnergyKwh,
            meterSubscribedKva = meterKva,
            effectiveDailyHsp = effectiveDailyHsp,
            performanceRatio = pr,
            requiredPeakPowerKwc = requiredPeakPowerKwc,
            panelCount = panelCount,
            installedPeakPowerKwc = installedPeakPowerKwc,
            netPanelSurfaceM2 = netPanelSurfaceM2,
            totalSurfaceWithMarginM2 = totalSurfaceWithMarginM2,
            estimatedAnnualProductionKwh = estimatedAnnualProductionKwh,
            coverageRatioPercent = coverageRatioPercent,
            monthlyProductionKwh = monthlyProductionKwh,
            monthlyConsumptionKwh = monthlyConsumptionKwh,
            resolvedSystemVoltageV = resolvedVoltageV,
            usableBatteryKwh = usableBatteryKwh,
            totalBatteryKwh = totalBatteryKwh,
            batteryCapacityAh = batteryCapacityAh,
            batteryUnitVoltageV = unitVoltage,
            batteryUnitCapacityAh = unitCapacityAh,
            batterySeriesCount = batterySeriesCount,
            batteryParallelCount = batteryParallelCount,
            totalBatteryCount = totalBatteryCount,
            installedBatteryBankKwh = installedBatteryBankKwh,
            installedBatteryBankAh = installedBatteryBankAh,
            recommendedInverterVa = commercialInverterVa,
            recommendedInverterLabel = recommendedInverterLabel,
            recommendedMpptAmps = rawMpptAmps,
            idealRegulatorAmps = idealRegulatorAmps,
            idealRegulatorMaxPvV = idealRegulatorMaxPvV,
            idealRegulatorLabel = idealRegulatorLabel,
            loadRegime = input.loadRegime,
            estimatedLoadCurrentA = estimatedLoadCurrentA,
            regimeAdjustmentNote = regimeAdjustmentNote,
            wiringSpec = wiringSpec,
            co2AvoidedKgPerYear = co2AvoidedKgPerYear,
            profitability = profitability
        )
    }

    private fun computeWiringSpec(
        input: SolarProjectInput,
        panelCount: Int,
        panelWp: Int,
        installedPeakPowerKwc: Double,
        isStorageSystem: Boolean,
        resolvedVoltageV: Int,
        idealRegulatorMaxPvV: Int,
        commercialInverterVa: Int,
        estimatedLoadCurrentA: Double
    ): WiringSpec {
        // Module electrical characteristics scaled cleanly by nominal cell architecture & Wp
        val (vocUnit, vmpUnit) = when {
            panelWp <= 130 -> 21.8 to 18.2   // 36-cell 12V class
            panelWp <= 260 -> 36.8 to 30.2   // 60-cell 24V class
            panelWp <= 410 -> 37.2 to 31.2   // 108/120 half-cut
            panelWp <= 470 -> 41.5 to 34.8   // 120/132 half-cut
            panelWp <= 520 -> 45.2 to 38.2   // 144 half-cut
            else -> 49.6 to 41.8             // Large commercial modules
        }
        val impUnit = (panelWp / vmpUnit).coerceAtLeast(1.0)
        val iscUnit = impUnit * 1.07

        val maxPvVoltageAllowed = if (isStorageSystem) {
            idealRegulatorMaxPvV.toDouble().coerceAtLeast(100.0)
        } else {
            600.0
        }
        // Account for cold temperature Voc rise (+13% at -10°C / -15°C)
        val maxSeriesByVoltage = (maxPvVoltageAllowed / (vocUnit * 1.13)).toInt().coerceAtLeast(1)
        // Account for hot cell Vmp drop (-16% at 70°C) so MPPT stays above battery bus
        val minSeriesByBus = if (isStorageSystem) {
            ceil((resolvedVoltageV + 6.0) / (vmpUnit * 0.84)).toInt().coerceAtLeast(1)
        } else {
            ceil(150.0 / (vmpUnit * 0.84)).toInt().coerceAtLeast(1).coerceAtMost(panelCount)
        }

        val targetMaxSeries = max(minSeriesByBus, maxSeriesByVoltage)

        // Choose cleanest factorization or balanced multi-string grouping
        val pvStrings: List<Int>
        val pvSeriesCount: Int
        val pvParallelCount: Int
        if (panelCount <= targetMaxSeries) {
            pvSeriesCount = panelCount
            pvParallelCount = 1
            pvStrings = listOf(panelCount)
        } else {
            val cleanDivisor = (targetMaxSeries downTo minSeriesByBus).firstOrNull { panelCount % it == 0 }
            if (cleanDivisor != null) {
                pvSeriesCount = cleanDivisor
                pvParallelCount = panelCount / cleanDivisor
                pvStrings = List(pvParallelCount) { cleanDivisor }
            } else {
                val stringsNeeded = ceil(panelCount.toDouble() / targetMaxSeries).toInt().coerceAtLeast(2)
                val baseLen = panelCount / stringsNeeded
                val rem = panelCount % stringsNeeded
                pvStrings = List(stringsNeeded) { idx -> if (idx < rem) baseLen + 1 else baseLen }
                pvSeriesCount = pvStrings.maxOrNull() ?: baseLen
                pvParallelCount = stringsNeeded
            }
        }

        val pvStringVocV = pvSeriesCount * vocUnit
        val pvStringVocColdV = pvStringVocV * 1.13
        val pvStringVmpV = pvSeriesCount * vmpUnit
        val pvTotalCurrentA = pvParallelCount * impUnit
        val pvTotalIscA = pvParallelCount * iscUnit

        // UTE C 15-712-1 / IEC 62548: Iz >= 1.25 * Isc with 60°C rooftop kt (0.71) & grouping kg, plus <= 3% drop with hot Cu (0.0225)
        val pvGroupingFactor = if (pvParallelCount >= 2) 0.80 else 1.0
        val pvCableSectionMm2 = normativeCableSectionMm2(
            designCurrentA = pvTotalIscA * 1.25,
            operatingCurrentA = pvTotalCurrentA,
            oneWayLengthM = input.pvToRegulatorDistanceM,
            voltageV = pvStringVmpV,
            maxDropPercent = 3.0,
            deratingFactor = 0.71 * pvGroupingFactor,
            minSectionMm2 = 2
        )
        val pvFuseOrBreakerAmps = standardBreakerRating(ceil(iscUnit * 1.25).toInt().coerceAtLeast(10))

        // Battery DC bus cable & fuse (UTE C 15-712-2 / NF C 15-100: Iz >= 1.25 * Imax, <= 1.5% drop)
        val peakBusWatts = max(
            commercialInverterVa.toDouble(),
            installedPeakPowerKwc * 1000.0
        )
        val batteryMaxCurrentA = if (isStorageSystem) peakBusWatts / (resolvedVoltageV * 0.90) else 0.0
        val batteryCableSectionMm2 = if (!isStorageSystem) {
            0
        } else {
            normativeCableSectionMm2(
                designCurrentA = batteryMaxCurrentA * 1.25,
                operatingCurrentA = batteryMaxCurrentA,
                oneWayLengthM = input.regToBatteryDistanceM,
                voltageV = resolvedVoltageV.toDouble(),
                maxDropPercent = 1.5,
                deratingFactor = 0.91,
                minSectionMm2 = 4
            )
        }
        val batteryFuseAmps = if (isStorageSystem) {
            standardFuseRating(ceil(batteryMaxCurrentA * 1.25).toInt())
        } else {
            0
        }

        // AC / Load side cable & breaker (NF C 15-100)
        val loadCurrentDesign = max(
            estimatedLoadCurrentA,
            if (commercialInverterVa > 0) {
                if (input.loadRegime.isThreePhase) commercialInverterVa / (sqrt(3.0) * 400.0)
                else commercialInverterVa / 230.0
            } else estimatedLoadCurrentA
        )
        val acCableSectionMm2 = normativeCableSectionMm2(
            designCurrentA = loadCurrentDesign * 1.15,
            operatingCurrentA = loadCurrentDesign,
            oneWayLengthM = 15.0,
            voltageV = input.loadRegime.nominalVoltageV.toDouble(),
            maxDropPercent = 3.0,
            deratingFactor = 0.91,
            minSectionMm2 = 2
        )
        val acBreakerAmps = standardBreakerRating(ceil(loadCurrentDesign * 1.15).toInt().coerceAtLeast(10))
        val earthCableSectionMm2 = if (installedPeakPowerKwc >= 6.0) 16 else 6

        return WiringSpec(
            pvStrings = pvStrings,
            pvSeriesCount = pvSeriesCount,
            pvParallelCount = pvParallelCount,
            pvStringVocV = pvStringVocV,
            pvStringVocColdV = pvStringVocColdV,
            pvStringVmpV = pvStringVmpV,
            pvTotalCurrentA = pvTotalCurrentA,
            pvCableSectionMm2 = pvCableSectionMm2,
            pvFuseOrBreakerAmps = pvFuseOrBreakerAmps,
            batteryCableSectionMm2 = batteryCableSectionMm2,
            batteryFuseAmps = batteryFuseAmps,
            acCableSectionMm2 = acCableSectionMm2,
            acBreakerAmps = acBreakerAmps,
            earthCableSectionMm2 = earthCableSectionMm2
        )
    }

    private fun baseAmpacityCu30C(sectionMm2: Double): Double = when {
        sectionMm2 <= 1.5 -> 16.0
        sectionMm2 <= 2.5 -> 24.0
        sectionMm2 <= 4.0 -> 32.0
        sectionMm2 <= 6.0 -> 41.0
        sectionMm2 <= 10.0 -> 57.0
        sectionMm2 <= 16.0 -> 76.0
        sectionMm2 <= 25.0 -> 101.0
        sectionMm2 <= 35.0 -> 125.0
        sectionMm2 <= 50.0 -> 151.0
        sectionMm2 <= 70.0 -> 192.0
        sectionMm2 <= 95.0 -> 232.0
        else -> 270.0
    }

    private fun normativeCableSectionMm2(
        designCurrentA: Double,
        operatingCurrentA: Double,
        oneWayLengthM: Double,
        voltageV: Double,
        maxDropPercent: Double,
        deratingFactor: Double,
        minSectionMm2: Int
    ): Int {
        val standards = listOf(2 to 2.5, 4 to 4.0, 6 to 6.0, 10 to 10.0, 16 to 16.0, 25 to 25.0, 35 to 35.0, 50 to 50.0, 70 to 70.0, 95 to 95.0, 120 to 120.0)
        val maxDeltaV = (voltageV * (maxDropPercent / 100.0)).coerceAtLeast(0.15)
        // Hot copper resistivity 0.0225 ohm*mm2/m (UTE C 15-712)
        val requiredDropMm2 = (2.0 * oneWayLengthM * operatingCurrentA * 0.0225) / maxDeltaV

        val chosen = standards.firstOrNull { (intCode, realMm2) ->
            intCode >= minSectionMm2 &&
                realMm2 >= requiredDropMm2 &&
                (baseAmpacityCu30C(realMm2) * deratingFactor) >= designCurrentA
        }?.first ?: 120
        return chosen
    }

    private fun standardBreakerRating(rawAmps: Int): Int {
        val list = listOf(10, 16, 20, 25, 32, 40, 50, 63, 80, 100, 125)
        return list.firstOrNull { it >= rawAmps } ?: (((rawAmps + 19) / 20) * 20)
    }

    private fun standardFuseRating(rawAmps: Int): Int {
        val list = listOf(40, 60, 80, 100, 125, 160, 200, 250, 300, 400)
        return list.firstOrNull { it >= rawAmps } ?: (((rawAmps + 49) / 50) * 50)
    }

    private fun formatVaOrKva(va: Int): String {
        return if (va >= 1000 && va % 500 == 0) {
            val kva = va / 1000.0
            if (va % 1000 == 0) "${va / 1000} kVA" else String.format(java.util.Locale.FRANCE, "%.1f kVA", kva)
        } else {
            "$va VA"
        }
    }

    private fun resolveMonthlyHsp(input: SolarProjectInput): List<Double> {
        if (input.monthlyHsp.size == 12 && input.monthlyHsp.all { it > 0.1 }) {
            val avg = input.monthlyHsp.average().coerceAtLeast(0.1)
            val scale = input.dailyHsp / avg
            return input.monthlyHsp.map { (it * scale).coerceAtLeast(0.3) }
        }
        val zone = OfflineSolarAtlas.findById(input.zoneId)
        return zone.monthlyWeights.map { weight ->
            (input.dailyHsp * weight).coerceAtLeast(0.3)
        }
    }

    fun estimateGrossSystemCost(
        mode: InstallationMode,
        installedPeakPowerKwc: Double,
        totalBatteryKwh: Double,
        batteryType: BatteryType,
        loadRegime: LoadRegime = LoadRegime.AC_230V
    ): Double {
        val ratePerKwc = when {
            installedPeakPowerKwc <= 3.0 -> 1950.0
            installedPeakPowerKwc <= 6.0 -> 1700.0
            installedPeakPowerKwc <= 12.0 -> 1450.0
            else -> 1250.0
        }
        val inverterSavings = if (loadRegime.isDc && mode == InstallationMode.OFF_GRID) -450.0 else 0.0
        val threePhaseFactor = if (loadRegime == LoadRegime.AC_400V_TRI) 1.12 else 1.0
        val pvCost = ((installedPeakPowerKwc * ratePerKwc + 850.0 + inverterSavings) * threePhaseFactor)
            .coerceAtLeast(400.0)
        val storageCost = if (mode == InstallationMode.OFF_GRID || mode == InstallationMode.HYBRID) {
            totalBatteryKwh * batteryType.costPerKwh + 450.0
        } else {
            0.0
        }
        return ((pvCost + storageCost) / 50.0).roundToInt() * 50.0
    }

    private fun calculateProfitability(
        input: SolarProjectInput,
        effectiveAnnualKwh: Double,
        installedPeakPowerKwc: Double,
        estimatedAnnualProductionKwh: Double,
        totalBatteryKwh: Double,
        classicGridSubscriptionAnnual: Double = 0.0
    ): ProfitabilityResult {
        val estimatedCost = estimateGrossSystemCost(
            mode = input.mode,
            installedPeakPowerKwc = installedPeakPowerKwc,
            totalBatteryKwh = totalBatteryKwh,
            batteryType = input.batteryType,
            loadRegime = input.loadRegime
        )
        val isCustom = input.customInstallationCost != null && input.customInstallationCost > 0.0
        val grossCost = if (isCustom) input.customInstallationCost!! else estimatedCost
        val netInvestment = (grossCost - input.subsidyAmount).coerceAtLeast(0.0)

        val rate = input.electricityRatePerKwh.coerceAtLeast(0.01)
        val feedIn = input.feedInTariffPerKwh.coerceAtLeast(0.0)
        val selfConsRatio = (input.selfConsumptionPercent / 100.0).coerceIn(0.1, 1.0)
        val inflation = (input.annualInflationPercent / 100.0).coerceIn(0.0, 0.15)
        val maintenance = input.annualMaintenanceCost.coerceAtLeast(0.0)
        val subscriptionCost = classicGridSubscriptionAnnual.coerceAtLeast(0.0)

        val classicGridEnergyCostEur = effectiveAnnualKwh * rate
        val annualBillBeforeSolar = classicGridEnergyCostEur + subscriptionCost

        val selfConsumedKwh: Double
        val surplusKwh: Double
        if (input.mode == InstallationMode.OFF_GRID) {
            selfConsumedKwh = min(estimatedAnnualProductionKwh, effectiveAnnualKwh)
            surplusKwh = 0.0
        } else {
            selfConsumedKwh = min(estimatedAnnualProductionKwh * selfConsRatio, effectiveAnnualKwh)
            surplusKwh = (estimatedAnnualProductionKwh - selfConsumedKwh).coerceAtLeast(0.0)
        }

        val residualGridKwh = if (input.mode == InstallationMode.OFF_GRID) {
            0.0
        } else {
            (effectiveAnnualKwh - selfConsumedKwh).coerceAtLeast(0.0)
        }
        val residualGridCostYear1 = residualGridKwh * rate
        val annualSelfSavings = selfConsumedKwh * rate
        val annualSurplusRev = if (input.mode == InstallationMode.OFF_GRID) 0.0 else surplusKwh * feedIn
        val gridAvoidedSubscriptionEur = if (input.mode == InstallationMode.OFF_GRID) subscriptionCost else 0.0
        val annualBillAfterSolar = if (input.mode == InstallationMode.OFF_GRID) {
            maintenance
        } else {
            residualGridCostYear1 + subscriptionCost - annualSurplusRev + maintenance
        }
        val annualNetSavings = annualBillBeforeSolar - annualBillAfterSolar
        val monthlyNetSavings = annualNetSavings / 12.0
        val billReductionPercent = if (annualBillBeforeSolar > 0.0) {
            ((annualNetSavings / annualBillBeforeSolar) * 100.0).coerceIn(-100.0, 100.0)
        } else {
            0.0
        }

        val yearlyPoints = mutableListOf<YearlyCostPoint>()
        var cumWithout = 0.0
        var cumWith = netInvestment
        var paybackYears = -1.0

        yearlyPoints.add(
            YearlyCostPoint(
                year = 0,
                annualCostWithoutSolar = 0.0,
                annualCostWithSolar = netInvestment,
                cumulativeCostWithoutSolar = 0.0,
                cumulativeCostWithSolar = netInvestment
            )
        )

        for (year in 1..25) {
            val inflationFactor = Math.pow(1.0 + inflation, (year - 1).toDouble())
            val pvDegradation = Math.pow(0.996, (year - 1).toDouble())
            val yearRate = rate * inflationFactor
            val yearSub = subscriptionCost * inflationFactor

            val costWithout = (effectiveAnnualKwh * yearRate) + yearSub
            val yearProd = estimatedAnnualProductionKwh * pvDegradation
            val yearSelf = if (input.mode == InstallationMode.OFF_GRID) {
                min(yearProd, effectiveAnnualKwh)
            } else {
                min(yearProd * selfConsRatio, effectiveAnnualKwh)
            }
            val yearSurplus = if (input.mode == InstallationMode.OFF_GRID) {
                0.0
            } else {
                (yearProd - yearSelf).coerceAtLeast(0.0)
            }
            val yearResidual = if (input.mode == InstallationMode.OFF_GRID) {
                0.0
            } else {
                (effectiveAnnualKwh - yearSelf).coerceAtLeast(0.0)
            }
            val costWith = if (input.mode == InstallationMode.OFF_GRID) {
                maintenance
            } else {
                (yearResidual * yearRate) + yearSub - (yearSurplus * feedIn) + maintenance
            }

            val prevDiff = cumWith - cumWithout
            cumWithout += costWithout
            cumWith += costWith
            val currDiff = cumWith - cumWithout

            if (paybackYears < 0.0 && currDiff <= 0.0) {
                val fraction = if ((prevDiff - currDiff) > 0.001) {
                    (prevDiff / (prevDiff - currDiff)).coerceIn(0.0, 1.0)
                } else {
                    1.0
                }
                paybackYears = (year - 1) + fraction
            }

            yearlyPoints.add(
                YearlyCostPoint(
                    year = year,
                    annualCostWithoutSolar = costWithout,
                    annualCostWithSolar = costWith,
                    cumulativeCostWithoutSolar = cumWithout,
                    cumulativeCostWithSolar = cumWith
                )
            )
        }

        if (paybackYears < 0.0 && annualNetSavings > 0.0) {
            paybackYears = netInvestment / annualNetSavings
        }

        val paybackFormatted = when {
            netInvestment <= 0.0 -> "Immédiat"
            annualNetSavings <= 0.0 -> "Non rentable"
            paybackYears > 25.0 -> "> 25 ans"
            else -> {
                val wholeYears = paybackYears.toInt()
                val months = ((paybackYears - wholeYears) * 12.0).roundToInt().coerceIn(0, 11)
                when {
                    wholeYears == 0 -> "$months mois"
                    months == 0 -> "$wholeYears an${if (wholeYears > 1) "s" else ""}"
                    else -> "$wholeYears an${if (wholeYears > 1) "s" else ""} $months mois"
                }
            }
        }

        val finalPoint = yearlyPoints.last()
        val netGain25Years = finalPoint.cumulativeCostWithoutSolar - finalPoint.cumulativeCostWithSolar
        val roiPercent = if (netInvestment > 0.0) (netGain25Years / netInvestment) * 100.0 else 0.0
        val pt5 = yearlyPoints.getOrNull(5)
        val pt10 = yearlyPoints.getOrNull(10)
        val savings5Years = if (pt5 != null) {
            pt5.cumulativeCostWithoutSolar - (pt5.cumulativeCostWithSolar - netInvestment)
        } else {
            annualNetSavings * 5.0
        }
        val savings10Years = if (pt10 != null) {
            pt10.cumulativeCostWithoutSolar - (pt10.cumulativeCostWithSolar - netInvestment)
        } else {
            annualNetSavings * 10.0
        }

        return ProfitabilityResult(
            estimatedGrossCost = grossCost,
            isCustomCost = isCustom,
            netInvestment = netInvestment,
            annualBillBeforeSolar = annualBillBeforeSolar,
            annualBillAfterSolar = annualBillAfterSolar,
            annualSelfConsumptionSavings = annualSelfSavings,
            annualSurplusRevenue = annualSurplusRev,
            annualNetSavings = annualNetSavings,
            paybackYears = paybackYears,
            paybackFormatted = paybackFormatted,
            netGain25Years = netGain25Years,
            roi25YearsPercent = roiPercent,
            yearlyComparison = yearlyPoints,
            monthlyNetSavings = monthlyNetSavings,
            billReductionPercent = billReductionPercent,
            classicGridEnergyCostEur = classicGridEnergyCostEur,
            classicGridSubscriptionEur = subscriptionCost,
            gridAvoidedSubscriptionEur = gridAvoidedSubscriptionEur,
            selfConsumedKwhYear1 = selfConsumedKwh,
            surplusExportedKwhYear1 = surplusKwh,
            residualGridKwhYear1 = residualGridKwh,
            residualGridCostYear1 = residualGridCostYear1,
            savings5Years = savings5Years,
            savings10Years = savings10Years
        )
    }

    fun computeSimpleSummary(
        input: SolarProjectInput,
        result: SolarSizingResult
    ): com.example.domain.model.SimpleSizingSummary {
        val totalPowerW = input.appliances.sumOf { it.totalPowerWatts }
        val totalWh = input.appliances.sumOf { it.dailyKwh * 1000.0 }
        val hasApps = input.appliances.isNotEmpty()
        if (!hasApps) {
            return com.example.domain.model.SimpleSizingSummary(
                hasAppliances = false,
                totalAppliancePowerW = 0,
                totalApplianceEnergyWh = 0.0,
                energyToProduceKwh = 0.0,
                pvArrayPowerWp = 0,
                pvArrayPowerKwc = 0.0,
                panelCount = 0,
                chargeCurrentAmps = 0.0,
                batteryCapacityAh = 0.0,
                batteryCount = 0,
                batteryParallelStrings = 0,
                batteriesPerSeries = 0,
                regulatorCount = 0,
                regulatorAmps = 0,
                inverterPowerWatts = 0,
                inverterPowerVa = 0
            )
        }
        val pvWp = (result.installedPeakPowerKwc * 1000.0).roundToInt()
        val sysVoltage = result.resolvedSystemVoltageV.coerceAtLeast(12)
        val chargeAmps = pvWp.toDouble() / sysVoltage
        val regulatorCount = when {
            result.idealRegulatorAmps <= 0 -> 0
            result.idealRegulatorAmps > 120 -> ceil(result.idealRegulatorAmps / 80.0).toInt()
            else -> 1
        }
        val inverterWatts = if (result.recommendedInverterVa > 0) {
            (result.recommendedInverterVa * 0.9).roundToInt()
        } else {
            0
        }
        return com.example.domain.model.SimpleSizingSummary(
            hasAppliances = true,
            totalAppliancePowerW = totalPowerW,
            totalApplianceEnergyWh = totalWh,
            energyToProduceKwh = result.dailyEnergyKwh,
            pvArrayPowerWp = pvWp,
            pvArrayPowerKwc = result.installedPeakPowerKwc,
            panelCount = result.panelCount,
            chargeCurrentAmps = chargeAmps,
            batteryCapacityAh = result.installedBatteryBankAh,
            batteryCount = result.totalBatteryCount,
            batteryParallelStrings = result.batteryParallelCount,
            batteriesPerSeries = result.batterySeriesCount,
            regulatorCount = regulatorCount,
            regulatorAmps = result.idealRegulatorAmps,
            inverterPowerWatts = inverterWatts,
            inverterPowerVa = result.recommendedInverterVa
        )
    }
}

object OfflineIrradiationEstimator {

    private val midMonthDays = listOf(17, 47, 75, 105, 135, 162, 198, 228, 258, 288, 318, 344)

    data class OfflineSolarEstimate(
        val dailyAverageHsp: Double,
        val monthlyHsp: List<Double>,
        val dailyAverageGhi: Double,
        val monthlyGhi: List<Double>,
        val optimalTiltDeg: Int
    )

    fun estimateFromCoordinates(latitudeDeg: Double, longitudeDeg: Double): OfflineSolarEstimate {
        val latRad = latitudeDeg * PI / 180.0
        val absLat = kotlin.math.abs(latitudeDeg)

        val baseKt = when {
            absLat < 12.0 -> 0.54
            absLat in 12.0..28.0 -> 0.65
            absLat in 28.0..38.0 -> 0.61
            absLat in 38.0..46.0 -> 0.52
            absLat in 46.0..54.0 -> 0.44
            else -> 0.39
        }
        val regionalBoost = if (latitudeDeg in 35.0..52.0 && longitudeDeg in -2.0..20.0) {
            if (latitudeDeg < 44.5) 0.04 else -0.01
        } else {
            0.0
        }
        val kt = (baseKt + regionalBoost).coerceIn(0.35, 0.72)

        val monthlyGhi = mutableListOf<Double>()
        val monthlyHsp = midMonthDays.map { dayOfYear ->
            val dr = 1.0 + 0.033 * cos(2.0 * PI * dayOfYear / 365.0)
            val decl = 0.409 * sin((2.0 * PI * dayOfYear / 365.0) - 1.39)
            val arg = (-tan(latRad) * tan(decl)).coerceIn(-1.0, 1.0)
            val ws = acos(arg)
            val raMj = (24.0 * 60.0 / PI) * 0.0820 * dr *
                (ws * sin(latRad) * sin(decl) + cos(latRad) * cos(decl) * sin(ws))
            val raKwh = raMj / 3.6
            val ghi = (raKwh * kt).coerceIn(0.5, 7.5)
            monthlyGhi.add(ghi)
            val tiltGain = 1.0 + (absLat / 45.0).coerceAtMost(1.0) * 0.12
            (ghi * tiltGain).coerceIn(0.6, 7.8)
        }

        val optimalTilt = (absLat * 0.76 + 3.1).roundToInt().coerceIn(8, 55)
        return OfflineSolarEstimate(
            dailyAverageHsp = monthlyHsp.average(),
            monthlyHsp = monthlyHsp,
            dailyAverageGhi = monthlyGhi.average(),
            monthlyGhi = monthlyGhi,
            optimalTiltDeg = optimalTilt
        )
    }
}
