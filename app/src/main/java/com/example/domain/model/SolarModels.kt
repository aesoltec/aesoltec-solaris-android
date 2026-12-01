package com.example.domain.model

enum class InstallationMode(
    val label: String,
    val shortLabel: String,
    val description: String,
    val defaultPr: Double,
    val defaultSelfConsumption: Double
) {
    GRID_TIED(
        label = "Raccordé au réseau",
        shortLabel = "Réseau",
        description = "Autoconsommation avec revente ou injection du surplus",
        defaultPr = 0.80,
        defaultSelfConsumption = 65.0
    ),
    OFF_GRID(
        label = "Site isolé (Autonome)",
        shortLabel = "Isolé",
        description = "Autonomie totale avec parc batteries, régulateur MPPT et convertisseur",
        defaultPr = 0.68,
        defaultSelfConsumption = 100.0
    ),
    HYBRID(
        label = "Hybride (Réseau + Batteries)",
        shortLabel = "Hybride",
        description = "Autoconsommation optimisée avec stockage batterie et secours réseau",
        defaultPr = 0.74,
        defaultSelfConsumption = 88.0
    )
}

enum class MeterPhase(val label: String, val shortLabel: String, val lineVoltageV: Int) {
    MONO("Monophasé (230 V)", "Monophasé", 230),
    TRIPHASE("Triphasé (400 V)", "Triphasé", 400)
}

enum class LoadRegime(
    val label: String,
    val shortLabel: String,
    val isDc: Boolean,
    val nominalVoltageV: Int,
    val isThreePhase: Boolean,
    val prBonus: Double
) {
    DC_12V("12 V DC (Courant continu)", "12V DC", true, 12, false, 0.07),
    DC_24V("24 V DC (Courant continu)", "24V DC", true, 24, false, 0.07),
    DC_48V("48 V DC (Courant continu)", "48V DC", true, 48, false, 0.08),
    AC_230V("230 V AC (Monophasé)", "230V AC", false, 230, false, 0.0),
    AC_400V_TRI("400 V AC (Triphasé)", "Triphasé", false, 400, true, -0.02)
}

enum class ConsumptionInputMode(val label: String) {
    ANNUAL("Saisie kWh/an"),
    METER("Compteur (A)"),
    APPLIANCES("Équipements")
}

enum class ProjectStatus(val label: String) {
    IN_PROGRESS("En cours"),
    COMPLETED("Finalisé")
}

enum class BatteryType(val label: String, val shortLabel: String, val maxDod: Double, val costPerKwh: Double) {
    LIFEPO4("Lithium LiFePO4 (85% DoD)", "LiFePO4", 0.85, 480.0),
    LEAD_GEL("Plomb Gel / AGM (50% DoD)", "Plomb Gel", 0.50, 260.0)
}

enum class OrientationPreset(val label: String, val factor: Double) {
    SOUTH_30("Plein Sud • 30° (Optimal)", 1.00),
    SOUTH_15("Plein Sud • 15° (Toiture faible pente)", 0.96),
    SE_SW_30("Sud-Est / Sud-Ouest • 30°", 0.94),
    EAST_WEST("Est / Ouest • 25°", 0.84),
    FLAT("À plat • 0° à 5°", 0.89),
    CUSTOM_VERTICAL("Façade / Ombrage partiel", 0.72)
}

enum class IrradiationSource(val label: String) {
    PRESET("Base hors-ligne régionale"),
    GPS_ONLINE("GPS + PVGIS / Satellite (En ligne)"),
    GPS_OFFLINE("GPS + Modèle astronomique (Hors-ligne)"),
    MANUAL("Saisie manuelle")
}

enum class CableKind(val label: String, val shortLabel: String, val isRigid: Boolean) {
    SOLAR_FLEX_H1Z2Z2("Souple solaire H1Z2Z2-K (EN 50618)", "Souple solaire", false),
    FLEXIBLE_CU("Cuivre souple multibrin (H07V-K)", "Souple multibrin", false),
    RIGID_CU("Câble rigide (U1000R2V / H07VU)", "Rigide", true)
}

