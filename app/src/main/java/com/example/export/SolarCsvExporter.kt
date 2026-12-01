package com.example.export

import android.content.Context
import com.example.data.local.AppSettings
import com.example.data.local.SolarProjectMapper
import com.example.data.local.SolarProjectWithDetails
import com.example.domain.engine.SolarAdvisorEngine
import com.example.domain.engine.SolarSizingCalculator
import com.example.domain.model.InstallationMode
import com.example.domain.model.MeasurementUnitSystem
import com.example.domain.model.ProjectStatus
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.domain.model.UnitConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exportateur CSV structuré (UTF-8 avec BOM) pour analyse externe sur tableur
 * (Excel, Google Sheets, LibreOffice Calc).
 */
object SolarCsvExporter {

    private val monthLabels = listOf(
        "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
        "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"
    )

    fun buildCsvString(
        input: SolarProjectInput,
        result: SolarSizingResult,
        appSettings: AppSettings = AppSettings()
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM pour ouverture directe avec accents dans Excel
        sb.append('\uFEFF')

        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val unitSystem = appSettings.unitSystem
        val currency = appSettings.currencySymbol
        val pvAudit = SolarAdvisorEngine.evaluatePvCable(
            input = input,
            result = result,
            rooftopAmbientTempC = appSettings.rooftopAmbientTempC,
            maxPvDropPct = appSettings.maxPvVoltageDropPercent,
            safetyCurrentFactor = appSettings.safetyCurrentFactor
        )
        val regBatAudit = if (input.mode != InstallationMode.GRID_TIED) {
            SolarAdvisorEngine.evaluateRegBatteryCable(
                input = input,
                result = result,
                maxBatDropPct = appSettings.maxBatteryVoltageDropPercent,
                safetyCurrentFactor = appSettings.safetyCurrentFactor
            )
        } else null

        fun row(vararg cells: Any?) {
            sb.append(cells.joinToString(",") { escapeCsv(it?.toString().orEmpty()) })
            sb.append("\r\n")
        }

        fun num(value: Double, decimals: Int = 2): String =
            String.format(Locale.US, "%.${decimals}f", value)

        // 1. Métadonnées du projet
        row("SECTION", "PARAMETRE", "VALEUR", "UNITE", "COMMENTAIRE")
        row("PROJET", "Nom du projet", input.name, "", "")
        row("PROJET", "Site / Localisation", input.clientLocationName, "", "")
        row("PROJET", "Architecture", input.mode.label, "", "")
        row("PROJET", "Statut", input.status.label, "", "")
        row("PROJET", "Date de mise à jour", dateFmt.format(Date(input.updatedAt)), "", "")
        row("PROJET", "Régime d'alimentation", input.loadRegime.label, "", "")
        row("PROJET", "Mode de saisie consommation", input.consumptionInputMode.label, "", "")
        row("PROJET", "Source irradiation", input.irradiationSource.label, "", "")
        row("PROJET", "Latitude", input.latitude?.let { num(it, 4) } ?: "", "deg", "")
        row("PROJET", "Longitude", input.longitude?.let { num(it, 4) } ?: "", "deg", "")
        row("PROJET", "GHI locale moyenne", num(input.dailyGhiKwhM2 ?: (input.dailyHsp * 0.91), 2), "kWh/m2/j", "")
        row("PROJET", "HSP plan incliné", num(input.dailyHsp, 2), "kWh/m2/j", "Effective: ${num(result.effectiveDailyHsp, 2)}")
        row("PROJET", "Orientation / Inclinaison", input.orientation.label, "", "Facteur x${num(input.orientation.factor, 2)}")
        row("PROJET", "Système d'unités affichage", unitSystem.label, "", "")
        if (input.notes.isNotBlank()) {
            row("PROJET", "Notes terrain", input.notes, "", "")
        }

        sb.append("\r\n")

        // 2. Dimensionnement photovoltaïque
        row("DIMENSIONNEMENT_PV", "Consommation annuelle retenue", num(result.effectiveAnnualConsumptionKwh, 1), "kWh/an", "")
        row("DIMENSIONNEMENT_PV", "Consommation journalière", num(result.dailyEnergyKwh, 2), "kWh/j", "")
        row("DIMENSIONNEMENT_PV", "Puissance crête requise", num(result.requiredPeakPowerKwc, 2), "kWc", "PR = ${num(result.performanceRatio, 2)}")
        row("DIMENSIONNEMENT_PV", "Nombre de panneaux", result.panelCount, "unites", "Puissance unitaire: ${input.panelPowerWp} Wc")
        row("DIMENSIONNEMENT_PV", "Puissance crête installée", num(result.installedPeakPowerKwc, 2), "kWc", "")
        row("DIMENSIONNEMENT_PV", "Surface nette capteurs", num(result.netPanelSurfaceM2, 2), "m2", "${num(input.panelAreaM2, 2)} m2/panneau")
        row("DIMENSIONNEMENT_PV", "Surface totale avec marge", num(result.totalSurfaceWithMarginM2, 2), "m2", "Marge ${num(input.spacingMarginPercent, 0)}%")
        row("DIMENSIONNEMENT_PV", "Production annuelle estimée", num(result.estimatedAnnualProductionKwh, 1), "kWh/an", "")
        row("DIMENSIONNEMENT_PV", "Taux de couverture", num(result.coverageRatioPercent, 1), "%", "")
        row("DIMENSIONNEMENT_PV", "CO2 évité", num(result.co2AvoidedKgPerYear, 0), "kg/an", "")
        row("DIMENSIONNEMENT_PV", "Onduleur / Convertisseur recommandé", result.recommendedInverterLabel, "VA", "${result.recommendedInverterVa} VA")

        sb.append("\r\n")

        // 3. Stockage, régulation & câblage normatif
        val lengthUnit = unitSystem.lengthSymbol
        val tempUnit = unitSystem.tempSymbol
        val pvDistDisplay = UnitConverter.toDisplayLength(input.pvToRegulatorDistanceM, unitSystem)
        val regBatDistDisplay = UnitConverter.toDisplayLength(input.regToBatteryDistanceM, unitSystem)
        val rooftopTempDisplay = UnitConverter.toDisplayTemperature(appSettings.rooftopAmbientTempC.toDouble(), unitSystem)
        val deratingKt = UnitConverter.rooftopDeratingKt(appSettings.rooftopAmbientTempC)

        row("CABLAGE_ET_STOCKAGE", "Configuration strings PV", "${result.wiringSpec.pvParallelCount}P x ${result.wiringSpec.pvSeriesCount}S", "", result.wiringSpec.pvStrings.joinToString("+"))
        row("CABLAGE_ET_STOCKAGE", "Tension Voc string à froid (-10°C)", num(result.wiringSpec.pvStringVocColdV, 1), "V", "Voc STC: ${num(result.wiringSpec.pvStringVocV, 1)} V")
        row("CABLAGE_ET_STOCKAGE", "Courant PV total", num(result.wiringSpec.pvTotalCurrentA, 1), "A", "")
        row("CABLAGE_ET_STOCKAGE", "Distance PV -> Régulateur/Onduleur", num(pvDistDisplay, 1), lengthUnit, "Type: ${input.pvCableKind.shortLabel}")
        row("CABLAGE_ET_STOCKAGE", "Section câble PV choisie", num(input.pvToRegulatorCableMm2, 1), "mm2", "Min normatif: ${pvAudit.recommendedMm2} mm2")
        row("CABLAGE_ET_STOCKAGE", "Chute de tension PV", num(pvAudit.dropPct, 2), "%", "Max autorisé: ${num(appSettings.maxPvVoltageDropPercent, 1)}% (${if (pvAudit.isCompliant) "Conforme" else "Non conforme"})")
        row("CABLAGE_ET_STOCKAGE", "Température ambiante toiture", num(rooftopTempDisplay, 0), tempUnit, "Facteur déclassement kt = ${num(deratingKt, 2)}")
        row("CABLAGE_ET_STOCKAGE", "Protection DC PV", result.wiringSpec.pvFuseOrBreakerAmps, "A", "")
        row("CABLAGE_ET_STOCKAGE", "Section câble AC / Terre", "${result.wiringSpec.acCableSectionMm2} / ${result.wiringSpec.earthCableSectionMm2}", "mm2", "Disjoncteur AC: ${result.wiringSpec.acBreakerAmps} A")

        if (input.mode != InstallationMode.GRID_TIED && regBatAudit != null) {
            row("CABLAGE_ET_STOCKAGE", "Technologie batterie", input.batteryType.label, "", "DoD max: ${(input.batteryType.maxDod * 100).toInt()}%")
            row("CABLAGE_ET_STOCKAGE", "Autonomie sans soleil", input.autonomyDays, "jours", "")
            row("CABLAGE_ET_STOCKAGE", "Tension bus DC", result.resolvedSystemVoltageV, "V", "")
            row("CABLAGE_ET_STOCKAGE", "Parc batteries requis", result.totalBatteryCount, "unites", "${result.batterySeriesCount}S x ${result.batteryParallelCount}P (${result.batteryUnitVoltageV}V ${result.batteryUnitCapacityAh}Ah)")
            row("CABLAGE_ET_STOCKAGE", "Capacité parc installée", num(result.installedBatteryBankKwh, 2), "kWh", "${num(result.installedBatteryBankAh, 0)} Ah")
            row("CABLAGE_ET_STOCKAGE", "Régulateur MPPT idéal", result.idealRegulatorAmps, "A", "Max PV ${result.idealRegulatorMaxPvV} V")
            row("CABLAGE_ET_STOCKAGE", "Distance Régulateur -> Batteries", num(regBatDistDisplay, 1), lengthUnit, "Type: ${input.regToBatteryCableKind.shortLabel}")
            row("CABLAGE_ET_STOCKAGE", "Section câble Batterie choisie", num(input.regToBatteryCableMm2, 1), "mm2", "Min normatif: ${regBatAudit.recommendedMm2} mm2")
            row("CABLAGE_ET_STOCKAGE", "Chute de tension Batterie", num(regBatAudit.dropPct, 2), "%", "Max autorisé: ${num(appSettings.maxBatteryVoltageDropPercent, 1)}% (${if (regBatAudit.isCompliant) "Conforme" else "Non conforme"})")
        }

        sb.append("\r\n")

        // 4. Économies financières vs réseau classique & Rentabilité
        val roi = result.profitability
        row("RENTABILITE_ROI", "Tarif électricité réseau", num(input.electricityRatePerKwh, 3), "$currency/kWh", "")
        row("RENTABILITE_ROI", "Tarif revente surplus", num(input.feedInTariffPerKwh, 3), "$currency/kWh", "")
        row("RENTABILITE_ROI", "Taux d'autoconsommation", num(input.selfConsumptionPercent, 1), "%", "")
        row("RENTABILITE_ROI", "Abonnement réseau classique", num(roi.classicGridSubscriptionEur, 2), "$currency/an", "Évité en site isolé: ${num(roi.gridAvoidedSubscriptionEur, 2)} $currency/an")
        row("RENTABILITE_ROI", "Facture annuelle sans solaire", num(roi.annualBillBeforeSolar, 2), "$currency/an", "Énergie réseau: ${num(roi.classicGridEnergyCostEur, 2)} $currency/an")
        row("RENTABILITE_ROI", "Coût annuel avec solaire (An 1)", num(roi.annualBillAfterSolar, 2), "$currency/an", "Maintenance: ${num(input.annualMaintenanceCost, 2)} $currency/an")
        row("RENTABILITE_ROI", "Économie nette annuelle (An 1)", num(roi.annualNetSavings, 2), "$currency/an", "Soit ${num(roi.monthlyNetSavings, 2)} $currency/mois (-${num(roi.billReductionPercent, 1)}%)")
        row("RENTABILITE_ROI", "Économie autoconsommation (An 1)", num(roi.annualSelfConsumptionSavings, 2), "$currency/an", "${num(roi.selfConsumedKwhYear1, 0)} kWh autoconsommés")
        row("RENTABILITE_ROI", "Revenu vente surplus (An 1)", num(roi.annualSurplusRevenue, 2), "$currency/an", "${num(roi.surplusExportedKwhYear1, 0)} kWh injectés")
        row("RENTABILITE_ROI", "Coût brut installation", num(roi.estimatedGrossCost, 2), currency, if (roi.isCustomCost) "Devis saisi" else "Estimation auto")
        row("RENTABILITE_ROI", "Aides / Subventions", num(input.subsidyAmount, 2), currency, "")
        row("RENTABILITE_ROI", "Investissement net", num(roi.netInvestment, 2), currency, "")
        row("RENTABILITE_ROI", "Temps de retour sur investissement", roi.paybackFormatted, "", "Exact: ${num(roi.paybackYears, 2)} ans")
        row("RENTABILITE_ROI", "Économies cumulées 5 ans", num(roi.savings5Years, 2), currency, "")
        row("RENTABILITE_ROI", "Économies cumulées 10 ans", num(roi.savings10Years, 2), currency, "")
        row("RENTABILITE_ROI", "Gain net à 25 ans", num(roi.netGain25Years, 2), currency, "ROI 25 ans: ${num(roi.roi25YearsPercent, 1)}%")

        sb.append("\r\n")

        // 5. Bilan mensuel
        row("BILAN_MENSUEL", "Mois", "Production_kWh", "Consommation_kWh", "Bilan_Net_kWh")
        for (i in 0 until 12) {
            val prod = result.monthlyProductionKwh.getOrNull(i) ?: 0.0
            val cons = result.monthlyConsumptionKwh.getOrNull(i) ?: 0.0
            row("BILAN_MENSUEL", monthLabels[i], num(prod, 1), num(cons, 1), num(prod - cons, 1))
        }

        sb.append("\r\n")

        // 6. Projection financière 25 ans
        row(
            "PROJECTION_25_ANS",
            "Annee",
            "Cout_Annuel_Sans_Solaire_$currency",
            "Cout_Annuel_Avec_Solaire_$currency",
            "Cumul_Sans_Solaire_$currency",
            "Cumul_Avec_Solaire_$currency",
            "Economie_Cumulee_$currency"
        )
        roi.yearlyComparison.forEach { pt ->
            val netSavingsCumul = pt.cumulativeCostWithoutSolar - pt.cumulativeCostWithSolar
            row(
                "PROJECTION_25_ANS",
                pt.year,
                num(pt.annualCostWithoutSolar, 2),
                num(pt.annualCostWithSolar, 2),
                num(pt.cumulativeCostWithoutSolar, 2),
                num(pt.cumulativeCostWithSolar, 2),
                num(netSavingsCumul, 2)
            )
        }

        // 7. Liste des équipements (si définie)
        if (input.appliances.isNotEmpty()) {
            sb.append("\r\n")
            row(
                "EQUIPEMENTS",
                "Nom",
                "Quantite",
                "Puissance_Unitaire_W",
                "Puissance_Totale_W",
                "Tension_V",
                "Heures_Par_Jour",
                "Energie_kWh_Jour",
                "Courant_Estime_A",
                "Essentiel"
            )
            input.appliances.forEach { app ->
                row(
                    "EQUIPEMENTS",
                    app.name,
                    app.quantity,
                    app.powerWatts,
                    app.totalPowerWatts,
                    app.voltageV,
                    num(app.hoursPerDay, 1),
                    num(app.dailyKwh, 3),
                    num(app.estimatedCurrentA, 2),
                    if (app.isEssential) "Oui" else "Non"
                )
            }
        }

        return sb.toString()
    }

