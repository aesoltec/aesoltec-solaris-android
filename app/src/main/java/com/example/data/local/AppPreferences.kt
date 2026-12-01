package com.example.data.local

import android.content.Context
import com.example.domain.model.BatteryType
import com.example.domain.model.MeasurementUnitSystem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("Système"),
    LIGHT("Clair"),
    DARK("Sombre Terrain")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isExpertMode: Boolean = false,
    val unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    val currencySymbol: String = "€",
    val defaultPanelPowerWp: Int = 450,
    val defaultSpacingMarginPercent: Double = 15.0,
    val defaultAutonomyDays: Int = 3,
    val defaultBatteryType: BatteryType = BatteryType.LIFEPO4,
    val defaultElectricityRate: Double = 0.25,
    val defaultGridSubscriptionAnnual: Double = 160.0,
    val autoDetectGpsGhi: Boolean = true,
    val forceOfflineMode: Boolean = false,
    val maxPvVoltageDropPercent: Double = 3.0,
    val maxBatteryVoltageDropPercent: Double = 1.5,
    val rooftopAmbientTempC: Int = 60,
    val safetyCurrentFactor: Double = 1.25
)

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings {
        val themeStr = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM)
        val unitStr = prefs.getString(KEY_UNIT_SYSTEM, MeasurementUnitSystem.METRIC.name)
            ?: MeasurementUnitSystem.METRIC.name
        val unitSystem = runCatching { MeasurementUnitSystem.valueOf(unitStr) }
            .getOrDefault(MeasurementUnitSystem.METRIC)
        val batStr = prefs.getString(KEY_BAT_TYPE, BatteryType.LIFEPO4.name) ?: BatteryType.LIFEPO4.name
        val batType = runCatching { BatteryType.valueOf(batStr) }.getOrDefault(BatteryType.LIFEPO4)
        return AppSettings(
            themeMode = theme,
            isExpertMode = prefs.getBoolean(KEY_EXPERT_MODE, false),
            unitSystem = unitSystem,
            currencySymbol = prefs.getString(KEY_CURRENCY, "€") ?: "€",
            defaultPanelPowerWp = prefs.getInt(KEY_PANEL_WP, 450),
            defaultSpacingMarginPercent = prefs.getFloat(KEY_MARGIN_PCT, 15.0f).toDouble(),
            defaultAutonomyDays = prefs.getInt(KEY_AUTONOMY_DAYS, 3),
            defaultBatteryType = batType,
            defaultElectricityRate = prefs.getFloat(KEY_ELEC_RATE, 0.25f).toDouble(),
            defaultGridSubscriptionAnnual = prefs.getFloat(KEY_GRID_SUBSCRIPTION, 160.0f).toDouble(),
            autoDetectGpsGhi = prefs.getBoolean(KEY_AUTO_GPS, true),
            forceOfflineMode = prefs.getBoolean(KEY_FORCE_OFFLINE, false),
            maxPvVoltageDropPercent = prefs.getFloat(KEY_MAX_PV_DROP, 3.0f).toDouble(),
            maxBatteryVoltageDropPercent = prefs.getFloat(KEY_MAX_BAT_DROP, 1.5f).toDouble(),
            rooftopAmbientTempC = prefs.getInt(KEY_ROOF_TEMP, 60),
            safetyCurrentFactor = prefs.getFloat(KEY_SAFETY_FACTOR, 1.25f).toDouble()
        )
    }

    fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        val next = transform(_settings.value)
        save(next)
        _settings.value = next
        return next
    }

    fun reset(): AppSettings {
        val defaults = AppSettings()
        save(defaults)
        _settings.value = defaults
        return defaults
    }

    private fun save(s: AppSettings) {
        prefs.edit()
            .putString(KEY_THEME, s.themeMode.name)
            .putBoolean(KEY_EXPERT_MODE, s.isExpertMode)
            .putString(KEY_UNIT_SYSTEM, s.unitSystem.name)
            .putString(KEY_CURRENCY, s.currencySymbol)
            .putInt(KEY_PANEL_WP, s.defaultPanelPowerWp)
            .putFloat(KEY_MARGIN_PCT, s.defaultSpacingMarginPercent.toFloat())
            .putInt(KEY_AUTONOMY_DAYS, s.defaultAutonomyDays)
            .putString(KEY_BAT_TYPE, s.defaultBatteryType.name)
            .putFloat(KEY_ELEC_RATE, s.defaultElectricityRate.toFloat())
            .putFloat(KEY_GRID_SUBSCRIPTION, s.defaultGridSubscriptionAnnual.toFloat())
            .putBoolean(KEY_AUTO_GPS, s.autoDetectGpsGhi)
            .putBoolean(KEY_FORCE_OFFLINE, s.forceOfflineMode)
            .putFloat(KEY_MAX_PV_DROP, s.maxPvVoltageDropPercent.toFloat())
            .putFloat(KEY_MAX_BAT_DROP, s.maxBatteryVoltageDropPercent.toFloat())
            .putInt(KEY_ROOF_TEMP, s.rooftopAmbientTempC)
            .putFloat(KEY_SAFETY_FACTOR, s.safetyCurrentFactor.toFloat())
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "aesoltec_solaris_prefs"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_EXPERT_MODE = "is_expert_mode"
        private const val KEY_UNIT_SYSTEM = "measurement_unit_system"
        private const val KEY_CURRENCY = "currency_symbol"
        private const val KEY_PANEL_WP = "default_panel_wp"
        private const val KEY_MARGIN_PCT = "default_margin_pct"
        private const val KEY_AUTONOMY_DAYS = "default_autonomy_days"
        private const val KEY_BAT_TYPE = "default_bat_type"
        private const val KEY_ELEC_RATE = "default_elec_rate"
        private const val KEY_GRID_SUBSCRIPTION = "default_grid_subscription_annual"
        private const val KEY_AUTO_GPS = "auto_detect_gps_ghi"
        private const val KEY_FORCE_OFFLINE = "force_offline_mode"
        private const val KEY_MAX_PV_DROP = "max_pv_drop_pct"
        private const val KEY_MAX_BAT_DROP = "max_bat_drop_pct"
        private const val KEY_ROOF_TEMP = "rooftop_ambient_temp_c"
        private const val KEY_SAFETY_FACTOR = "safety_current_factor"
    }
}
