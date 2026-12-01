package com.example.domain.engine

import com.example.domain.model.BatteryType
import com.example.domain.model.InstallationMode
import com.example.domain.model.LoadRegime
import com.example.domain.model.MeasurementUnitSystem
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.domain.model.UnitConverter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

enum class AdviceSeverity { INFO, SUCCESS, WARNING }

data class PracticalAdviceItem(
    val id: String,
    val category: String,
    val title: String,
    val body: String,
    val severity: AdviceSeverity
)

data class PracticalAdviceModule(
    val id: String,
    val title: String,
    val subtitle: String,
    val tips: List<String>
)

data class CableAuditMetrics(
    val currentA: Double,
    val designCurrentA: Double,
    val voltageV: Double,
    val distanceM: Double,
    val selectedMm2: Double,
    val recommendedMm2: Int,
    val effectiveIzA: Double,
    val dropV: Double,
    val dropPct: Double,
    val maxDropPct: Double,
    val isRigid: Boolean
) {
    val isCompliant: Boolean
        get() = !isRigid && effectiveIzA >= designCurrentA && dropPct <= maxDropPct
}

object SolarAdvisorEngine {

    // Base current-carrying capacity Iz0 at 30°C free air (IEC 60364-5-52 / NF C 15-100)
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

    private fun fmtMm2(mm2: Double): String {
        return if (mm2 % 1.0 == 0.0) mm2.toInt().toString() else String.format(Locale.FRANCE, "%.1f", mm2)
    }

