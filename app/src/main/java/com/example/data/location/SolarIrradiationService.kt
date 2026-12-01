package com.example.data.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.example.domain.engine.OfflineIrradiationEstimator
import com.example.domain.model.IrradiationSource
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.coroutines.resume

data class LocalSolarIrradiationData(
    val latitude: Double,
    val longitude: Double,
    val locationLabel: String,
    val dailyAverageHsp: Double,
    val dailyAverageGhi: Double,
    val monthlyHsp: List<Double>,
    val optimalTiltDeg: Int?,
    val source: IrradiationSource
)

class SolarIrradiationService(private val context: Context) {

    private val fusedLocationClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchLocalSolarIrradiation(forceOffline: Boolean): Result<LocalSolarIrradiationData> =
        withContext(Dispatchers.IO) {
            val location = acquireDeviceLocation()
                ?: return@withContext Result.failure(
                    IllegalStateException("Position GPS indisponible. Activez la localisation sur l'appareil ou choisissez une zone dans l'atlas hors-ligne.")
                )

            val lat = location.latitude
            val lon = location.longitude
            val placeName = resolvePlaceName(lat, lon)

            if (!forceOffline && isNetworkAvailable()) {
                // 1) EU PVGIS v5.2 MRcalc (renvoie GHI horizontal H(h)_m + plan optimal H(i_opt)_m, sans clé API)
                fetchFromPvgisMrCalc(lat, lon, placeName)?.let { pvgisMrData ->
                    return@withContext Result.success(pvgisMrData)
                }
                // 2) Fallback PVGIS PVcalc
                fetchFromPvgis(lat, lon, placeName)?.let { pvgisData ->
                    return@withContext Result.success(pvgisData)
                }
                // 3) Fallback global Open-Meteo (GHI shortwave_radiation_sum)
                fetchFromOpenMeteo(lat, lon, placeName)?.let { openMeteoData ->
                    return@withContext Result.success(openMeteoData)
                }
            }

            // Modèle astronomique GPS 100% hors-ligne (GHI horizontal + plan incliné optimal)
            val offlineEstimate = OfflineIrradiationEstimator.estimateFromCoordinates(lat, lon)
            Result.success(
                LocalSolarIrradiationData(
                    latitude = lat,
                    longitude = lon,
                    locationLabel = placeName,
                    dailyAverageHsp = offlineEstimate.dailyAverageHsp,
                    dailyAverageGhi = offlineEstimate.dailyAverageGhi,
                    monthlyHsp = offlineEstimate.monthlyHsp,
                    optimalTiltDeg = offlineEstimate.optimalTiltDeg,
                    source = IrradiationSource.GPS_OFFLINE
                )
            )
        }

