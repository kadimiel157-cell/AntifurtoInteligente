package com.antifurto.app.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.os.Looper
import com.google.android.gms.location.*
import java.util.Locale

data class LocationReport(
    val latitude: Double,
    val longitude: Double,
    val approximateAddress: String?,
    val timestampMillis: Long,
    val batteryPercent: Int,
    val connected: Boolean
)

class LocationTracker(private val context: Context) {

    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    private var callback: LocationCallback? = null

    @SuppressLint("MissingPermission") // permissão checada antes de chamar (ver AntitheftForegroundService)
    fun startUpdates(intervalSeconds: Int, onUpdate: (LocationReport) -> Unit) {
        stopUpdates()
        val request = LocationRequest.Builder(intervalSeconds * 1000L)
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setMinUpdateIntervalMillis((intervalSeconds * 1000L) / 2)
            .build()

        callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val address = reverseGeocode(loc.latitude, loc.longitude)
                onUpdate(
                    LocationReport(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        approximateAddress = address,
                        timestampMillis = System.currentTimeMillis(),
                        batteryPercent = BatteryUtil.currentLevel(context),
                        connected = NetworkUtil.isConnected(context)
                    )
                )
            }
        }
        fusedClient.requestLocationUpdates(request, callback as LocationCallback, Looper.getMainLooper())
    }

    fun stopUpdates() {
        callback?.let { fusedClient.removeLocationUpdates(it) }
        callback = null
    }

    private fun reverseGeocode(lat: Double, lng: Double): String? = runCatching {
        @Suppress("DEPRECATION")
        Geocoder(context, Locale("pt", "BR")).getFromLocation(lat, lng, 1)
            ?.firstOrNull()?.getAddressLine(0)
    }.getOrNull()

    /** Gera o link privado de acompanhamento (consome o próprio backend do app — ver README seção 5). */
    fun buildTrackingLink(deviceId: String, report: LocationReport): String =
        "https://rastreio.antifurto.app/m/$deviceId?lat=${report.latitude}&lng=${report.longitude}&t=${report.timestampMillis}"
}