    fun analyzeProject(
        input: SolarProjectInput,
        result: SolarSizingResult,
        unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
        rooftopAmbientTempC: Int = 60,
        maxPvDropPct: Double = 3.0,
        maxBatDropPct: Double = 1.5,
        safetyCurrentFactor: Double = 1.25
    ): List<PracticalAdviceItem> {
        val list = mutableListOf<PracticalAdviceItem>()
        val wiring = result.wiringSpec

        // 1. Module granularity vs BOS / failure-point complexity (purely architectural ratio, not tied to fixed Wp)
        val std450Count = ceil((result.installedPeakPowerKwc * 1000.0) / 450.0).toInt().coerceAtLeast(1)
        if (result.panelCount >= 16 && result.panelCount >= std450Count * 2) {
            list.add(
                PracticalAdviceItem(
                    id = "bad_panel_power_choice",
                    category = "Optimisation champ PV",
                    title = "Multiplication excessive des modules (${result.panelCount} × ${input.panelPowerWp} Wc)",
                    body = "L'utilisation de modules de ${input.panelPowerWp} Wc double au moins le nombre de panneaux par rapport à des modules standard 450 Wc (~$std450Count unités) pour ${String.format(Locale.FRANCE, "%.1f", result.installedPeakPowerKwc)} kWc. Cela augmente fortement les connecteurs MC4 (points chauds), la structure, l'emprise au sol et les pertes de câblage.",
                    severity = AdviceSeverity.WARNING
                )
            )
        }

        // 2. Battery bank parallel balance & C-rate audit (UTE C 15-712-2)
        if (input.mode != InstallationMode.GRID_TIED && result.totalBatteryCount > 0) {
            val maxParallelNormative = 4
            if (result.batteryParallelCount > maxParallelNormative) {
                list.add(
                    PracticalAdviceItem(
                        id = "bad_battery_unit_choice",
                        category = "Architecture batteries (UTE C 15-712-2)",
                        title = "${result.batteryParallelCount} branches en parallèle (> $maxParallelNormative max recommandées)",
                        body = "Le parc totalise ${result.totalBatteryCount} éléments (${result.batteryUnitVoltageV}V ${result.batteryUnitCapacityAh}Ah) en ${result.batterySeriesCount}S × ${result.batteryParallelCount}P pour ${result.installedBatteryBankAh.roundToInt()} Ah. Au-delà de 3 à 4 branches parallèles, les courants se déséquilibrent, accélérant le vieillissement et compliquant les protections. Optez pour des éléments de plus forte capacité unitaire (2V OPzS/OPzV, 12V 200–300 Ah ou rack 48V).",
                        severity = AdviceSeverity.WARNING
                    )
                )
            }

            // C-rate check against battery chemistry (Peukert C5/C10 for Lead-Acid, BMS limit for LiFePO4)
            val maxDischargeA = if (result.recommendedInverterVa > 0) {
                result.recommendedInverterVa / (result.resolvedSystemVoltageV * 0.90)
            } else {
                result.estimatedLoadCurrentA
            }
            val bankAh = result.installedBatteryBankAh.coerceAtLeast(1.0)
            val cRate = maxDischargeA / bankAh
            if (input.batteryType == BatteryType.LEAD_GEL && cRate > 0.20) {
                list.add(
                    PracticalAdviceItem(
                        id = "battery_crate_lead",
                        category = "Régime de décharge (Peukert)",
                        title = "Courant de décharge élevé (${String.format(Locale.FRANCE, "%.2f", cRate)}C > C5)",
                        body = "À ${maxDischargeA.roundToInt()} A sur ${bankAh.roundToInt()} Ah en Plomb Gel/AGM, le taux de décharge dépasse C5 (0,2C). L'effet Peukert réduit la capacité réellement utilisable et écourte la durée de vie ; augmentez la capacité ou passez en LiFePO4.",
                        severity = AdviceSeverity.WARNING
                    )
                )
            } else if (input.batteryType == BatteryType.LIFEPO4 && cRate > 0.80) {
                list.add(
                    PracticalAdviceItem(
                        id = "battery_crate_lfp",
                        category = "BMS Lithium",
                        title = "Fort appel en décharge (${String.format(Locale.FRANCE, "%.2f", cRate)}C)",
                        body = "Vérifiez que le BMS de chaque module LiFePO4 supporte un courant continu de ${maxDischargeA.roundToInt()} A (soit ${(maxDischargeA / result.batteryParallelCount.coerceAtLeast(1)).roundToInt()} A par branche).",
                        severity = AdviceSeverity.INFO
                    )
                )
            }
        }

        // 3. Regulator <-> Battery Distance & Cable Audit (UTE C 15-712-2 & NF C 15-100)
        if (input.mode != InstallationMode.GRID_TIED) {
            val regAudit = evaluateRegBatteryCable(
                input = input,
                result = result,
                maxBatDropPct = maxBatDropPct,
                safetyCurrentFactor = safetyCurrentFactor
            )
            val regCurrentA = regAudit.currentA
            val recBatMm2 = regAudit.recommendedMm2

            // Voltage-sensing accuracy & UTE C 15-712-2 proximity check (voltage drop > 0.25V or L > 2.5m skews MPPT charging stages)
            if (input.regToBatteryDistanceM > 2.5 && (regAudit.dropPct > 1.0 || regAudit.dropV > 0.25)) {
                val distLabel = UnitConverter.formatLength(input.regToBatteryDistanceM, unitSystem, 1)
                val maxRecDist = "${UnitConverter.formatLength(1.5, unitSystem, 1)} à ${UnitConverter.formatLength(2.0, unitSystem, 1)}"
                list.add(
                    PracticalAdviceItem(
                        id = "bad_reg_bat_distance",
                        category = "Distance Régulateur ↔ Batterie",
                        title = "Liaison trop longue : $distLabel (ΔU = ${String.format(Locale.FRANCE, "%.2f", regAudit.dropV)} V / ${String.format(Locale.FRANCE, "%.1f", regAudit.dropPct)}%)",
                        body = "Selon l'UTE C 15-712-2, le régulateur MPPT doit être implanté au plus près des batteries (≤ $maxRecDist). À cette distance pour ${regCurrentA.roundToInt()} A sous ${regAudit.voltageV.roundToInt()} V, la chute de tension fausse les seuils d'absorption/floating, sous-charge les batteries et impose une section de ${if (recBatMm2 == 2) "2,5" else recBatMm2} mm².",
                        severity = AdviceSeverity.WARNING
                    )
                )
            }

            // Conductor rigidity, ampacity (Iz >= safetyFactor * I), and maxBatDropPct voltage drop check
            if (!regAudit.isCompliant) {
                val reasons = buildList {
                    if (regAudit.isRigid) {
                        add("conducteur RIGIDE non adapté aux borniers batteries/MPPT (risque de desserrage par fluage thermique, fatigue mécanique et mauvais sertissage)")
                    }
                    if (regAudit.effectiveIzA < regAudit.designCurrentA) {
                        add("courant admissible corrigé Iz = ${String.format(Locale.FRANCE, "%.0f", regAudit.effectiveIzA)} A < ${String.format(Locale.FRANCE, "%.2f", safetyCurrentFactor)} × I (${regAudit.designCurrentA.roundToInt()} A requis par NF C 15-100 -> surchauffe dangereuse)")
                    }
                    if (regAudit.dropPct > regAudit.maxDropPct) {
                        add("chute de tension ${String.format(Locale.FRANCE, "%.1f", regAudit.dropPct)}% > ${String.format(Locale.FRANCE, "%.1f", maxBatDropPct)}% admissible")
                    }
                }.joinToString(" ; ")
                list.add(
                    PracticalAdviceItem(
                        id = "bad_reg_bat_cable",
                        category = "Câble Régulateur ↔ Batterie",
                        title = "Câble non conforme : ${fmtMm2(input.regToBatteryCableMm2)} mm² ${input.regToBatteryCableKind.shortLabel}",
                        body = "Non-conformité : $reasons. Utilisez du cuivre SOUPLE multibrin classe 5 (H07V-K / H07RN-F) de section ${maxOf(wiring.batteryCableSectionMm2, recBatMm2)} mm² avec cosses serties et fusible ${wiring.batteryFuseAmps} A.",
                        severity = AdviceSeverity.WARNING
                    )
                )
            }
        }

        // 4. PV <-> Regulator/Inverter Cable Audit (UTE C 15-712-1 / IEC 62548 / EN 50618)
        val pvAudit = evaluatePvCable(
            input = input,
            result = result,
            rooftopAmbientTempC = rooftopAmbientTempC,
            maxPvDropPct = maxPvDropPct,
            safetyCurrentFactor = safetyCurrentFactor
        )
        val recPvMm2 = pvAudit.recommendedMm2
        val roofTempLabel = UnitConverter.formatTemperature(rooftopAmbientTempC, unitSystem)

        if (!pvAudit.isCompliant) {
            val reasons = buildList {
                if (pvAudit.isRigid) {
                    add("câble RIGIDE proscrit en DC photovoltaïque (non conforme EN 50618 / UTE C 15-712-1 : non résistant aux UV/intempéries et incompatible avec le sertissage MC4 -> risque d'arc électrique DC)")
                }
                if (pvAudit.effectiveIzA < pvAudit.designCurrentA) {
                    add("Iz corrigé ($roofTempLabel + groupement) = ${String.format(Locale.FRANCE, "%.1f", pvAudit.effectiveIzA)} A < ${String.format(Locale.FRANCE, "%.2f", safetyCurrentFactor)} × Isc (${String.format(Locale.FRANCE, "%.1f", pvAudit.designCurrentA)} A)")
                }
                if (pvAudit.dropPct > pvAudit.maxDropPct) {
                    add("chute de tension à chaud ${String.format(Locale.FRANCE, "%.1f", pvAudit.dropPct)}% > ${String.format(Locale.FRANCE, "%.1f", maxPvDropPct)}% max UTE C 15-712-1")
                }
            }.joinToString(" ; ")
            list.add(
                PracticalAdviceItem(
                    id = "bad_pv_cable",
                    category = "Câble Panneaux PV (UTE C 15-712-1)",
                    title = "Liaison PV non conforme : ${fmtMm2(input.pvToRegulatorCableMm2)} mm² ${input.pvCableKind.shortLabel}",
                    body = "Problème détecté : $reasons. Adoptez du câble solaire souple étamé double isolation H1Z2Z2-K (EN 50618) de ${if (recPvMm2 == 2) "2,5" else recPvMm2} mm² minimum (objectif idéal ≤ 1% de chute).",
                    severity = AdviceSeverity.WARNING
                )
            )
        } else if (pvAudit.dropPct > 1.0) {
            list.add(
                PracticalAdviceItem(
                    id = "pv_drop_opt",
                    category = "Rendement câblage PV",
                    title = "Chute de tension PV à ${String.format(Locale.FRANCE, "%.1f", pvAudit.dropPct)}% (conforme ≤ ${String.format(Locale.FRANCE, "%.1f", maxPvDropPct)}%)",
                    body = "La liaison PV respecte la limite normative de ${String.format(Locale.FRANCE, "%.1f", maxPvDropPct)}%, mais passer à la section supérieure réduirait la chute sous le seuil optimal de 1%.",
                    severity = AdviceSeverity.INFO
                )
            )
        }

        // 5. High current / Voltage drop advice in 12V DC
        if (input.loadRegime == LoadRegime.DC_12V && result.estimatedLoadCurrentA > 35.0) {
            val maxLen3m = UnitConverter.formatLength(3.0, unitSystem, 1)
            list.add(
                PracticalAdviceItem(
                    id = "high_curr_12v",
                    category = "Câblage & Régime",
                    title = "Intensité élevée en 12V DC (${String.format(Locale.FRANCE, "%.0f", result.estimatedLoadCurrentA)} A)",
                    body = "À cette intensité, limitez les longueurs de câbles sous $maxLen3m ou passez en 24V / 48V DC pour diviser les pertes Joule par 2 à 4.",
                    severity = AdviceSeverity.WARNING
                )
            )
        }

        // 6. Inductive motor inrush surge warning (3x - 7x)
        val hasMotorAppliances = input.appliances.any { app ->
            val n = app.name.lowercase(Locale.FRANCE)
            app.id in setOf("pump", "fridge", "freezer", "washer", "ac", "heat_pump") ||
                n.contains("pompe") || n.contains("moteur") || n.contains("frigo") ||
                n.contains("réfrig") || n.contains("cong") || n.contains("clim") || n.contains("compresseur")
        }
        if (input.mode != InstallationMode.GRID_TIED && hasMotorAppliances && result.recommendedInverterVa > 0) {
            list.add(
                PracticalAdviceItem(
                    id = "motor_inrush",
                    category = "Charges inductives",
                    title = "Pointe de démarrage moteurs (3× à 7×)",
                    body = "Vos équipements comportent des moteurs/compresseurs. Vérifiez que l'onduleur (${result.recommendedInverterVa} VA) accepte une puissance crête transitoire ≥ ${(result.recommendedInverterVa * 2)} W pendant 2 à 5 secondes au démarrage.",
                    severity = AdviceSeverity.INFO
                )
            )
        }

        // 7. Cold weather Voc check & Hot cell Vmp check (70°C / 158°F)
        val vmpHot70C = wiring.pvStringVmpV * 0.84
        val coldMinLabel = UnitConverter.formatTemperature(-10, unitSystem)
        val coldMaxLabel = UnitConverter.formatTemperature(-15, unitSystem)
        val hotCellLabel = UnitConverter.formatTemperature(70, unitSystem)
        if (input.mode != InstallationMode.GRID_TIED && wiring.pvStringVocColdV > result.idealRegulatorMaxPvV * 0.95) {
            list.add(
                PracticalAdviceItem(
                    id = "voc_cold",
                    category = "Sécurité PV ($coldMinLabel)",
                    title = "Tension à froid critique (${wiring.pvStringVocColdV.roundToInt()} V)",
                    body = "Par temps froid ($coldMinLabel à $coldMaxLabel), Voc augmente d'environ +13%. Assurez-vous que le régulateur MPPT choisi supporte au moins ${result.idealRegulatorMaxPvV} V en entrée.",
                    severity = AdviceSeverity.WARNING
                )
            )
        } else if (input.mode != InstallationMode.GRID_TIED && vmpHot70C < result.resolvedSystemVoltageV + 2.0) {
            list.add(
                PracticalAdviceItem(
                    id = "vmp_hot",
                    category = "Plage MPPT à chaud ($hotCellLabel)",
                    title = "Tension Vmp à $hotCellLabel trop basse (${vmpHot70C.roundToInt()} V)",
                    body = "En plein soleil (cellules à $hotCellLabel), Vmp chute d'environ 16% et risque de passer sous le seuil d'amorçage du MPPT (${result.resolvedSystemVoltageV} V). Ajoutez un module en série par chaîne.",
                    severity = AdviceSeverity.WARNING
                )
            )
        } else {
            list.add(
                PracticalAdviceItem(
                    id = "voc_ok",
                    category = "Plage tension MPPT",
                    title = "Fenêtre Vmp/Voc conforme (${vmpHot70C.roundToInt()} V à $hotCellLabel / ${wiring.pvStringVocColdV.roundToInt()} V à froid)",
                    body = "La chaîne ${wiring.pvSeriesCount}S × ${wiring.pvParallelCount}P reste dans la fenêtre MPPT aussi bien en canicule qu'en hiver.",
                    severity = AdviceSeverity.SUCCESS
                )
            )
        }

        // 8. Multi-string parallel fusing (UTE C 15-712 / IEC 60269-6 gPV & Irm)
        if (wiring.pvParallelCount >= 3) {
            list.add(
                PracticalAdviceItem(
                    id = "string_fuses",
                    category = "Protections gPV & Irm",
                    title = "Fusibles gPV obligatoires (${wiring.pvParallelCount} chaînes)",
                    body = "À partir de 3 chaînes en parallèle (ou avec batteries), protégez chaque chaîne sur + et - par un fusible gPV (CEI 60269-6) vérifiant 1,1×Isc_max ≤ In ≤ Irm (${wiring.pvFuseOrBreakerAmps} A ici).",
                    severity = AdviceSeverity.WARNING
                )
            )
        }

        // 9. Worst-month off-grid winter deficit check
        val minMonthProd = result.monthlyProductionKwh.minOrNull() ?: 0.0
        val minMonthCons = result.monthlyConsumptionKwh.minOrNull() ?: 1.0
        if (input.mode == InstallationMode.OFF_GRID && minMonthProd < minMonthCons * 0.75) {
            val pct = ((minMonthProd / minMonthCons) * 100.0).roundToInt()
            list.add(
                PracticalAdviceItem(
                    id = "winter_deficit",
                    category = "Mois le plus défavorable",
                    title = "Mois critique couvert à $pct%",
                    body = "En site isolé, le dimensionnement pro se calibre sur le mois le plus défavorable (hiver). Inclinez les panneaux à ~${((input.latitude ?: 45.0) + 15).roundToInt()}° ou ajustez la puissance.",
                    severity = AdviceSeverity.INFO
                )
            )
        }

        // 10. Battery technology advice
        if (input.mode != InstallationMode.GRID_TIED) {
            if (input.batteryType == BatteryType.LIFEPO4) {
                val zeroTemp = UnitConverter.formatTemperature(0, unitSystem)
                list.add(
                    PracticalAdviceItem(
                        id = "bat_lifepo4",
                        category = "Stockage Lithium",
                        title = "Équilibrage & Température LiFePO4 (DoD 85%)",
                        body = "Pré-équilibrez les ${result.totalBatteryCount} modules avant câblage en ${result.batterySeriesCount}S × ${result.batteryParallelCount}P. Ne chargez jamais une LiFePO4 sous $zeroTemp sans BMS chauffant.",
                        severity = AdviceSeverity.INFO
                    )
                )
            } else {
                val coldBatTemp = UnitConverter.formatTemperature(10, unitSystem)
                list.add(
                    PracticalAdviceItem(
                        id = "bat_lead",
                        category = "Stockage Plomb",
                        title = "Longévité Plomb Gel/AGM (DoD 50%)",
                        body = "Ne descendez jamais sous 50% de décharge. Effectuez un câblage en diagonale (+ en tête, - en fin du parc parallèle) et appliquez un facteur de correction si local froid (< $coldBatTemp).",
                        severity = AdviceSeverity.INFO
                    )
                )
            }
        }

        // 11. ROI advice
        if (result.profitability.paybackYears in 0.5..8.0) {
            list.add(
                PracticalAdviceItem(
                    id = "roi_good",
                    category = "Rentabilité",
                    title = "Amortissement rapide (${result.profitability.paybackFormatted})",
                    body = "Pour maximiser l'autoconsommation, programmez les appareils énergivores (chauffe-eau, pompe, lave-linge) entre 11h et 16h.",
                    severity = AdviceSeverity.SUCCESS
                )
            )
        }

        return list
    }

