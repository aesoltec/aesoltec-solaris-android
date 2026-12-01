package com.example.data.remote

import com.example.domain.model.ApplianceItem
import com.example.domain.model.ConsumptionInputMode
import com.example.domain.model.InstallationMode
import com.example.domain.model.IrradiationSource
import com.example.domain.model.LoadRegime
import com.example.domain.model.OfflinePanelCatalog
import com.example.domain.model.SolarProjectInput
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt

enum class AiPrimaryGoal(val title: String, val subtitle: String, val targetMode: InstallationMode) {
    REDUCE_BILL(
        title = "Réduire ma facture",
        subtitle = "Autoconsommation raccordée au réseau",
        targetMode = InstallationMode.GRID_TIED
    ),
    FULL_AUTONOMY(
        title = "Autonomie complète",
        subtitle = "Site isolé indépendant avec batteries",
        targetMode = InstallationMode.OFF_GRID
    ),
    BACKUP_SECURITY(
        title = "Sécuriser les coupures",
        subtitle = "Système hybride réseau + stockage secours",
        targetMode = InstallationMode.HYBRID
    )
}

enum class AiBillInputUnit(val label: String) {
    MONTHLY_CURRENCY("par mois"),
    ANNUAL_CURRENCY("par an"),
    ANNUAL_KWH("kWh / an")
}

data class AiSetupRecommendation(
    val projectName: String,
    val resolvedLocationName: String,
    val dailyHsp: Double,
    val estimatedAnnualConsumptionKwh: Double,
    val recommendedMode: InstallationMode,
    val recommendedPanelPowerWp: Int,
    val recommendedSystemVoltageV: Int,
    val recommendedBatteryUnitVoltageV: Int,
    val recommendedBatteryUnitCapacityAh: Int,
    val recommendedAutonomyDays: Int,
    val suggestedAppliances: List<ApplianceItem>,
    val rationale: String
)

fun AiSetupRecommendation.applyToProject(
    base: SolarProjectInput,
    electricityRatePerKwh: Double
): SolarProjectInput {
    val panelArea = OfflinePanelCatalog.presets
        .firstOrNull { it.powerWp == recommendedPanelPowerWp }
        ?.areaM2
        ?: (recommendedPanelPowerWp / 215.0).coerceIn(0.4, 3.0)

    val peakWatts = suggestedAppliances.sumOf { it.totalPowerWatts }.coerceAtLeast(1000)

    return base.copy(
        name = projectName.ifBlank { "Projet IA • $resolvedLocationName" },
        clientLocationName = resolvedLocationName.ifBlank { base.clientLocationName },
        mode = recommendedMode,
        loadRegime = LoadRegime.AC_230V,
        consumptionInputMode = if (suggestedAppliances.isNotEmpty() && recommendedMode == InstallationMode.OFF_GRID) {
            ConsumptionInputMode.APPLIANCES
        } else if (suggestedAppliances.isNotEmpty()) {
            ConsumptionInputMode.APPLIANCES
        } else {
            ConsumptionInputMode.ANNUAL
        },
        annualConsumptionKwh = estimatedAnnualConsumptionKwh.coerceIn(300.0, 50000.0),
        appliances = suggestedAppliances,
        dailyHsp = dailyHsp.coerceIn(1.5, 7.5),
        dailyGhiKwhM2 = (dailyHsp * 0.91).coerceIn(1.5, 7.2),
        monthlyHsp = emptyList(),
        irradiationSource = IrradiationSource.MANUAL,
        panelPowerWp = recommendedPanelPowerWp,
        panelAreaM2 = panelArea,
        systemVoltageV = recommendedSystemVoltageV,
        batteryUnitVoltageV = recommendedBatteryUnitVoltageV,
        batteryUnitCapacityAh = recommendedBatteryUnitCapacityAh,
        autonomyDays = recommendedAutonomyDays.coerceIn(1, 14),
        peakLoadWatts = peakWatts,
        electricityRatePerKwh = electricityRatePerKwh,
        selfConsumptionPercent = recommendedMode.defaultSelfConsumption,
        notes = "Pré-rempli par l'Assistant IA : $rationale"
    )
}

