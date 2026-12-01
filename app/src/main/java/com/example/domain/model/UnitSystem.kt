package com.example.domain.model

import java.util.Locale
import kotlin.math.roundToInt

enum class MeasurementUnitSystem(
    val label: String,
    val shortLabel: String,
    val lengthSymbol: String,
    val tempSymbol: String
) {
    METRIC(
        label = "Métrique (m, °C)",
        shortLabel = "Métrique",
        lengthSymbol = "m",
        tempSymbol = "°C"
    ),
    IMPERIAL(
        label = "Impérial (ft, °F)",
        shortLabel = "Impérial",
        lengthSymbol = "ft",
        tempSymbol = "°F"
    )
}

object UnitConverter {
    private const val FEET_PER_METER = 3.280839895013123

    fun metersToFeet(meters: Double): Double = meters * FEET_PER_METER

    fun feetToMeters(feet: Double): Double = feet / FEET_PER_METER

    fun celsiusToFahrenheit(celsius: Double): Double = (celsius * 9.0 / 5.0) + 32.0

    fun celsiusToFahrenheitInt(celsius: Int): Int = celsiusToFahrenheit(celsius.toDouble()).roundToInt()

    fun fahrenheitToCelsius(fahrenheit: Double): Double = (fahrenheit - 32.0) * 5.0 / 9.0

    fun toDisplayLength(meters: Double, system: MeasurementUnitSystem): Double {
        return when (system) {
            MeasurementUnitSystem.METRIC -> meters
            MeasurementUnitSystem.IMPERIAL -> metersToFeet(meters)
        }
    }

    fun fromDisplayLengthToMeters(displayValue: Double, system: MeasurementUnitSystem): Double {
        return when (system) {
            MeasurementUnitSystem.METRIC -> displayValue
            MeasurementUnitSystem.IMPERIAL -> feetToMeters(displayValue)
        }
    }

    fun toDisplayTemperature(celsius: Double, system: MeasurementUnitSystem): Double {
        return when (system) {
            MeasurementUnitSystem.METRIC -> celsius
            MeasurementUnitSystem.IMPERIAL -> celsiusToFahrenheit(celsius)
        }
    }

    fun formatLength(
        meters: Double,
        system: MeasurementUnitSystem,
        decimals: Int = 1
    ): String {
        val value = toDisplayLength(meters, system)
        return if (decimals <= 0) {
            "${value.roundToInt()} ${system.lengthSymbol}"
        } else {
            String.format(Locale.FRANCE, "%.${decimals}f %s", value, system.lengthSymbol)
        }
    }

    fun formatTemperature(
        celsius: Int,
        system: MeasurementUnitSystem
    ): String {
        return when (system) {
            MeasurementUnitSystem.METRIC -> "$celsius°C"
            MeasurementUnitSystem.IMPERIAL -> "${celsiusToFahrenheitInt(celsius)}°F"
        }
    }

    fun formatTemperature(
        celsius: Double,
        system: MeasurementUnitSystem
    ): String {
        return when (system) {
            MeasurementUnitSystem.METRIC -> "${celsius.roundToInt()}°C"
            MeasurementUnitSystem.IMPERIAL -> "${celsiusToFahrenheit(celsius).roundToInt()}°F"
        }
    }

    /**
     * Facteur de déclassement thermique kt (UTE C 15-712-1 / HD 60364-5-52) selon la température ambiante (°C).
     */
    fun rooftopDeratingKt(ambientTempC: Int): Double = when {
        ambientTempC <= 30 -> 1.00
        ambientTempC <= 40 -> 0.91
        ambientTempC <= 50 -> 0.82
        ambientTempC <= 60 -> 0.71
        else -> 0.58
    }
}