    val staticModules: List<PracticalAdviceModule> = listOf(
        PracticalAdviceModule(
            id = "mod_pro_rules",
            title = "Règles normatives (UTE C 15-712-1 / 15-712-2 & EN 50618)",
            subtitle = "Section calculée selon courant, tension, longueur, température et pose",
            tips = listOf(
                "• Critères d'une section câble : S ≥ (2 × ρ × L × I) / ΔU avec ρ = 0,0225 Ω·mm²/m (cuivre à chaud) ET courant admissible corrigé Iz = Iz0 × kt × kg ≥ 1,25 × Isc (UTE C 15-712-1 / HD 60364-5-52).",
                "• Conducteurs souples normalisés : câble solaire H1Z2Z2-K (EN 50618, 120°C âme / UV) côté PV, et cuivre souple classe 5 (NF EN 60228, cosses serties) côté batteries.",
                "• Chutes de tension limites : ≤ 3% max côté PV (1% recommandé) et ≤ 1% à 1,5% côté batterie/convertisseur pour préserver la tension de référence.",
                "• Symétrie des branches parallèles (UTE C 15-712-2) : longueurs et sections strictement identiques sur chaque branche (ou jeu de barres / busbars) ; limiter à 3–4 branches max et vérifier C5/C10 (Peukert).",
                "• Fenêtre MPPT & gPV : vérifier Voc à froid (+13%) < Vmax_MPPT, Vmp à 70°C (-16%) > Vmin_MPPT, et fusibles gPV (CEI 60269-6) vérifiant 1,1×Isc_max ≤ In ≤ Irm."
            )
        ),
        PracticalAdviceModule(
            id = "mod_bad_choices",
            title = "Erreurs de dimensionnement matériel à éviter",
            subtitle = "Cohérence des composants, conducteurs souples et implantation",
            tips = listOf(
                "• Granularité modules PV & batteries : éviter de multiplier des dizaines de petits panneaux ou > 4 branches parallèles de petites batteries (déséquilibre de courant, points chauds MC4, coûts BOS).",
                "• Conducteurs rigides en DC : proscrire le câble rigide (U1000R2V / H07VU) sur les liaisons PV (non anti-UV, incompatible MC4 -> arc DC) et sur cosses batteries/régulateur (rupture/desserrage -> échauffement).",
                "• Implantation régulateur ↔ batteries : placer le régulateur au plus près du parc (≤ 1,5–2 m) pour éviter les pertes Joule et la fausse lecture des seuils d'absorption/floating.",
                "• Charges inductives : vérifier que la puissance crête transitoire de l'onduleur couvre l'appel au démarrage des moteurs (3× à 7×)."
            )
        ),
        PracticalAdviceModule(
            id = "mod_safety",
            title = "Ordre de raccordement & Sécurité",
            subtitle = "Évitez d'endommager le régulateur MPPT lors de la mise en service",
            tips = listOf(
                "1. Toujours raccorder les BATTERIES au régulateur MPPT en premier (détection automatique 12V/24V/48V).",
                "2. Raccorder ensuite les PANNEAUX PV via le sectionneur DC (vérifier la polarité au multimètre avant enclenchement !).",
                "3. Raccorder en dernier le convertisseur / les charges et la mise à la terre (PE) avec parafoudres Type 2 DC et AC.",
                "4. Pour déconnecter : effectuer strictement l'ordre inverse (Charges -> PV -> Batteries)."
            )
        ),
        PracticalAdviceModule(
            id = "mod_mounting",
            title = "Pose, Inclinaison & Ventilation",
            subtitle = "Gagner jusqu'à 12% de rendement réel sur site",
            tips = listOf(
                "• Ventilation arrière : laissez au minimum 8 à 10 cm d'air sous les modules ; chaque +10°C sur les cellules réduit la puissance de ~4%.",
                "• Inclinaison hiver (site isolé) : Latitude + 15° (ex: 55°–60° en France) pour capter le soleil bas et éviter l'accumulation de neige.",
                "• Inclinaison annuelle (réseau) : ~30°–35° plein Sud (ou Est/Ouest 15° pour lisser la courbe matin/soir).",
                "• Ombrage : même l'ombre d'une petite cheminée ou antenne sur 10% d'un panneau peut chuter la production de la chaîne de 50%."
            )
        ),
        PracticalAdviceModule(
            id = "mod_maintenance",
            title = "Maintenance préventive annuelle",
            subtitle = "Assurer une durée de vie de 25+ ans",
            tips = listOf(
                "• À J+30 après mise en service : resserrer tous les borniers DC/AC au couple préconisé (le fluage du cuivre peut desserrer les vis).",
                "• Nettoyage des panneaux : eau déminéralisée + raclette souple tôt le matin (jamais d'eau froide sur verre brûlant en plein midi).",
                "• Tester mensuellement le bouton « Test » de l'interrupteur différentiel 30 mA côté AC.",
                "• Inspecter les témoins des parafoudres DC et AC après chaque épisode orageux."
            )
        )
    )