data class SolarZonePreset(
    val id: String,
    val name: String,
    val region: String,
    val dailyHsp: Double,
    val optimalTiltDeg: Int,
    val latitude: Double,
    val longitude: Double,
    val monthlyWeights: List<Double>
)

object OfflineSolarAtlas {
    private val northernMidWeights = listOf(0.42, 0.64, 0.95, 1.22, 1.42, 1.56, 1.60, 1.44, 1.15, 0.78, 0.46, 0.36)
    private val medWeights = listOf(0.55, 0.74, 1.02, 1.20, 1.38, 1.50, 1.55, 1.40, 1.14, 0.84, 0.58, 0.48)
    private val tropicalWeights = listOf(0.96, 1.02, 1.08, 1.08, 1.02, 0.96, 0.94, 0.96, 1.00, 1.02, 0.98, 0.94)
    private val saharaSahelWeights = listOf(0.84, 0.94, 1.06, 1.12, 1.14, 1.12, 1.08, 1.04, 1.02, 0.96, 0.86, 0.80)

    val zones: List<SolarZonePreset> = listOf(
        SolarZonePreset("fr_sud", "Marseille / Côte d'Azur", "France Sud-Est", 4.65, 32, 43.30, 5.37, medWeights),
        SolarZonePreset("fr_so", "Toulouse / Bordeaux", "France Sud-Ouest", 4.10, 32, 43.60, 1.44, northernMidWeights),
        SolarZonePreset("fr_lyon", "Lyon / Auvergne-Rhône", "France Centre-Est", 3.85, 35, 45.76, 4.83, northernMidWeights),
        SolarZonePreset("fr_ouest", "Nantes / Rennes", "France Grand-Ouest", 3.60, 35, 47.22, -1.55, northernMidWeights),
        SolarZonePreset("fr_paris", "Paris / Île-de-France", "France Nord-Centre", 3.40, 35, 48.86, 2.35, northernMidWeights),
        SolarZonePreset("fr_est", "Strasbourg / Lille", "France Nord-Est", 3.25, 36, 48.57, 7.75, northernMidWeights),
        SolarZonePreset("fr_alpes", "Haute-Savoie / Montagne", "Zone Alpine", 4.15, 40, 45.90, 6.12, medWeights),
        SolarZonePreset("ma_casa", "Casablanca / Rabat", "Maghreb Littoral", 5.25, 30, 33.57, -7.59, medWeights),
        SolarZonePreset("ma_marrakech", "Marrakech / Ouarzazate", "Maghreb Intérieur", 5.85, 28, 31.63, -7.98, saharaSahelWeights),
        SolarZonePreset("dz_tunis", "Alger / Tunis", "Afrique du Nord", 5.15, 31, 36.75, 3.06, medWeights),
        SolarZonePreset("sn_dakar", "Dakar / Bamako", "Afrique de l'Ouest", 5.75, 15, 14.72, -17.47, saharaSahelWeights),
        SolarZonePreset("ci_abidjan", "Abidjan / Yaoundé", "Zone Équatoriale", 4.80, 10, 5.36, -4.01, tropicalWeights),
        SolarZonePreset("dom_antilles", "Guadeloupe / Martinique", "Antilles (DOM)", 5.20, 15, 16.24, -61.53, tropicalWeights),
        SolarZonePreset("dom_reunion", "La Réunion / Mayotte", "Océan Indien", 5.35, 20, -20.88, 55.45, tropicalWeights)
    )

    fun findById(id: String): SolarZonePreset = zones.firstOrNull { it.id == id } ?: zones.first()
}

data class ApplianceItem(
    val id: String,
    val name: String,
    val powerWatts: Int,
    val hoursPerDay: Double,
    val quantity: Int = 1,
    val voltageV: Int = 230,
    val isEssential: Boolean = true
) {
    val totalPowerWatts: Int get() = powerWatts * quantity
    val dailyKwh: Double get() = (powerWatts * hoursPerDay * quantity) / 1000.0
    val estimatedCurrentA: Double get() = if (voltageV > 0) totalPowerWatts.toDouble() / voltageV else 0.0
}