    @SuppressLint("MissingPermission")
    private suspend fun acquireDeviceLocation(): Location? {
        val fusedCurrent = withTimeoutOrNull(6500L) {
            suspendCancellableCoroutine<Location?> { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                runCatching {
                    fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                        .addOnSuccessListener { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        if (fusedCurrent != null) return fusedCurrent

        val fusedLast = withTimeoutOrNull(2500L) {
            suspendCancellableCoroutine<Location?> { cont ->
                runCatching {
                    fusedLocationClient.lastLocation
                        .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        if (fusedLast != null) return fusedLast

        val lm = runCatching {
            context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        }.getOrNull() ?: return null

        val lastKnown = runCatching {
            lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        }.getOrNull()
        if (lastKnown != null) return lastKnown

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val provider = when {
                lm.isProviderEnabled(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                else -> null
            }
            if (provider != null) {
                return withTimeoutOrNull(5000L) {
                    suspendCancellableCoroutine { cont ->
                        val executor = Executors.newSingleThreadExecutor()
                        runCatching {
                            lm.getCurrentLocation(provider, null, executor) { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
            }
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun resolvePlaceName(lat: Double, lon: Double): String {
        val coordsLabel = String.format(Locale.US, "%.2f°, %.2f°", lat, lon)
        if (!Geocoder.isPresent()) return "Position GPS ($coordsLabel)"
        return runCatching {
            val geocoder = Geocoder(context, Locale.FRENCH)
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull()
            val city = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
            val country = addr?.countryName
            when {
                !city.isNullOrBlank() && !country.isNullOrBlank() -> "$city, $country"
                !city.isNullOrBlank() -> city
                else -> "Position GPS ($coordsLabel)"
            }
        }.getOrDefault("Position GPS ($coordsLabel)")
    }

    private fun fetchFromPvgisMrCalc(lat: Double, lon: Double, placeName: String): LocalSolarIrradiationData? {
        return runCatching {
            val urlStr = String.format(
                Locale.US,
                "https://re.jrc.ec.europa.eu/api/v5_2/MRcalc?lat=%.4f&lon=%.4f&horirrad=1&optrad=1&outputformat=json",
                lat,
                lon
            )
            val jsonStr = httpGet(urlStr) ?: return null
            val root = JSONObject(jsonStr)
            val monthlyArr = root.optJSONObject("outputs")?.optJSONArray("monthly") ?: return null
            if (monthlyArr.length() < 12) return null

            val daysInMonth = listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
            val monthGhiSums = DoubleArray(12)
            val monthOptSums = DoubleArray(12)
            val monthCounts = IntArray(12)

            for (i in 0 until monthlyArr.length()) {
                val item = monthlyArr.getJSONObject(i)
                val monthIdx = (item.optInt("month", 0) - 1)
                if (monthIdx !in 0..11) continue
                val ghiMonth = item.optDouble("H(h)_m", Double.NaN)
                val optMonth = item.optDouble("H(i_opt)_m", Double.NaN)
                if (!ghiMonth.isNaN() && ghiMonth > 0.0) {
                    val days = daysInMonth[monthIdx]
                    monthGhiSums[monthIdx] += ghiMonth / days
                    monthOptSums[monthIdx] += if (!optMonth.isNaN() && optMonth > 0.0) optMonth / days else ghiMonth / days
                    monthCounts[monthIdx]++
                }
            }
            if (monthCounts.any { it == 0 }) return null

            val monthlyGhi = (0..11).map { m -> monthGhiSums[m] / monthCounts[m] }
            val monthlyHsp = (0..11).map { m -> monthOptSums[m] / monthCounts[m] }
            val estimate = OfflineIrradiationEstimator.estimateFromCoordinates(lat, lon)

            LocalSolarIrradiationData(
                latitude = lat,
                longitude = lon,
                locationLabel = placeName,
                dailyAverageHsp = monthlyHsp.average(),
                dailyAverageGhi = monthlyGhi.average(),
                monthlyHsp = monthlyHsp,
                optimalTiltDeg = estimate.optimalTiltDeg,
                source = IrradiationSource.GPS_ONLINE
            )
        }.getOrNull()
    }

    private fun fetchFromPvgis(lat: Double, lon: Double, placeName: String): LocalSolarIrradiationData? {
        return runCatching {
            val urlStr = String.format(
                Locale.US,
                "https://re.jrc.ec.europa.eu/api/v5_2/PVcalc?lat=%.4f&lon=%.4f&peakpower=1&loss=0&optimalangles=1&outputformat=json",
                lat,
                lon
            )
            val jsonStr = httpGet(urlStr) ?: return null
            val root = JSONObject(jsonStr)
            val outputs = root.optJSONObject("outputs") ?: return null
            val monthlyArr = outputs.optJSONObject("monthly")?.optJSONArray("fixed") ?: return null
            if (monthlyArr.length() < 12) return null

            val daysInMonth = listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
            val monthlyHsp = MutableList(12) { 0.0 }
            for (i in 0 until monthlyArr.length()) {
                val item = monthlyArr.getJSONObject(i)
                val monthIdx = (item.optInt("month", i + 1) - 1).coerceIn(0, 11)
                val monthlyKwhM2 = item.optDouble("H(i)_m", 0.0)
                if (monthlyKwhM2 > 0.0) {
                    monthlyHsp[monthIdx] = monthlyKwhM2 / daysInMonth[monthIdx]
                }
            }
            if (monthlyHsp.any { it <= 0.1 }) return null

            val avgDaily = monthlyHsp.average()
            val optSlope = root.optJSONObject("inputs")
                ?.optJSONObject("mounting_system")
                ?.optJSONObject("fixed")
                ?.optJSONObject("slope")
                ?.optInt("value")

            val absLat = kotlin.math.abs(lat)
            val tiltGain = 1.0 + (absLat / 45.0).coerceAtMost(1.0) * 0.12
            val estGhi = (avgDaily / tiltGain).coerceAtLeast(0.5)

            LocalSolarIrradiationData(
                latitude = lat,
                longitude = lon,
                locationLabel = placeName,
                dailyAverageHsp = avgDaily,
                dailyAverageGhi = estGhi,
                monthlyHsp = monthlyHsp,
                optimalTiltDeg = optSlope,
                source = IrradiationSource.GPS_ONLINE
            )
        }.getOrNull()
    }

    private fun fetchFromOpenMeteo(lat: Double, lon: Double, placeName: String): LocalSolarIrradiationData? {
        return runCatching {
            val urlStr = String.format(
                Locale.US,
                "https://archive-api.open-meteo.com/v1/archive?latitude=%.4f&longitude=%.4f&start_date=2024-01-01&end_date=2024-12-31&daily=shortwave_radiation_sum&timezone=auto",
                lat,
                lon
            )
            val jsonStr = httpGet(urlStr) ?: return null
            val root = JSONObject(jsonStr)
            val daily = root.optJSONObject("daily") ?: return null
            val times = daily.optJSONArray("time") ?: return null
            val rads = daily.optJSONArray("shortwave_radiation_sum") ?: return null
            if (times.length() < 300 || rads.length() < 300) return null

            val monthGhiSums = DoubleArray(12)
            val monthCounts = IntArray(12)
            for (i in 0 until minOf(times.length(), rads.length())) {
                val dateStr = times.optString(i)
                val mjVal = rads.optDouble(i, Double.NaN)
                if (dateStr.length >= 7 && !mjVal.isNaN() && mjVal > 0.0) {
                    val month = dateStr.substring(5, 7).toIntOrNull() ?: continue
                    val idx = (month - 1).coerceIn(0, 11)
                    // shortwave_radiation_sum (MJ/m2/jour) / 3.6 = GHI exact (kWh/m2/jour)
                    monthGhiSums[idx] += (mjVal / 3.6)
                    monthCounts[idx]++
                }
            }
            val monthlyGhi = (0..11).map { m ->
                if (monthCounts[m] > 0) monthGhiSums[m] / monthCounts[m] else return null
            }
            val absLat = kotlin.math.abs(lat)
            val tiltGain = 1.0 + (absLat / 45.0).coerceAtMost(1.0) * 0.12
            val monthlyHsp = monthlyGhi.map { it * tiltGain }
            val estimate = OfflineIrradiationEstimator.estimateFromCoordinates(lat, lon)

            LocalSolarIrradiationData(
                latitude = lat,
                longitude = lon,
                locationLabel = placeName,
                dailyAverageHsp = monthlyHsp.average(),
                dailyAverageGhi = monthlyGhi.average(),
                monthlyHsp = monthlyHsp,
                optimalTiltDeg = estimate.optimalTiltDeg,
                source = IrradiationSource.GPS_ONLINE
            )
        }.getOrNull()
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", "AESOLTEC-Solaris-Android/1.0")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