    fun evaluatePvCable(
        input: SolarProjectInput,
        result: SolarSizingResult,
        rooftopAmbientTempC: Int = 60,
        maxPvDropPct: Double = 3.0,
        safetyCurrentFactor: Double = 1.25
    ): CableAuditMetrics {
        val wiring = result.wiringSpec
        val pvCurrentA = wiring.pvTotalCurrentA.coerceAtLeast(1.0)
        val pvIscTotalA = pvCurrentA * 1.07
        val pvRequiredDesignA = pvIscTotalA * safetyCurrentFactor
        val baseKt = UnitConverter.rooftopDeratingKt(rooftopAmbientTempC)
        val pvKt = if (input.pvCableKind.isRigid) (baseKt * 0.70) else baseKt
        val pvKg = if (wiring.pvParallelCount >= 2) 0.80 else 1.0
        val pvEffectiveIz = baseAmpacityCu30C(input.pvToRegulatorCableMm2) * pvKt * pvKg
        val pvVmp = wiring.pvStringVmpV.coerceAtLeast(12.0)
        val pvDropV = (2.0 * input.pvToRegulatorDistanceM * pvCurrentA * 0.0225) / input.pvToRegulatorCableMm2.coerceAtLeast(0.5)
        val pvDropPct = (pvDropV / pvVmp) * 100.0
        val recPvMm2 = computeRecommendedDcCableMm2(
            currentAmps = pvCurrentA,
            oneWayLengthMeters = input.pvToRegulatorDistanceM,
            voltageV = pvVmp.roundToInt(),
            maxDropPercent = maxPvDropPct,
            deratingFactor = baseKt * pvKg,
            designCurrentOverride = pvRequiredDesignA
        )
        return CableAuditMetrics(
            currentA = pvCurrentA,
            designCurrentA = pvRequiredDesignA,
            voltageV = pvVmp,
            distanceM = input.pvToRegulatorDistanceM,
            selectedMm2 = input.pvToRegulatorCableMm2,
            recommendedMm2 = recPvMm2,
            effectiveIzA = pvEffectiveIz,
            dropV = pvDropV,
            dropPct = pvDropPct,
            maxDropPct = maxPvDropPct,
            isRigid = input.pvCableKind.isRigid
        )
    }