object OfflineApplianceCatalog {
    val voltageOptions = listOf(12, 24, 48, 230, 400)
    val presets: List<ApplianceItem> = listOf(
        ApplianceItem("led", "Éclairage LED (maison)", 60, 5.0, 1, 230),
        ApplianceItem("fridge", "Réfrigérateur A++", 95, 8.0, 1, 230),
        ApplianceItem("freezer", "Congélateur coffre", 120, 8.0, 1, 230),
        ApplianceItem("router", "Box Internet / Routeur 4G", 18, 24.0, 1, 12),
        ApplianceItem("laptop", "Ordinateur portable / Bureau", 65, 5.0, 1, 230),
        ApplianceItem("tv", "Téléviseur LED", 85, 4.0, 1, 230),
        ApplianceItem("pump", "Pompe à eau immergée", 750, 1.5, 1, 230),
        ApplianceItem("washer", "Lave-linge (cycle éco)", 1200, 1.0, 1, 230),
        ApplianceItem("ac", "Climatisation Inverter", 950, 5.0, 1, 230),
        ApplianceItem("heat_pump", "Pompe à chaleur / Chauffage", 1800, 4.0, 1, 230),
        ApplianceItem("ev_charger", "Recharge véhicule / Vélo", 2200, 2.0, 1, 230)
    )
}

data class PanelPreset(
    val id: String,
    val label: String,
    val powerWp: Int,
    val areaM2: Double,
    val efficiencyPercent: Double
)

object OfflinePanelCatalog {
    val presets = listOf(
        PanelPreset("p100", "100 Wc • Nomade (0.65 m²)", 100, 0.65, 15.4),
        PanelPreset("p400", "400 Wc • Standard (1.95 m²)", 400, 1.95, 20.5),
        PanelPreset("p450", "450 Wc • Haut rendement (2.05 m²)", 450, 2.05, 21.9),
        PanelPreset("p500", "500 Wc • Bifacial (2.22 m²)", 500, 2.22, 22.5),
        PanelPreset("p550", "550 Wc • Grand format (2.58 m²)", 550, 2.58, 21.3)
    )
}

object OfflineBatteryCatalog {
    val unitVoltages = listOf(2, 6, 12, 24, 48)
    val unitCapacitiesAh = listOf(7, 9, 50, 100, 150, 200, 250, 300, 500)
    val meterAmperages = listOf(15, 20, 30, 32, 45, 60, 63, 90)
    val pvCableSectionsMm2 = listOf(1.5, 2.5, 4.0, 6.0, 10.0, 16.0, 25.0, 35.0)
    val batteryCableSectionsMm2 = listOf(1.5, 2.5, 4.0, 6.0, 10.0, 16.0, 25.0, 35.0, 50.0, 70.0, 95.0)
}