    private fun escapeCsv(raw: String): String {
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        if (!needsQuotes) return raw
        return "\"${raw.replace("\"", "\"\"")}\""
    }

    suspend fun exportFromRoomDetails(
        context: Context,
        details: SolarProjectWithDetails,
        result: SolarSizingResult? = null,
        appSettings: AppSettings = AppSettings()
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val input = SolarProjectMapper.toInput(details)
            val sizing = result ?: SolarSizingCalculator.calculate(input, appSettings.defaultGridSubscriptionAnnual)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = details.project.name
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .ifBlank { "projet_solaire" }
                .take(32)
            val suffix = if (input.status == ProjectStatus.COMPLETED) "_FINALISE" else ""
            val file = File(exportDir, "AESOLTEC_Solaris_${safeName}${suffix}.csv")
            FileOutputStream(file).use { out ->
                out.write(buildCsvString(input, sizing, appSettings).toByteArray(Charsets.UTF_8))
                out.flush()
            }
            file
        }
    }

    suspend fun exportToCacheFile(
        context: Context,
        input: SolarProjectInput,
        result: SolarSizingResult,
        appSettings: AppSettings = AppSettings()
    ): Result<File> {
        val mapped = SolarProjectMapper.toEntities(input, result)
        val details = SolarProjectWithDetails(
            project = mapped.project,
            appliances = mapped.appliances,
            systemConfig = mapped.systemConfig
        )
        return exportFromRoomDetails(context, details, result, appSettings)
    }

    suspend fun writeRoomDetailsToStream(
        details: SolarProjectWithDetails,
        result: SolarSizingResult,
        outputStream: OutputStream,
        appSettings: AppSettings = AppSettings()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val input = SolarProjectMapper.toInput(details)
            outputStream.write(buildCsvString(input, result, appSettings).toByteArray(Charsets.UTF_8))
            outputStream.flush()
        }
    }

    suspend fun writeCsvToStream(
        input: SolarProjectInput,
        result: SolarSizingResult,
        outputStream: OutputStream,
        appSettings: AppSettings = AppSettings()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            outputStream.write(buildCsvString(input, result, appSettings).toByteArray(Charsets.UTF_8))
            outputStream.flush()
        }
    }
}