    fun evaluateRegBatteryCable(
        input: SolarProjectInput,
        result: SolarSizingResult,
        maxBatDropPct: Double = 1.5,
        safetyCurrentFactor: Double = 1.25
    ): CableAuditMetrics {
        val regCurrentA = max(result.idealRegulatorAmps.toDouble(), result.recommendedMpptAmps.toDouble()).coerceAtLeast(10.0)
        val requiredDesignCurrent = regCurrentA * safetyCurrentFactor
        val regKt = if (input.regToBatteryCableKind.isRigid) 0.87 else 0.91
        val effectiveIz = baseAmpacityCu30C(input.regToBatteryCableMm2) * regKt
        val voltageV = result.resolvedSystemVoltageV.coerceAtLeast(12).toDouble()
        val regBatDropV = (2.0 * input.regToBatteryDistanceM * regCurrentA * 0.0225) / input.regToBatteryCableMm2.coerceAtLeast(0.5)
        val regBatDropPct = (regBatDropV / voltageV) * 100.0
        val recBatMm2 = computeRecommendedDcCableMm2(
            currentAmps = regCurrentA,
            oneWayLengthMeters = input.regToBatteryDistanceM,
            voltageV = voltageV.roundToInt(),
            maxDropPercent = maxBatDropPct,
            deratingFactor = 0.91,
            designCurrentOverride = requiredDesignCurrent
        )
        return CableAuditMetrics(
            currentA = regCurrentA,
            designCurrentA = requiredDesignCurrent,
            voltageV = voltageV,
            distanceM = input.regToBatteryDistanceM,
            selectedMm2 = input.regToBatteryCableMm2,
            recommendedMm2 = recBatMm2,
            effectiveIzA = effectiveIz,
            dropV = regBatDropV,
            dropPct = regBatDropPct,
            maxDropPct = maxBatDropPct,
            isRigid = input.regToBatteryCableKind.isRigid
        )
    }

    fun computeRecommendedDcCableMm2(
        currentAmps: Double,
        oneWayLengthMeters: Double,
        voltageV: Int,
        maxDropPercent: Double = 2.5,
        deratingFactor: Double = 0.80,
        designCurrentOverride: Double? = null
    ): Int {
        // Hot copper resistivity rho = 0.0225 ohm*mm2/m (UTE C 15-712 / NF C 15-100)
        val maxDeltaV = (voltageV * (maxDropPercent / 100.0)).coerceAtLeast(0.15)
        val requiredDropMm2 = (2.0 * oneWayLengthMeters * currentAmps * 0.0225) / maxDeltaV
        val designCurrent = designCurrentOverride ?: (currentAmps * 1.25)

        val standards = listOf(2 to 2.5, 4 to 4.0, 6 to 6.0, 10 to 10.0, 16 to 16.0, 25 to 25.0, 35 to 35.0, 50 to 50.0, 70 to 70.0, 95 to 95.0, 120 to 120.0)
        return standards.firstOrNull { (_, realMm2) ->
            realMm2 >= requiredDropMm2 && (baseAmpacityCu30C(realMm2) * deratingFactor) >= designCurrent
        }?.first ?: 120
    }
}