data class SolarProjectInput(
    val id: Long = 0L,
    val name: String = "Projet Solaire",
    val clientLocationName: String = "Marseille / Côte d'Azur",
    val mode: InstallationMode = InstallationMode.GRID_TIED,
    val status: ProjectStatus = ProjectStatus.IN_PROGRESS,
    val loadRegime: LoadRegime = LoadRegime.AC_230V,
    val consumptionInputMode: ConsumptionInputMode = ConsumptionInputMode.ANNUAL,
    val annualConsumptionKwh: Double = 4800.0,
    val appliances: List<ApplianceItem> = emptyList(),
    // Meter specs for non-off-grid (Grid-Tied / Hybrid)
    val meterPhase: MeterPhase = MeterPhase.MONO,
    val meterAmperageA: Int = 30,
    val meterLoadFactorPercent: Double = 10.0,
    // Solar resource
    val zoneId: String = "fr_sud",
    val dailyHsp: Double = 4.65,
    val dailyGhiKwhM2: Double? = null,
    val optimalTiltDeg: Int? = null,
    val monthlyHsp: List<Double> = emptyList(),
    val irradiationSource: IrradiationSource = IrradiationSource.PRESET,
    val latitude: Double? = 43.30,
    val longitude: Double? = 5.37,
    val orientation: OrientationPreset = OrientationPreset.SOUTH_30,
    val panelPowerWp: Int = 450,
    val panelAreaM2: Double = 2.05,
    val spacingMarginPercent: Double = 15.0,
    val customPr: Double? = null,
    // Off-grid / Hybrid battery & BOS fields
    val autonomyDays: Int = 3,
    val batteryType: BatteryType = BatteryType.LIFEPO4,
    val systemVoltageV: Int = 0, // 0 = Auto
    val batteryUnitVoltageV: Int = 12,
    val batteryUnitCapacityAh: Int = 150,
    val peakLoadWatts: Int = 2500,
    // Wiring choices & distances for professional compliance audit
    val pvToRegulatorDistanceM: Double = 10.0,
    val pvToRegulatorCableMm2: Double = 6.0,
    val pvCableKind: CableKind = CableKind.SOLAR_FLEX_H1Z2Z2,
    val regToBatteryDistanceM: Double = 1.5,
    val regToBatteryCableMm2: Double = 25.0,
    val regToBatteryCableKind: CableKind = CableKind.FLEXIBLE_CU,
    // Profitability / ROI fields
    val electricityRatePerKwh: Double = 0.25,
    val feedInTariffPerKwh: Double = 0.12,
    val selfConsumptionPercent: Double = 65.0,
    val customInstallationCost: Double? = null,
    val subsidyAmount: Double = 0.0,
    val annualInflationPercent: Double = 3.0,
    val annualMaintenanceCost: Double = 60.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val cloudId: String = "",
    val ownerUserId: String = "",
    val lastSyncedAt: Long = 0L
)

data class YearlyCostPoint(
    val year: Int,
    val annualCostWithoutSolar: Double,
    val annualCostWithSolar: Double,
    val cumulativeCostWithoutSolar: Double,
    val cumulativeCostWithSolar: Double
)

data class ProfitabilityResult(
    val estimatedGrossCost: Double,
    val isCustomCost: Boolean,
    val netInvestment: Double,
    val annualBillBeforeSolar: Double,
    val annualBillAfterSolar: Double,
    val annualSelfConsumptionSavings: Double,
    val annualSurplusRevenue: Double,
    val annualNetSavings: Double,
    val paybackYears: Double,
    val paybackFormatted: String,
    val netGain25Years: Double,
    val roi25YearsPercent: Double,
    val yearlyComparison: List<YearlyCostPoint>,
    val monthlyNetSavings: Double = annualNetSavings / 12.0,
    val billReductionPercent: Double = if (annualBillBeforeSolar > 0.0) {
        ((annualNetSavings / annualBillBeforeSolar) * 100.0).coerceIn(-100.0, 100.0)
    } else 0.0,
    val classicGridEnergyCostEur: Double = annualBillBeforeSolar,
    val classicGridSubscriptionEur: Double = 0.0,
    val gridAvoidedSubscriptionEur: Double = 0.0,
    val selfConsumedKwhYear1: Double = 0.0,
    val surplusExportedKwhYear1: Double = 0.0,
    val residualGridKwhYear1: Double = 0.0,
    val residualGridCostYear1: Double = 0.0,
    val savings5Years: Double = annualNetSavings * 5.0,
    val savings10Years: Double = annualNetSavings * 10.0
)

data class WiringSpec(
    val pvStrings: List<Int>,
    val pvSeriesCount: Int,
    val pvParallelCount: Int,
    val pvStringVocV: Double,
    val pvStringVocColdV: Double,
    val pvStringVmpV: Double,
    val pvTotalCurrentA: Double,
    val pvCableSectionMm2: Int,
    val pvFuseOrBreakerAmps: Int,
    val batteryCableSectionMm2: Int,
    val batteryFuseAmps: Int,
    val acCableSectionMm2: Int,
    val acBreakerAmps: Int,
    val earthCableSectionMm2: Int
)