class SolarAiSetupService {

    private val setupSchema = Schema.obj(
        properties = mapOf(
            "projectName" to Schema.string("Short French project title combining goal and city"),
            "resolvedLocationName" to Schema.string("Normalized city and country/region name"),
            "dailyHsp" to Schema.double("Realistic average daily Peak Sun Hours (kWh/m2/day) between 2.2 and 6.8 for this location"),
            "estimatedAnnualConsumptionKwh" to Schema.double("Estimated annual electricity consumption in kWh/year"),
            "recommendedMode" to Schema.enumeration(
                values = listOf("GRID_TIED", "OFF_GRID", "HYBRID"),
                description = "Recommended solar installation mode"
            ),
            "recommendedPanelPowerWp" to Schema.integer("Standard panel wattage Wp: 100, 300, 400, 450, 500, or 550"),
            "recommendedSystemVoltageV" to Schema.integer("System DC voltage: 12, 24, or 48"),
            "recommendedBatteryUnitVoltageV" to Schema.integer("Battery unit voltage: 12 or 24"),
            "recommendedBatteryUnitCapacityAh" to Schema.integer("Battery unit capacity in Ah: 50, 100, 150, 200, 250, or 300"),
            "recommendedAutonomyDays" to Schema.integer("Recommended days of battery autonomy between 1 and 7"),
            "suggestedAppliances" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string("Appliance name in French"),
                        "powerWatts" to Schema.integer("Nominal power in Watts"),
                        "hoursPerDay" to Schema.double("Average daily usage hours between 0.5 and 24.0"),
                        "quantity" to Schema.integer("Number of units >= 1")
                    )
                ),
                description = "3 to 5 typical household appliances whose combined daily kWh matches the user's consumption"
            ),
            "rationale" to Schema.string("Concise 2-sentence explanation in French summarizing why these parameters fit")
        )
    )

    private val model by lazy {
        val config = generationConfig {
            responseMimeType = "application/json"
            responseSchema = setupSchema
        }
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = config
        )
    }

    suspend fun generateSetupRecommendation(
        location: String,
        billAmount: Double,
        billUnit: AiBillInputUnit,
        currencySymbol: String,
        electricityRatePerKwh: Double,
        goal: AiPrimaryGoal
    ): AiSetupRecommendation {
        val billDescription = when (billUnit) {
            AiBillInputUnit.MONTHLY_CURRENCY -> "$billAmount $currencySymbol par mois (tarif local ~ $electricityRatePerKwh $currencySymbol/kWh)"
            AiBillInputUnit.ANNUAL_CURRENCY -> "$billAmount $currencySymbol par an (tarif local ~ $electricityRatePerKwh $currencySymbol/kWh)"
            AiBillInputUnit.ANNUAL_KWH -> "$billAmount kWh par an"
        }

        val prompt = """
            Tu es un ingénieur photovoltaïque expert pour AESOLTEC Solaris.
            À partir des 3 réponses suivantes de l'utilisateur, pré-remplis les paramètres initiaux de son projet solaire :
            1. Localisation : ${location.trim()}
            2. Consommation / facture approximative : $billDescription
            3. Objectif principal : ${goal.title} (${goal.subtitle})

            Règles strictes :
            - Estime dailyHsp de manière réaliste selon la latitude et le climat de la localisation (ex: 3.4 à Paris, 4.6 à Marseille, 5.3 à Casablanca, 5.7 à Dakar).
            - Calcule estimatedAnnualConsumptionKwh de façon cohérente avec la facture fournie.
            - Choisis recommendedMode correspondant à l'objectif (${goal.targetMode.name}).
            - Génère 3 à 5 appareils réalistes dans suggestedAppliances dont la consommation journalière totale (en kWh/j) correspond approximativement à estimatedAnnualConsumptionKwh / 365.
            - Choisis recommendedPanelPowerWp parmi [100, 300, 400, 450, 500, 550].
            - Choisis recommendedSystemVoltageV parmi [12, 24, 48], recommendedBatteryUnitVoltageV parmi [12, 24] (<= recommendedSystemVoltageV), et recommendedBatteryUnitCapacityAh parmi [50, 100, 150, 200, 250, 300].
            - Rédige rationale en français, clair et concis (maximum 2 phrases).
        """.trimIndent()

        val response = withTimeout(60_000L) {
            model.generateContent(prompt)
        }
        val jsonText = response.text ?: throw IllegalStateException("Le modèle IA n'a renvoyé aucune réponse.")
        return parseRecommendationJson(jsonText, location, goal)
    }

    internal fun parseRecommendationJson(
        jsonString: String,
        fallbackLocation: String,
        fallbackGoal: AiPrimaryGoal
    ): AiSetupRecommendation {
        val json = JSONObject(jsonString)

        val modeStr = json.optString("recommendedMode", fallbackGoal.targetMode.name)
        val parsedMode = runCatching { InstallationMode.valueOf(modeStr) }
            .getOrDefault(fallbackGoal.targetMode)

        val validPanelPowers = listOf(100, 150, 200, 250, 300, 350, 400, 450, 500, 550)
        val rawWp = json.optInt("recommendedPanelPowerWp", 450)
        val panelWp = validPanelPowers.minByOrNull { kotlin.math.abs(it - rawWp) } ?: 450

        val rawSysV = json.optInt("recommendedSystemVoltageV", 24)
        val sysV = listOf(12, 24, 48).minByOrNull { kotlin.math.abs(it - rawSysV) } ?: 24

        val rawBatV = json.optInt("recommendedBatteryUnitVoltageV", 12)
        val batV = listOf(12, 24).filter { it <= sysV }.minByOrNull { kotlin.math.abs(it - rawBatV) } ?: 12

        val validAh = listOf(50, 100, 150, 200, 250, 300, 500)
        val rawAh = json.optInt("recommendedBatteryUnitCapacityAh", 150)
        val batAh = validAh.minByOrNull { kotlin.math.abs(it - rawAh) } ?: 150

        val appliancesArray = json.optJSONArray("suggestedAppliances")
        val appliances = buildList {
            if (appliancesArray != null) {
                for (i in 0 until appliancesArray.length()) {
                    val obj = appliancesArray.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isBlank()) continue
                    val watts = obj.optInt("powerWatts", 100).coerceIn(5, 10000)
                    val hours = obj.optDouble("hoursPerDay", 4.0).coerceIn(0.2, 24.0)
                    val qty = obj.optInt("quantity", 1).coerceIn(1, 50)
                    add(
                        ApplianceItem(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            powerWatts = watts,
                            hoursPerDay = (hours * 10.0).roundToInt() / 10.0,
                            quantity = qty,
                            voltageV = 230
                        )
                    )
                }
            }
        }

        return AiSetupRecommendation(
            projectName = json.optString("projectName", "Projet Solaire IA").ifBlank { "Projet Solaire IA" },
            resolvedLocationName = json.optString("resolvedLocationName", fallbackLocation).ifBlank { fallbackLocation },
            dailyHsp = json.optDouble("dailyHsp", 4.5).coerceIn(1.5, 7.5),
            estimatedAnnualConsumptionKwh = json.optDouble("estimatedAnnualConsumptionKwh", 3600.0).coerceIn(200.0, 50000.0),
            recommendedMode = parsedMode,
            recommendedPanelPowerWp = panelWp,
            recommendedSystemVoltageV = sysV,
            recommendedBatteryUnitVoltageV = batV,
            recommendedBatteryUnitCapacityAh = batAh,
            recommendedAutonomyDays = json.optInt("recommendedAutonomyDays", 2).coerceIn(1, 14),
            suggestedAppliances = appliances,
            rationale = json.optString("rationale", "Paramètres dimensionnés automatiquement selon votre profil.")
        )
    }
}