data class SolarSizingResult(
    val effectiveAnnualConsumptionKwh: Double,
    val dailyEnergyKwh: Double,
    val meterSubscribedKva: Double,
    val effectiveDailyHsp: Double,
    val performanceRatio: Double,
    val requiredPeakPowerKwc: Double,
    val panelCount: Int,
    val installedPeakPowerKwc: Double,
    val netPanelSurfaceM2: Double,
    val totalSurfaceWithMarginM2: Double,
    val estimatedAnnualProductionKwh: Double,
    val coverageRatioPercent: Double,
    val monthlyProductionKwh: List<Double>,
    val monthlyConsumptionKwh: List<Double>,
    // Battery sizing
    val resolvedSystemVoltageV: Int,
    val usableBatteryKwh: Double,
    val totalBatteryKwh: Double,
    val batteryCapacityAh: Double,
    val batteryUnitVoltageV: Int,
    val batteryUnitCapacityAh: Int,
    val batterySeriesCount: Int,
    val batteryParallelCount: Int,
    val totalBatteryCount: Int,
    val installedBatteryBankKwh: Double,
    val installedBatteryBankAh: Double,
    // Regulator & Inverter sizing
    val recommendedInverterVa: Int,
    val recommendedInverterLabel: String,
    val recommendedMpptAmps: Int,
    val idealRegulatorAmps: Int,
    val idealRegulatorMaxPvV: Int,
    val idealRegulatorLabel: String,
    val loadRegime: LoadRegime,
    val estimatedLoadCurrentA: Double,
    val regimeAdjustmentNote: String,
    val wiringSpec: WiringSpec,
    val co2AvoidedKgPerYear: Double,
    val profitability: ProfitabilityResult
)

data class SolarProjectSummary(
    val id: Long,
    val name: String,
    val locationName: String,
    val mode: InstallationMode,
    val status: ProjectStatus,
    val annualConsumptionKwh: Double,
    val installedPeakPowerKwc: Double,
    val panelCount: Int,
    val netSurfaceM2: Double,
    val totalSurfaceM2: Double,
    val paybackFormatted: String,
    val updatedAt: Long,
    val loadRegime: LoadRegime = LoadRegime.AC_230V,
    val systemVoltageV: Int = 48,
    val cloudId: String = "",
    val isSynced: Boolean = false
)

data class AutonomyDayPoint(
    val day: Int,
    val remainingPercent: Double,
    val remainingKwh: Double,
    val isAboveDodLimit: Boolean
)

data class AutonomySimulationResult(
    val simulatedDaysWithoutSun: Int,
    val requiredBatteryCount: Int,
    val requiredSeriesCount: Int,
    val requiredParallelCount: Int,
    val requiredBankKwh: Double,
    val requiredBankAh: Double,
    val usableEnergyKwh: Double,
    val exactAutonomyHours: Double,
    val exactAutonomyDays: Double,
    val deltaBatteriesVsCurrent: Int,
    val estimatedBatteryCostDeltaEur: Double,
    val minSafeSocPercent: Double,
    val dayByDayReserve: List<AutonomyDayPoint>
)

data class SimpleSizingSummary(
    val hasAppliances: Boolean,
    val totalAppliancePowerW: Int,
    val totalApplianceEnergyWh: Double,
    val energyToProduceKwh: Double,
    val pvArrayPowerWp: Int,
    val pvArrayPowerKwc: Double,
    val panelCount: Int,
    val chargeCurrentAmps: Double,
    val batteryCapacityAh: Double,
    val batteryCount: Int,
    val batteryParallelStrings: Int,
    val batteriesPerSeries: Int,
    val regulatorCount: Int,
    val regulatorAmps: Int,
    val inverterPowerWatts: Int,
    val inverterPowerVa: Int
)
